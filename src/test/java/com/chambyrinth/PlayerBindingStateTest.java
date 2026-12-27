package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerBindingStateTest {
    @Test void repeatedHitsCannotRefreshTheBindOrShortenTheReleaseGrace() {
        var binding=new PlayerBindingState();
        assertTrue(binding.bind(1.5));
        binding.advance(1.0);
        assertTrue(binding.active());
        assertFalse(binding.bind(1.5));
        assertEquals(.5,binding.remaining(),1e-9);

        binding.advance(.5);
        assertFalse(binding.active());
        assertFalse(binding.bind(1.5));
        binding.advance(1.49);
        assertFalse(binding.active());
        assertFalse(binding.bind(1.5));
        binding.advance(.01);
        assertTrue(binding.bind(1.5));
    }

    @Test void longFrameCountsItsTimeOnBothSidesOfRelease() {
        var binding=new PlayerBindingState();
        binding.bind(1.5);
        binding.advance(2.75);
        assertFalse(binding.active());
        assertFalse(binding.bind(1.5));
        binding.advance(.25);
        assertTrue(binding.bind(1.5));
    }

    @Test void clearingThePlayerAlsoClearsReleaseGrace() {
        var binding=new PlayerBindingState();
        binding.bind(1.5);
        binding.advance(1.5);
        binding.clear();
        assertTrue(binding.bind(1.5));
    }

    @Test void damageRemainsAvailableWhilePlayerIsBound() {
        var binding=new PlayerBindingState();
        var vitals=new PlayerVitals();
        binding.bind(1.5);
        assertTrue(binding.active());
        assertTrue(vitals.hit(1));
        assertEquals(5,vitals.shield());
        binding.advance(1.5);
        assertFalse(binding.active());
    }
}
