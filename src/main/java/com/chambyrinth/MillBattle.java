package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import static com.chambyrinth.MillEncounter.*;

/** Arena adapter for the mill. Only a lit clutch intercepts shots. */
final class MillBattle extends BossBattle {
    static final String NAME = "逆水磨偶";
    private static final int HALF = 256;
    private static final Color INK = Color.web("#231e2e"), GOLD = Color.web("#ffcd64"),
            LIGHT = Color.web("#fff3bd"), CYAN = Color.web("#73ffed"), RED = Color.web("#ff674e");
    final MillEncounter model;
    private final MillArena arena;
    private final ColorAdjust flash = new ColorAdjust();
    private final Point2D center;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Runnable victory;
    private final Canvas floor = new Canvas(2*HALF, 2*HALF), air = new Canvas(2*HALF, 2*HALF);
    private final Canvas body = new Canvas(120, 120), panel = new Canvas(SlimeBattle.HUD_WIDTH, SlimeBossHud.HUD_HEIGHT);
    private final List<Entity> entities;
    private final List<SolidBounds> brakes = new ArrayList<>();
    private final SolidBounds[] bags = new SolidBounds[SACKS.size()];
    private Font title = Font.getDefault(), hint = Font.getDefault(), badgeFont = Font.getDefault();
    private boolean engaged, disposed, releasedEnergy;
    private double angle, contactDelay, flashTime, clock, current, shownHp;

    MillBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory) {
        this(center, shots, world, victory, CampaignLoop.FIRST);
    }

    MillBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory, CampaignLoop loop) {
        model = new MillEncounter(loop.millBossHealth());
        shownHp = model.hp();
        arena = new MillArena(model, floor, air);
        flash.setBrightness(.85);
        this.center = center;
        this.shots = shots;
        this.world = world;
        this.victory = victory;
        entities = List.of(world.place(floor, center.subtract(HALF, HALF), 6),
                world.place(body, center.subtract(60, 75), 20000 + (int)center.getY()),
                world.place(air, center.subtract(HALF, HALF), 39000));
        panel.setVisible(false);
        arena.draw(0, 0, false);
        drawBody();
    }

    private static final Color HUD_RIM_ENRAGED = Color.web("#D84A58");
    private static final Color HUD_RIM_NORMAL = Color.web("#BC803B");
    private static final Color HUD_HI_STALLED = Color.web("#B8FAFF");
    private static final Color HUD_HI_ENRAGED = Color.web("#FF8898");
    private static final Color HUD_NAVY = Color.web("#18274C");
    private static final Color HUD_LINING = Color.web("#0A1422", .96);
    private static final Color HUD_BRASS_DARK = Color.web("#6C461D");
    private static final Color HUD_LOOP_RIM = Color.web("#845A20");
    private static final Color HUD_LOOP_BG = Color.web("#2B1F12");
    private static final Color HUD_CUE_BRAKE = Color.web("#7CF2FF");
    private static final Color HUD_TROUGH = Color.web("#0A0F20");
    private static final Color HUD_TROUGH_SHADOW = Color.web("#050812");
    private static final Color HUD_TICK = Color.web("#141E3A");
    private static final Color HUD_LAG_TOP = Color.web("#D68A88");
    private static final Color HUD_LAG_BODY = Color.web("#995351");
    private static final Color[] HP_STALLED = {Color.web("#DCFCFF"), Color.web("#58E6FF"), Color.web("#2B98C8"), Color.web("#185C84")};
    private static final Color[] HP_ENRAGED = {Color.web("#FF94A8"), Color.web("#E8304C"), Color.web("#B41636"), Color.web("#740C22")};
    private static final Color[] HP_NORMAL = {Color.web("#FFF2B8"), Color.web("#EAB440"), Color.web("#C2822A"), Color.web("#7A4C18")};
    private static final Color HUD_SHEEN_HI = Color.web("#FFFFFF", .34);
    private static final Color HUD_SHEEN_LO = Color.web("#FFFFFF", .18);
    private static final Color HUD_PIN_SPENT = Color.web("#6C5B54");
    private static final Color HUD_PIN_DIAMOND_SPENT = Color.web("#846E64");
    private static final Color HUD_PIN_DIAMOND_LIT = Color.web("#DAFDFF");
    private static final Color HUD_SACK_BG = Color.web("#0E1A2A");
    private static final Color HUD_SACK_CLOTH = Color.web("#E6D5B4");
    private static final Color HUD_SACK_HI = Color.web("#FFF6DE");
    private static final Color HUD_SACK_TIE = Color.web("#C8444A");
    private static final Color MEDAL_RIM_ENRAGED = Color.web("#E8485C");
    private static final Color MEDAL_RIM_NORMAL = Color.web("#D6A03E");
    private static final Color MEDAL_RING = Color.web("#162336");
    private static final Color MEDAL_WELL = Color.web("#0A1220");
    private static final Color MEDAL_SPOKE = Color.web("#AB693C");
    private static final Color MEDAL_HUB = Color.web("#8C4831");
    private static final Color MEDAL_CAP = Color.web("#C47934");
    private static final Color MEDAL_KNOT = Color.web("#E2393E");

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
    @Override boolean activate() {
        if (engaged || disposed) return false;
        engaged = true;
        var box = new SolidBounds(center.getX()-35, center.getY()-54, 70, 64);
        shots.trackHit(model, () -> box, () -> model.hp() == model.maxHp(), (amount, direction, critical) -> {
            if (shots.oneHitKill()) {
                double hp = model.hp();
                model.defeat();
                return hp;
            }
            boolean wasEnraged = model.halfPhaseTriggered();
            double actual = model.damage(amount);
            if (!wasEnraged && model.halfPhaseTriggered()) armMark();
            return actual;
        });
        shots.trackBossHealth(model, () -> model.hp() / model.maxHp());
        panel.setVisible(true);
        drawHud();
        return true;
    }

    private void armMark() {
        disarm();
        world.sound(GameSound.WARNING);
        for (int i=0; i<BRAKES.size(); i++) {
            if (!model.lit(i)) continue;
            int index = i;
            var at = center.add(BRAKES.get(i));
            var plate = new SolidBounds(at.getX()-19, at.getY()-19, 38, 38);
            brakes.add(plate);
            shots.onPlateHit(plate, () -> {
                if (!model.stop(index)) return;
                disarm();
                world.sound(GameSound.REEL_LATCH);
                shots.bodyCues.anchored("impacts/parry",at,50,.32,.85);
                shots.bodyCues.anchored("pickups/collect-burst",at,48,.36,.82);
            });
        }
        if (model.dualBrake()) {
            for (int i=0; i<SACKS.size(); i++) if (bags[i] == null) armSack(i);
        }
    }

    private void armSack(int index) {
        var at = center.add(SACKS.get(index));
        var plate = new SolidBounds(at.getX()-14, at.getY()-21, 28, 32);
        bags[index] = plate;
        shots.onPlateHit(plate, () -> {
            if (bags[index] != plate || !model.burstSack(index)) return;
            shots.forgetPlate(plate);
            bags[index] = null;
            world.sound(GameSound.FLOUR_PUFF);
            shots.effects.play("nature/garden-mist", at.getX(), at.getY(), 88, .5);
        });
    }

    private void disarm() {
        brakes.forEach(shots::forgetPlate);
        brakes.clear();
    }
    @Override void clearHostileShots() { model.clearKernels(); }
    @Override void dispose() {
        if (disposed) return;
        disposed = true;
        shots.cues.follow("water/ripples",false,0,0,110,.55);
        shots.bodyCues.follow("status/stunned",false,0,0,48,.90);
        disarm();
        for (var bag : bags) if (bag != null) shots.forgetPlate(bag);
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
        Point2D local = feet.subtract(center);
        Step before = model.step();
        clock += dt;
        if (model.waveHits(local, dt)) {
            if (before == Step.SURGE) world.millSurge(model.aim().multiply(22));
            else world.hurt(1);
        }
        if (active()) moveKernels(dt, local);
        // A reflected kernel may have started the dual-axle warning during this tick.
        if (model.step() == before) model.advance(dt, local);
        if (model.step() != before) switch (model.step()) {
            case MARK -> { if (brakes.isEmpty()) armMark(); }
            case SURGE_WARN -> world.sound(GameSound.WARNING);
            case SURGE -> {
                world.sound(GameSound.BOSS_SWEEP);
                shots.cues.anchored("water/splash",center.add(model.aim().multiply(model.crest())),110,.55,.85);
            }
            case SHOCK_WARN -> {
                world.sound(GameSound.WARNING);
                shots.cues.anchored("water/splash",center.add(model.aim().multiply(196)),110,.55,.85);
            }
            case SHOCKWAVE -> {
                world.sound(GameSound.BOSS_PULSE);
                shots.cues.anchored("impacts/heavy-landing",center,144,.55,.85);
            }
            case IMPACT -> {
                disarm();
                world.slamImpact();
                world.sound(GameSound.BOSS_PULSE);
                for (var p : model.marks())
                    shots.cues.anchored("impacts/heavy-landing",center.add(p),120,.55,.85);
                if (model.marks().stream().anyMatch(p -> p.distance(local) <= RADIUS)) world.hurt(2);
            }
            default -> { }
        }
        if (active() && model.enraged() && !releasedEnergy) {
            releasedEnergy = true;
            world.reward(0, 30);
            shots.effects.play("pickups/collect-burst", feet.getX(), feet.getY(), 48, .4);
            world.sound(GameSound.PICKUP);
        }
        if (finished()) {
            dispose();
            victory.run();
            return;
        }
        shots.bodyCues.follow("status/stunned",model.step() == Step.STALLED,center.getX(),center.getY()-36,48,.90);
        var crest = center.add(model.aim().multiply(model.crest()));
        shots.cues.follow("water/ripples",model.step() == Step.SURGE,crest.getX(),crest.getY(),110,.55);
        if (model.step() != Step.STALLED) {
            current += dt * (model.enraged() ? -42 : 32);
            angle -= dt * (model.enraged() ? 2.4 : 1.3);
            contactDelay -= dt;
            if (contactDelay <= 0 && local.magnitude() < 30) {
                world.hurt(1);
                contactDelay = .8;
            }
        }
        flashTime = Math.max(0, flashTime-dt);
        body.setEffect(flashTime > 0 ? flash : null);
        shownHp = Math.max(model.hp(), shownHp - dt * model.maxHp() * 1.5);
        arena.draw(clock, current, true);
        drawBody();
        drawHud();
    }

    private void moveKernels(double dt, Point2D feet) {
        var shield = world.reflector();
        var normal = new SolidBounds(feet.getX()-10, feet.getY()-23, 20, 25);
        var heavy = new SolidBounds(feet.getX()-14, feet.getY()-27, 28, 33);
        for (int i = model.kernels().size()-1; i >= 0; i--) {
            Kernel k = model.kernels().get(i);
            Point2D from = k.at(), delta = k.velocity().multiply(dt), next = from.add(delta);
            var hurt = k.heavy() ? heavy : normal;
            double contact = hurt.hit(from.getX(), from.getY(), delta.getX(), delta.getY());
            double hit = shield.contact(from.subtract(feet.add(0,-10)), delta);
            double dust = model.dustContact(from, delta, dt);
            if (dust <= 1 && dust <= contact && dust <= hit) {
                model.removeKernel(i);
                continue;
            }
            if (hit <= 1 && hit <= contact) {
                var result = shield.intercept(dt * hit, true);
                if (result.type() != ReflectShield.Interception.MISS) {
                    model.removeKernel(i);
                    if (result.reflected()) {
                        var at = center.add(from).add(delta.multiply(hit));
                        world.reflected(at, result.from(model));
                        if (k.heavy()) {
                            world.slamImpact();
                            shots.effects.play("impacts/parry", at.getX(), at.getY(), 56, .3);
                            flashTime = .14;
                        }
                        shots.damageOwner(model, k.counter(result.perfect()));
                        if (model.kernels().isEmpty()) return;
                    } else world.absorbed(center.add(from).add(delta.multiply(hit)));
                    continue;
                }
            }
            // The shield may expire before contact, leaving flour next in the flight path.
            if (dust <= 1 && dust <= contact) {
                model.removeKernel(i);
                continue;
            }
            var player=center.add(feet).add(0,-10);
            var start=center.add(from);
            if (!k.heavy() && shots.mods.mirror(player,start,start.add(delta.multiply(Math.min(contact,1))),null)) {
                model.removeKernel(i);
                shots.mods.reflectedHit(shots.mods.nest(),model,null);
                shots.damageOwner(model,k.counter(false));
                if (model.kernels().isEmpty()) return;
                continue;
            }
            if (contact>1) shots.mods.graze(player,start,center.add(next),null);
            if (contact <= 1) {
                model.removeKernel(i);
                world.hurt(k.heavy() ? 2 : 1);
            } else if (next.magnitude() > 204) model.removeKernel(i);
            else model.updateKernel(i, new Kernel(next, k.velocity(), k.heavy()));
        }
    }

    /** Twin millstones, grain hopper, red boat knot and reverse-running paddle wheel. */
    private void drawBody() {
        body.getGraphicsContext2D().clearRect(0,0,120,120);
        drawModel(body.getGraphicsContext2D(), angle, model.step() == Step.STALLED, model.enraged());
    }
    static void drawModel(GraphicsContext g, double angle, boolean stalled, boolean enraged) {
        g.save(); g.translate(60,60); g.scale(2,2);
        g.setFill(Color.rgb(16,12,29,.45)); g.fillOval(-21,3,42,10);
        g.translate(0,stalled ? 4 : Math.round(Math.sin(angle*4)));
        g.save(); g.translate(0,-4); g.rotate(Math.toDegrees(angle));
        for (int i=0;i<10;i++) {
            g.rotate(36);
            rect(g,-2,-22,4,20,"#352437"); rect(g,-1,-21,2,19,"#ab693c");
            rect(g,-5,-24,10,6,"#302236"); rect(g,-4,-23,8,4,"#c3763f"); rect(g,-4,-23,8,1,"#ffda76");
        }
        g.setStroke(INK); g.setLineWidth(4); g.strokeOval(-17,-17,34,34);
        g.setStroke(GOLD); g.setLineWidth(1.5); g.strokeOval(-17,-17,34,34); g.restore();
        for (int side : new int[]{-1,1}) {
            g.save(); g.scale(side,1);
            rect(g,3,4,9,8,"#251d2b"); rect(g,4,6,6,4,"#695068"); rect(g,5,6,5,1,"#afa2a0");
            rect(g,12,-6,9,13,"#211b2c"); rect(g,13,-5,7,10,"#735163"); rect(g,13,-4,6,4,"#a79586");
            rect(g,14,-4,4,1,"#ffe0a4"); rect(g,14,2,4,2,"#e7a540"); g.restore();
        }
        rect(g,-13,-14,26,20,"#241d30"); rect(g,-11,-12,22,16,"#8c4831"); rect(g,-10,-10,20,10,"#41273d");
        rect(g,-14,-17,28,7,"#322032"); rect(g,-13,-16,26,4,"#c47934"); rect(g,-13,-16,26,1,"#ffda71");
        rect(g,-9,-19,18,4,"#f1af48"); rect(g,-7,-19,13,1,"#ffe8a2");
        rect(g,-11,1,22,4,"#a52939"); rect(g,-10,1,19,1,"#ff6350"); rect(g,8,3,7,3,"#e2393e"); rect(g,13,5,6,3,"#bb3139");
        for (int x : new int[]{-8,3}) {
            g.setFill(stalled ? CYAN : enraged ? RED : GOLD);
            g.fillRect(x,-7,5,stalled ? 1 : 4);
            if (!stalled) { g.setFill(LIGHT); g.fillRect(x+1,-7,2,2); }
        }
        rect(g,-3,-2,6,6,"#331f3b"); rect(g,-2,-1,4,4,"#c275de"); rect(g,-1,-1,2,2,"#ffe2ff");
        g.restore();
    }
    private static void rect(GraphicsContext g, int x,int y,int w,int h,String fill) {
        g.setFill(Color.web(fill)); g.fillRect(x,y,w,h);
    }
    private void drawHud() {
        var g = panel.getGraphicsContext2D();
        g.setImageSmoothing(false);
        int w = (int) panel.getWidth(), h = (int) panel.getHeight();
        g.clearRect(0, 0, w, h);

        boolean stalled = model.step() == Step.STALLED;
        boolean enraged = model.enraged();
        boolean loop2 = model.maxHp() > MAX_HP;
        Color frameRim = stalled ? CYAN : enraged ? HUD_RIM_ENRAGED : HUD_RIM_NORMAL;
        Color frameHi = stalled ? HUD_HI_STALLED : enraged ? HUD_HI_ENRAGED : GOLD;

        // 1. Main V3 chamfered boss bar housing (matching SlimeBossHud width 666, height 96).
        WorkshopFramePainter.fillOctagon(g, 50, 6, 636, 66, 8, INK);
        WorkshopFramePainter.fillOctagon(g, 52, 8, 634, 64, 6, frameRim);
        WorkshopFramePainter.fillOctagon(g, 54, 10, 632, 62, 4, HUD_NAVY);
        WorkshopFramePainter.fillOctagon(g, 56, 12, 630, 60, 4, HUD_LINING);
        g.setFill(frameHi);
        g.fillRect(68, 8, 550, 2);
        g.setFill(HUD_BRASS_DARK);
        g.fillRect(68, 62, 550, 2);
        g.setFill(GOLD);
        g.fillRect(622, 14, 2, 2);
        g.fillRect(622, 56, 2, 2);

        // 2. Left octagonal millstone-gear boss medallion (56x56, live rotation with boss angle).
        drawBossMedallion(g, 16, 10, stalled, enraged);

        // 3. Header row: Boss name (+ Loop 2 badge), numeric HP, and color-coded tactical phase cue.
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(title);
        hudShadowText(g, NAME, 78, 24, 100, stalled ? CYAN : GOLD);
        if (loop2) {
            g.setFill(INK);
            g.fillRect(150, 15, 50, 18);
            g.setFill(HUD_LOOP_RIM);
            g.fillRect(152, 17, 46, 14);
            g.setFill(HUD_LOOP_BG);
            g.fillRect(154, 19, 42, 10);
            g.setFont(badgeFont);
            g.setTextAlign(TextAlignment.CENTER);
            hudShadowText(g, "二周目", 175, 24, 40, GOLD);
        }

        g.setFont(hint);
        g.setTextAlign(TextAlignment.CENTER);
        String hpReadout = (int) Math.ceil(model.hp()) + " / " + (int) model.maxHp();
        hudShadowText(g, hpReadout, 270, 24, 110, LIGHT);

        String cue = switch (model.step()) {
            case WIND_UP, VOLLEY -> "飞谷 · 弹反金粒";
            case SURGE_WARN, SURGE -> "逆水激流 · 侧移或冲刺";
            case SHOCK_WARN, SHOCKWAVE -> "磨轮震环 · 冲刺穿环";
            case MARK -> model.dualBrake() ? "双轴急转 · 击中亮轴停机" : "重碾 · 射击亮轴或躲开红圈";
            case STALLED -> "停转 · 伤害翻倍";
            default -> "重碾";
        };
        Color cueColor = stalled ? CYAN : !brakes.isEmpty() ? HUD_CUE_BRAKE
                : (model.step() == Step.SURGE_WARN || model.step() == Step.SHOCK_WARN) ? GOLD : LIGHT;
        g.setTextAlign(TextAlignment.RIGHT);
        hudShadowText(g, cue, 616, 24, 276, cueColor);

        // 4. Recessed multi-band HP trough (x=76, y=38, w=540, h=18) matching SlimeBossHud track scale.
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
            Color[] bands = stalled ? HP_STALLED : enraged ? HP_ENRAGED : HP_NORMAL;
            g.setFill(bands[0]); g.fillRect(tx, ty, hpW, 2);
            g.setFill(bands[1]); g.fillRect(tx, ty + 2, hpW, 6);
            g.setFill(bands[2]); g.fillRect(tx, ty + 8, hpW, 6);
            g.setFill(bands[3]); g.fillRect(tx, ty + 14, hpW, 4);
            // Moving metallic sheen across HP fill
            int sheenX = 2 * (int) Math.round(((clock % 3.2) / 3.2) * (tw + th) / 2);
            for (int sy = 0; sy < th; sy += 2) {
                int left = Math.max(0, sheenX - sy);
                int right = Math.min(hpW, sheenX - sy + 6);
                if (right > left) {
                    g.setFill(sy < 6 ? HUD_SHEEN_HI : HUD_SHEEN_LO);
                    g.fillRect(tx + left, ty + sy, right - left, 2);
                }
            }
            g.setFill(bands[0]);
            g.fillRect(tx + Math.max(0, hpW - 2), ty, 2, th);
        }

        // 50% Phase threshold clasp pin + diamond indicator
        int midX = tx + tw / 2;
        g.setFill(INK);
        g.fillRect(midX - 2, ty - 3, 6, th + 6);
        g.setFill(model.halfPhaseTriggered() ? HUD_PIN_SPENT : CYAN);
        g.fillRect(midX, ty - 2, 2, th + 4);
        WorkshopFramePainter.drawDiamond(g, midX + 1, ty - 2,
                model.halfPhaseTriggered() ? HUD_PIN_DIAMOND_SPENT : HUD_PIN_DIAMOND_LIT);

        // 5. Hanging V3 flour-sack tactical badge when flour sacks are live.
        if (!model.sacks().isEmpty()) {
            int bx = 228, by = 68, bw = 210, bh = 24;
            WorkshopFramePainter.fillOctagon(g, bx, by, bx + bw, by + bh, 4, INK);
            WorkshopFramePainter.fillOctagon(g, bx + 2, by + 2, bx + bw - 2, by + bh - 2, 2, HUD_RIM_NORMAL);
            g.setFill(HUD_SACK_BG);
            g.fillRect(bx + 4, by + 4, bw - 8, bh - 8);
            g.setFill(GOLD);
            g.fillRect(bx + 6, by + 2, bw - 12, 2);
            // Tiny pixel flour-sack icon
            g.setFill(INK);
            g.fillRect(bx + 12, by + 6, 10, 12);
            g.setFill(HUD_SACK_CLOTH);
            g.fillRect(bx + 14, by + 9, 6, 7);
            g.setFill(HUD_SACK_HI);
            g.fillRect(bx + 14, by + 9, 4, 3);
            g.setFill(HUD_SACK_TIE);
            g.fillRect(bx + 14, by + 8, 6, 2);
            g.setFont(badgeFont);
            g.setTextAlign(TextAlignment.CENTER);
            hudShadowText(g, "面粉囊 · 打爆可挡弹", bx + 114, by + 12, 174, LIGHT);
        }
    }

    private void drawBossMedallion(GraphicsContext g, int x, int y, boolean stalled, boolean enraged) {
        int s = 56;
        Color rim = stalled ? CYAN : enraged ? MEDAL_RIM_ENRAGED : MEDAL_RIM_NORMAL;
        WorkshopFramePainter.fillOctagon(g, x, y, x + s, y + s, 10, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + s - 2, y + s - 2, 8, rim);
        WorkshopFramePainter.fillOctagon(g, x + 4, y + 4, x + s - 4, y + s - 4, 6, MEDAL_RING);
        WorkshopFramePainter.fillOctagon(g, x + 6, y + 6, x + s - 6, y + s - 6, 4, MEDAL_WELL);
        int cx = x + s / 2, cy = y + s / 2;
        // 8 pixel paddle-wheel spokes quantized to 2px grid
        double base = angle;
        for (int i = 0; i < 8; i++) {
            double a = base + i * Math.PI / 4;
            double cos = Math.cos(a), sin = Math.sin(a);
            for (int r = 8; r <= 16; r += 4) {
                int px = cx + 2 * (int) Math.round(r * cos / 2);
                int py = cy + 2 * (int) Math.round(r * sin / 2);
                g.setFill(r >= 14 ? (stalled ? CYAN : GOLD) : MEDAL_SPOKE);
                g.fillRect(px - 2, py - 2, 4, 4);
            }
        }
        // Central stone mill wheel + crimson boat knot + glowing eyes
        WorkshopFramePainter.fillOctagon(g, cx - 10, cy - 10, cx + 10, cy + 10, 4, INK);
        WorkshopFramePainter.fillOctagon(g, cx - 8, cy - 8, cx + 8, cy + 8, 2, MEDAL_HUB);
        g.setFill(MEDAL_CAP);
        g.fillRect(cx - 6, cy - 6, 12, 4);
        g.setFill(MEDAL_KNOT);
        g.fillRect(cx - 6, cy + 4, 12, 2);
        Color eye = stalled ? CYAN : enraged ? RED : GOLD;
        g.setFill(eye);
        g.fillRect(cx - 5, cy - 1, 4, stalled ? 2 : 4);
        g.fillRect(cx + 1, cy - 1, 4, stalled ? 2 : 4);
    }

    private static void hudShadowText(GraphicsContext g, String text, double x, double y, double maxW, Color fill) {
        g.setFill(INK);
        g.fillText(text, x + 1, y + 1, maxW);
        g.setFill(fill);
        g.fillText(text, x, y, maxW);
    }
}
