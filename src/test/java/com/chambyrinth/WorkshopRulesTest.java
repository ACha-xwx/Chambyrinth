package com.chambyrinth;

import org.junit.jupiter.api.Test;
import java.util.*;
import static com.chambyrinth.WeaponMod.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopRulesTest {
    @Test void linesRequireTheSameSymbolAndStarterGuaranteeCostsThreeTickets() {
        assertEquals(List.of(6), SlotMachine.lines(new int[]{0,2,1,2,0,1,1,5,0}));
        for(int seed=0;seed<256;seed++) {
            WeaponState w=new WeaponState();
            w.unlock(WeaponState.Profile.SHOTGUN);
            SlotMachine m=new SlotMachine(null,true,seed);
            int[] money={3};
            for(int i=0;i<3;i++) assertTrue(m.spin(w,money[0],()->money[0]--));
            assertEquals(0,money[0]);
            var offered=m.prizes().getFirst();
            assertTrue(m.install(offered,w)); assertSame(offered.mod(),w.installed(offered.mod().slot));
            assertFalse(m.install(offered,w)); assertFalse(m.spin(w,0,()->fail("spent absent ticket")));
            money[0]++;
            var kept=m.prizes();
            assertTrue(m.spin(w,money[0],()->money[0]--));
            assertTrue(m.prizes().containsAll(kept)); assertEquals(4,m.spins());assertEquals(0,money[0]);
        }
    }
    @Test void themeBoardsAndReplacementAreConfinedToThemeAndSlot() {
        WeaponState w=new WeaponState(); w.unlock(WeaponState.Profile.SHOTGUN); w.install(SPLITTER);w.install(FUSE);w.install(POWER);
        assertFalse(new SlotMachine(null,false,0).spin(w,0,()->fail("spent absent ticket")));
        int wins=0;
        for(int seed=0;seed<500;seed++) {
            SlotMachine m=new SlotMachine(Theme.PRISM,false,seed);m.spin(w,1,()->{});
            if(!m.prizes().isEmpty()) wins++;
            assertEquals(m.winningLines().size(),m.prizes().size());
            for(var prize:m.prizes()) {
                var mod=prize.mod();
                assertEquals(Theme.PRISM,mod.theme);
            }
        }
        assertTrue(wins>370 && wins<445, "theme hit rate: "+wins+"/500");
        w.install(HEAVY);
        assertEquals(HEAVY,w.installed(Slot.TRAJECTORY)); assertEquals(FUSE,w.installed(Slot.IMPACT));
        assertEquals(POWER,w.installed(Slot.ACTION));
    }
    @Test void sharedReelsMapOneSymbolToEachThemeAndDemoOffersAllSixThemes() {
        var machine=new SlotMachine(null,false,654184);
        assertEquals(Arrays.asList(Theme.values()),java.util.stream.IntStream.range(0,Theme.values().length)
                .mapToObj(machine::symbolTheme).toList());
        var available=Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).toList();
        assertEquals(49,available.size());
        assertTrue(available.containsAll(List.of(DELAYED_SPLIT, SHORT_BURST)));
        assertTrue(available.containsAll(List.of(MAGNET_STORM,RESONANCE,MAGNET_LOCK,ELECTROMAGNETIC,
                TRACER,OVERHEAT_STRIKE,FOCUS_HEAT,AIR_FUEL,HOMING_BEE,DENSE_FORMATION,QUEEN_MARK,
                PREDATORY,HIVE_SCHEDULER,HIGH_FREQUENCY)));
        assertEquals(EnumSet.allOf(Theme.class),available.stream().map(mod->mod.theme)
                .collect(java.util.stream.Collectors.toCollection(()->EnumSet.noneOf(Theme.class))));
        assertEquals(EnumSet.allOf(Slot.class),available.stream().map(mod->mod.slot)
                .collect(java.util.stream.Collectors.toCollection(()->EnumSet.noneOf(Slot.class))));
        for(var theme:Theme.values()) {
            assertTrue(available.stream().anyMatch(mod->mod.theme==theme),theme+" must have demo parts");
            var themed=new SlotMachine(theme,false,3);
            for(int symbol=0;symbol<4;symbol++) assertEquals(theme,themed.symbolTheme(symbol));
        }
    }
    @Test void chestMachineProvidesExactlyThreeFreeSpinsWithoutSpendingTickets() {
        var machine=new SlotMachine(null,false,654184,3);
        var weapons=new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
        int[] tickets={0};
        for(int spin=1;spin<=3;spin++) {
            assertEquals(4-spin,machine.freeSpinsLeft());
            assertTrue(machine.spin(weapons,tickets[0],()->tickets[0]--));
            assertEquals(0,tickets[0]);
        }
        assertEquals(3,machine.spins());
        assertEquals(0,machine.freeSpinsLeft());
        assertTrue(machine.exhausted());
        assertFalse(machine.spin(weapons,tickets[0],()->tickets[0]--));
        assertEquals(0,tickets[0]);
    }
    @Test void chestMachinesChooseASeededThemeAndOnlyOfferMatchingParts() {
        var seen=EnumSet.noneOf(Theme.class);
        for(long seed=0;seed<180;seed++) {
            var machine=SlotMachine.chestMachine(seed);
            var repeated=SlotMachine.chestMachine(seed);
            assertNotNull(machine.theme);
            assertEquals(machine.theme,repeated.theme);
            assertEquals(machine.title(),repeated.title());
            assertEquals(3,machine.freeSpinLimit());
            assertTrue(machine.freeMachine());
            assertEquals(machine.theme.name+"改枪机",machine.title());
            seen.add(machine.theme);

            var weapons=new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            int[] tickets={0};
            assertTrue(machine.spin(weapons,tickets[0],()->tickets[0]--));
            assertEquals(0,tickets[0]);
            assertTrue(machine.prizes().stream().allMatch(prize->prize.mod().theme==machine.theme));
        }
        assertEquals(EnumSet.allOf(Theme.class),seen);
    }
    @Test void independentLineAwardsSurviveMenuReopenAndCanBeResolvedSeparately() {
        var w=new WeaponState(); w.unlock(WeaponState.Profile.SHOTGUN);
        boolean sawMixed=false,sawThree=false;
        int wins=0;
        for(int seed=0;seed<12_000;seed++) {
            var machine=new SlotMachine(null,false,seed);
            machine.spin(w,1,()->{});
            var prizes=machine.prizes();
            assertEquals(machine.winningLines().size(),prizes.size());
            sawThree|=prizes.size()>=3;
            sawMixed|=prizes.stream().map(p->p.mod().theme).distinct().count()>1;
            if(!prizes.isEmpty()) wins++;
            assertEquals(prizes.size(),prizes.stream().map(SlotMachine.Prize::mod).distinct().count());
            for(var prize:prizes) {
                int symbol=machine.cell(SlotMachine.LINES[prize.line()][0]);
                assertSame(machine.symbolTheme(symbol),prize.mod().theme);
            }
            for(var prize:prizes) {
                assertTrue(machine.discard(prize));assertFalse(machine.discard(prize));
                assertFalse(machine.install(prize,w));
            }
        }
        assertTrue(sawMixed && sawThree);
        assertTrue(wins>6800 && wins<7600, "normal hit rate: "+wins+"/12000");
    }
    @Test void queuedPrizesCanRepeatAndOwnedPartsCanBeWonAgain() {
        var w=new WeaponState();w.unlock(WeaponState.Profile.SHOTGUN);w.install(SPLITTER);w.install(FUSE);w.install(POWER);
        var machine=new SlotMachine(Theme.PRISM,false,654184);
        var expected=Arrays.stream(WeaponMod.values())
                .filter(mod->mod.availableInDemo() && mod.theme==Theme.PRISM)
                .collect(java.util.stream.Collectors.toSet());
        var awarded=new HashSet<WeaponMod>();
        for(int spin=1;spin<=300;spin++) {
            var earlier=machine.prizes();
            assertTrue(machine.hasAvailablePart(w));
            assertTrue(machine.spin(w,1,()->{}));
            var queue=machine.prizes();
            var fresh=queue.subList(earlier.size(),queue.size());
            assertEquals(machine.winningLines(),fresh.stream().map(SlotMachine.Prize::line).toList());
            assertEquals(fresh.size(),fresh.stream().map(SlotMachine.Prize::mod).distinct().count());
            assertTrue(fresh.stream().allMatch(p->expected.contains(p.mod())));
            for(var prize:fresh) awarded.add(prize.mod());
        }
        assertTrue(machine.prizes().size()>expected.size());
        assertEquals(expected,awarded);
        var copies=machine.prizes().stream().filter(p->p.mod()==SPLITTER).limit(2).toList();
        assertEquals(2,copies.size());
        for(var prize:copies) {
            assertTrue(machine.install(prize,w));
            assertFalse(machine.install(prize,w));
        }
        assertEquals(1,w.reserveCount(SPLITTER));
        assertSame(SPLITTER,w.installed(Slot.TRAJECTORY));
        assertSame(SPLITTER,w.installed(WeaponState.Profile.SHOTGUN,Slot.TRAJECTORY));
        assertFalse(w.unlocked(WeaponState.Profile.SMG));
    }
    @Test void everyVisibleTriplePaysOutEvenWithOlderUnclaimedRewards() {
        assertEquals(List.of(2),SlotMachine.lines(new int[]{3,3,5,5,2,5,4,4,4}));
        var markets=new ArrayList<>(Arrays.asList(Theme.values()));
        markets.add(null); // The shared workshop in the reported screenshot.
        for(var market:markets) for(int seed=0;seed<24;seed++) {
            var weapons=new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
            var machine=new SlotMachine(market,false,seed);
            for(int spin=1;spin<=240 && machine.hasAvailablePart(weapons);spin++) {
                int start=machine.prizes().size();
                assertTrue(machine.spin(weapons,1,()->{}));
                var board=java.util.stream.IntStream.range(0,9).map(machine::cell).toArray();
                var lines=SlotMachine.lines(board);
                var queue=machine.prizes();
                var fresh=queue.subList(start,queue.size());
                assertEquals(lines,machine.winningLines(),"grid highlights must match all visible triples");
                assertEquals(lines,fresh.stream().map(SlotMachine.Prize::line).toList());
                assertEquals(fresh.size(),fresh.stream().map(SlotMachine.Prize::mod).distinct().count());
                for(var prize:fresh) {
                    assertEquals(spin,prize.spin());
                    assertSame(machine.symbolTheme(board[SlotMachine.LINES[prize.line()][0]]),prize.mod().theme);
                }
            }
            assertTrue(machine.hasAvailablePart(weapons));
        }
    }
    @Test void actionModsAndPotionsSnapshotConditionalStatsAndCost() {
        for(var mod:List.of(POWER,INTERLOCK,MOBILE,LIGHT,LOW_ENERGY,ECONOMY)) {
            WeaponState w=new WeaponState();w.unlock(WeaponState.Profile.SHOTGUN);w.select(WeaponState.Profile.SHOTGUN);w.advance(1);w.install(mod);
            var s=w.shoot(false,true,true,true,true);
            double expected = switch (mod) {
                case POWER -> 1.525;
                case INTERLOCK -> 1.5;
                case LIGHT -> 1.4;
                default -> 1.425;
            };
            assertEquals(expected, s.power(), 1e-8);
            assertEquals(239,w.energy());
            assertEquals("1",w.shotCostText(true));
            w.advance(.44);
            assertEquals(mod==LIGHT,w.fire(false)!=null);
        }
        var w=new WeaponState();w.install(LOW_ENERGY);
        while(w.energy()>60){w.fire(false);w.advance(.50);}
        assertEquals(1,w.shoot(false,false,false,false,false).power(),1e-8);
        w.advance(WeaponState.Profile.PISTOL.interval);
        var boosted=w.shoot(false,false,false,false,false);
        assertEquals(1.675,boosted.power(),1e-8);
        assertEquals(1.675,boosted.power()*boosted.directPower(),1e-8);
        w.increaseCapacity();w.increaseCapacity();assertEquals(340,w.capacity()); assertEquals(158,w.energy());
    }
    @Test void thirdCountersRemainIndependentOfPracticeAndSwapping() {
        var w=new WeaponState();w.unlock(WeaponState.Profile.SHOTGUN);
        w.fire(false); w.advance(.50);
        w.install(THIRD);
        assertFalse(w.shoot(false,false,false,false,false).thirdCharge());
        for(int i=0;i<3;i++){w.advance(.50);assertEquals(i==2,w.shoot(true,false,false,false,false).thirdCharge());}
        w.advance(.50); w.select(WeaponState.Profile.SHOTGUN);w.advance(.18);
        assertNull(w.installed(Slot.IMPACT));
        assertTrue(w.receive(THIRD));
        w.setPassives(java.util.Set.of(RunEconomy.Passive.QUICK_SHOOTER));
        var fast=w.shoot(false,false,false,false,false);assertEquals(440,fast.speed(),1e-8);assertFalse(fast.thirdCharge());
        w.advance(.5);var normal=w.shoot(false,false,false,false,false);
        assertFalse(normal.thirdCharge());assertEquals(440,normal.speed());
        w.select(WeaponState.Profile.PISTOL);
        w.advance(.5);
        assertFalse(w.shoot(false,false,false,false,false).thirdCharge());
        w.advance(.5);
        assertTrue(w.shoot(false,false,false,false,false).thirdCharge());
        w.select(WeaponState.Profile.SHOTGUN);
        w.advance(.5);
        assertTrue(w.shoot(false,false,false,false,false).thirdCharge());
    }
    @Test void oneVolleySoftCapsIndividualAndCombinedDamageAndAllPelletsShareOneProc() {
        var budget=new VolleyBudget(ShotSpec.plain(WeaponState.Profile.PISTOL),2);
        var a=new Object();var b=new Object();
        assertEquals(2,budget.allocate(a,2));assertEquals(1.85,budget.allocate(a,3),1e-8);
        assertEquals(1.5,budget.allocate(b,3),1e-8);
        assertTrue(budget.claimImpact());assertFalse(budget.claimImpact());
    }
}
