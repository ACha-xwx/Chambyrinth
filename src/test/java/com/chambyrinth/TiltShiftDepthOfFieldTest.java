package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TiltShiftDepthOfFieldTest {
    @Test void disablingDepthOfFieldAlsoDisablesItsCustomViewportClip() {
        assertTrue(TiltShiftDepthOfField.depthOfFieldActive(true, .01));
        assertFalse(TiltShiftDepthOfField.depthOfFieldActive(true, 0));
        assertFalse(TiltShiftDepthOfField.depthOfFieldActive(false, .58));
    }

    @Test void focusBandIsUntouchedAndBothScreenEdgesReachFullBlur() {
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .36), 1e-9);
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .56), 1e-9);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, 0) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, 1) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, .26) > .4);
    }

    @Test void focusFallsOffTowardHorizontalEdgesAndCorners() {
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .46), 1e-9);
        assertTrue(TiltShiftDepthOfField.blurWeight(0, .46) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(1, .46) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.05, .30) > .95);
    }
}
