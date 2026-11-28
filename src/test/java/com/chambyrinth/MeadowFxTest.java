package com.chambyrinth;

import javafx.scene.Group;
import javafx.geometry.Point2D;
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

    @Test void vineWhipPlantsItsRootAndCracksAtTheTargetBeforeRetracting() {
        var whip=new VineWhip();
        var frames=PixelFxLayer.strip("nature/vine-whip").frames();
        assertFalse(whip.isVisible());
        for(var target:java.util.List.of(new Point2D(110,-17),new Point2D(-48,35),new Point2D(0,75))) {
            whip.windUp(target,.5);
            assertTrue(whip.isVisible());
            assertEquals(frames[8],whip.getViewport());
            whip.strike(target);
            assertEquals(frames[17],whip.getViewport());
            assertEquals(0,whip.localToParent(Point2D.ZERO).magnitude(),1e-5);
            assertEquals(0,whip.localToParent(70,-20).distance(target),1e-5);
            whip.recover(.5);
            assertEquals(frames[30],whip.getViewport());
            whip.recover(1);
            assertFalse(whip.isVisible());
        }
        whip.windUp(new Point2D(80,0),.6);
        whip.recover(.1);
        assertFalse(whip.isVisible(),"An interrupted windup must not show the impact");
    }
}
