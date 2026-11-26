package com.chambyrinth;

import javafx.scene.Group;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeadowFxTest {
    @Test void exportedEcologyAndStatusStripsLoadAsTransparentNativePixelFrames() {
        for(String id:new String[]{"critters/butterfly","nature/earth-spike","nature/spore-burst",
                "status/poisoned","status/slowed"}) {
            var view=PixelFxLayer.sprite(id);
            var image=view.getImage();
            var strip=PixelFxLayer.strip(id);
            assertTrue(view.getViewport().getHeight()>16,id);
            for(var frame:strip.frames()) {
                assertTrue(frame.getMaxX()<=image.getWidth(),id);
                assertTrue(frame.getMaxY()<=image.getHeight(),id);
            }
            boolean alpha=false;
            for(int y=0;y<image.getHeight() && !alpha;y++) for(int x=0;x<image.getWidth();x++)
                if((image.getPixelReader().getArgb(x,y)>>>24)>0) {alpha=true;break;}
            assertTrue(alpha,id);
        }
    }

    @Test void loopSamplingAndActualSporeReleaseStayBoundedToTheirTimelines() {
        var butterfly=new MeadowFx("critters/butterfly",32);
        butterfly.sample(-.2);
        assertEquals(128,butterfly.view.getViewport().getWidth());
        butterfly.sample(9.6);
        assertEquals(128,butterfly.view.getViewport().getWidth());
        var spore=new MeadowFx("nature/spore-burst",32);
        for(double t:new double[]{0,.4,.8,1}) {
            spore.sample(t);
            assertTrue(spore.view.getViewport().getMinX()>=0);
            assertTrue(spore.view.getViewport().getMaxX()<=spore.view.getImage().getWidth());
        }
        var roots=new Group();
        var strip=new PixelFxLayer(roots);
        strip.play("nature/spore-burst",24,29,32,1);
        var sprite=(javafx.scene.image.ImageView)roots.getChildren().getFirst();
        for(int i=0;i<16;i++)strip.update(1./16);
        assertNotNull(sprite.getViewport());
        strip.update(.1);
        assertTrue(roots.getChildren().isEmpty());
    }

    @Test void electricStormRingExpandsAndFadesOutCleanly() {
        var roots=new Group();
        var effects=new PixelFxLayer(roots);
        effects.playRing(24,29,42,.4);
        var ring=(Circle)roots.getChildren().getFirst();
        assertEquals(42,ring.getRadius());
        assertEquals(4,ring.getStrokeWidth());
        assertTrue(ring.getEffect() instanceof javafx.scene.effect.DropShadow);
        effects.update(.2);
        assertEquals(.5,ring.getOpacity(),1e-9);
        assertTrue(ring.getScaleX()>0.9);
        effects.update(.21);
        assertTrue(roots.getChildren().isEmpty());
    }

    @Test void vineWhipDrawsAVisibleLashBetweenEnemyAndPlayerAndExpires() {
        var roots=new Group();
        var effects=new PixelFxLayer(roots);
        effects.playVineWhip(new javafx.geometry.Point2D(10,20),
                new javafx.geometry.Point2D(170,100),.32);

        assertEquals(1,roots.getChildren().size());
        var whip=(Group)roots.getChildren().getFirst();
        assertEquals(1,whip.getChildren().size());
        assertTrue(((javafx.scene.canvas.Canvas)whip.getChildren().getFirst()).getWidth()>150);
        effects.update(.16);
        assertEquals(.5,whip.getOpacity(),1e-9);
        effects.update(.17);
        assertTrue(roots.getChildren().isEmpty());
    }
}
