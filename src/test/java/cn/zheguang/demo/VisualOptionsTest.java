package cn.zheguang.demo;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.prefs.Preferences;
import static org.junit.jupiter.api.Assertions.*;

class VisualOptionsTest {
    @BeforeAll static void toolkit() { try{Platform.startup(()->{});} catch(IllegalStateException started){} }
    private Preferences prefs;
    @BeforeEach void open() { prefs=Preferences.userRoot().node("cn/zheguang/test/"+UUID.randomUUID()); }
    @AfterEach void close() throws Exception { prefs.removeNode(); }
    @Test void persistedValuesClampAndControlActiveGlows() {
        var store=new SettingsStore(prefs);var settings=store.visuals();
        Group fixture=new Group();
        settings.lightFixture(fixture,"传送门",32,48);
        for(var ch:VisualOptions.Channel.values()) {
            settings.set(ch,-7);
            assertEquals(0,new SettingsStore(prefs).visuals().get(ch));
            settings.set(ch,9);
            assertEquals(1,new SettingsStore(prefs).visuals().get(ch));
        }
        settings.set(VisualOptions.Channel.LIGHT,.32);
        assertEquals(.32,fixture.getChildren().getFirst().getOpacity());
        assertFalse(fixture.getChildren().getFirst().isFocusTraversable());
        settings.set(VisualOptions.Channel.FLASH,0);
        HeldWeapon gun=new HeldWeapon();gun.flashOpacityProperty().bind(settings.flashProperty());
        assertEquals(0,gun.flashOpacityProperty().get());
    }
    @Test void lowAndHighSettingsChangeDecorAndShakeButNotHitOrProjectileCount() {
        var settings=new SettingsStore(prefs).visuals();
        var counts=new int[2];
        for(int mode=0; mode<2; mode++) {
            for(var ch:VisualOptions.Channel.values()) settings.set(ch,mode);
            var shots=new ShotField(List.of(),new Random(93));
            double[] shake={0},damage={0};
            shots.visuals(settings,strength->shake[0]=strength);
            shots.trackPrecise(new Object(),()->new SolidBounds(30,-100,3,200),n->damage[0]+=n);
            shots.fire(WeaponState.Profile.SHOTGUN,false,Point2D.ZERO,Point2D.ZERO,0,null);
            assertEquals(5,shots.layer.getChildren().size());
            shots.update(.08,null);
            assertEquals(6,damage[0]);
            assertEquals(mode==0?0:1.25,shake[0]);
            counts[mode]=shots.layer.getChildren().size();
        }
        assertTrue(counts[1]>counts[0]);
    }
}
