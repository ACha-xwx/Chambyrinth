package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoomBountyTest {
    @Test void bountiesOnlyAppearOnCombatAndEliteRooms() {
        assertNull(RoomBounty.forRoom(12, 1, 2, RoomKind.SHOP));
        assertNotNull(RoomBounty.forRoom(12, 1, 2, RoomKind.COMBAT));
        assertNotNull(RoomBounty.forRoom(12, 1, 2, RoomKind.ELITE));
    }

    @Test void seededRoomsOfferAllFourObjectiveKinds() {
        Set<RoomBounty.Kind> kinds = new HashSet<>();
        for (int room = 0; room < 32; room++)
            kinds.add(RoomBounty.forRoom(12, 2, room, RoomKind.COMBAT).kind());
        assertEquals(Set.of(RoomBounty.Kind.PERFECT_PARRY, RoomBounty.Kind.TRAP_KILL,
                RoomBounty.Kind.SPEED_CLEAR, RoomBounty.Kind.NO_HEALTH_LOSS), kinds);
    }

    @Test void parryBountyPaysOnceAfterTwoPerfectParries() {
        var bounty = new RoomBounty(RoomBounty.Kind.PERFECT_PARRY, 2, 0, 1);
        bounty.start();
        bounty.perfectParry();
        assertEquals(1, bounty.progress());
        bounty.perfectParry();
        assertTrue(bounty.completeOnClear());
        assertFalse(bounty.completeOnClear());
    }

    @Test void trapAndNoHealthBountiesCanFailBeforeClear() {
        var trap = new RoomBounty(RoomBounty.Kind.TRAP_KILL, 3, 0, 1);
        trap.start();
        trap.trapKill();
        trap.trapKill();
        trap.healthLost();
        assertFalse(trap.completeOnClear());

        var noHealth = new RoomBounty(RoomBounty.Kind.NO_HEALTH_LOSS, 1, 0, 1);
        noHealth.start();
        noHealth.healthLost();
        assertTrue(noHealth.failed());
        assertFalse(noHealth.completeOnClear());
    }

    @Test void speedBountyFailsAfterThirtySeconds() {
        var bounty = new RoomBounty(RoomBounty.Kind.SPEED_CLEAR, 1, 30, 1);
        bounty.start();
        bounty.advance(29.99);
        assertTrue(bounty.completeOnClear());

        var late = new RoomBounty(RoomBounty.Kind.SPEED_CLEAR, 1, 30, 1);
        late.start();
        late.advance(30.01);
        assertFalse(late.completeOnClear());
        assertTrue(late.failed());
    }
}
