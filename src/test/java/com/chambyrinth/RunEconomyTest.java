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

    @Test void potionPaymentWaitsForConfirmationAndCannotRepeat() {
        var shop=economy.shop(1,3);
        assertFalse(economy.purchase(shop,0,false));
        vitals.coins=100;
        assertTrue(economy.purchase(shop,0,false));
        assertEquals(88,vitals.coins);
        assertTrue(economy.drink(false).contains("已满"));
        assertFalse(economy.purchase(shop,1,false));
        assertEquals(88,vitals.coins);
        assertFalse(shop.sold(1));
        assertTrue(economy.purchase(shop,1,true));
        assertEquals(78,vitals.coins);
        assertSame(shop,economy.shop(1,3));
        assertFalse(economy.purchase(shop,1,true));
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        guns.fire(false);
        economy.drink(true);
        assertEquals(240,guns.energy());
        assertNull(economy.carried());
        assertEquals(RunEconomy.Potion.LIFE,shop.leftAt(1));
        assertTrue(economy.retrieveBottle(economy.shop(1,3),1));
        assertNull(shop.leftAt(1));
        assertEquals(RunEconomy.Potion.LIFE,economy.carried());
        assertEquals(78,vitals.coins);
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
        assertEquals(8,vitals.coins);
        assertEquals(RunEconomy.Potion.LIFE,chest.waiting);
        assertEquals(RunEconomy.Potion.ENERGY,economy.carried());
        assertSame(chest,economy.chest(5,8,RunEconomy.ChestKind.BOSS));
        assertEquals(8,vitals.coins);
        guns.fire(false);economy.drink(true);
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(RunEconomy.Potion.LIFE,chest.lastTaken);
        vitals.health=2;economy.drink(true);
        assertEquals(4,vitals.health);
        assertNull(chest.waiting);assertNull(economy.carried());
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(8,vitals.coins);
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
        economy.drink(true);assertEquals(potion,economy.carried());
        economy.drink(false);assertNull(economy.carried());
        assertTrue(economy.effectText().contains("下一战"));
        for(int i=potion.rooms;i>0;i--) {
            economy.beginBattle();assertTrue(economy.effectText().contains("剩 "+i));
            economy.beginBattle();economy.clearBattle();economy.clearBattle();
        }
        assertEquals("",economy.effectText());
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
