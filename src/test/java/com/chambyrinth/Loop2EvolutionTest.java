package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.GrassEnemy.Affix;
import com.chambyrinth.GrassEnemy.EliteType;
import com.chambyrinth.map.*;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.chambyrinth.CampaignLoop.*;
import static org.junit.jupiter.api.Assertions.*;

class Loop2EvolutionTest {
    private static final double EPS = 1e-9;
    private static final Point2D ZERO = Point2D.ZERO;
    private static final ShotSpec PISTOL = ShotSpec.plain(WeaponState.Profile.PISTOL);

    @BeforeAll static void toolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static void onFx(Runnable body) throws Exception {
        var task = new FutureTask<Void>(body, null);
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    @Test void highPowerActionsKeepTheEntireSoftCappedMultiplier() {
        for (var loop : CampaignLoop.values()) {
            assertEquals(loop == FIRST ? .5 : .75, loop.damageOverflowRetention());
            for (var mod : List.of(WeaponMod.HEAT_LOCK, WeaponMod.ALTERNATOR, WeaponMod.LOW_ENERGY)) {
                var guns = new WeaponState();
                guns.setLoop(loop);
                guns.install(mod);
                guns.spendEnergy(200);
                var shot = guns.shoot(false, false, false, true, false);
                double expected = switch (mod) {
                    case HEAT_LOCK -> loop==FIRST ? 1.55 : 1.65;
                    case ALTERNATOR -> loop==FIRST ? 2.85 : 2.925;
                    default -> loop==FIRST ? 1.925 : 2.2125;
                };
                assertEquals(expected, shot.power(), EPS);
                assertEquals(1, shot.directPower());
            }
        }
    }

    @Test void splitRequestsCrossBothKneesOnlyOnceAndPiercingSkipsOnlyTheSecond() {
        for (var loop : CampaignLoop.values()) {
            double rate = loop.damageOverflowRetention();
            var a = new Object();
            var b = new Object();
            var split = new VolleyBudget(PISTOL, 10, rate);
            var whole = new VolleyBudget(PISTOL, 10, rate);
            assertEquals(0, split.projectedTotal(-1));
            assertEquals(0, split.projectedTotal(Double.NaN));
            double total = 0;
            for (int i = 0; i < 20; i++) total += split.allocate(a, 1);
            assertEquals(whole.allocate(a, 20), total, EPS);
            assertEquals(Math.max(0, 18.5 - (15 + 5 * rate)), split.remaining(), EPS);
            double projection = split.projectedTotal(10);
            for (int i = 0; i < 10; i++) total += split.allocate(b, 1);
            assertEquals(whole.allocate(b, 10), projection, EPS);
            assertEquals(18.5 + (15 + 5 * rate + 10 - 18.5) * rate, total, EPS);
            assertEquals(0, split.remaining());
            var spec = new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.SUPER_PIERCE, null, 1, 440, false);
            var pierce = new VolleyBudget(spec, 10, rate);
            assertEquals(15 + 5 * rate, pierce.allocate(a, 20), EPS);
            assertEquals(10, pierce.allocate(b, 10));
            assertTrue(Double.isInfinite(pierce.remaining()));

            var move = new SwitchCombo.Move(SwitchCombo.Skill.PIERCE, false, null, false);
            var combo = new ShotSpec(WeaponState.Profile.SNIPER, null, null, 1, 550, false, false,
                    false, 1, null, ShootingTalents.Shot.NONE, new SwitchCombo.Round(null, 1, move, null, 0, 0, 0, false));
            var skill = new VolleyBudget(combo, 10, rate);
            assertEquals(15 + 5 * rate, skill.allocate(a, 20), EPS);
            assertEquals(10, skill.allocate(b, 10));
            assertTrue(Double.isInfinite(skill.remaining()));
        }
    }

    private static ShotField field(List<SolidBounds> walls, CampaignLoop loop) {
        var field = new ShotField(walls, new Random(1) {
            @Override public double nextDouble() { return .99; }
        });
        field.setLoop(loop);
        return field;
    }

    @Test void arcBurstDistributesOverflowProportionallyAcrossBothHops() {
        for (var loop : CampaignLoop.values()) {
            var field = field(List.of(), loop);
            var boxes = List.of(new SolidBounds(18,-4,12,8), new SolidBounds(32,-12,6,6),
                    new SolidBounds(32,8,6,6), new SolidBounds(42,-2,6,6), new SolidBounds(52,-2,6,6));
            double[] hits = new double[5];
            for (int i=0; i<hits.length; i++) {
                int index = i;
                field.trackPrecise(boxes.get(i), () -> boxes.get(index), d -> hits[index] += d);
            }
            var arc = new ShotSpec(WeaponState.Profile.PISTOL, null, WeaponMod.ARC_BURST, 1, 440, false);
            field.fire(arc, false, ZERO, ZERO, 0, null);
            field.update(.2, null);
            double share = (loop == FIRST ? 4.5 : 5.05) / 1.4;
            assertArrayEquals(new double[]{5, share*.5, share*.5, share*.2, share*.2}, hits, EPS);
        }
    }

    @Test void fractionalGatesAndHalfHealthDropUseTheActualBossMaximum() {
        var boss = new SlimeEncounter(17, SECOND);
        assertEquals("1250 / 1250", SlimeBossHud.healthText(boss));
        assertEquals(1250, new SlimeMeterMotion(boss.maxTotalHealth()).health);
        assertEquals(SlimeBossHud.hpPixels(450,900), SlimeBossHud.hpPixels(625,1250));
        assertEquals(1250 / 3.0, boss.phaseHealth());
        var events = new SlimeEncounter.Events() {
            public void hurt(int damage) {}
            public void energy() {}
            public ReflectShield reflector() { return new ReflectShield(); }
        };
        var player = new Point2D(0,105);
        boss.damage(SlimeEncounterTest.live(boss), 2000);
        assertEquals(2500 / 3.0, boss.total(), EPS);
        assertEquals(0, boss.damage(SlimeEncounterTest.live(boss), 1));
        for (int i=0; i<32; i++) boss.update(1./60, player, events);
        boss.damage(SlimeEncounterTest.live(boss), boss.total()-626);
        boss.update(.01, player, events);
        assertNull(boss.orb);
        boss.damage(SlimeEncounterTest.live(boss), 1);
        boss.update(.01, player, events);
        assertEquals(625, boss.total(), EPS);
        assertNotNull(boss.orb);
        for (int i=0; i<75; i++) boss.update(1./60, player, events);
        boss.damage(SlimeEncounterTest.live(boss), 999);
        assertEquals(1250 / 3.0, boss.total(), EPS);
        for (int i=0; i<32; i++) boss.update(1./60, player, events);
        assertEquals(boss.phaseHealth(), boss.damage(SlimeEncounterTest.live(boss), 999), EPS);
        boss.update(1./60, player, events);
        assertEquals(0, boss.total());
        assertEquals(SlimeEncounter.Formation.CLEARED, boss.formation);
    }

    @Test void onlySecondLoopElitesRollAffixesAndSpeedBonuses() {
        var untouched = new Random(42);
        assertEquals(Affix.NONE, Affix.roll(FIRST, EliteType.ARMORED_GOBLIN, untouched));
        assertEquals(Affix.NONE, Affix.roll(SECOND, EliteType.NONE, untouched));
        assertEquals(new Random(42).nextLong(), untouched.nextLong());
        assertEquals(12, FIRST.scaleEnemyHealth(12));
        assertEquals(24, FIRST.scaleEnemyHealth(24));
        var kind = EnemyKind.AXEMAN;
        var regular = new GrassEnemy(kind, EliteType.NONE, ZERO, untouched, SECOND.enemyHealthMultiplier(), Affix.NONE);
        assertEquals(17, regular.maxHp());
        assertEquals(Affix.NONE, new GrassEnemy(kind, EliteType.ARMORED_GOBLIN, ZERO, untouched, 1, null).affix);
        for (var affix : Affix.values()) {
            var elite = new GrassEnemy(kind, EliteType.ARMORED_GOBLIN, ZERO, untouched, SECOND.enemyHealthMultiplier(), affix);
            assertEquals(34, elite.maxHp());
            double rate = affix == Affix.SWIFT ? 1.25 : affix == Affix.FRENZIED ? 1.2 : 1;
            assertEquals(rate, elite.attackSpeedMultiplier());
            assertEquals(kind.speed * rate, elite.movementSpeed(), EPS);
        }
    }

    private static final class Arena implements GrassBattle.World {
        final Map<Entity,Node> nodes = new HashMap<>();
        final List<GrassEnemy> enemies = new ArrayList<>();
        final List<GameSound> sounds = new ArrayList<>();
        final ReflectShield shield = new ReflectShield();
        final ShotField shots;
        final GrassBattle battle;
        int damage, gold, energy;

        Arena(long seed) {
            var template = new RoomTemplate("arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                    new RoomTemplate.Point(0,0), List.of());
            var room = new RoomNode(0, RoomKind.ELITE, 0, 0, template, Map.of(DoorSide.NORTH, 1));
            var map = new GameMap(seed, List.of(room), 0, 0, Map.of());
            var walls = new ArrayList<SolidBounds>();
            shots = field(walls, SECOND);
            var doors = new BattleDoors(walls, this, new WritableImage(48,160));
            battle = new GrassBattle(map, walls, shots, this, 5, doors, SECOND);
            battle.enter(0, ZERO);
            for (int i=0; i<enemies.size(); i++) {
                var mob = enemies.get(i);
                mob.cooldown = 10;
                mob.feet = new Point2D(100, i*24-60);
            }
        }

        public Entity place(Node node, Point2D at, int depth) {
            var entity = new Entity();
            nodes.put(entity, node);
            return entity;
        }
        public void remove(Entity entity) { nodes.remove(entity); }
        public void encountered(GrassEnemy mob) { enemies.add(mob); }
        public void sound(GameSound sound) { sounds.add(sound); }
        public void hurt(int amount) { damage += amount; }
        public ReflectShield reflector() { return shield; }
        public void hazard(FloorHazard.Type type) {}
        public void reward(int coins, int amount) { gold += coins; energy += amount; }
        public void cleared(int room, Point2D chest) {}

        GrassEnemy target(Affix affix) {
            var target = enemies.stream().filter(e -> e.affix == affix && !e.isTwinElite()).findFirst().orElseThrow();
            target.feet = ZERO;
            return target;
        }
    }

    private static Arena arena(Affix affix) {
        for (int seed=0; seed<64; seed++) {
            var arena = new Arena(seed);
            if (arena.enemies.stream().noneMatch(GrassEnemy::isTwinElite)
                    && arena.enemies.stream().anyMatch(e -> e.affix == affix)) return arena;
        }
        throw new AssertionError(affix);
    }

    @Test void explosiveWarnsForOneSecondThenHitsPlayerAndNearbyEnemy() throws Exception {
        onFx(() -> {
            var arena = arena(Affix.EXPLOSIVE);
            var elite = arena.target(Affix.EXPLOSIVE);
            var other = arena.enemies.stream().filter(e -> e != elite).findFirst().orElseThrow();
            arena.shots.damageOwner(elite, 100);
            assertTrue(arena.sounds.contains(GameSound.WARNING));
            var ring = arena.nodes.values().stream().filter(Circle.class::isInstance).map(Circle.class::cast).findFirst().orElseThrow();
            assertEquals(64, ring.getRadius());
            arena.battle.update(.99, ZERO, 0);
            assertEquals(0, arena.damage);
            assertTrue(arena.nodes.containsValue(ring));
            other.feet = new Point2D(32, 0);
            arena.battle.update(.01, ZERO, 0);
            assertEquals(24, other.hp);
            assertEquals(2, arena.damage);
            assertFalse(arena.nodes.containsValue(ring));
            assertTrue(arena.sounds.contains(GameSound.EXPLOSION));
        });
    }

    @Test void pendingBlastDelaysWaveAndIsRemovedOnForcedClearOrUnload() throws Exception {
        onFx(() -> {
            for (boolean unload : List.of(false, true)) {
                var arena = arena(Affix.EXPLOSIVE);
                arena.battle.damageNearby(0, ZERO, 500, 999);
                arena.battle.update(.5, ZERO, 0);
                assertTrue(arena.battle.locked());
                assertTrue(arena.nodes.values().stream().anyMatch(Circle.class::isInstance));
                if (unload) arena.battle.dispose();
                else arena.battle.completeRoom(ZERO);
                assertFalse(arena.nodes.values().stream().anyMatch(Circle.class::isInstance));
                assertFalse(arena.sounds.contains(GameSound.EXPLOSION));
            }
        });
    }

    @Test void lastExplosiveClearsHostileAttacksButLeavesPlayerShotsInFlight() throws Exception {
        onFx(() -> {
            var arena = arena(Affix.EXPLOSIVE);
            var last = arena.target(Affix.EXPLOSIVE);
            for (var mob : arena.enemies) if (mob != last) arena.shots.damageOwner(mob, 100);
            var battle = arena.battle;
            battle.launchTrainingSeed(new Point2D(80, 0), 340);
            try {
                var launch = GrassBattle.class.getDeclaredMethod("launchAxe", GrassEnemy.class);
                launch.setAccessible(true);
                launch.invoke(battle, last);
                var pending = GrassBattle.class.getDeclaredField("thunderStrikes");
                pending.setAccessible(true);
                @SuppressWarnings("unchecked")
                var strikes = (List<ThunderStrike>)pending.get(battle);
                strikes.add(new ThunderStrike(ZERO));
                var axes = GrassBattle.class.getDeclaredField("axeMissiles");
                axes.setAccessible(true);
                var flights = (List<?>)axes.get(battle);
                assertEquals(1, flights.size());
                assertTrue(battle.updateTrainingSeeds(0, 0, ZERO));
                arena.shots.damageOwner(last, 100);
                arena.shots.fire(PISTOL, false, ZERO, ZERO, 0, null);
                var pellet = arena.shots.layer.getChildren().getLast();
                battle.update(.01, ZERO, 0);
                assertFalse(battle.updateTrainingSeeds(0, 0, ZERO));
                assertTrue(flights.isEmpty());
                assertTrue(strikes.isEmpty());
                assertTrue(arena.shots.layer.getChildren().contains(pellet));
                assertTrue(battle.locked());
                assertFalse(arena.sounds.contains(GameSound.EXPLOSION));
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    @Test void mirrorStopsPiercingAndRicochetBeforeTheyCanReachAnotherTarget() throws Exception {
        onFx(() -> {
            for (var mod : List.of(WeaponMod.PIERCE, WeaponMod.SUPER_PIERCE, WeaponMod.RICOCHET)) {
                var arena = arena(Affix.MIRROR);
                var elite = arena.target(Affix.MIRROR);
                var origin = new Point2D(-50,-10);
                double[] damage = {0};
                for (int x : new int[]{-80, 40}) {
                    arena.shots.trackPrecise(new Object(), () -> new SolidBounds(x,-24,8,30), d -> damage[0] += d);
                }
                var shot = new ShotSpec(WeaponState.Profile.PISTOL, mod, null, 1, 440, false);
                arena.shots.fire(shot, false, origin, origin, 0, null);
                for (int i=0; i<30; i++) arena.shots.update(1./60, null);
                assertTrue(arena.sounds.contains(GameSound.REFLECT));
                assertEquals(34, elite.hp);
                assertEquals(0, damage[0], mod.name());
            }
        });
    }

    @Test void reflectedBurstRoundSpendsNeitherCharacterDamageNorSoftCapHeadroom() throws Exception {
        onFx(() -> {
            var arena = arena(Affix.MIRROR);
            var elite = arena.target(Affix.MIRROR);
            var origin = new Point2D(-50,-10);
            // Two surviving rounds at 2.25x reach exactly 150% of the three-round basis.
            var burst = new ShotSpec(WeaponState.Profile.PISTOL, null, null, 1, 440, false,
                    false, false, 2.25, WeaponMod.SHORT_BURST);
            arena.shots.fire(burst, false, origin, origin, 0, null);
            for (int i=0; i<30; i++) arena.shots.update(1./60, null);
            assertEquals(1, Collections.frequency(arena.sounds, GameSound.REFLECT));
            assertEquals(2 * 4 * .45 * 2.25 + 1, elite.maxHp() - elite.hp, EPS);
        });
    }

    @Test void mirrorReflectsOneBulletAndSecondHitDealsDamage() throws Exception {
        onFx(() -> {
            var arena = arena(Affix.MIRROR);
            var elite = arena.target(Affix.MIRROR);
            var origin = new Point2D(-50,-10);
            arena.shots.fire(PISTOL, false, origin, origin, 0, null);
            arena.shots.update(.16, null);
            assertEquals(34, elite.hp);
            assertEquals(0, elite.hitFlash);
            assertTrue(arena.sounds.contains(GameSound.REFLECT));
            arena.battle.update(.12, new Point2D(-50,0), 0);
            assertEquals(0, arena.damage);
            arena.battle.update(.01, new Point2D(-50,0), 0);
            assertEquals(1, arena.damage);
            arena.shots.fire(PISTOL, false, origin, origin, 0, null);
            arena.shots.update(.16, null);
            assertEquals(29, elite.hp);
            assertEquals(1, Collections.frequency(arena.sounds, GameSound.REFLECT));
        });
    }

    @Test void frenziedDropsGuaranteedBonusOnTopOfNormalLoot() throws Exception {
        onFx(() -> {
            var arena = arena(Affix.FRENZIED);
            arena.shots.damageOwner(arena.target(Affix.FRENZIED), 100);
            arena.battle.update(.01, ZERO, 0);
            assertTrue(arena.gold == 7 || arena.gold == 9);
            assertTrue(arena.energy == 12 || arena.energy == 16);
        });
    }

    record ShopSave(int schemaVersion, RunEconomy.State economy) {}

    private static RunEconomy economy() {
        var guns = new WeaponState();
        return new RunEconomy(134, new PlayerVitals(guns), guns, i -> {});
    }

    @Test void refreshPreservesCounterCreditAndSpentStateAcrossResume() {
        var run = economy();
        assertFalse(run.refreshShop(run.shop(1,9)));
        run.enterFreshFloor(1,2);
        var shop = run.shop(1,9);
        run.beginBattle();
        run.clearBattle();
        run.vitals.setCoins(0);
        run.putInBelt(RunEconomy.Potion.POWER);
        assertTrue(run.purchase(shop,1,true));
        assertEquals(6, run.shopCredit(shop));
        var before = run.save(1);
        var old = before.shops().getFirst().goods();
        assertEquals(1, shop.freeRefreshes);
        assertTrue(run.refreshShop(shop));
        assertNotEquals(old.get(4), shop.goods.get(4));
        assertNotEquals(old.get(5), shop.goods.get(5));
        assertTrue(shop.sold(1));
        assertEquals(old.get(1), shop.goods.get(1));
        assertEquals(0, shop.freeRefreshes);
        assertFalse(run.refreshShop(shop));
        var replay = economy();
        replay.restore(SaveCodec.decode(SaveCodec.encode(new ShopSave(1,before)), ShopSave.class).economy());
        assertTrue(replay.refreshShop(replay.shop(1,9)));
        assertEquals(shop.goods, replay.shop(1,9).goods);
        String json = SaveCodec.encode(new ShopSave(1,run.save(1)));
        replay.restore(SaveCodec.decode(json, ShopSave.class).economy());
        var restored = replay.shop(1,9);
        assertEquals(1, restored.refreshCount);
        assertFalse(replay.canRefresh(restored));
        assertEquals(6, replay.shopCredit(restored));
        assertEquals(RunEconomy.Potion.POWER, restored.leftAt(1));
    }

    @Test void restockingSoldSlotsDoesNotReopenTheFirstSaleCredit() {
        var run = economy();
        run.enterFreshFloor(1,2);
        run.beginBattle();
        run.clearBattle();
        run.vitals.setCoins(0);
        var shop = run.shop(1,9);
        assertTrue(run.purchase(shop,0,true));
        assertTrue(run.refreshShop(shop));
        assertFalse(shop.sold(0));
        assertEquals(4, run.shopCredit(shop));
        run.restore(SaveCodec.decode(SaveCodec.encode(new ShopSave(1,run.save(1))), ShopSave.class).economy());
        assertEquals(4, run.shopCredit(run.shop(1,9)));
    }

    @Test void oldShopsKeepTheirCreditAndCannotRegenerateRefreshes() {
        var run = economy();
        run.enterFreshFloor(1,2);
        run.beginBattle();
        run.clearBattle();
        run.vitals.setCoins(0);
        assertTrue(run.purchase(run.shop(1,9), 0, true));
        String json = SaveCodec.encode(new ShopSave(1,run.save(1)));
        String legacy = json.replace(",\"freeRefreshes\":1,\"refreshCount\":0,\"creditLocked\":true", "");
        assertNotEquals(json, legacy);
        run.restore(SaveCodec.decode(legacy, ShopSave.class).economy());
        assertFalse(run.canRefresh(run.shop(1,9)));
        assertEquals(4, run.shopCredit(run.shop(1,9)));
    }

    @Test void freeRefreshFitsBesideBackAndCheckpointsExactlyOnce() throws Exception {
        onFx(() -> {
            String font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"),12).getName();
            var run = economy();
            run.enterFreshFloor(1,2);
            run.putInBelt(RunEconomy.Potion.POWER);
            var changes = new AtomicInteger();
            var panel = EconomyPanel.shop(run, run.shop(1,9), changes::incrementAndGet, () -> {}, font);
            var root = new StackPane(panel);
            new Scene(root,1280,720);
            GameUi.theme(root);
            root.applyCss();
            root.layout();
            var buttons = panel.lookupAll(".button").stream().map(PauseButton.class::cast).toList();
            var refresh = buttons.stream().filter(b -> b.getText().equals("免费刷新 (1)")).findFirst().orElseThrow();
            var back = buttons.stream().filter(b -> b.getText().equals("返回")).findFirst().orElseThrow();
            assertEquals(148, refresh.getWidth());
            assertEquals(40, refresh.getHeight());
            assertFalse(refresh.isTextTruncated());
            assertTrue(refresh.getBoundsInParent().getMaxX() < back.getBoundsInParent().getMinX());
            refresh.fire();
            assertEquals(1, changes.get());
            assertFalse(run.canRefresh(run.shop(1,9)));
        });
    }
}
