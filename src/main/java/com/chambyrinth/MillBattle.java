package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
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
    private final Canvas body = new Canvas(120, 120), panel = new Canvas(SlimeBattle.HUD_WIDTH, 78);
    private final List<Entity> entities;
    private final List<SolidBounds> brakes = new ArrayList<>();
    private final SolidBounds[] bags = new SolidBounds[SACKS.size()];
    private Font title = Font.getDefault(), hint = Font.getDefault();
    private boolean engaged, disposed, releasedEnergy;
    private double angle, contactDelay, flashTime, clock, current, shownHp;

    MillBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory) {
        this(center, shots, world, victory, CampaignLoop.FIRST);
    }

    MillBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory, CampaignLoop loop) {
        model = new MillEncounter(loop.millBossHealth());
        shownHp = model.hp;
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

    @Override Node hud(String family) {
        title = Font.font(family, 20);
        hint = Font.font(family, 16);
        return panel;
    }
    @Override boolean active() { return engaged && !disposed && !finished(); }
    @Override boolean finished() { return model.step == Step.CLEARED; }
    @Override boolean activate() {
        if (engaged || disposed) return false;
        engaged = true;
        var box = new SolidBounds(center.getX()-35, center.getY()-54, 70, 64);
        shots.trackHit(model, () -> box, () -> model.hp == model.maxHp, (amount, direction, critical) -> {
            if (shots.oneHitKill()) {
                double hp = model.hp;
                model.defeat();
                return hp;
            }
            boolean wasEnraged = model.halfPhaseTriggered;
            double actual = model.damage(amount);
            if (!wasEnraged && model.halfPhaseTriggered) armMark();
            return actual;
        });
        shots.trackBossHealth(model, () -> model.hp / model.maxHp);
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
        if (model.dualBrake) {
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
    @Override void clearHostileShots() { model.kernels.clear(); }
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
        Step before = model.step;
        clock += dt;
        if (model.waveHits(local, dt)) {
            if (before == Step.SURGE) world.millSurge(model.aim.multiply(22));
            else world.hurt(1);
        }
        if (active()) moveKernels(dt, local);
        // A reflected kernel may have started the dual-axle warning during this tick.
        if (model.step == before) model.advance(dt, local);
        if (model.step != before) switch (model.step) {
            case MARK -> { if (brakes.isEmpty()) armMark(); }
            case SURGE_WARN -> world.sound(GameSound.WARNING);
            case SURGE -> {
                world.sound(GameSound.BOSS_SWEEP);
                shots.cues.anchored("water/splash",center.add(model.aim.multiply(model.crest())),110,.55,.85);
            }
            case SHOCK_WARN -> {
                world.sound(GameSound.WARNING);
                shots.cues.anchored("water/splash",center.add(model.aim.multiply(196)),110,.55,.85);
            }
            case SHOCKWAVE -> {
                world.sound(GameSound.BOSS_PULSE);
                shots.cues.anchored("impacts/heavy-landing",center,144,.55,.85);
            }
            case IMPACT -> {
                disarm();
                world.slamImpact();
                world.sound(GameSound.BOSS_PULSE);
                for (var p : model.marks)
                    shots.cues.anchored("impacts/heavy-landing",center.add(p),120,.55,.85);
                if (model.marks.stream().anyMatch(p -> p.distance(local) <= RADIUS)) world.hurt(2);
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
        shots.bodyCues.follow("status/stunned",model.step == Step.STALLED,center.getX(),center.getY()-36,48,.90);
        var crest = center.add(model.aim.multiply(model.crest()));
        shots.cues.follow("water/ripples",model.step == Step.SURGE,crest.getX(),crest.getY(),110,.55);
        if (model.step != Step.STALLED) {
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
        shownHp = Math.max(model.hp, shownHp - dt * model.maxHp * 1.5);
        arena.draw(clock, current, true);
        drawBody();
        drawHud();
    }

    private void moveKernels(double dt, Point2D feet) {
        var shield = world.reflector();
        var normal = new SolidBounds(feet.getX()-10, feet.getY()-23, 20, 25);
        var heavy = new SolidBounds(feet.getX()-14, feet.getY()-27, 28, 33);
        for (int i = model.kernels.size()-1; i >= 0; i--) {
            Kernel k = model.kernels.get(i);
            Point2D from = k.at(), delta = k.velocity().multiply(dt), next = from.add(delta);
            var hurt = k.heavy() ? heavy : normal;
            double contact = hurt.hit(from.getX(), from.getY(), delta.getX(), delta.getY());
            double hit = shield.contact(from.subtract(feet.add(0,-10)), delta);
            double dust = model.dustContact(from, delta, dt);
            if (dust <= 1 && dust <= contact && dust <= hit) {
                model.kernels.remove(i);
                continue;
            }
            if (hit <= 1 && hit <= contact) {
                var result = shield.intercept(dt * hit, true);
                if (result.type() != ReflectShield.Interception.MISS) {
                    model.kernels.remove(i);
                    if (result.reflected()) {
                        var at = center.add(from).add(delta.multiply(hit));
                        world.reflected(at, result.from(model));
                        if (k.heavy()) {
                            world.slamImpact();
                            shots.effects.play("impacts/parry", at.getX(), at.getY(), 56, .3);
                            flashTime = .14;
                        }
                        shots.damageOwner(model, k.counter(result.perfect()));
                        if (model.kernels.isEmpty()) return;
                    } else world.absorbed(center.add(from).add(delta.multiply(hit)));
                    continue;
                }
            }
            // The shield may expire before contact, leaving flour next in the flight path.
            if (dust <= 1 && dust <= contact) {
                model.kernels.remove(i);
                continue;
            }
            var player=center.add(feet).add(0,-10);
            var start=center.add(from);
            if (!k.heavy() && shots.mods.mirror(player,start,start.add(delta.multiply(Math.min(contact,1))),null)) {
                model.kernels.remove(i);
                shots.mods.reflectedHit(shots.mods.nest(),model,null);
                shots.damageOwner(model,k.counter(false));
                if (model.kernels.isEmpty()) return;
                continue;
            }
            if (contact>1) shots.mods.graze(player,start,center.add(next),null);
            if (contact <= 1) {
                model.kernels.remove(i);
                world.hurt(k.heavy() ? 2 : 1);
            } else if (next.magnitude() > 204) model.kernels.remove(i);
            else model.kernels.set(i, new Kernel(next, k.velocity(), k.heavy()));
        }
    }

    /** Twin millstones, grain hopper, red boat knot and reverse-running paddle wheel. */
    private void drawBody() {
        body.getGraphicsContext2D().clearRect(0,0,120,120);
        drawModel(body.getGraphicsContext2D(), angle, model.step == Step.STALLED, model.enraged());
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
        g.clearRect(0,0,panel.getWidth(),panel.getHeight());
        g.setFill(Color.rgb(12,21,37,.93)); g.fillRect(44,6,578,61);
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(title);
        g.setFill(GOLD);
        g.fillText(NAME + (model.maxHp > MAX_HP ? " · 二周目" : ""), 62, 32);
        g.setFont(hint);
        g.setFill(LIGHT);
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText((int)Math.ceil(model.hp) + " / " + (int)model.maxHp, 310, 31);
        g.setTextAlign(TextAlignment.RIGHT);
        g.setFill(brakes.isEmpty() ? LIGHT : CYAN);
        g.fillText(switch(model.step) {
            case WIND_UP, VOLLEY -> "飞谷 · 弹反金粒";
            case SURGE_WARN, SURGE -> "逆水激流 · 侧移或冲刺";
            case SHOCK_WARN, SHOCKWAVE -> "磨轮震环 · 冲刺穿环";
            case MARK -> model.dualBrake ? "双轴急转 · 击中亮轴停机" : "重碾 · 射击亮轴或躲开红圈";
            case STALLED -> "停转 · 伤害翻倍";
            default -> "重碾";
        }, 603, 31);
        g.setFill(INK); g.fillRect(61,41,544,16);
        g.setFill(Color.web("#995351")); g.fillRect(63,43,540*shownHp/model.maxHp,12);
        g.setFill(model.step == Step.STALLED ? CYAN : model.enraged() ? RED : GOLD);
        g.fillRect(63,43,540*model.hp/model.maxHp,12);
        g.setFill(model.halfPhaseTriggered ? Color.web("#806b67") : CYAN);
        g.fillRect(331,40,4,18);
        if (!model.sacks.isEmpty()) {
            g.setTextAlign(TextAlignment.CENTER);
            g.setFill(INK); g.fillRect(229,57,208,21);
            g.setFill(LIGHT); g.fillText("面粉囊 · 打爆可挡弹",333,74);
        }
    }
}
