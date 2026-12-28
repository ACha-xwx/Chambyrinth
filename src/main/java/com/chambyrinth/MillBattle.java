package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.List;
import static com.chambyrinth.MillEncounter.*;

/** Arena adapter for the mill. Only a lit clutch intercepts shots. */
final class MillBattle extends BossBattle {
    static final String NAME = "逆水磨偶";
    private static final int HALF = 256;
    private static final Color INK = Color.web("#231e2e"), GOLD = Color.web("#ffcd64"),
            LIGHT = Color.web("#fff3bd"), CYAN = Color.web("#73ffed"), RED = Color.web("#ff674e");
    private final MillEncounter model = new MillEncounter();
    private final Point2D center;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Runnable victory;
    private final Canvas floor = new Canvas(2*HALF, 2*HALF), air = new Canvas(2*HALF, 2*HALF);
    private final Canvas body = new Canvas(120, 120), panel = new Canvas(SlimeBattle.HUD_WIDTH, 78);
    private final Image wheel = MeadowStudyRoom.image("blade").getImage();
    private final List<Entity> entities;
    private SolidBounds plate;
    private Font title = Font.getDefault(), hint = Font.getDefault();
    private boolean engaged, disposed, releasedEnergy;
    private double angle, contactDelay;

    MillBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable victory) {
        this.center = center;
        this.shots = shots;
        this.world = world;
        this.victory = victory;
        entities = List.of(world.place(floor, center.subtract(HALF, HALF), 6),
                world.place(body, center.subtract(60, 75), 20000 + (int)center.getY()),
                world.place(air, center.subtract(HALF, HALF), 39000));
        panel.setVisible(false);
        drawFloor();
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
        shots.trackHit(model, () -> box, () -> model.hp == MAX_HP, (amount, direction, critical) -> model.damage(amount));
        panel.setVisible(true);
        drawHud();
        return true;
    }

    private void armBrake() {
        Point2D at = center.add(BRAKES.get(model.brake));
        plate = new SolidBounds(at.getX()-19, at.getY()-19, 38, 38);
        shots.onPlateHit(plate, () -> {
            if (model.stop(model.brake)) {
                disarm();
                world.sound(GameSound.REEL_LATCH);
                shots.effects.play("impacts/parry", at.getX(), at.getY(), 50, .32);
            }
        });
    }
    private void disarm() {
        if (plate != null) shots.forgetPlate(plate);
        plate = null;
    }
    @Override void clearHostileShots() { model.kernels.clear(); }
    @Override void dispose() {
        if (disposed) return;
        disposed = true;
        disarm();
        shots.untrack(model);
        panel.setVisible(false);
        entities.forEach(world::remove);
    }
    @Override void completeRoom(Point2D feet) {
        if (!active()) return;
        model.damage(MAX_HP);
        update(0, feet);
    }
    @Override void update(double dt, Point2D feet) {
        if (!engaged || disposed) return;
        Point2D local = feet.subtract(center);
        Step before = model.step;
        model.advance(dt, local);
        if (before != model.step && model.step == Step.MARK) {
            armBrake();
            world.sound(GameSound.WARNING);
        } else if (before == Step.MARK && model.step == Step.IMPACT) {
            disarm();
            world.slamImpact();
            world.sound(GameSound.BOSS_PULSE);
            if (model.marks.stream().anyMatch(p -> p.distance(local) <= RADIUS)) world.hurt(2);
        }
        if (active()) moveKernels(dt, local);
        if (active() && model.enraged() && !releasedEnergy) {
            releasedEnergy = true;
            world.reward(0, 30);
            world.sound(GameSound.PICKUP);
        }
        if (finished()) {
            dispose();
            victory.run();
            return;
        }
        if (model.step != Step.STALLED) {
            angle -= dt * (model.enraged() ? 2.4 : 1.3);
            contactDelay -= dt;
            if (contactDelay <= 0 && local.magnitude() < 30) {
                world.hurt(1);
                contactDelay = .8;
            }
        }
        drawFloor();
        drawBody();
        drawAir();
        drawHud();
    }

    private void moveKernels(double dt, Point2D feet) {
        var hurt = new SolidBounds(feet.getX()-10, feet.getY()-23, 20, 25);
        var shield = world.reflector();
        for (int i = model.kernels.size()-1; i >= 0; i--) {
            Kernel k = model.kernels.get(i);
            Point2D from = k.at(), delta = k.velocity().multiply(dt), next = from.add(delta);
            double contact = hurt.hit(from.getX(), from.getY(), delta.getX(), delta.getY());
            double hit = shield.contact(from.subtract(feet.add(0,-10)), delta);
            if (hit <= 1 && hit <= contact) {
                var result = shield.intercept(dt * hit, true);
                if (result.type() != ReflectShield.Interception.MISS) {
                    model.kernels.remove(i);
                    if (result.reflected()) {
                        world.reflected(center.add(from).add(delta.multiply(hit)), result);
                        shots.damageOwner(model, result.perfect() ? 24 : 12);
                        if (finished()) return;
                    } else world.absorbed(center.add(from).add(delta.multiply(hit)));
                    continue;
                }
            }
            if (contact <= 1) {
                model.kernels.remove(i);
                world.hurt(1);
            } else if (next.magnitude() > 204) model.kernels.remove(i);
            else model.kernels.set(i, new Kernel(next, k.velocity()));
        }
    }

    private void drawFloor() {
        var g = floor.getGraphicsContext2D();
        g.clearRect(0,0,2*HALF,2*HALF);
        g.save();
        g.translate(HALF,HALF);
        g.setImageSmoothing(false);
        for (int i = 0; i < BRAKES.size(); i++) {
            Point2D p = BRAKES.get(i);
            boolean lit = plate != null && model.brake == i;
            g.setStroke(INK); g.setLineWidth(7); g.strokeLine(0,0,p.getX(),p.getY());
            g.setStroke(lit ? CYAN : Color.web("#b68455")); g.setLineWidth(3); g.strokeLine(0,0,p.getX(),p.getY());
            g.save();
            g.translate(p.getX(),p.getY());
            g.setFill(INK); g.fillOval(-22,-22,44,44);
            if (lit) {
                g.setStroke(CYAN); g.strokeOval(-23,-23,46,46);
                g.setFill(CYAN); g.fillPolygon(new double[]{-7,7,0},new double[]{-34,-34,-26},3);
                g.rotate(Math.toDegrees(angle*3));
            } else g.setGlobalAlpha(.57);
            g.drawImage(wheel,-20,-20,40,40);
            g.restore();
        }
        if (engaged && model.step == Step.WIND_UP) {
            g.setStroke(GOLD); g.setLineDashes(6,5); g.setLineWidth(1.5);
            g.translate(SPOUT.getX(),SPOUT.getY());
            g.rotate(Math.toDegrees(Math.atan2(model.aim.getY(),model.aim.getX())));
            int n = model.enraged() ? 3 : 2;
            for (int i = -n; i <= n; i++) g.strokeLine(0,0,195*Math.cos(i*.34),195*Math.sin(i*.34));
        }
        g.restore();
    }

    private void drawAir() {
        var g = air.getGraphicsContext2D();
        g.clearRect(0,0,2*HALF,2*HALF);
        g.save(); g.translate(HALF,HALF);
        for (var p : model.marks) {
            double x = p.getX(), y = p.getY();
            boolean impact = model.step == Step.IMPACT;
            g.setFill(impact ? Color.rgb(255,211,106,.65) : Color.rgb(215,42,50,.26));
            g.fillOval(x-RADIUS,y-RADIUS,2*RADIUS,2*RADIUS);
            g.setStroke(INK); g.setLineWidth(4); g.strokeOval(x-RADIUS,y-RADIUS,2*RADIUS,2*RADIUS);
            g.setStroke(RED); g.setLineWidth(2); g.strokeOval(x-RADIUS,y-RADIUS,2*RADIUS,2*RADIUS);
            double r = RADIUS * (1-model.remaining/model.duration);
            g.setStroke(LIGHT); g.strokeOval(x-r,y-r,2*r,2*r);
        }
        for (Kernel k : model.kernels) {
            double x = k.at().getX(), y = k.at().getY();
            g.setFill(INK); g.fillOval(x-5,y-5,10,10);
            g.setFill(GOLD); g.fillOval(x-4,y-4,8,8);
            g.setFill(LIGHT); g.fillRect(x-2,y-2,4,3);
        }
        g.restore();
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
        g.setTextAlign(TextAlignment.LEFT); g.setFont(title); g.setFill(GOLD); g.fillText(NAME,62,32);
        g.setTextAlign(TextAlignment.RIGHT); g.setFont(hint); g.setFill(plate == null ? LIGHT : CYAN);
        g.fillText(switch(model.step) {
            case WIND_UP, VOLLEY -> "飞谷  /  侧移或弹反";
            case MARK -> "重碾  /  离开红圈，射击发亮的轮轴";
            case STALLED -> "停转  /  伤害翻倍";
            default -> "重碾";
        },603,31);
        g.setFill(INK); g.fillRect(61,41,544,16);
        g.setFill(model.step == Step.STALLED ? CYAN : model.enraged() ? RED : GOLD);
        g.fillRect(63,43,540*model.hp/MAX_HP,12);
        g.setFill(INK); g.fillRect(332,42,2,14);
    }
}
