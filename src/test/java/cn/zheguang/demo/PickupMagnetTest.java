package cn.zheguang.demo;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PickupMagnetTest {
    @Test void pickupWaitsOutsideMagnetRadiusThenMovesAtPixelWorldSpeed() {
        Point2D player=new Point2D(0,0);
        Point2D pickup=new Point2D(PickupMagnet.RADIUS+1,0);
        var outside=PickupMagnet.advance(pickup,player,.1,false);
        assertEquals(pickup,outside.position());
        assertFalse(outside.attracted());

        var pulled=PickupMagnet.advance(new Point2D(80,0),player,.1,false);
        assertTrue(pulled.attracted());
        assertEquals(56,pulled.position().getX(),1e-9);
        assertFalse(pulled.collected());
    }

    @Test void attractionKeepsFollowingAfterItHasStartedAndCollectsAtPlayer() {
        var step=PickupMagnet.advance(new Point2D(56,0),new Point2D(-100,0),.2,true);
        assertTrue(step.attracted());
        assertEquals(8,step.position().getX(),1e-9);
        assertFalse(step.collected());

        var collected=PickupMagnet.advance(step.position(),new Point2D(-100,0),.5,step.attracted());
        assertTrue(collected.collected());
        assertEquals(-100,collected.position().getX(),1e-9);
    }
}
