package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.transform.Rotate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.io.IOException;

/** Floor-local one-shots advanced by the gameplay clock (menus freeze them). */
final class PixelFxLayer {
    record Strip(Image image,Rectangle2D[] frames,int originX,int originY,double fps) {}
    private static final Properties atlas=new Properties();
    static {
        try(var input=Objects.requireNonNull(PixelFxLayer.class.getResourceAsStream("/art/pixelfx/atlas.properties"))) {
            atlas.load(input);
        } catch(IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
    private static final Map<String,Strip> strips=new HashMap<>();
    private static final class Burst {
        final ImageView view;
        final Strip strip;
        final double lifetime;
        double age;
        Burst(ImageView view,Strip strip,double lifetime) {
            this.view=view;this.strip=strip;this.lifetime=lifetime;
        }
    }
    private static final class RingBurst {
        final Circle view;
        final double lifetime;
        double age;
        RingBurst(Circle view,double lifetime) { this.view=view;this.lifetime=lifetime; }
    }
    private static final class VineBurst {
        final Group view;
        final double lifetime;
        double age;
        VineBurst(Group view,double lifetime) { this.view=view;this.lifetime=lifetime; }
    }
    private final Group layer;
    private final Pane ui;
    private final ArrayList<Burst> active=new ArrayList<>();
    private final ArrayList<RingBurst> rings=new ArrayList<>();
    private final ArrayList<VineBurst> vines=new ArrayList<>();
    PixelFxLayer(Group layer) { this(layer,null); }
    PixelFxLayer(Group layer,Pane ui) { this.layer=layer;this.ui=ui; }

    static Strip strip(String id) {
        return strips.computeIfAbsent(id,PixelFxLayer::load);
    }
    static ImageView sprite(String id) {
        var strip=strip(id);
        var view=new ImageView(strip.image);
        view.setViewport(strip.frames[0]);
        view.setMouseTransparent(true);
        view.setSmooth(false);
        return view;
    }
    private static Strip load(String id) {
        var url=Objects.requireNonNull(PixelFxLayer.class.getResource("/art/pixelfx/"+id+".png"),id);
        var image=new Image(url.toExternalForm());
        int[] spec=java.util.Arrays.stream(Objects.requireNonNull(atlas.getProperty(id),id).split(","))
                .mapToInt(Integer::parseInt).toArray();
        int w=spec[0],h=spec[1],cols=spec[2],count=spec[3];
        if(image.getWidth()!=w*cols || image.getHeight()!=h*Math.ceilDiv(count,cols))
            throw new IllegalArgumentException("Unexpected PixelFX atlas dimensions for "+id);
        var frames=new Rectangle2D[count];
        for(int i=0;i<count;i++) frames[i]=new Rectangle2D(w*(i%cols),h*(i/cols),w,h);
        return new Strip(image,frames,spec[4],spec[5],spec[6]);
    }
    void play(String id,double x,double y,double size,double seconds) {
        play(id,x,y,size,seconds,0);
    }
    void play(String id,double x,double y,double size,double seconds,double degrees) {
        playOn(layer.getChildren(),id,x,y,size,seconds,degrees);
    }
    void playHud(String id,double x,double y,double size,double seconds) {
        playOn(ui==null?layer.getChildren():ui.getChildren(),id,x,y,size,seconds,0);
    }
    void playRing(double x,double y,double radius,double seconds) {
        var ring=new Circle(radius);
        ring.setFill(Color.color(.12,.64,1,.16));
        ring.setStroke(Color.color(.42,.88,1,.96));
        ring.setStrokeWidth(4);
        ring.setEffect(new DropShadow(14,Color.color(.12,.68,1,.9)));
        ring.setMouseTransparent(true);
        ring.setTranslateX(Math.rint(x));
        ring.setTranslateY(Math.rint(y));
        ring.setScaleX(.90);
        ring.setScaleY(.90);
        layer.getChildren().add(ring);
        rings.add(new RingBurst(ring,seconds));
    }
    void playVineWhip(javafx.geometry.Point2D from,javafx.geometry.Point2D to,double seconds) {
        double length=from.distance(to);
        if(length<1 || seconds<=0) return;
        var canvas=new Canvas(length+8,36);
        canvas.setTranslateY(-18);
        drawPixelVine(canvas.getGraphicsContext2D(),length);
        var view=new Group(canvas);
        view.setMouseTransparent(true);
        view.setTranslateX(Math.rint(from.getX()));
        view.setTranslateY(Math.rint(from.getY()));
        view.getTransforms().add(new Rotate(
                Math.toDegrees(Math.atan2(to.getY()-from.getY(),to.getX()-from.getX())),0,0));
        layer.getChildren().add(view);
        vines.add(new VineBurst(view,seconds));
    }
    private static void drawPixelVine(GraphicsContext graphics,double length) {
        graphics.setImageSmoothing(false);
        int segments=Math.max(2,(int)Math.ceil(length/8));
        double[] centerX=new double[segments+1];
        double[] centerY=new double[segments+1];
        for(int i=0;i<=segments;i++) {
            centerX[i]=length*i/segments;
            centerY[i]=Math.sin(centerX[i]/length*Math.PI*2)*4;
        }
        double[] xPoints=new double[(segments+1)*2];
        double[] yPoints=new double[xPoints.length];
        for(int i=0;i<=segments;i++) {
            int before=Math.max(0,i-1), after=Math.min(segments,i+1);
            double dx=centerX[after]-centerX[before];
            double dy=centerY[after]-centerY[before];
            double normalLength=Math.hypot(dx,dy);
            double normalX=-dy/normalLength;
            double normalY=dx/normalLength;
            double halfWidth=2.5+2.5*i/segments;
            xPoints[i]=centerX[i]+normalX*halfWidth;
            yPoints[i]=centerY[i]+normalY*halfWidth;
            int opposite=2*segments+1-i;
            xPoints[opposite]=centerX[i]-normalX*halfWidth;
            yPoints[opposite]=centerY[i]-normalY*halfWidth;
        }
        graphics.setFill(Color.web("#557a3b"));
        graphics.fillPolygon(xPoints,yPoints,xPoints.length);
    }
    void collectCoins(double walletX,double walletY) {
        var strip=strip("ui/coin-collect");
        if(active.stream().anyMatch(b->b.strip==strip)) return;
        // The native 176x116 frame delivers the coins at (122,25).
        playHud("ui/coin-collect",walletX+88-122,walletY+58-25,176,2.45);
    }
    private void remove(Burst b) {
        if(ui!=null && b.view.getParent()==ui) ui.getChildren().remove(b.view);
        else layer.getChildren().remove(b.view);
    }
    private void playOn(javafx.collections.ObservableList<javafx.scene.Node> nodes,String id,double x,double y,double size,double seconds,double degrees) {
        if(seconds<=0 || size<=0) return;
        if(active.size()>=48) remove(active.removeFirst());
        var view=sprite(id);
        view.setFitWidth(size);view.setPreserveRatio(true);
        view.setRotate(degrees);
        view.setTranslateX(Math.rint(x-size/2));
        view.setTranslateY(Math.rint(y-size*view.getViewport().getHeight()/view.getViewport().getWidth()/2));
        view.setMouseTransparent(true);
        nodes.add(view);
        active.add(new Burst(view,strips.get(id),seconds));
    }
    void update(double dt) {
        active.removeIf(b->{
            b.age+=dt;
            if(b.age>=b.lifetime) {remove(b);return true;}
            int index=(int)(b.strip.frames.length*b.age/b.lifetime);
            b.view.setViewport(b.strip.frames[index]);return false;
        });
        rings.removeIf(ring->{
            ring.age+=dt;
            double progress=Math.clamp(ring.age/ring.lifetime,0,1);
            double scale=.90+.20*progress;
            ring.view.setScaleX(scale);
            ring.view.setScaleY(scale);
            ring.view.setOpacity(1-progress);
            if(progress<1) return false;
            layer.getChildren().remove(ring.view);
            return true;
        });
        vines.removeIf(vine->{
            vine.age+=dt;
            double progress=Math.clamp(vine.age/vine.lifetime,0,1);
            vine.view.setOpacity(1-progress);
            if(progress<1) return false;
            layer.getChildren().remove(vine.view);
            return true;
        });
    }
}
