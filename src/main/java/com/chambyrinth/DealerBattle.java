package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.net.URL;
import java.util.*;

import static com.chambyrinth.DealerEncounter.*;

/**
 * Arena adapter, pixel-art renderer, projectile handler, and Boss HUD for
 * Stage 1-3 Boss: 「暴走改枪炉 · 千手庄家」.
 */
final class DealerBattle extends BossBattle {
    static final String NAME = "千手庄家";
    static final String FULL_TITLE = "暴走改枪炉 千手庄家";

    static final int CELL_W = 176, CELL_H = 152;
    private static final int REEL_X = 55, REEL_Y = 47;
    private static final int HALF = 256;

    // Exact per-frame body offsets matching build_dealer_c_animations.py for zero-drift 3x3 reels.
    private static final int[] P1_IDLE_DY = {0, 1, 1, 0, -1, -1};
    private static final int[] P1_PULL_DY = {0, 2, 3, 3, 1, 0};
    private static final int[] ATK_DY = {1, 2, 3, 2, -2, -1, 1, 0};
    private static final int[] SHIFT_DX = {0, -2, 2, 0, 0, 0, 0, 0};
    private static final int[] SHIFT_DY = {2, 3, 1, -1, -2, -1, 0, 0};
    private static final int[] P2_IDLE_DY = {0, 2, 2, 0, -2, -2};
    private static final int[] P2_CHEAT_DY = {0, 0, 1, 1, 0, 0};
    private static final int[] OVERHEAT_DX = {0, 1, -1, 0, 1, -1};
    private static final int[] OVERHEAT_DY = {3, 4, 4, 3, 2, 2};
    private static final int[] HURT_DX = {-3, 3, -2, 0};
    private static final int[] HURT_DY = {-2, 2, 1, 0};

    private static final Color INK = Color.web("#050A14");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color BRASS_DARK = Color.web("#6C461D");
    private static final Color LIGHT = Color.web("#FFF3BD");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color CYAN_HI = Color.web("#DAFDFF");
    private static final Color RED = Color.web("#E8485C");
    private static final Color RED_HI = Color.web("#FF90A4");
    private static final Color PURPLE = Color.web("#C864FF");
    private static final Color FIRE_ORANGE = Color.web("#FF7838");
    private static final Color FIRE_CORE = Color.web("#FFE89C");
    private static final Color HIVE_GREEN = Color.web("#74E882");
    private static final Color HUD_NAVY = Color.web("#18274C");
    private static final Color HUD_LINING = Color.web("#0A1422", .96);
    private static final Color HUD_TROUGH = Color.web("#0A0F20");
    private static final Color HUD_TROUGH_SHADOW = Color.web("#050812");
    private static final Color HUD_TICK = Color.web("#141E3A");
    private static final Color HUD_LAG_TOP = Color.web("#D68A88");
    private static final Color HUD_LAG_BODY = Color.web("#995351");
    private static final Color[] HP_OVERHEAT = {Color.web("#DCFCFF"), Color.web("#58E6FF"), Color.web("#2B98C8"), Color.web("#185C84")};
    private static final Color[] HP_PHASE2 = {Color.web("#FF94A8"), Color.web("#E8304C"), Color.web("#B41636"), Color.web("#740C22")};
    private static final Color[] HP_NORMAL = {Color.web("#FFF2B8"), Color.web("#EAB440"), Color.web("#C2822A"), Color.web("#7A4C18")};

    private static final Map<String, Image> ART_CACHE = new HashMap<>();

    static Image sheet(String relPath) {
        return ART_CACHE.computeIfAbsent(relPath, key -> {
            String full = "/art/boss/Dealer/" + key;
            URL url = DealerBattle.class.getResource(full);
            if (url == null) throw new IllegalStateException("Missing Dealer Boss art: " + full);
            return new Image(url.toExternalForm(), false);
        });
    }

    static Image idleSheet() { return sheet("Sheets/dealer_p1_idle.png"); }
    static Image reelIconsSheet() { return sheet("Overlay/dealer_reel_icons.png"); }
    static Image targetPlatesSheet() { return sheet("Overlay/dealer_target_plates.png"); }

    private record BeeTarget(int id) {}

    final DealerEncounter model;
    private final Point2D center;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Runnable victory;
    private final ColorAdjust flash = new ColorAdjust();
    private final Canvas floor = new Canvas(2 * HALF, 2 * HALF);
    private final Canvas body = new Canvas(CELL_W, CELL_H);
    private final Canvas air = new Canvas(2 * HALF, 2 * HALF);
    private final Canvas panel = new Canvas(SlimeBattle.HUD_WIDTH, SlimeBossHud.HUD_HEIGHT);
    private final List<Entity> entities;
    private final SolidBounds[] plateBounds = new SolidBounds[3];
    private final double[] plateCrackFlash = new double[3];
    private final Map<Integer, BeeTarget> trackedBees = new HashMap<>();

    private Font title = Font.getDefault(), hint = Font.getDefault(), badgeFont = Font.getDefault();
    private boolean engaged, disposed;
    private double clock, flashTime, contactDelay, shownHp;
    private double hurtAnimTime;
    private Point2D lastPlayerLocal = new Point2D(0, 120);
    private int armedPlateCol = -1;

    DealerBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory) {
        this(center, shots, world, victory, CampaignLoop.FIRST);
    }

    DealerBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory, CampaignLoop loop) {
        this(center, shots, world, victory, loop, new Random(103 ^ loop.number() * 31L));
    }

    DealerBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory,
                 CampaignLoop loop, Random rng) {
        this.model = new DealerEncounter(loop.dealerBossHealth(), rng);
        this.shownHp = model.hp();
        this.center = center;
        this.shots = shots;
        this.world = world;
        this.victory = victory;
        this.flash.setBrightness(.80);

        floor.getGraphicsContext2D().setImageSmoothing(false);
        body.getGraphicsContext2D().setImageSmoothing(false);
        air.getGraphicsContext2D().setImageSmoothing(false);

        // Anchor (88, 138) placed at center + (0, 16) so Boss chest sits right at arena heart.
        entities = List.of(
                world.place(floor, center.subtract(HALF, HALF), 6),
                world.place(body, center.subtract(88, 122), 20000 + (int) center.getY() + 16),
                world.place(air, center.subtract(HALF, HALF), 39000)
        );
        panel.setVisible(false);
        drawFloor();
        drawBody();
        drawAir();
    }

    @Override Node hud(String family) {
        title = Font.font(family, 16);
        hint = Font.font(family, 13);
        badgeFont = Font.font(family, 12);
        panel.setMouseTransparent(true);
        panel.getGraphicsContext2D().setImageSmoothing(false);
        return panel;
    }

    @Override boolean active() { return engaged && !disposed && !finished(); }
    @Override boolean finished() { return model.step() == Step.CLEARED; }

    @Override double walkMultiplier(Point2D feet) {
        if (!active() || feet == null) return 1.0;
        return model.walkMultiplier(feet.subtract(center));
    }

    @Override boolean activate() {
        if (engaged || disposed) return false;
        engaged = true;
        var box = new SolidBounds(center.getX() - 36, center.getY() - 68, 72, 74);
        shots.trackHit(model, () -> box, () -> model.hp() == model.maxHp(), (amount, direction, critical) -> {
            if (shots.oneHitKill()) {
                double rem = model.hp();
                model.defeat();
                return rem;
            }
            boolean wasPhase2 = model.phase2();
            double actual = model.damage(amount, lastPlayerLocal);
            if (actual > 0) {
                flashTime = .09;
                hurtAnimTime = .18;
            } else if (model.mirrorShieldActive()) {
                world.sound(GameSound.SHIELD_BLOCK);
                shots.effects.play("impacts/bullet-impact", center.getX(), center.getY() - 24, 42, .35);
            }
            if (!wasPhase2 && model.phase2()) {
                onPhaseShiftTriggered();
            }
            return actual;
        });
        shots.trackBossHealth(model, () -> model.hp() / model.maxHp());
        panel.setVisible(true);
        syncPlates();
        drawHud();
        return true;
    }

    private void onPhaseShiftTriggered() {
        disarmPlates();
        clearTrackedBees();
        world.sound(GameSound.BOSS_PHASE);
        world.slamImpact();
        shots.bodyCues.anchored("impacts/heavy-landing", center, 156, .55, .90);
    }

    private boolean hasPiercingEquipped(WeaponState.Profile profile) {
        if (profile == WeaponState.Profile.SNIPER) return true;
        var weapons = shots.mods.weapons;
        if (weapons == null || profile == null) return false;
        var traj = weapons.installed(profile, WeaponMod.Slot.TRAJECTORY);
        return traj == WeaponMod.PIERCE || traj == WeaponMod.SUPER_PIERCE
                || traj == WeaponMod.LONG_BARREL || traj == WeaponMod.RETURN_PRISM;
    }

    private void syncPlates() {
        int wantCol = -1;
        for (int c = 0; c < 3; c++) {
            if (model.isPlateLit(c)) {
                wantCol = c;
                break;
            }
        }
        if (wantCol == armedPlateCol) return;
        disarmPlates();
        armedPlateCol = wantCol;
        if (wantCol < 0) return;

        int col = wantCol;
        Point2D at = center.add(PLATES.get(col));
        var bounds = new SolidBounds(at.getX() - 18, at.getY() - 18, 36, 36);
        plateBounds[col] = bounds;
        shots.onPlateHit(bounds, profile -> handlePlateHit(col, profile));
    }

    private void handlePlateHit(int col, WeaponState.Profile profile) {
        boolean piercing = hasPiercingEquipped(profile);
        PlateHitResult result = model.hitPlate(col, profile, piercing);
        Point2D at = center.add(PLATES.get(col));
        switch (result) {
            case LOCKED, PIERCED_LOCK -> {
                if (result == PlateHitResult.PIERCED_LOCK) plateCrackFlash[col] = 0.24;
                world.sound(GameSound.REEL_LATCH);
                shots.bodyCues.anchored("impacts/parry", at, 44, .28, .85);
                syncPlates();
            }
            case SHIELD_HIT -> {
                plateCrackFlash[col] = 0.22;
                world.sound(GameSound.SHIELD_BLOCK);
                shots.bodyCues.anchored("impacts/bullet-impact", at, 44, .28, .80);
            }
            case SHIELD_BROKEN -> {
                plateCrackFlash[col] = 0.30;
                world.sound(GameSound.SHIELD_BREAK);
                shots.bodyCues.anchored("impacts/parry", at, 54, .34, .88);
            }
            case CHEAT_CAUGHT -> {
                plateCrackFlash[col] = 0.28;
                world.sound(GameSound.SLOT_JACKPOT);
                world.slamImpact();
                shots.bodyCues.anchored("pickups/collect-burst", at, 64, .42, .92);
                syncPlates();
            }
            case IGNORED -> { }
        }
    }

    private void disarmPlates() {
        for (int i = 0; i < plateBounds.length; i++) {
            if (plateBounds[i] != null) {
                shots.forgetPlate(plateBounds[i]);
                plateBounds[i] = null;
            }
        }
        armedPlateCol = -1;
    }

    private void syncBees() {
        Set<Integer> liveIds = new HashSet<>();
        for (var bee : model.bees()) {
            liveIds.add(bee.id());
            if (!trackedBees.containsKey(bee.id())) {
                int id = bee.id();
                var token = new BeeTarget(id);
                trackedBees.put(id, token);
                shots.trackHit(token, () -> beeBounds(id), () -> true, (amount, dir, crit) -> {
                    boolean killed = model.damageBee(id, amount);
                    if (killed) {
                        Point2D pos = beeCenterWorld(id);
                        shots.untrack(token);
                        trackedBees.remove(id);
                        world.sound(GameSound.HIVE_BEE);
                        if (pos != null) shots.effects.play("impacts/hit-spark", pos.getX(), pos.getY(), 36, .30);
                    }
                    return amount;
                });
            }
        }
        var iter = trackedBees.entrySet().iterator();
        while (iter.hasNext()) {
            var entry = iter.next();
            if (!liveIds.contains(entry.getKey())) {
                shots.untrack(entry.getValue());
                iter.remove();
            }
        }
    }

    private void clearTrackedBees() {
        for (var token : trackedBees.values()) shots.untrack(token);
        trackedBees.clear();
    }

    private SolidBounds beeBounds(int id) {
        for (var bee : model.bees()) {
            if (bee.id() == id) {
                Point2D p = center.add(bee.at());
                return new SolidBounds(p.getX() - 10, p.getY() - 10, 20, 20);
            }
        }
        return new SolidBounds(-10000, -10000, 1, 1);
    }

    private Point2D beeCenterWorld(int id) {
        for (var bee : model.bees()) {
            if (bee.id() == id) return center.add(bee.at());
        }
        return null;
    }

    @Override void clearHostileShots() {
        model.clearHostileProjectiles();
        clearTrackedBees();
    }

    @Override void dispose() {
        if (disposed) return;
        disposed = true;
        shots.bodyCues.follow("status/stunned", false, 0, 0, 52, .90);
        disarmPlates();
        clearTrackedBees();
        shots.untrack(model);
        panel.setVisible(false);
        entities.forEach(world::remove);
    }

    @Override void completeRoom(Point2D feet) {
        if (!active()) return;
        model.defeat();
        update(0, feet);
    }

    @Override void update(double dt, Point2D feet) {
        if (!engaged || disposed) return;
        Point2D local = feet == null ? lastPlayerLocal : feet.subtract(center);
        lastPlayerLocal = local;
        Step before = model.step();
        clock += dt;
        for (int i = 0; i < 3; i++) plateCrackFlash[i] = Math.max(0, plateCrackFlash[i] - dt);
        hurtAnimTime = Math.max(0, hurtAnimTime - dt);

        if (active()) moveProjectiles(dt, local);
        if (model.step() == before) model.advance(dt, local);

        Step after = model.step();
        if (after != before) onStepChanged(after);
        syncPlates();
        syncBees();

        // Deliver pooled attack damage & VFX events from simulation.
        int dmg = model.pollPlayerDamage();
        if (dmg > 0) world.hurt(dmg);
        int fireDmg = model.pollFireDamage();
        if (fireDmg > 0) world.hazard(FloorHazard.Type.FIRE);

        for (Point2D thunderAt : model.pollStruckThunders()) {
            Point2D w = center.add(thunderAt);
            world.sound(GameSound.THUNDER_STRIKE);
            shots.bodyCues.anchored("lightning/lightning-strike", w, 92, .38, .95);
            shots.effects.play("lightning/thunderclap", w.getX(), w.getY(), 86, .42);
        }
        for (Point2D bombAt : model.pollDetonatedBombs()) {
            Point2D w = center.add(bombAt);
            world.sound(GameSound.FIRE_BURST);
            shots.effects.play("explosions/plasma-explosion", w.getX(), w.getY(), 92, .42);
        }

        // Deliver Overheat Jackpot rewards (coins, energy, BattleSlot bonus charge, 3-JAM heal!).
        var reward = model.pollOverheatReward();
        if (reward != null) {
            world.reward(reward.coins(), reward.energy());
            world.chargeBattleSlot(reward.slotCharge());
            if (reward.healAmount() > 0) world.healPlayer(reward.healAmount());
            world.sound(reward.superJackpot() ? GameSound.SLOT_JACKPOT : GameSound.REEL_LATCH);
            shots.effects.play("spawn/coin-drop", center.getX(), center.getY() + 18, 72, .50);
            shots.effects.play("pickups/collect-burst", center.getX(), center.getY() - 10, 84, .46);
        }
        if (model.pollEnergyOrbCollected()) {
            world.reward(0, BossEnergyOrb.FULL_ENERGY_REFILL);
            world.sound(GameSound.PICKUP);
            if (feet != null) shots.effects.play("pickups/collect-burst", feet.getX(), feet.getY() - 10, 56, .42);
        }

        if (finished()) {
            shots.effects.play("explosions/plasma-explosion", center.getX(), center.getY() - 14, 140, .55);
            world.sound(GameSound.BOSS_PHASE);
            dispose();
            victory.run();
            return;
        }

        shots.bodyCues.follow("status/stunned", after == Step.OVERHEAT, center.getX(), center.getY() - 62, 54, .90);

        if (after != Step.OVERHEAT && after != Step.PHASE_SHIFT) {
            contactDelay -= dt;
            if (contactDelay <= 0 && local.magnitude() < 34) {
                world.hurt(1);
                contactDelay = 0.8;
            }
        }

        flashTime = Math.max(0, flashTime - dt);
        body.setEffect(flashTime > 0 ? flash : null);
        shownHp = Math.max(model.hp(), shownHp - dt * model.maxHp() * 1.5);

        drawFloor();
        drawBody();
        drawAir();
        drawHud();
    }

    private void onStepChanged(Step next) {
        switch (next) {
            case SPIN_REELS -> world.sound(GameSound.WORKSHOP_FEED);
            case CHEAT_WINDOW -> world.sound(GameSound.WARNING);
            case ATTACK -> {
                if (model.activeTier(Symbol.ARC) > 0) world.sound(GameSound.ARC_ZAP);
                else if (model.activeTier(Symbol.FIRE) > 0) world.sound(GameSound.FIRE_BURST);
                else if (model.activeTier(Symbol.HIVE) > 0) world.sound(GameSound.HIVE_BEE);
                else world.sound(GameSound.BOSS_PULSE);
            }
            case OVERHEAT -> {
                world.slamImpact();
                shots.bodyCues.anchored("impacts/heavy-landing", center, 130, .48, .85);
            }
            default -> { }
        }
    }

    private void moveProjectiles(double dt, Point2D feet) {
        var shield = world.reflector();
        var normalHurt = new SolidBounds(feet.getX() - 10, feet.getY() - 23, 20, 25);
        var heavyHurt = new SolidBounds(feet.getX() - 14, feet.getY() - 27, 28, 33);
        Point2D playerWorld = center.add(feet).add(0, -10);

        // Heavy reflectable Mirror Orbs
        for (int i = model.orbs().size() - 1; i >= 0; i--) {
            var orb = model.orbs().get(i);
            Point2D from = orb.at(), delta = orb.velocity().multiply(dt), next = from.add(delta);
            double contact = heavyHurt.hit(from.getX(), from.getY(), delta.getX(), delta.getY());
            double hit = shield.contact(from.subtract(feet.add(0, -10)), delta);
            if (hit <= 1 && hit <= contact) {
                var result = shield.intercept(dt * hit, true);
                if (result.type() != ReflectShield.Interception.MISS) {
                    model.removeOrb(i);
                    Point2D at = center.add(from).add(delta.multiply(hit));
                    if (result.reflected()) {
                        world.reflected(at, result.from(model));
                        world.slamImpact();
                        shots.effects.play("impacts/parry", at.getX(), at.getY(), 60, .34);
                        flashTime = .16;
                        hurtAnimTime = .22;
                        boolean wasPhase2 = model.phase2();
                        double dealt = model.applyOrbCounter(result.perfect());
                        if (dealt > 0) shots.showDamage(center.add(0, -68), dealt, result.perfect());
                        if (!wasPhase2 && model.phase2()) onPhaseShiftTriggered();
                        if (model.orbs().isEmpty()) return;
                    } else {
                        world.absorbed(at);
                    }
                    continue;
                }
            }
            if (contact > 1) shots.mods.graze(playerWorld, center.add(from), center.add(next), null);
            if (contact <= 1) {
                model.removeOrb(i);
                world.hurt(2);
            } else if (next.magnitude() > ARENA_RADIUS + 14) {
                model.removeOrb(i);
            } else {
                model.updateOrb(i, new DealerOrb(next, orb.velocity(), orb.heavy()));
            }
        }

        // Ordinary fire-fan bolts
        for (int i = model.bolts().size() - 1; i >= 0; i--) {
            var bolt = model.bolts().get(i);
            Point2D from = bolt.at(), delta = bolt.velocity().multiply(dt), next = from.add(delta);
            double contact = normalHurt.hit(from.getX(), from.getY(), delta.getX(), delta.getY());
            double hit = shield.contact(from.subtract(feet.add(0, -10)), delta);
            if (hit <= 1 && hit <= contact) {
                var result = shield.intercept(dt * hit, true);
                if (result.type() != ReflectShield.Interception.MISS) {
                    model.removeBolt(i);
                    Point2D at = center.add(from).add(delta.multiply(hit));
                    if (result.reflected()) {
                        world.reflected(at, result.from(model));
                        shots.damageOwner(model, result.perfect() ? 22 : 12);
                    } else {
                        world.absorbed(at);
                    }
                    continue;
                }
            }
            if (shots.mods.mirror(playerWorld, center.add(from), center.add(from).add(delta.multiply(Math.min(contact, 1))), null)) {
                model.removeBolt(i);
                shots.mods.reflectedHit(shots.mods.nest(), model, null);
                shots.damageOwner(model, 12);
                continue;
            }
            if (contact > 1) shots.mods.graze(playerWorld, center.add(from), center.add(next), null);
            if (contact <= 1) {
                model.removeBolt(i);
                world.hurt(1);
            } else if (next.magnitude() > ARENA_RADIUS + 14) {
                model.removeBolt(i);
            } else {
                model.updateBolt(i, new DealerBolt(next, bolt.velocity()));
            }
        }
    }

    // --- Floor Layer Rendering ---

    static Canvas spentDais() {
        var canvas = new Canvas(256, 192);
        var g = canvas.getGraphicsContext2D();
        g.translate(128, 64);
        drawDisk(g, Point2D.ZERO, 54, Color.web("#2B2330", .36));
        drawRing(g, Point2D.ZERO, 54, 4, Color.web("#1C1726", .72));
        drawRing(g, Point2D.ZERO, 50, 2, BRASS);
        for (Point2D plate : PLATES) {
            drawConduit(g, plate);
            for (int i = 1; i < 9; i++) {
                double t = i / 10.0;
                stamp(g, plate.getX() * t, 12 + (plate.getY() - 12) * t, 3, 3, GOLD);
            }
        }
        canvas.setMouseTransparent(true);
        return canvas;
    }

    private static void drawConduit(GraphicsContext g, Point2D p) {
        for (int step = 0; step <= 22; step++) {
            double t = step / 22.0;
            double x = p.getX() * t, y = 12 + (p.getY() - 12) * t;
            stamp(g, x, y, 8, 8, Color.web("#1B1624"));
            stamp(g, x, y, 4, 4, Color.web("#5C4630"));
        }
    }

    private void drawFloor() {
        var g = floor.getGraphicsContext2D();
        g.clearRect(0, 0, 2 * HALF, 2 * HALF);
        g.save();
        try {
            g.translate(HALF, HALF);

            // Ornate brass-and-slate Furnace Casino Dais
            drawRing(g, Point2D.ZERO, 186, 4, Color.web("#2B2330", .65));
            drawRing(g, Point2D.ZERO, 182, 2, Color.web("#A87E38", .55));
            drawRing(g, Point2D.ZERO, 54, 4, Color.web("#1C1726", .85));
            drawRing(g, Point2D.ZERO, 50, 2, model.phase2() ? RED : BRASS);

            // 8 radial floor brass inlay ticks
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                for (int r = 64; r <= 176; r += 16) {
                    stamp(g, Math.cos(a) * r, Math.sin(a) * r, 4, 4, Color.web("#8B6930", .42));
                }
            }

            // Brass conduit stalks connecting Boss pedestal to the 3 Target Plates
            for (int c = 0; c < PLATES.size(); c++) {
                Point2D p = PLATES.get(c);
                boolean lit = model.isPlateLit(c);
                boolean cheat = model.step() == Step.CHEAT_WINDOW && model.cheatColumn() == c;
                boolean locked = model.columnLocked(c);
                Color pulseColor = cheat ? PURPLE : lit ? CYAN : locked ? GOLD : BRASS;
                drawConduit(g, p);
                for (int k = 0; k < 5; k++) {
                    double t = ((k / 5.0) + (lit ? (clock * 1.8) % 0.2 : 0)) % 1.0;
                    if (locked && !cheat) t = 1 - (k + (clock * 5) % 1) / 5.0;
                    double x = p.getX() * t, y = 12 + (p.getY() - 12) * t;
                    stamp(g, x, y, 4, 4, pulseColor);
                }
                if (engaged && (lit || locked)) {
                    // The three lamps below each plate echo that column of the bridge seal.
                    for (int row = 0; row < 3; row++) {
                        boolean payline = row == 1 || model.phase2() && c != 1;
                        double y = p.getY() + 32 + row * 6; // Below the reel timer and shield pips.
                        stamp(g, p.getX(), y, 6, 6, INK);
                        stamp(g, p.getX(), y, 4, 4, locked || payline ? pulseColor : HUD_TICK);
                    }
                }
            }

            if (!engaged) return;

            // Slow zone (Tier 3 HIVE)
            if (model.slowZoneRemaining() > 0) {
                double alpha = Math.clamp(Math.min(1, model.slowZoneRemaining()) * 0.22, 0, 1);
                drawDisk(g, Point2D.ZERO, (int) SLOW_ZONE_RADIUS, Color.web("#66D87A", alpha));
                drawRing(g, Point2D.ZERO, SLOW_ZONE_RADIUS, 3, Color.web("#86FF98", Math.clamp(alpha * 2.5, 0, 1)));
            }

            // Fire pools
            for (var fp : model.firePools()) {
                double a = Math.clamp(fp.remaining() / 0.5, 0, 1);
                drawDisk(g, fp.at(), (int) fp.radius(), Color.web("#FF5020", 0.30 * a));
                drawRing(g, fp.at(), fp.radius(), 2, Color.web("#FFA840", 0.70 * a));
                for (int k = 0; k < 6; k++) {
                    double ang = clock * 4 + k * Math.PI / 3;
                    double rr = fp.radius() * 0.55;
                    stamp(g, fp.at().getX() + Math.cos(ang) * rr, fp.at().getY() + Math.sin(ang) * rr,
                            4, 6, k % 2 == 0 ? FIRE_CORE : FIRE_ORANGE);
                }
            }

            // Fire bombs landing telegraph rings
            for (var fb : model.fireBombs()) {
                drawDisk(g, fb.target(), (int) fb.blastRadius(), Color.web("#FF4828", 0.18));
                drawRing(g, fb.target(), fb.blastRadius(), 3, RED);
                drawRing(g, fb.target(), fb.blastRadius() * fb.progress(), 2, FIRE_CORE);
            }

            // Fire rings
            for (var fr : model.fireRings()) {
                drawRing(g, Point2D.ZERO, fr.radius(), 8, Color.web("#FF5422", .78));
                drawRing(g, Point2D.ZERO, fr.radius(), 4, FIRE_CORE);
            }

            // Thunder strike telegraphs (unmistakable lightning icon + shrinking/filling charge ring)
            Image icons = reelIconsSheet();
            for (var tm : model.thunderMarks()) {
                double p = Math.clamp(tm.progress(), 0, 1);
                drawDisk(g, tm.at(), (int) tm.radius(), Color.web("#4CE4FF", 0.16 + 0.14 * p));
                drawRing(g, tm.at(), tm.radius(), 3, CYAN);
                drawRing(g, tm.at(), Math.max(4, tm.radius() * p), 2, CYAN_HI);
                g.drawImage(icons, Symbol.ARC.ordinal() * 20, 0, 20, 20,
                        Math.rint(tm.at().getX() - 10), Math.rint(tm.at().getY() - 10), 20, 20);
                for (int k = 0; k < 4; k++) {
                    double a = clock * 7 + k * (Math.PI / 2);
                    double r = tm.radius() * (0.85 - 0.35 * p);
                    stamp(g, tm.at().getX() + Math.cos(a) * r, tm.at().getY() + Math.sin(a) * r, 3, 3, GOLD);
                }
            }

            // Laser telegraph sightlines
            for (var lb : model.lasers()) {
                if (!lb.active()) {
                    double cos = Math.cos(lb.angle()), sin = Math.sin(lb.angle());
                    double blink = 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(clock * 28));
                    double alpha = Math.clamp(blink * (0.4 + 0.6 * lb.warnProgress()), 0.15, 1.0);
                    Color sightColor = Color.web("#58E6FF", alpha);
                    for (int dist = 24; dist <= ARENA_RADIUS; dist += 6) {
                        double lx = lb.origin().getX() + cos * dist;
                        double ly = lb.origin().getY() + sin * dist;
                        stamp(g, lx, ly, 4, 4, sightColor);
                    }
                }
            }
            BossEnergyOrb.drawFloor(g, model.energyOrb(), clock);
        } finally {
            g.restore();
        }
    }

    // --- Boss Body + Dynamic 3x3 Drum Window Rendering ---

    private void drawBody() {
        var g = body.getGraphicsContext2D();
        g.clearRect(0, 0, CELL_W, CELL_H);

        Image strip;
        int frames;
        int frameIdx;
        int dx = 0, dy = 0;

        Step st = model.step();
        boolean p2 = model.phase2();
        if (st == Step.PHASE_SHIFT) {
            strip = sheet("Sheets/dealer_phase_shift.png");
            frames = 8;
            frameIdx = Math.clamp((int) Math.floor(model.progress() * frames), 0, frames - 1);
            dx = SHIFT_DX[frameIdx];
            dy = SHIFT_DY[frameIdx];
        } else if (st == Step.OVERHEAT) {
            strip = sheet("Sheets/dealer_overheat.png");
            frames = 6;
            frameIdx = Math.floorMod((int) Math.floor(clock * 8.0), frames);
            dx = OVERHEAT_DX[frameIdx];
            dy = OVERHEAT_DY[frameIdx];
        } else if (hurtAnimTime > 0 && st != Step.CHEAT_WINDOW) {
            strip = sheet("Sheets/dealer_hurt.png");
            frames = 4;
            frameIdx = Math.clamp((int) Math.floor((1 - hurtAnimTime / 0.18) * frames), 0, frames - 1);
            dx = HURT_DX[frameIdx];
            dy = HURT_DY[frameIdx];
        } else if (st == Step.CHEAT_WINDOW) {
            strip = sheet("Sheets/dealer_p2_cheat.png");
            frames = 6;
            frameIdx = Math.clamp((int) Math.floor(model.progress() * frames), 0, frames - 1);
            dy = P2_CHEAT_DY[frameIdx];
        } else if (st == Step.TRANSITION) {
            strip = sheet("Sheets/dealer_p1_pull.png");
            frames = 6;
            frameIdx = Math.clamp((int) Math.floor(model.progress() * frames), 0, frames - 1);
            dy = P1_PULL_DY[frameIdx];
        } else if (st == Step.ATTACK) {
            strip = sheet(p2 ? "Sheets/dealer_p2_attack.png" : "Sheets/dealer_p1_attack.png");
            frames = 8;
            frameIdx = Math.floorMod((int) Math.floor(clock * 10.0), frames);
            dy = ATK_DY[frameIdx];
        } else {
            strip = sheet(p2 ? "Sheets/dealer_p2_idle.png" : "Sheets/dealer_p1_idle.png");
            frames = 6;
            frameIdx = Math.floorMod((int) Math.floor(clock * (p2 ? 8.0 : 6.0)), frames);
            dy = p2 ? P2_IDLE_DY[frameIdx] : P1_IDLE_DY[frameIdx];
        }

        g.drawImage(strip, frameIdx * CELL_W, 0, CELL_W, CELL_H, 0, 0, CELL_W, CELL_H);
        drawDynamicReels(g, REEL_X + dx, REEL_Y + dy);

        // Mirror Shield overlay around Boss body
        if (model.mirrorShieldActive()) {
            double pulse = Math.clamp(0.55 + 0.35 * Math.sin(clock * 12), 0.1, 1.0);
            g.setStroke(Color.web("#7CF2FF", pulse));
            g.setLineWidth(3);
            if (model.mirrorFullShield()) {
                g.strokeOval(28, 22, 120, 120);
                g.setStroke(Color.web("#FFE080", pulse * 0.8));
                g.setLineWidth(1.5);
                g.strokeOval(32, 26, 112, 112);
            } else {
                // Front hemisphere lotus-mirror arc (y >= center)
                g.strokeArc(28, 22, 120, 120, 190, 160, javafx.scene.shape.ArcType.OPEN);
                g.setStroke(Color.web("#FFE080", pulse * 0.8));
                g.setLineWidth(1.5);
                g.strokeArc(32, 26, 112, 112, 190, 160, javafx.scene.shape.ArcType.OPEN);
            }
        }
    }

    private void drawDynamicReels(GraphicsContext g, int rx, int ry) {
        Image icons = reelIconsSheet();
        Step st = model.step();
        boolean spinning = st == Step.SPIN_REELS;
        double slideOffset = spinning ? model.scrollProgress() * 19.0 : 0.0;

        for (int c = 0; c < 3; c++) {
            int cx = rx + 3 + c * 20;
            boolean colSpinning = spinning && c >= model.activeColumn() && !model.columnLocked(c);
            boolean activeCol = spinning && c == model.activeColumn();
            boolean cheatCol = st == Step.CHEAT_WINDOW && c == model.cheatColumn();

            g.save();
            g.beginPath();
            g.rect(cx, ry + 3, 19, 57);
            g.clip();

            for (int r = 0; r < 3; r++) {
                int cy = ry + 3 + r * 19;
                Symbol sym = model.symbolAt(r, c);
                boolean bright = (r == 1) || (model.phase2() && isOnWinningDiagonal(r, c));
                int srcX = sym.ordinal() * 20;
                int srcY = bright ? 0 : 20;
                double drawY = cy + (colSpinning ? slideOffset * 0.45 : 0);
                g.drawImage(icons, srcX, srcY, 20, 20, cx - 1, Math.rint(drawY) - 1, 20, 20);
            }
            g.restore();

            // Active column cyan highlight or cheat purple flicker
            if (cheatCol) {
                g.setStroke((int) (clock * 20) % 2 == 0 ? PURPLE : GOLD);
                g.setLineWidth(2);
                g.strokeRect(cx + 1, ry + 4, 17, 55);
            } else if (activeCol) {
                g.setStroke(CYAN);
                g.setLineWidth(2);
                g.strokeRect(cx + 1, ry + 4, 17, 55);
            } else if (spinning && model.columnLocked(c)) {
                g.setStroke(GOLD);
                g.setLineWidth(1);
                g.strokeRect(cx + 1, ry + 22, 17, 19);
            }
        }

        // Phase 2 glowing diagonal payline wires!
        if (model.phase2()) {
            boolean diag1Lit = isPaylineHighlighted(1);
            boolean diag2Lit = isPaylineHighlighted(2);
            double baseAlpha = model.diagonalBonusActive() ? 0.90 : 0.35;
            g.setLineWidth(diag1Lit ? 2.5 : 1.0);
            g.setStroke(diag1Lit ? GOLD : Color.web("#FF6878", baseAlpha));
            g.strokeLine(rx + 6, ry + 6, rx + 60, ry + 56);

            g.setLineWidth(diag2Lit ? 2.5 : 1.0);
            g.setStroke(diag2Lit ? GOLD : Color.web("#FF6878", baseAlpha));
            g.strokeLine(rx + 6, ry + 56, rx + 60, ry + 6);
        }
    }

    private boolean isPaylineHighlighted(int index) {
        for (var pl : model.paylines()) {
            if (pl.index() == index && (pl.triggersOverheat() || pl.triggersAttackCombo())) return true;
        }
        return false;
    }

    private boolean isOnWinningDiagonal(int r, int c) {
        if (r == c && isPaylineHighlighted(1)) return true;
        return r + c == 2 && isPaylineHighlighted(2);
    }

    // --- Air Layer Rendering (Target Plates, Lasers, Orbs, FireBombs, Bees) ---

    private void drawAir() {
        var g = air.getGraphicsContext2D();
        g.clearRect(0, 0, 2 * HALF, 2 * HALF);
        g.save();
        g.translate(HALF, HALF);

        Image platesImg = targetPlatesSheet();
        Image iconsImg = reelIconsSheet();

        // 3 Shootable Target Plates
        for (int c = 0; c < PLATES.size(); c++) {
            Point2D p = PLATES.get(c);
            boolean lit = model.isPlateLit(c);
            boolean shielded = model.isColumnShielded(c);
            boolean cheat = model.step() == Step.CHEAT_WINDOW && model.cheatColumn() == c;
            boolean locked = model.step() == Step.SPIN_REELS && model.columnLocked(c);

            int plateFrame;
            if (plateCrackFlash[c] > 0) plateFrame = 4;
            else if (cheat) plateFrame = 5;
            else if (shielded && (lit || model.step() == Step.SPIN_REELS)) plateFrame = 3;
            else if (lit) plateFrame = 1;
            else if (locked) plateFrame = 2;
            else plateFrame = 0;

            double bob = (lit || cheat) ? Math.rint(Math.sin(clock * 12) * 2) : 0;
            g.drawImage(platesImg, plateFrame * 36, 0, 36, 36, p.getX() - 18, p.getY() - 18 + bob, 36, 36);

            // Overlay current middle-row icon on unshielded plates
            if (!shielded && plateFrame != 4) {
                Symbol mid = model.symbolAt(1, c);
                int iconRow = (lit || locked || cheat) ? 0 : 1;
                g.drawImage(iconsImg, mid.ordinal() * 20, iconRow * 20, 20, 20,
                        p.getX() - 10, p.getY() - 10 + bob, 20, 20);
            } else if (shielded) {
                // Shield hit-count pips (2 pips -> 1 pip)
                int hits = model.shieldHitsRemaining();
                for (int h = 0; h < hits; h++) {
                    double px = p.getX() - (hits == 2 ? 6 : 2) + h * 8;
                    stamp(g, px, p.getY() + 18, 6, 6, INK);
                    stamp(g, px, p.getY() + 18, 4, 4, GOLD);
                }
            }

            // Floating timing bar under currently shootable plate
            if (lit && engaged) {
                double frac = model.step() == Step.CHEAT_WINDOW
                        ? Math.clamp(model.remaining() / CHEAT_WINDOW_SECONDS, 0, 1)
                        : Math.clamp(model.columnRemaining() / REEL_WINDOW_SECONDS, 0, 1);
                int bw = 32;
                g.setFill(INK);
                g.fillRect(p.getX() - bw / 2.0 - 1, p.getY() + 21, bw + 2, 6);
                g.setFill(cheat ? PURPLE : shielded ? RED : CYAN);
                g.fillRect(p.getX() - bw / 2.0, p.getY() + 22, Math.round(bw * frac), 4);
                // Bouncing pointer diamond above lit plate
                double arrowY = p.getY() - 25 + Math.sin(clock * 14) * 2.5;
                WorkshopFramePainter.drawDiamond(g, (int) Math.rint(p.getX()), (int) Math.rint(arrowY),
                        cheat ? PURPLE : GOLD);
            }
        }

        if (!engaged) {
            g.restore();
            return;
        }

        // Active Lasers
        for (var lb : model.lasers()) {
            if (!lb.active()) continue;
            double cos = Math.cos(lb.angle()), sin = Math.sin(lb.angle());
            double x1 = lb.origin().getX() + cos * 14, y1 = lb.origin().getY() + sin * 14;
            double x2 = lb.origin().getX() + cos * ARENA_RADIUS, y2 = lb.origin().getY() + sin * ARENA_RADIUS;
            g.setStroke(Color.web("#38D6FF", 0.45));
            g.setLineWidth(lb.halfWidth() * 2 + 4);
            g.strokeLine(x1, y1, x2, y2);
            g.setStroke(CYAN);
            g.setLineWidth(lb.halfWidth() * 1.2);
            g.strokeLine(x1, y1, x2, y2);
            g.setStroke(Color.WHITE);
            g.setLineWidth(Math.max(3, lb.halfWidth() * 0.45));
            g.strokeLine(x1, y1, x2, y2);
        }

        // Flying Fire Bombs (arc trajectory)
        for (var fb : model.fireBombs()) {
            Point2D pos = fb.position();
            double t = fb.progress();
            double arcHeight = Math.sin(t * Math.PI) * 58;
            drawDisk(g, pos, 6, Color.web("#050A14", 0.45));
            Point2D airPos = pos.add(0, -arcHeight);
            drawDisk(g, airPos, 8, INK);
            drawDisk(g, airPos, 6, FIRE_ORANGE);
            stamp(g, airPos.getX() - 1, airPos.getY() - 1, 4, 4, FIRE_CORE);
        }

        // Reflectable Heavy Mirror Orbs (gold-cyan shimmer matching parriable heavy attacks!)
        for (var orb : model.orbs()) {
            Point2D p = orb.at();
            drawDisk(g, p, 14, Color.web("#7CF2FF", 0.35));
            drawStar(g, p, 18 + (int) (3 * Math.sin(clock * 16)), clock * 3.2, GOLD);
            drawStar(g, p, 12, clock * 3.2, CYAN_HI);
            drawDisk(g, p, 9, INK);
            drawDisk(g, p, 7, CYAN);
            stamp(g, p.getX() - 1, p.getY() - 1, 5, 5, Color.WHITE);
        }

        // Ordinary Fire Bolts
        for (var bolt : model.bolts()) {
            Point2D p = bolt.at();
            drawDisk(g, p, 6, INK);
            drawDisk(g, p, 4, FIRE_ORANGE);
            stamp(g, p.getX(), p.getY(), 2, 2, FIRE_CORE);
        }

        // Homing Bees (shootable!)
        for (var bee : model.bees()) {
            Point2D p = bee.at();
            double wing = Math.sin(clock * 42 + bee.id()) * 3;
            stamp(g, p.getX() - 4, p.getY() - 4 + wing, 4, 3, CYAN_HI);
            stamp(g, p.getX() + 4, p.getY() - 4 - wing, 4, 3, CYAN_HI);
            drawDisk(g, p, 6, INK);
            drawDisk(g, p, 4, GOLD);
            stamp(g, p.getX(), p.getY(), 2, 6, INK);
            stamp(g, p.getX() + 3, p.getY(), 2, 4, HIVE_GREEN);
        }

        BossEnergyOrb.drawAir(g, model.energyOrb(), clock);
        g.restore();
    }

    // --- Boss HUD (666x96 matching SlimeBattle / MillBattle V3 HUD standard) ---

    private void drawHud() {
        var g = panel.getGraphicsContext2D();
        g.setImageSmoothing(false);
        int w = (int) panel.getWidth(), h = (int) panel.getHeight();
        g.clearRect(0, 0, w, h);

        boolean overheat = model.step() == Step.OVERHEAT;
        boolean phase2 = model.phase2();
        boolean loop2 = model.maxHp() > MAX_HP;
        Color frameRim = overheat ? CYAN : phase2 ? RED : BRASS;
        Color frameHi = overheat ? CYAN_HI : phase2 ? RED_HI : GOLD;

        // 1. Main V3 chamfered Boss bar housing
        WorkshopFramePainter.fillOctagon(g, 50, 6, 636, 66, 8, INK);
        WorkshopFramePainter.fillOctagon(g, 52, 8, 634, 64, 6, frameRim);
        WorkshopFramePainter.fillOctagon(g, 54, 10, 632, 62, 4, HUD_NAVY);
        WorkshopFramePainter.fillOctagon(g, 56, 12, 630, 60, 4, HUD_LINING);
        g.setFill(frameHi);
        g.fillRect(68, 8, 550, 2);
        g.setFill(BRASS_DARK);
        g.fillRect(68, 62, 550, 2);
        g.setFill(GOLD);
        g.fillRect(622, 14, 2, 2);
        g.fillRect(622, 56, 2, 2);

        // 2. Left octagonal Dealer Medallion
        drawBossMedallion(g, 16, 10, overheat, phase2);

        // 3. Header row: Name (+ Loop 2 badge), numeric HP, and live tactical phase cue
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(title);
        hudShadowText(g, NAME, 78, 24, 100, overheat ? CYAN : GOLD);
        if (loop2) {
            g.setFill(INK);
            g.fillRect(150, 15, 50, 18);
            g.setFill(Color.web("#845A20"));
            g.fillRect(152, 17, 46, 14);
            g.setFill(Color.web("#2B1F12"));
            g.fillRect(154, 19, 42, 10);
            g.setFont(badgeFont);
            g.setTextAlign(TextAlignment.CENTER);
            hudShadowText(g, "二周目", 175, 24, 40, GOLD);
        }

        g.setFont(hint);
        g.setTextAlign(TextAlignment.CENTER);
        String hpReadout = (int) Math.ceil(model.hp()) + " / " + (int) model.maxHp();
        hudShadowText(g, hpReadout, 270, 24, 110, LIGHT);

        String cue = tacticalCue();
        Color cueColor = overheat ? CYAN
                : model.step() == Step.CHEAT_WINDOW ? PURPLE
                : model.mirrorShieldActive() ? CYAN_HI
                : model.step() == Step.SPIN_REELS ? GOLD : LIGHT;
        g.setTextAlign(TextAlignment.RIGHT);
        hudShadowText(g, cue, 616, 24, 276, cueColor);

        // 4. Recessed multi-band HP trough
        int tx = 76, ty = 38, tw = 540, th = 18;
        g.setFill(INK);
        g.fillRect(tx - 2, ty - 2, tw + 4, th + 4);
        g.setFill(HUD_TROUGH);
        g.fillRect(tx, ty, tw, th);
        g.setFill(HUD_TROUGH_SHADOW);
        g.fillRect(tx, ty, tw, 2);
        g.setFill(HUD_TICK);
        for (int tick = 30; tick < tw; tick += 30) g.fillRect(tx + tick, ty + 4, 2, 10);

        int lagW = (int) Math.clamp(Math.round(tw * shownHp / model.maxHp()), 0, tw);
        int hpW = (int) Math.clamp(Math.round(tw * model.hp() / model.maxHp()), 0, tw);
        if (lagW > hpW) {
            g.setFill(HUD_LAG_TOP);
            g.fillRect(tx + hpW, ty, lagW - hpW, 2);
            g.setFill(HUD_LAG_BODY);
            g.fillRect(tx + hpW, ty + 2, lagW - hpW, th - 2);
        }
        if (hpW > 0) {
            Color[] bands = overheat ? HP_OVERHEAT : phase2 ? HP_PHASE2 : HP_NORMAL;
            g.setFill(bands[0]); g.fillRect(tx, ty, hpW, 2);
            g.setFill(bands[1]); g.fillRect(tx, ty + 2, hpW, 6);
            g.setFill(bands[2]); g.fillRect(tx, ty + 8, hpW, 6);
            g.setFill(bands[3]); g.fillRect(tx, ty + 14, hpW, 4);
            int sheenX = 2 * (int) Math.round(((clock % 3.2) / 3.2) * (tw + th) / 2);
            for (int sy = 0; sy < th; sy += 2) {
                int left = Math.max(0, sheenX - sy);
                int right = Math.min(hpW, sheenX - sy + 6);
                if (right > left) {
                    g.setFill(sy < 6 ? Color.web("#FFFFFF", .34) : Color.web("#FFFFFF", .18));
                    g.fillRect(tx + left, ty + sy, right - left, 2);
                }
            }
            g.setFill(bands[0]);
            g.fillRect(tx + Math.max(0, hpW - 2), ty, 2, th);
        }

        // 50% Phase threshold pin
        int midX = tx + tw / 2;
        g.setFill(INK);
        g.fillRect(midX - 2, ty - 3, 6, th + 6);
        g.setFill(phase2 ? Color.web("#6C5B54") : CYAN);
        g.fillRect(midX, ty - 2, 2, th + 4);
        WorkshopFramePainter.drawDiamond(g, midX + 1, ty - 2, phase2 ? Color.web("#846E64") : CYAN_HI);

        // 5. Hanging live 3-Reel status tray below HP bar
        int bx = 220, by = 68, bw = 226, bh = 26;
        WorkshopFramePainter.fillOctagon(g, bx, by, bx + bw, by + bh, 4, INK);
        WorkshopFramePainter.fillOctagon(g, bx + 2, by + 2, bx + bw - 2, by + bh - 2, 2, frameRim);
        g.setFill(Color.web("#0E1A2A"));
        g.fillRect(bx + 4, by + 4, bw - 8, bh - 8);
        Image icons = reelIconsSheet();
        for (int c = 0; c < 3; c++) {
            int ix = bx + 12 + c * 28;
            boolean lit = model.isPlateLit(c);
            g.setFill(lit ? CYAN : Color.web("#2B3D52"));
            g.fillRect(ix - 1, by + 3, 22, 20);
            g.setFill(Color.web("#142234"));
            g.fillRect(ix, by + 4, 20, 18);
            Symbol s = model.symbolAt(1, c);
            g.drawImage(icons, s.ordinal() * 20, 0, 20, 20, ix, by + 3, 20, 20);
        }
        g.setFont(badgeFont);
        g.setTextAlign(TextAlignment.LEFT);
        String trayText = overheat ? "炸膛 2× 易伤"
                : phase2 ? "九宫斜线激活" : "中排两处故障炸膛";
        hudShadowText(g, trayText, bx + 104, by + 13, 114, overheat ? CYAN : phase2 ? RED_HI : GOLD);
    }

    private String tacticalCue() {
        return switch (model.step()) {
            case TRANSITION -> model.phase2() ? "机灵：斜线也能让它炸膛！" : "机灵：盯紧中间一排！";
            case SPIN_REELS -> model.isColumnShielded(model.activeColumn())
                    ? "连打两次破盾，或用狙击枪穿透"
                    : "打亮起的靶盘，停住第 " + (model.activeColumn() + 1) + " 列";
            case RESULT_HOLD -> "九宫定格：结算连线";
            case CHEAT_WINDOW -> "机灵：它要换牌，快打紫色靶盘！";
            case OVERHEAT -> "机灵：趁现在，打炉心！";
            case PHASE_SHIFT -> "机灵：这回斜线也算！";
            case ATTACK -> {
                if (model.mirrorShieldActive()) yield "镜面护盾：弹反重球破盾！";
                StringBuilder sb = new StringBuilder();
                for (Symbol s : new Symbol[]{Symbol.ARC, Symbol.FIRE, Symbol.MIRROR, Symbol.HIVE}) {
                    int tier = model.activeTier(s);
                    if (tier > 0) {
                        if (!sb.isEmpty()) sb.append(" / ");
                        sb.append(s.label).append("×").append(tier);
                    }
                }
                yield sb.isEmpty() ? "哑火空转" : sb.toString();
            }
            case COOLDOWN -> "回收机械臂：喘息间隙";
            case CLEARED -> "停转";
        };
    }

    private void drawBossMedallion(GraphicsContext g, int x, int y, boolean overheat, boolean phase2) {
        int s = 56;
        Color rim = overheat ? CYAN : phase2 ? RED : BRASS;
        WorkshopFramePainter.fillOctagon(g, x, y, x + s, y + s, 10, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + s - 2, y + s - 2, 8, rim);
        WorkshopFramePainter.fillOctagon(g, x + 4, y + 4, x + s - 4, y + s - 4, 6, Color.web("#162336"));
        WorkshopFramePainter.fillOctagon(g, x + 6, y + 6, x + s - 6, y + s - 6, 4, Color.web("#0A1220"));
        int cx = x + s / 2, cy = y + s / 2;
        double base = clock * (overheat ? 0.3 : phase2 ? 2.6 : 1.4);
        for (int i = 0; i < 8; i++) {
            double a = base + i * Math.PI / 4;
            int px = cx + 2 * (int) Math.round(15 * Math.cos(a) / 2);
            int py = cy + 2 * (int) Math.round(15 * Math.sin(a) / 2);
            g.setFill(i % 2 == 0 ? rim : GOLD);
            g.fillRect(px - 2, py - 2, 4, 4);
        }
        // Central Buddha-forge mask (gold smiling P1 / crimson wrath P2 / cyan smoke overheat)
        Color mask = overheat ? Color.web("#4D768E") : phase2 ? Color.web("#C83044") : Color.web("#E0A83C");
        Color maskHi = overheat ? CYAN_HI : phase2 ? RED_HI : GOLD;
        WorkshopFramePainter.fillOctagon(g, cx - 10, cy - 10, cx + 10, cy + 10, 4, INK);
        WorkshopFramePainter.fillOctagon(g, cx - 8, cy - 8, cx + 8, cy + 8, 2, mask);
        g.setFill(maskHi);
        g.fillRect(cx - 6, cy - 7, 12, 3);
        Color eye = overheat ? CYAN : phase2 ? GOLD : Color.web("#2B1A0E");
        g.setFill(eye);
        g.fillRect(cx - 5, cy - 1, 4, 3);
        g.fillRect(cx + 1, cy - 1, 4, 3);
        g.setFill(phase2 ? INK : Color.web("#6A3A14"));
        g.fillRect(cx - 4, cy + 4, 8, 2);
    }

    /**
     * Reusable animated portrait for BestiaryPanel, StoryPanel, DiscoveryAlertHud, and SlimeIntroduction.
     * Renders the crisp native pixel sprite with live cycling 3x3 reel icons inside a 120x120 coordinate space.
     */
    static void drawPortrait(GraphicsContext g, double clock, boolean phase2) {
        double safe = PauseSubmenu.sanitizeClock(clock);
        Image strip = sheet(phase2 ? "Sheets/dealer_p2_idle.png" : "Sheets/dealer_p1_idle.png");
        Image icons = reelIconsSheet();
        int frame = Math.floorMod((int) Math.floor(safe * 6.0), 6);
        int dy = phase2 ? P2_IDLE_DY[frame] : P1_IDLE_DY[frame];

        g.save();
        g.setImageSmoothing(false);
        double scale = 120.0 / CELL_W;
        double topPad = (120.0 - CELL_H * scale) / 2.0;
        g.translate(0, topPad);
        g.scale(scale, scale);
        g.drawImage(strip, frame * CELL_W, 0, CELL_W, CELL_H, 0, 0, CELL_W, CELL_H);

        int rx = REEL_X, ry = REEL_Y + dy;
        int tick = Math.floorMod((int) Math.floor(safe * 3.2), 5);
        for (int c = 0; c < 3; c++) {
            int cx = rx + 3 + c * 20;
            for (int r = 0; r < 3; r++) {
                int cy = ry + 3 + r * 19;
                int symIdx = (tick + c * 2 + r) % 5;
                g.drawImage(icons, symIdx * 20, r == 1 ? 0 : 20, 20, 20, cx - 1, cy - 1, 20, 20);
            }
        }
        g.restore();
    }

    private static void stamp(GraphicsContext g, double x, double y, double w, double h, Color color) {
        g.setFill(color);
        g.fillRect(Math.rint(x - w / 2), Math.rint(y - h / 2), w, h);
    }

    private static void drawDisk(GraphicsContext g, Point2D at, int radius, Color color) {
        for (int y = -radius + 1; y < radius; y += 2) {
            int width = 2 * (int) Math.round(Math.sqrt(Math.max(0, radius * radius - y * y)));
            stamp(g, at.getX(), at.getY() + y, width, 2, color);
        }
    }

    private static void drawRing(GraphicsContext g, Point2D at, double radius, int size, Color color) {
        int r = (int) Math.round(radius);
        if (r <= 0) return;
        for (int x = 0; x <= r * .7072; x++) {
            int y = (int) Math.round(Math.sqrt(Math.max(0, r * r - x * x)));
            for (int i = 0; i < 4; i++) {
                int sx = (i & 1) == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
                stamp(g, at.getX() + sx * x, at.getY() + sy * y, size, size, color);
                stamp(g, at.getX() + sx * y, at.getY() + sy * x, size, size, color);
            }
        }
    }

    private static void drawStar(GraphicsContext g, Point2D at, int reach, double angle, Color color) {
        for (int arm = 0; arm < 4; arm++) {
            double a = angle + arm * Math.PI / 2;
            for (int i = 0; i < reach; i += 2) {
                int size = i < reach / 2 ? 4 : 2;
                stamp(g, at.getX() + i * Math.cos(a), at.getY() + i * Math.sin(a), size, size, color);
            }
        }
    }

    private static void hudShadowText(GraphicsContext g, String text, double x, double y, double maxW, Color fill) {
        g.setFill(INK);
        g.fillText(text, x + 1, y + 1, maxW);
        g.setFill(fill);
        g.fillText(text, x, y, maxW);
    }
}
