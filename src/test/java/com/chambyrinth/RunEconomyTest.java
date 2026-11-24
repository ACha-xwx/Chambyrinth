package com.chambyrinth;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class RunEconomyTest {
    private final PlayerVitals vitals=new PlayerVitals();
    private final WeaponState guns=new WeaponState();
    private final AtomicInteger tickets=new AtomicInteger();
    private final RunEconomy economy=new RunEconomy(134L,vitals,guns,tickets::addAndGet);

    @Test void firstClearAwardsExistingPartsOnceAndLeavesChoiceToThePlayer() {
        for(int seed=0;seed<48;seed++) {
            var weapon=new WeaponState();
            var run=new RunEconomy(seed,new PlayerVitals(),weapon,n->{});
            var first=run.clearRoomChest(1,3,RunEconomy.ChestKind.NORMAL);
            var trajectory=first.part;
            assertEquals(WeaponMod.Slot.TRAJECTORY,trajectory.slot);
            assertNull(weapon.installed(trajectory.slot));
            assertSame(first,run.chest(1,3,RunEconomy.ChestKind.NORMAL));
            run.resolvePart(first,true);
            assertSame(trajectory,weapon.shoot(false,true,false,false,false).trajectory());
            assertNull(run.clearRoomChest(1,3,RunEconomy.ChestKind.NORMAL).part);
            assertNull(run.clearRoomChest(1,5,RunEconomy.ChestKind.NORMAL).part);
            assertNull(run.clearRoomChest(2,3,RunEconomy.ChestKind.NORMAL).part);
            var late=run.clearRoomChest(4,3,RunEconomy.ChestKind.NORMAL);
            var impact=late.part;
            run.resolvePart(late,true);
            weapon.advance(1);
            var combined=weapon.shoot(false,true,false,false,false);
            assertSame(trajectory,combined.trajectory());
            assertSame(impact,combined.impact());
        }
    }

    @Test void existingTrajectoryGetsAComplementaryFirstClearReward() {
        guns.install(WeaponMod.RICOCHET);
        var first=economy.clearRoomChest(1,3,RunEconomy.ChestKind.NORMAL);
        assertEquals(WeaponMod.Slot.IMPACT, first.part.slot);
        economy.resolvePart(first,false);
        assertNull(economy.clearRoomChest(1,3,RunEconomy.ChestKind.NORMAL).part);
        assertSame(WeaponMod.RICOCHET,guns.installed(WeaponMod.Slot.TRAJECTORY));
    }

    @Test void potionPaymentWaitsForConfirmationAndCannotRepeat() {
        var shop=economy.shop(1,3);
        assertFalse(economy.purchase(shop,0,false));
        vitals.coins=100;
        assertTrue(economy.purchase(shop,0,false));
        assertEquals(94,vitals.coins);
        assertTrue(economy.drink().contains("已满"));
        assertFalse(economy.purchase(shop,1,false));
        assertEquals(94,vitals.coins);
        assertFalse(shop.sold(1));
        assertTrue(economy.purchase(shop,1,true));
        assertEquals(90,vitals.coins);
        assertSame(shop,economy.shop(1,3));
        assertFalse(economy.purchase(shop,1,true));
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        guns.fire(false);
        economy.drink();
        assertEquals(240,guns.energy());
        assertNull(economy.carried());
        assertEquals(RunEconomy.Potion.LIFE,shop.leftAt(1));
        assertTrue(economy.retrieveBottle(economy.shop(1,3),1));
        assertNull(shop.leftAt(1));
        assertEquals(RunEconomy.Potion.LIFE,economy.carried());
        assertEquals(90,vitals.coins);
        assertFalse(economy.retrieveBottle(shop,1));
    }
    @Test void buyingAModKeepsThePotionAlreadyInTheBelt() {
        vitals.coins=100;
        assertTrue(economy.purchase(economy.shop(1,3),0,false));
        var shelf=new RunEconomy.Shop(List.of(new RunEconomy.Offer(null,WeaponMod.THIRD,24)));
        assertTrue(economy.purchase(shelf,0,true));
        assertEquals(RunEconomy.Potion.LIFE,economy.carried());
    }
    @Test void stockIsIndependentOfVisitOrder() {
        var mirror=new RunEconomy(134L,new PlayerVitals(),new WeaponState(),n->{});
        var original=economy.shop(2,5);
        mirror.shop(1,8);
        assertEquals(original.goods,mirror.shop(2,5).goods);
        assertNotEquals(original.goods.get(2).potion(),original.goods.get(3).potion());
    }
    @Test void bossRewardCanStayInTheChestAndBePickedUpOnce() {
        vitals.coins=10;
        assertTrue(economy.purchase(economy.shop(3,0),1,false));
        var chest=economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(14,vitals.coins);
        assertEquals(RunEconomy.Potion.LIFE,chest.waiting);
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        assertSame(chest,economy.chest(5,8,RunEconomy.ChestKind.BOSS));
        assertEquals(14,vitals.coins);
        guns.fire(false);economy.drink();
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(RunEconomy.Potion.LIFE,chest.lastTaken);
        vitals.health=2;economy.drink();
        assertEquals(5,vitals.health);
        assertNull(chest.waiting);assertNull(economy.carried());
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(14,vitals.coins);
        assertNull(economy.carried());
    }
    @Test void replacingTheCarriedPotionLeavesItInTheChestForRevisit() {
        vitals.coins=100;
        economy.purchase(economy.shop(1,4),1,true);
        var chest=economy.chest(5,9,RunEconomy.ChestKind.BOSS);
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        assertEquals(RunEconomy.Potion.LIFE,chest.waiting);
        assertTrue(economy.exchangeBottle(chest));
        assertEquals(RunEconomy.Potion.LIFE,economy.carried());
        assertEquals(RunEconomy.Potion.ENERGY,chest.waiting);
        assertSame(chest,economy.chest(5,9,RunEconomy.ChestKind.BOSS));
        assertEquals(RunEconomy.Potion.ENERGY,chest.waiting);
        var receipts=List.copyOf(chest.receipts);
        for (int i=0;i<25;i++) assertTrue(economy.exchangeBottle(chest));
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        assertEquals(RunEconomy.Potion.LIFE,chest.waiting);
        assertEquals(receipts,chest.receipts);
    }
    @Test void effectStartsWithBattleAndClearsOnlyOncePerRoom() {
        vitals.coins=100;
        var shop=economy.shop(1,6);
        var potion=shop.goods.get(2).potion();
        economy.purchase(shop,2,false);
        economy.drink();assertNull(economy.carried());
        assertTrue(economy.effectText().contains("下一战"));
        for(int i=potion.rooms;i>0;i--) {
            economy.beginBattle();assertTrue(economy.effectText().contains("·"+i+"战"));
            economy.beginBattle();economy.clearBattle();economy.clearBattle();
        }
        assertEquals("",economy.effectText());
    }
    private void use(RunEconomy.Potion potion) {
        var chest=new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
        chest.waiting=potion;
        assertTrue(economy.exchangeBottle(chest));
        economy.drink();
        assertNull(economy.carried());
    }

    @Test void combatBottlesStackAndRefreshingOneDoesNotExtendTheOthers() {
        economy.beginBattle();
        use(RunEconomy.Potion.POWER);
        use(RunEconomy.Potion.SAVING);
        assertTrue(economy.power());
        assertTrue(economy.saving());
        assertEquals(1.5,guns.shoot(false,false,false,economy.power(),economy.saving()).power());
        economy.clearBattle();
        economy.beginBattle();
        use(RunEconomy.Potion.POWER);
        economy.clearBattle();
        economy.beginBattle();
        assertTrue(economy.power());
        assertTrue(economy.saving());
        economy.clearBattle();
        economy.beginBattle();
        assertFalse(economy.power());
        assertFalse(economy.saving());
    }

    @Test void restorativeAndDefensiveBottlesWorkDuringCombat() {
        economy.beginBattle();
        assertTrue(vitals.hit(5));
        use(RunEconomy.Potion.ARMOR);
        assertEquals(4,vitals.shield);
        vitals.update(3,false);
        assertEquals(5,vitals.shield);
        vitals.applyPoison();
        use(RunEconomy.Potion.LIFE);
        assertTrue(vitals.poison<0,"full health still permits an antidote");
        use(RunEconomy.Potion.STRIDE);use(RunEconomy.Potion.DASH);
        assertEquals(1.3,economy.walkMultiplier());
        assertEquals(.55,economy.dashCooldownMultiplier());
    }

    @Test void fieldRewardsCanBuyWorkingPartsAndNeverRefillAnOrdinaryRoomByDefault() {
        for(int i=0;i<4;i++) economy.chest(1,i,RunEconomy.ChestKind.NORMAL);
        var shelf=economy.shop(1,9);
        assertTrue(vitals.coins>=12);
        assertEquals(WeaponMod.Slot.TRAJECTORY,shelf.goods.get(4).mod().slot);
        assertEquals(WeaponMod.Slot.IMPACT,shelf.goods.get(5).mod().slot);
        assertTrue(economy.purchase(shelf,4,true));
        assertSame(shelf.goods.get(4).mod(),guns.installed(WeaponMod.Slot.TRAJECTORY));
        assertFalse(economy.purchase(shelf,4,true));
        for(var stage:GrassBattle.STAGES) {
            var budget=new WeaponState();
            for(int shots=0;shots<stage.minGroup()*3;shots++) {
                budget.fire(false);budget.advance(1);
            }
            budget.restore(stage.energy());
            assertTrue(budget.energy()<budget.capacity());
        }
    }

    @Test void passiveOffersAreStableAndFilteredAcrossBothWorkshops() {
        var reached=EnumSet.noneOf(RunEconomy.Passive.class);
        for(int seed=0;seed<400;seed++) {
            var v=new PlayerVitals();var w=new WeaponState();
            var run=new RunEconomy(seed,v,w,n->{});
            assertFalse(run.passivePending(1));
            var choices=run.passives(3);
            assertEquals(3,choices.size());assertSame(choices,run.passives(3));
            assertTrue(choices.stream().filter(RunEconomy.Passive::immunity).count()<=1);
            var picked=choices.getFirst();reached.add(picked);
            assertTrue(run.choose(3,picked));assertFalse(run.choose(3,picked));
            assertFalse(run.passives(5).contains(picked));
            if(picked==RunEconomy.Passive.CELL) assertEquals(340,w.capacity());
            if(picked==RunEconomy.Passive.HEART) assertEquals(7,v.maxHealth);
            if(picked==RunEconomy.Passive.SHIELD) assertEquals(7,v.maxShield);
            if(picked==RunEconomy.Passive.ARC) assertEquals(85,run.shieldHalfAngle());
        }
        assertEquals(EnumSet.allOf(RunEconomy.Passive.class),reached);
    }
    @Test void lootTableCoversAllRewardsAndEliteGuarantee() {
        Set<String> results=new HashSet<>();
        for(int id=0;id<250;id++) {
            var v=new PlayerVitals();var run=new RunEconomy(414L,v,new WeaponState(),n->{});
            var c=run.chest(2,id,RunEconomy.ChestKind.ELITE);
            assertTrue(v.coins>=4);
            if(c.part!=null) results.add("mod");
            if(run.carried()!=null) results.add(run.carried().rooms>0?"temp":"restore");
            c.receipts.stream().filter(s->s.contains("券")).findAny().ifPresent(s->results.add("ticket"));
            if(v.coins==16) results.add("coins");
        }
        assertEquals(Set.of("mod","temp","restore","ticket","coins"),results);
    }
}
