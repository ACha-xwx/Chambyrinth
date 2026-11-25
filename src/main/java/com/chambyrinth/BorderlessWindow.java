package com.chambyrinth;

import com.almasb.fxgl.app.MainWindow;
import com.almasb.fxgl.dsl.FXGL;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.Pointer;
import javafx.beans.property.DoubleProperty;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
final class BorderlessWindow {
    private static final int GWL_STYLE = -16;
    private static final int GWL_EXSTYLE = -20;
    private static final long WS_CAPTION = 0x00C00000L;
    private static final long WS_THICKFRAME = 0x00040000L;
    private static final long WS_EX_WINDOWEDGE = 0x00000100L;
    private static final long WS_EX_CLIENTEDGE = 0x00000200L;
    private static final long WS_EX_STATICEDGE = 0x00020000L;
    private static final int SWP_NOSIZE = 0x0001;
    private static final int SWP_NOMOVE = 0x0002;
    private static final int SWP_FRAMECHANGED = 0x0020;
    private static final int SWP_NOZORDER = 0x0004;
    private static final int SWP_NOOWNERZORDER = 0x0200;

    private final boolean windows = System.getProperty("os.name", "").startsWith("Windows");
    private WinDef.HWND hwnd;
    private long decoratedStyle;
    private long decoratedExtendedStyle;
    private boolean captured;

    static void bindFxglClientSize(Scene scene) {
        // FXGL 25 caches the decorated frame insets and only ignores them in JavaFX fullscreen.
        // The Scene already reports the client area for both native window styles.
        MainWindow window = FXGL.getWindowService().getWindow$fxgl();
        try {
            Method width = MainWindow.class.getDeclaredMethod("getScaledWidth");
            Method height = MainWindow.class.getDeclaredMethod("getScaledHeight");
            width.setAccessible(true);
            height.setAccessible(true);
            ((DoubleProperty) width.invoke(window)).bind(scene.widthProperty());
            ((DoubleProperty) height.invoke(window)).bind(scene.heightProperty());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot bind FXGL 25 to the window client area", exception);
        }
    }

    void setBorderless(Stage stage, boolean borderless) {
        if (!windows) return;
        if (hwnd == null) hwnd = windowHandle(stage);
        if (!User32.INSTANCE.IsWindow(hwnd)) {
            throw new IllegalStateException("JavaFX returned an invalid native window handle: " + hwnd);
        }
        if (!captured) {
            decoratedStyle = getStyle(GWL_STYLE);
            decoratedExtendedStyle = getStyle(GWL_EXSTYLE);
            captured = true;
        }

        if (borderless) {
            setStyle(GWL_STYLE, decoratedStyle & ~(WS_CAPTION | WS_THICKFRAME));
            setStyle(GWL_EXSTYLE, decoratedExtendedStyle
                    & ~(WS_EX_WINDOWEDGE | WS_EX_CLIENTEDGE | WS_EX_STATICEDGE));
        } else {
            setStyle(GWL_STYLE, decoratedStyle);
            setStyle(GWL_EXSTYLE, decoratedExtendedStyle);
        }
        User32.INSTANCE.SetWindowPos(hwnd, null, 0, 0, 0, 0,
                SWP_NOSIZE | SWP_NOMOVE | SWP_FRAMECHANGED | SWP_NOZORDER | SWP_NOOWNERZORDER);
    }

    long currentStyle() {
        return getStyle(GWL_STYLE);
    }

    boolean hasCaptionAndResizeBorder() {
        long style = currentStyle();
        return (style & WS_CAPTION) == WS_CAPTION && (style & WS_THICKFRAME) != 0;
    }

    boolean isNativeWindowValid() {
        return hwnd != null && User32.INSTANCE.IsWindow(hwnd);
    }

    String nativeWindowHandle() {
        return hwnd == null ? "null" : hwnd.getPointer().toString();
    }

    private long getStyle(int index) {
        return Integer.toUnsignedLong(User32.INSTANCE.GetWindowLong(hwnd, index));
    }

    private void setStyle(int index, long style) {
        User32.INSTANCE.SetWindowLong(hwnd, index, (int) style);
    }

    private static WinDef.HWND windowHandle(Stage stage) {
        try {
            Field peerField = javafx.stage.Window.class.getDeclaredField("peer");
            peerField.setAccessible(true);
            Object peer = peerField.get(stage);
            Method rawHandle = peer.getClass().getMethod("getRawHandle");
            return new WinDef.HWND(new Pointer((long) rawHandle.invoke(peer)));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot access the JavaFX window handle", exception);
        }
    }

}
