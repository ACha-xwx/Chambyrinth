package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeldWeaponAnchorTest {
    @Test
    void leftAndRightPalmAnchorsAreExactMirrorsInsideHandBounds() {
        for (int col = 0; col < 9; col++) {
            assertEquals(63, HeldWeapon.palmX(1, col) + HeldWeapon.palmX(2, col),
                    "Left/Right palm X must mirror around 64px cell center at col=" + col);
            assertEquals(HeldWeapon.palmY(2, col), HeldWeapon.palmY(1, col),
                    "Left/Right palm Y must match at col=" + col);
        }
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int x = HeldWeapon.palmX(row, col);
                int y = HeldWeapon.palmY(row, col);
                assertTrue(x >= 25 && x <= 39, "Palm X out of hero hand bounds: R" + row + "C" + col + "=" + x);
                assertTrue(y >= 35 && y <= 40, "Palm Y out of hero hand bounds: R" + row + "C" + col + "=" + y);
            }
        }
    }

    @Test
    void posePlacesGripAtExactCalibratedPalmCenter() {
        var gun = new HeldWeapon();
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                gun.pose(row, col, 1.0, new Point2D(100, 38.5));
                assertEquals(HeldWeapon.palmX(row, col) + 0.5, gun.getTranslateX(), 1e-9);
                assertEquals(HeldWeapon.palmY(row, col) + 0.5, gun.getTranslateY(), 1e-9);
            }
        }
    }
}
