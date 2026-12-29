package com.chambyrinth;

import org.junit.jupiter.api.Test;
import javafx.geometry.Point2D;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class RunEconomyTest {
    @Test void nullPassiveDoesNotConsumeOrChangeTheDeal() {
        var guns = new WeaponState();
        var run = new RunEconomy(16, new PlayerVitals(guns), guns, ignored -> {});
        var offered = run.passives(3);
        assertFalse(run.choose(3, null));
        assertEquals(offered, run.passives(3));
        assertTrue(run.choose(3, offered.getFirst()));
    }

    private final PlayerVitals vitals=new PlayerVitals();
    private final WeaponState guns=new WeaponState();
    private final AtomicInteger tickets=new AtomicInteger();
    private final RunEconomy economy=new RunEconomy(134L,vitals,guns,tickets::addAndGet);

    @Test void secondLoopRegeneratesShopAndChestRollsForReusedFloorNumbers() {
        record ChestRoll(int coins,int tickets,RunEconomy.Potion waiting,
                         WeaponState.Profile weapon,WeaponMod part) {}
        var firstWeapons=new WeaponState();
        var firstRun=new RunEconomy(134L,new PlayerVitals(firstWeapons),firstWeapons,ignored -> {});
        var firstLoopCompatibility=new WeaponState();
        var compatibilityRun=new RunEconomy(134L,new PlayerVitals(firstLoopCompatibility),firstLoopCompatibility,ignored -> {});
        firstRun.enterFreshFloor(1);
        compatibilityRun.enterFreshFloor(1,1);
        var firstShops=new ArrayList<List<RunEconomy.Offer>>();
        var firstChests=new ArrayList<ChestRoll>();
        var compatibilityShops=new ArrayList<List<RunEconomy.Offer>>();
        var compatibilityChests=new ArrayList<ChestRoll>();
        for(int id=0;id<24;id++) {
            firstShops.add(firstRun.shop(1,id).goods);
            var firstChest=firstRun.prepareChest(1,id,RunEconomy.ChestKind.NORMAL);
            firstChests.add(new ChestRoll(firstChest.coins,firstChest.tickets,firstChest.waiting,
                    firstChest.weapon,firstChest.part));
            compatibilityShops.add(compatibilityRun.shop(1,id).goods);
            var compatibilityChest=compatibilityRun.prepareChest(1,id,RunEconomy.ChestKind.NORMAL);
            compatibilityChests.add(new ChestRoll(compatibilityChest.coins,compatibilityChest.tickets,
                    compatibilityChest.waiting,compatibilityChest.weapon,compatibilityChest.part));
        }
        assertEquals(firstShops,compatibilityShops);
        assertEquals(firstChests,compatibilityChests);

        firstRun.enterFreshFloor(1,2);
        var secondShops=new ArrayList<List<RunEconomy.Offer>>();
        var secondChests=new ArrayList<ChestRoll>();
        for(int id=0;id<24;id++) {
            secondShops.add(firstRun.shop(1,id).goods);
            var chest=firstRun.prepareChest(1,id,RunEconomy.ChestKind.NORMAL);
            secondChests.add(new ChestRoll(chest.coins,chest.tickets,chest.waiting,chest.weapon,chest.part));
        }
        assertNotEquals(firstShops,secondShops);
        assertNotEquals(firstChests,secondChests);
    }

    @Test void duplicateRewardPreviewsTheGunThatWillActuallyReceiveIt() {
        assertTrue(guns.unlock(WeaponState.Profile.SHOTGUN));
        assertTrue(guns.receive(WeaponMod.POWER));
        assertSame(WeaponState.Profile.SHOTGUN, economy.switchFor(WeaponMod.POWER));
        assertTrue(guns.receive(WeaponMod.POWER));
        assertSame(WeaponState.Profile.SHOTGUN, guns.equipped());
        assertTrue(economy.storeOnly(WeaponMod.POWER));
    }

    @Test void codexRemembersWorkshopAndForgePartsButNotUnvisitedShelves() {
        var shelf = economy.shop(1, 12);
        assertFalse(economy.codexUnlocked(shelf.goods.get(4).mod()));
        assertTrue(guns.acquire(WeaponMod.POWER));
        assertTrue(guns.acquire(WeaponMod.POWER));
        assertTrue(guns.forge(WeaponMod.POWER, WeaponMod.POWER, WeaponMod.LIGHT));
        assertFalse(guns.owns(WeaponMod.POWER));
        assertTrue(economy.codexUnlocked(WeaponMod.POWER));
        assertTrue(economy.codexUnlocked(WeaponMod.LIGHT));
    }

    @Test void firstClearOnFormerPartFloorsUsesTheOrdinaryLootTable() {
        for(int seed=0;seed<48;seed++) {
            var run=new RunEconomy(seed,new PlayerVitals(),new WeaponState(),n->{});
            for (int stage : List.of(1,4)) {
                var first=run.prepareChest(stage,3,RunEconomy.ChestKind.NORMAL);
                assertSame(first,run.chest(stage,3,RunEconomy.ChestKind.NORMAL));
            }
        }
    }

    @Test void newRunsStartWithOnlyThePistolAndChestWeaponsUnlockOnce() {
        var weapons=new WeaponState();
        assertEquals(Set.of(WeaponState.Profile.PISTOL),weapons.unlockedWeapons());
        var run=new RunEconomy(51,new PlayerVitals(weapons),weapons,n->{});
        int id=0;
        var seen=EnumSet.of(WeaponState.Profile.PISTOL);
        while (seen.size()<WeaponState.WEAPONS.size()) {
            var kind = id % 2 == 0 ? RunEconomy.ChestKind.NORMAL : RunEconomy.ChestKind.ELITE;
            int stage = kind == RunEconomy.ChestKind.NORMAL ? 1 : 2;
            while (id < 1000 && run.prepareChest(stage,id,kind).weapon == null) id++;
            assertTrue(id < 1000);
            var previouslyOwned=weapons.unlockedWeapons();
            var chest=run.chest(stage,id,kind);
            assertNotNull(chest.weapon);
            assertTrue(seen.add(chest.weapon));
            if (previouslyOwned.size()==2) {
                assertFalse(chest.weaponTaken);
                assertEquals(previouslyOwned,weapons.unlockedWeapons());
                assertSame(chest,run.chest(stage,id,kind));
                assertTrue(run.replaceWeapon(chest,weapons.equipped()));
                assertFalse(run.replaceWeapon(chest,weapons.equipped()));
            }
            assertTrue(chest.weaponTaken);
            assertEquals(2,weapons.unlockedWeapons().size());
            assertTrue(weapons.unlocked(chest.weapon));
            assertNull(chest.part);
            assertSame(chest,run.chest(stage,id,kind));
            assertEquals(1,chest.receipts.stream().filter(text -> text.startsWith("获得武器")).count());
            id++;
        }
        var fallback=run.chest(5,id,RunEconomy.ChestKind.BOSS);
        assertNull(fallback.weapon);
        assertNotNull(fallback.part);
    }

    private static void collectAllModels(WeaponState weapons) {
        assertTrue(weapons.unlock(WeaponState.Profile.SHOTGUN));
        assertTrue(weapons.replaceWeapon(WeaponState.Profile.SHOTGUN, WeaponState.Profile.SMG));
        assertTrue(weapons.replaceWeapon(WeaponState.Profile.SMG, WeaponState.Profile.SNIPER));
    }

    @Test void bossChestAlwaysContainsRestorationAndAnUnownedWeapon() {
        var weapons=new WeaponState();
        var run=new RunEconomy(77,new PlayerVitals(weapons),weapons,n->{});
        var kind=RunEconomy.ChestKind.BOSS;
        var chest=run.prepareChest(5,8,kind);
        assertNotNull(chest.waiting);
        assertNotNull(chest.weapon);
        assertEquals(0,chest.coins);
        assertEquals(0,chest.tickets);
        assertNull(chest.part);
        collectAllModels(weapons);
        var full=run.chest(5,8,kind);
        assertSame(chest,full);
        assertNotNull(run.carried());
        assertEquals(0,run.carried().rooms);
        assertNull(full.weapon);
        assertNotNull(full.part);
    }

    @Test void floorsOneAndTwoShareOneGuaranteeEvenWhenFloorOneIsSkipped() {
        for (int stage : List.of(1,2)) for (var kind : List.of(RunEconomy.ChestKind.NORMAL,RunEconomy.ChestKind.ELITE)) {
            var weapons=new WeaponState();
            var run=new RunEconomy(9301,new PlayerVitals(weapons),weapons,n->{});
            assertFalse(run.guaranteedWeaponChestPending(3));
            assertTrue(run.guaranteedWeaponChestPending(stage));
            var chest=run.chest(stage,0,kind);
            assertTrue(chest.weaponTaken);
            assertFalse(run.guaranteedWeaponChestPending(1));
            assertFalse(run.guaranteedWeaponChestPending(2));
            var rolled=run.prepareChest(2,1,kind).weapon;
            assertSame(rolled,run.chest(2,1,kind).weapon);
        }
    }

    @Test void consecutiveRunsAvoidRepeatingThePreviousGuaranteedWeapon() {
        var remembered=new java.util.concurrent.atomic.AtomicReference<WeaponState.Profile>();
        var firstWeapons=new WeaponState();
        var firstRun=new RunEconomy(771,new PlayerVitals(firstWeapons),firstWeapons,n->{},
                remembered::get,remembered::set);
        var first=firstRun.chest(1,0,RunEconomy.ChestKind.NORMAL).weapon;
        assertNotNull(first);
        assertEquals(first,remembered.get());

        var nextWeapons=new WeaponState();
        var nextRun=new RunEconomy(771,new PlayerVitals(nextWeapons),nextWeapons,n->{},
                remembered::get,remembered::set);
        var next=nextRun.chest(1,0,RunEconomy.ChestKind.NORMAL).weapon;
        assertNotNull(next);
        assertNotEquals(first,next);
        assertEquals(next,remembered.get());
    }

    @Test void exhaustedWeaponPoolTurnsRemainingGuaranteesIntoParts() {
        var weapons = new WeaponState();
        collectAllModels(weapons);
        var run = new RunEconomy(9302, new PlayerVitals(weapons), weapons, n -> {});
        var chest = run.chest(1, 0, RunEconomy.ChestKind.NORMAL);
        assertNull(chest.weapon);
        assertNotNull(chest.part);
        assertFalse(run.guaranteedWeaponChestPending(2));
    }

    @Test void ordinaryAndEliteChestsPayOnlyTheirBaseCoinsOnce() {
        for (var kind : List.of(RunEconomy.ChestKind.NORMAL,RunEconomy.ChestKind.ELITE)) {
            var player=new PlayerVitals();
            var weapons=new WeaponState();
            var run=new RunEconomy(134,player,weapons,n->{});
            int id=0;
            int expectedCoins=kind==RunEconomy.ChestKind.ELITE?4:3;
            assertEquals(0,player.coins());
            assertTrue(weapons.spendEnergy(60));
            var chest=run.chest(1,id,kind);
            assertTrue(chest.receipts.contains("金币 +"+expectedCoins));
            assertEquals(expectedCoins,player.coins());
            assertEquals(180,weapons.energy());
            assertSame(chest,run.chest(1,id,kind));
            assertEquals(expectedCoins,player.coins());
        }
    }

    @Test void potionPaymentWaitsForConfirmationAndCannotRepeat() {
        var shop=economy.shop(1,3);
        assertFalse(economy.purchase(shop,0,false));
        vitals.setCoins(100);
        assertTrue(economy.purchase(shop,0,false));
        assertEquals(94,vitals.coins());
        assertTrue(economy.drink().contains("已满"));
        assertFalse(economy.purchase(shop,1,false));
        assertEquals(94,vitals.coins());
        assertFalse(shop.sold(1));
        assertTrue(economy.purchase(shop,1,true));
        assertEquals(90,vitals.coins());
        assertSame(shop,economy.shop(1,3));
        assertFalse(economy.purchase(shop,1,true));
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,economy.carried());
        guns.fire(false);
        economy.drink();
        assertEquals(240,guns.energy());
        assertNull(economy.carried());
        assertEquals(RunEconomy.Potion.LIFE_SMALL,shop.leftAt(1));
        assertTrue(economy.retrieveBottle(economy.shop(1,3),1));
        assertNull(shop.leftAt(1));
        assertEquals(RunEconomy.Potion.LIFE_SMALL,economy.carried());
        assertEquals(90,vitals.coins());
        assertFalse(economy.retrieveBottle(shop,1));
    }
    @Test void buyingAModKeepsThePotionAlreadyInTheBelt() {
        vitals.setCoins(100);
        assertTrue(economy.purchase(economy.shop(1,3),0,false));
        var shelf=new RunEconomy.Shop(List.of(new RunEconomy.Offer(null,WeaponMod.THIRD,24)));
        assertTrue(economy.purchase(shelf,0,true));
        assertEquals(RunEconomy.Potion.LIFE_SMALL,economy.carried());
    }
    @Test void stockIsIndependentOfVisitOrder() {
        var mirror=new RunEconomy(134L,new PlayerVitals(),new WeaponState(),n->{});
        var original=economy.shop(2,5);
        mirror.shop(1,8);
        assertEquals(original.goods,mirror.shop(2,5).goods);
        assertNotEquals(original.goods.get(2).potion(),original.goods.get(3).potion());
    }
    @Test void bossRewardCanStayInTheChestAndBePickedUpOnce() {
        vitals.setCoins(20);
        assertTrue(economy.purchase(economy.shop(1,0),1,false));
        economy.prepareChest(5,8,RunEconomy.ChestKind.BOSS).waiting=RunEconomy.Potion.LIFE_LARGE;
        var chest=economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(16,vitals.coins());
        assertEquals(RunEconomy.Potion.LIFE_LARGE,chest.waiting);
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,economy.carried());
        assertSame(chest,economy.chest(5,8,RunEconomy.ChestKind.BOSS));
        assertEquals(16,vitals.coins());
        guns.fire(false);economy.drink();
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(RunEconomy.Potion.LIFE_LARGE,chest.lastTaken);
        vitals.setHealth(2);economy.drink();
        assertEquals(4,vitals.health());
        assertNull(chest.waiting);assertNull(economy.carried());
        economy.chest(5,8,RunEconomy.ChestKind.BOSS);
        assertEquals(16,vitals.coins());
        assertNull(economy.carried());
    }
    @Test void replacingTheCarriedPotionLeavesItInTheChestForRevisit() {
        vitals.setCoins(100);
        economy.purchase(economy.shop(1,4),1,true);
        economy.prepareChest(5,9,RunEconomy.ChestKind.BOSS).waiting=RunEconomy.Potion.LIFE_LARGE;
        var chest=economy.chest(5,9,RunEconomy.ChestKind.BOSS);
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,economy.carried());
        assertEquals(RunEconomy.Potion.LIFE_LARGE,chest.waiting);
        assertTrue(economy.exchangeBottle(chest));
        assertEquals(RunEconomy.Potion.LIFE_LARGE,economy.carried());
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,chest.waiting);
        assertSame(chest,economy.chest(5,9,RunEconomy.ChestKind.BOSS));
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,chest.waiting);
        var receipts=List.copyOf(chest.receipts);
        for (int i=0;i<25;i++) assertTrue(economy.exchangeBottle(chest));
        assertEquals(RunEconomy.Potion.ENERGY_SMALL,economy.carried());
        assertEquals(RunEconomy.Potion.LIFE_LARGE,chest.waiting);
        assertEquals(receipts,chest.receipts);
    }
    @Test void effectStartsWithBattleAndClearsOnlyOncePerRoom() {
        vitals.setCoins(100);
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

    @Test void combatBottlesAddDurationWithoutExtendingOtherEffects() {
        economy.beginBattle();
        use(RunEconomy.Potion.POWER);
        use(RunEconomy.Potion.SAVING);
        assertTrue(economy.power());
        assertTrue(economy.saving());
        assertEquals(1.425,guns.shoot(false,false,false,economy.power(),economy.saving()).power());
        economy.clearBattle();
        economy.beginBattle();
        use(RunEconomy.Potion.POWER);
        economy.clearBattle();
        economy.beginBattle();
        assertTrue(economy.power());
        assertTrue(economy.saving());
        economy.clearBattle();
        economy.beginBattle();
        assertTrue(economy.power());
        assertFalse(economy.saving());
        economy.clearBattle();
        economy.beginBattle();
        assertFalse(economy.power());
    }

    private void spend(WeaponState weapons,int points) {
        for(int i=0;i<points;i++) {
            weapons.fire(false);
            weapons.advance(1);
        }
    }

    @Test void bothRestorativeBottleSizesUseTheirOwnAmountAndCapAtMaximum() {
        economy.beginBattle();
        vitals.setHealth(1);
        use(RunEconomy.Potion.LIFE_SMALL);
        assertEquals(2,vitals.health());
        use(RunEconomy.Potion.LIFE_LARGE);
        assertEquals(4,vitals.health());
        vitals.setHealth(vitals.maxHealth()-1);
        use(RunEconomy.Potion.LIFE_LARGE);
        assertEquals(vitals.maxHealth(),vitals.health());
        var chest=new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
        chest.waiting=RunEconomy.Potion.LIFE_SMALL;
        economy.exchangeBottle(chest);
        assertTrue(economy.drink().contains("已满"));
        assertSame(RunEconomy.Potion.LIFE_SMALL,economy.carried());
        spend(guns,230);
        use(RunEconomy.Potion.ENERGY_SMALL);
        assertEquals(110,guns.energy());
        spend(guns,110);
        use(RunEconomy.Potion.ENERGY_LARGE);
        assertEquals(200,guns.energy());
        use(RunEconomy.Potion.ENERGY_LARGE);
        assertEquals(240,guns.energy());
    }

    @Test void restorativeAndDefensiveBottlesWorkDuringCombat() {
        economy.beginBattle();
        assertTrue(vitals.hit(5));
        use(RunEconomy.Potion.ARMOR);
        assertEquals(4,vitals.shield());
        vitals.update(3,false);
        assertEquals(5,vitals.shield());
        vitals.applyPoison();
        use(RunEconomy.Potion.LIFE_SMALL);
        assertTrue(vitals.poison()<0,"full health still permits an antidote");
        use(RunEconomy.Potion.STRIDE);use(RunEconomy.Potion.DASH);
        assertEquals(1.3,economy.walkMultiplier());
        assertEquals(.55,economy.dashCooldownMultiplier());
    }

    @Test void shopStartsAtBasePricesAndAddsTwoPerFloor() {
        var pairs = new java.util.HashSet<java.util.Set<WeaponMod.Slot>>();
        for(int stage=1;stage<=5;stage++) for (int room=1;room<=20;room++) {
            var shelf=economy.shop(stage,room);
            int extra=2*(stage-1);
            assertEquals(6,shelf.goods.size());
            assertEquals(List.of(6+extra,4+extra,6+extra,6+extra),
                    shelf.goods.stream().limit(4).map(RunEconomy.Offer::price).toList());
            var first = shelf.goods.get(4).mod().slot;
            var second = shelf.goods.get(5).mod().slot;
            assertNotEquals(first,second);
            pairs.add(java.util.Set.of(first,second));
            for (var offer : shelf.goods.subList(4,6))
                assertEquals((offer.mod().slot == WeaponMod.Slot.IMPACT ? 8 : 10)+extra,offer.price());
        }
        assertEquals(3,pairs.size());
    }

    @Test void firstClearCoversEitherMainPartOrBothBasicPotionsEvenWithNoPickup() {
        for(int stage=1;stage<=5;stage++) {
            for(int balance : List.of(0,3,9,10,16,25,50)) {
                for(boolean buyPart : List.of(false,true)) {
                    var player=new PlayerVitals();
                    var weapons=new WeaponState();
                    var run=new RunEconomy(134,player,weapons,n->{});
                    run.enterFreshFloor(stage);
                    var shop=run.shop(stage,9); // shelves are created before entering combat
                    assertEquals(0,run.shopCredit(shop));
                    run.beginBattle();
                    player.setCoins(balance);
                    run.clearBattle();
                    int kit=shop.goods.get(0).price()+shop.goods.get(1).price();
                    int credit=Math.max(0,kit-balance);
                    assertEquals(credit,run.shopCredit(shop));
                    assertEquals(balance,player.coins());
                    if(buyPart) {
                        assertFalse(run.purchase(shop,4,false));
                        assertEquals(credit,run.shopCredit(shop));
                        assertTrue(run.purchase(shop,4,true));
                        assertSame(shop.goods.get(4).mod(),weapons.installed(shop.goods.get(4).mod().slot));
                        assertEquals(balance-Math.max(0,shop.goods.get(4).price()-credit),player.coins());
                        assertFalse(run.purchase(shop,4,true));
                    } else {
                        assertTrue(run.purchase(shop,0,false));
                        assertFalse(run.purchase(shop,1,false));
                        assertTrue(run.purchase(shop,1,true));
                        assertEquals(RunEconomy.Potion.LIFE_SMALL,shop.leftAt(1));
                        assertEquals(RunEconomy.Potion.ENERGY_SMALL,run.carried());
                        assertEquals(Math.max(0,balance-kit),player.coins());
                        assertEquals(0,run.shopCredit(shop));
                    }
                }
            }
        }
    }

    @Test void shopCreditCannotBeBankedOrReplenishedByReopeningOrClearingAgain() {
        economy.enterFreshFloor(1);
        var shop=economy.shop(1,9);
        economy.beginBattle();
        economy.clearBattle();
        economy.chest(1,1,RunEconomy.ChestKind.NORMAL);
        assertEquals(7,economy.shopCredit(shop));
        economy.chest(1,2,RunEconomy.ChestKind.NORMAL);
        assertEquals(4,economy.shopCredit(shop));
        assertTrue(economy.purchase(shop,1,false));
        assertEquals(6,vitals.coins());
        economy.beginBattle();
        economy.clearBattle();
        assertSame(shop,economy.shop(1,9));
        assertEquals(0,economy.shopCredit(shop));
        assertFalse(economy.purchase(shop,4,true));
        assertTrue(economy.purchase(shop,0,true));
        assertEquals(0,vitals.coins());
        assertFalse(economy.purchase(shop,2,true));
        economy.enterFreshFloor(2);
        assertEquals(0,economy.shopCredit(economy.shop(2,9)));
    }

    @Test void aRejectedPartLeavesTheShortfallAvailableAndOnlyUnspentCreditSurvives() {
        var shop=economy.shop(1,9);
        economy.beginBattle();
        economy.clearBattle();
        economy.chest(1,1,RunEconomy.ChestKind.NORMAL);
        assertTrue(guns.installCompatible(shop.goods.get(4).mod()));
        assertFalse(economy.purchase(shop,4,false));
        assertEquals(3,vitals.coins());
        assertEquals(7,economy.shopCredit(shop));
        assertTrue(economy.purchase(shop,1,true));
        assertEquals(3,economy.shopCredit(shop));
        economy.chest(1,2,RunEconomy.ChestKind.NORMAL);
        assertEquals(3,economy.shopCredit(economy.shop(1,9)));
        assertTrue(economy.purchase(shop,0,true));
        assertEquals(3,vitals.coins());
        assertEquals(0,economy.shopCredit(shop));
    }

    @Test void duplicatesFromDifferentSourcesAddOneCopyEachAndCannotBeClaimedTwice() {
        vitals.setCoins(20);
        var part=WeaponMod.POWER;
        assertTrue(guns.receive(part));
        var shop=new RunEconomy.Shop(List.of(new RunEconomy.Offer(null,part,10)));
        assertTrue(economy.storeOnly(part));
        assertTrue(economy.purchase(shop,0,true));
        assertFalse(economy.purchase(shop,0,true));
        assertEquals(10,vitals.coins());
        assertEquals(1,guns.reserveCount(part));
        var chest=new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
        chest.part=part;
        economy.resolvePart(chest,true);
        economy.resolvePart(chest,true);
        assertEquals(2,guns.reserveCount(part));
        assertSame(part,chest.receivedPart);
        assertSame(part,guns.installed(part.slot));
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
            if(picked==RunEconomy.Passive.HEART) assertEquals(7,v.maxHealth());
            if(picked==RunEconomy.Passive.SHIELD) assertEquals(7,v.maxShield());
            if(picked==RunEconomy.Passive.ARC) assertEquals(180,run.shieldHalfAngle());
        }
        assertEquals(EnumSet.allOf(RunEconomy.Passive.class),reached);
    }
    @Test void ordinaryAndEliteLootMatchesTheRewardRatesBeforeAndAfterUnlockingAllWeapons() {
        for (var kind : List.of(RunEconomy.ChestKind.NORMAL,RunEconomy.ChestKind.ELITE)) {
            boolean elite=kind==RunEconomy.ChestKind.ELITE;
            for (boolean allWeapons : List.of(false,true)) {
                var weapons=new WeaponState();
                if (allWeapons) collectAllModels(weapons);
                var run=new RunEconomy(414L,new PlayerVitals(),weapons,n->{});
                int ticketDrops=0, restorativeDrops=0, temporaryDrops=0, partDrops=0, weaponDrops=0;
                int sampleSize=5000;
                for (int id=0;id<sampleSize;id++) {
                    var chest=run.prepareChest(2,id,kind);
                    assertEquals(elite?4:3,chest.coins);
                    int rewards=0;
                    if (chest.tickets>0) {
                        assertEquals(elite?2:1,chest.tickets);
                        ticketDrops++; rewards++;
                    }
                    if (chest.waiting!=null) {
                        if (chest.waiting.rooms==0) restorativeDrops++;
                        else temporaryDrops++;
                        rewards++;
                    }
                    if (chest.part!=null) { partDrops++; rewards++; }
                    if (chest.weapon!=null) {
                        assertFalse(weapons.unlocked(chest.weapon));
                        weaponDrops++; rewards++;
                    }
                    assertEquals(1,rewards);
                }
                double rareRate=elite?.05:.025;
                assertEquals(elite?.45:.50,(double)ticketDrops/sampleSize,.02);
                assertEquals(.35,(double)restorativeDrops/sampleSize,.02);
                assertEquals(.10,(double)temporaryDrops/sampleSize,.015);
                assertEquals(allWeapons?2*rareRate:rareRate,(double)partDrops/sampleSize,.012);
                if (allWeapons) assertEquals(0,weaponDrops);
                else assertEquals(rareRate,(double)weaponDrops/sampleSize,.012);
            }
        }
    }

    @Test void everyChestKindCanDropEachRestorativeAndSmallBottlesAreMoreCommon() {
        for(var kind:RunEconomy.ChestKind.values()) {
            var totals=new EnumMap<RunEconomy.Potion,Integer>(RunEconomy.Potion.class);
            var run=new RunEconomy(654184,new PlayerVitals(),new WeaponState(),n->{});
            for(int id=0;id<2000;id++) {
                var potion=run.prepareChest(1,id,kind).waiting;
                if(potion!=null && potion.rooms==0) totals.merge(potion,1,Integer::sum);
            }
            assertEquals(4,totals.size());
            assertTrue(totals.get(RunEconomy.Potion.LIFE_SMALL)>totals.get(RunEconomy.Potion.LIFE_LARGE));
            assertTrue(totals.get(RunEconomy.Potion.ENERGY_SMALL)>totals.get(RunEconomy.Potion.ENERGY_LARGE));
            assertTrue(totals.values().stream().mapToInt(Integer::intValue).sum()>=600);
        }
    }

    @Test void addedPassiveIconsReuseTheGroupedExistingIcons() {
        assertEquals(RunEconomy.Passive.STRIDE.icon,RunEconomy.Passive.SHADOW_STEP.icon);
        assertEquals(RunEconomy.Passive.QUICK_SHOOTER.icon,RunEconomy.Passive.SLOW_DRAW.icon);
        assertEquals(RunEconomy.Passive.ANTIDOTE.icon,RunEconomy.Passive.AFTERTASTE.icon);
        assertEquals(RunEconomy.Passive.TRAP.icon,RunEconomy.Passive.PICKER.icon);
        assertEquals(RunEconomy.Passive.HEART.icon,RunEconomy.Passive.HARVEST.icon);
        assertEquals(RunEconomy.Passive.HEART.icon,RunEconomy.Passive.RENEWAL.icon);
        assertEquals(RunEconomy.Passive.HEART.icon,RunEconomy.Passive.LAST_STAND.icon);
        assertEquals(RunEconomy.Passive.SHIELD.icon,RunEconomy.Passive.TRICKLE.icon);
    }

    @Test void shadowStepAndFireRatePassivesExposeTheirRunModifiers() {
        var shadow=passive(RunEconomy.Passive.SHADOW_STEP,new PlayerVitals(),new WeaponState());
        assertEquals(.75,shadow.dashCooldownMultiplier());

        var quickGuns=new WeaponState();
        passive(RunEconomy.Passive.QUICK_SHOOTER,new PlayerVitals(),quickGuns);
        var fast=quickGuns.shoot(false,false,false,false,false);
        assertEquals(.50,WeaponState.Profile.PISTOL.interval);
        assertNull(quickGuns.shoot(false,false,false,false,false));
        quickGuns.advance(WeaponState.Profile.PISTOL.interval/1.15-.00001);
        assertNull(quickGuns.shoot(false,false,false,false,false));
        quickGuns.advance(.00002);
        assertNotNull(quickGuns.shoot(false,false,false,false,false));
        assertNotNull(fast);

        var slowGuns=new WeaponState();
        passive(RunEconomy.Passive.SLOW_DRAW,new PlayerVitals(),slowGuns);
        var boosted=slowGuns.shoot(false,false,false,false,false);
        assertEquals(4,boosted.baseDamage());
        assertEquals(3,boosted.characterDamage(false));
        assertEquals(6,boosted.characterDamage(true));
        spend(slowGuns,240);
        var emergency=slowGuns.shoot(false,false,false,false,false);
        assertEquals(WeaponState.Profile.EMERGENCY,emergency.profile());
        assertEquals(4,emergency.baseDamage());
        assertEquals(3,emergency.characterDamage(false));
        slowGuns.advance(.5 / .75 - .001);
        assertNull(slowGuns.shoot(false,false,false,false,false));
        slowGuns.advance(.002);
        assertNotNull(slowGuns.shoot(false,false,false,false,false));
    }

    @Test void aftertasteAddsOneBattleToEachDurationPotion() {
        var run=passive(RunEconomy.Passive.AFTERTASTE,new PlayerVitals(),new WeaponState());
        var chest=new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
        chest.waiting=RunEconomy.Potion.POWER;
        assertTrue(run.exchangeBottle(chest));
        run.drink();
        run.beginBattle();
        assertTrue(run.effectText().contains("强力药·3战"));
    }

    @Test void pickerRoundsChestGoldUpAndHarvestHealsEveryFifteenKills() {
        var picker=passive(RunEconomy.Passive.PICKER,new PlayerVitals(),new WeaponState());
        var normalChest=picker.chest(1,0,RunEconomy.ChestKind.NORMAL);
        assertTrue(normalChest.receipts.contains("金币 +5"));

        var player=new PlayerVitals();
        var harvest=passive(RunEconomy.Passive.HARVEST,player,new WeaponState());
        player.setHealth(3);
        for(int i=0;i<14;i++) harvest.enemyDefeated();
        assertEquals(3,player.health());
        harvest.enemyDefeated();
        assertEquals(4,player.health());
    }

    @Test void renewalRestoresHealthOnFloorEntryAndLastStandTriggersOnlyOnce() {
        var player=new PlayerVitals();
        var renewal=passive(RunEconomy.Passive.RENEWAL,player,new WeaponState());
        player.setHealth(3);
        renewal.enterFreshFloor(2);
        assertEquals(4,player.health());

        var protectedPlayer=new PlayerVitals();
        var lastStand=passive(RunEconomy.Passive.LAST_STAND,protectedPlayer,new WeaponState());
        assertFalse(lastStand.passivePending(3));
        protectedPlayer.setHealth(1);
        protectedPlayer.setShield(0);
        protectedPlayer.applyPoison();
        protectedPlayer.update(2,false);
        assertEquals(1,protectedPlayer.health());
        assertTrue(protectedPlayer.recentlyHit());
        assertTrue(protectedPlayer.poison()<0);
        assertFalse(protectedPlayer.lastStandAvailable());
        protectedPlayer.update(2,false);
        assertTrue(protectedPlayer.hit(2));
        assertEquals(0,protectedPlayer.health());
    }

    @Test void trickleReducesShieldRechargeWaitByOneSecond() {
        var player=new PlayerVitals();
        var trickle=passive(RunEconomy.Passive.TRICKLE,player,new WeaponState());
        assertEquals(4,player.regenDelay());
        player.hit(1);
        player.update(4.99,false);
        assertEquals(5,player.shield());
        player.update(.01,false);
        assertEquals(6,player.shield());
        trickle.beginBattle();
        var armor=new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
        armor.waiting=RunEconomy.Potion.ARMOR;
        trickle.exchangeBottle(armor);
        trickle.drink();
        assertEquals(1,player.regenDelay());
    }

    @Test void fullCircleReflectShieldAcceptsProjectilesFromBehind() {
        var shield=new ReflectShield();
        assertTrue(shield.start(new Point2D(1,0),false));
        shield.halfAngle=180;
        assertEquals(.4,shield.contact(new Point2D(-30,0),new Point2D(10,0)),1e-8);
    }

    private static RunEconomy passive(RunEconomy.Passive target,PlayerVitals player,WeaponState weapons) {
        for(long seed=0;seed<10000;seed++) {
            var run=new RunEconomy(seed,player,weapons,n->{});
            if(run.passives(3).contains(target)) {
                assertTrue(run.choose(3,target));
                return run;
            }
        }
        throw new AssertionError("No seeded offer found for "+target);
    }

}
