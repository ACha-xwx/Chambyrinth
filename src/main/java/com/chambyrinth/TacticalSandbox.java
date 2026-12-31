package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.EnumMap;
import java.util.List;

import static com.chambyrinth.WeaponState.Profile.*;

/** A fresh kit and fresh targets per drill. Only the workshop kit survives departure. */
final class TacticalSandbox {
    static final RoomNode ROOM = new RoomNode(-10, RoomKind.COMBAT, 0, 0,
            new RoomTemplate("tactical-sandbox", RoomShape.RECTANGLE, 34, 18, List.of(),
                    new RoomTemplate.Point(-156,0), List.of()), new EnumMap<>(DoorSide.class));

    enum Drill {
        SWITCH_COMBO("双枪快切派生靶", "达成条件后 " + CombatManual.SWITCH_SECONDS + " 秒内按 %s　前 " + CombatManual.PERFECT_SECONDS + " 秒完美，之后普通", "切换枪组"),
        PARRY_RESCUE("节奏弹反与空盾救援", "手枪朝右举盾　0.07s 完美 / 0.15s 弹反　空盾仍可抢救后按 %s", "模拟破盾 / 压低盾条"),
        SNIPER_SCOPE("狙击开镜远靶", "按住右键开镜消除散布，点左键射击。每轮命中回能 +10", null),
        BATTLE_SLOT("满充绝境转机演练", "按 %s 发动　补充后依次体验电弧、镜面、燃点、蜂巢、混搭", "再次满充转机");

        final String title, tip, pad;
        Drill(String title, String tip, String pad) {
            this.title = title;
            this.tip = tip;
            this.pad = pad;
        }
    }

    private record Pair(WeaponState.Profile first, WeaponState.Profile second) {}
    private static final List<Pair> PAIRS = List.of(new Pair(PISTOL,SHOTGUN), new Pair(SMG,SNIPER),
            new Pair(PISTOL,SNIPER), new Pair(SHOTGUN,SMG), new Pair(PISTOL,SMG), new Pair(SHOTGUN,SNIPER));
    private static final Point2D LAUNCHER = new Point2D(152,-10);
    private final ChambyrinthApp app;
    final Drill drill;
    String lastMove = "等待快切";
    private int pairIndex, scopedHits, crits, refunds;
    private double elapsed, countdown = .45;
    private boolean simulateBreak;
    private String defense = "等待来弹";
    private Canvas field, banner;

    private static final class Dummy {
        final double x;
        double y, flash;
        Dummy(double x, double y) { this.x = x; this.y = y; }
        SolidBounds box() { return new SolidBounds(x-15,y-16,30,32); }
    }
    private final List<Dummy> targets;

    TacticalSandbox(ChambyrinthApp app, Drill drill) {
        this.app = app;
        this.drill = drill;
        app.weapons = new WeaponState();
        app.weapons.setLoop(app.loop);
        app.vitals = new PlayerVitals(app.weapons);
        app.reflect = new ReflectShield(app.weapons, app::shieldBroken, app::shieldReady);
        app.economy = new RunEconomy(app.runSeed,app.vitals,app.weapons,n -> {});
        app.machine = SlotMachine.training(app.runSeed);
        app.tickets = 0;
        app.weapons.unlock(drill == Drill.PARRY_RESCUE || drill == Drill.SNIPER_SCOPE ? SNIPER : SHOTGUN);
        if (drill == Drill.SNIPER_SCOPE) app.weapons.select(SNIPER);
        if (drill == Drill.BATTLE_SLOT) app.weapons.slot.fillForPractice();
        app.weapons.refill();
        targets = switch (drill) {
            case SNIPER_SCOPE -> List.of(new Dummy(176,-38),new Dummy(224,40));
            case PARRY_RESCUE -> List.of(new Dummy(LAUNCHER.getX(),LAUNCHER.getY()));
            case SWITCH_COMBO, BATTLE_SLOT -> List.of(new Dummy(-68,-19),new Dummy(-68,19));
        };
    }

    Object launcherTarget() { return targets.getFirst(); }
    void blocked() { defense = "格挡"; }
    void parried(ReflectShield.ContactResult result) { defense = result.perfect() ? "完美弹反" : "普通弹反"; }

    private static final int HUD_W = 684, HUD_H = 94;
    private static final Color INK = Color.web("#050A14"), RECESS = Color.web("#08111B");
    private static final Color LINING = Color.web("#0A141F", .95), NAVY = Color.web("#18274C");
    private static final Color STEEL = Color.web("#365280"), RULE = Color.web("#263E52");
    private static final Color BRASS = Color.web("#D6A03E"), GOLD = Color.web("#FFE080");
    private static final Color CYAN = Color.web("#58E6FF"), PAPER = Color.web("#EEF2E8");

    void attach(int width) {
        field = new Canvas(544,288);
        field.getGraphicsContext2D().setImageSmoothing(false);
        app.stages.addWorldNode(field,null,-272,-144,false).setZIndex(5);
        banner = new Canvas(HUD_W,HUD_H);
        banner.setId("sandbox-hud");
        banner.setMouseTransparent(true);
        banner.getGraphicsContext2D().setImageSmoothing(false);
        banner.relocate((width-banner.getWidth())/2,8);
        app.uiLayer.getChildren().addFirst(banner);
        attachTargets();
        update(0,new Point2D(app.playerX,app.playerY));
    }

    void attachTargets() {
        for (var target : targets) {
            // A permanently wounded second dummy also gives EXECUTE a valid target.
            boolean wounded = drill == Drill.SWITCH_COMBO && target == targets.getLast();
            app.shots.trackVolleyHit(target,target::box,()->!wounded,(amount,direction,critical,volley)->{
                target.flash = .1;
                if (volley != null && volley.scoped) {
                    scopedHits++;
                    if (critical) crits++;
                }
                return amount;
            });
            // The red dummy simulates a pistol kill for RAPID and survives sniper hits for EXECUTE.
            if (wounded) app.shots.healthFraction(target, () ->
                    app.weapons.equipped()==PISTOL && app.weapons.unlocked(SMG) ? 0 : .2);
        }
        app.shots.onSniperHit(amount -> {
            app.weapons.restore(amount);
            refunds++;
        });
    }

    long flashingTargets() {
        return targets.stream().filter(target -> target.flash > 0).count();
    }

    void cyclePair() {
        var old = PAIRS.get(pairIndex);
        pairIndex = (pairIndex+1)%PAIRS.size();
        var next = PAIRS.get(pairIndex);
        for (var gun : List.of(old.first,old.second)) {
            if (gun != next.first && gun != next.second)
                app.weapons.replaceForTesting(gun,app.weapons.unlocked(next.first) ? next.second : next.first);
        }
        app.weapons.select(next.first);
        lastMove = "等待快切";
    }

    void usePad() {
        switch (drill) {
            case SWITCH_COMBO -> {
                app.shots.clearPellets();
                app.reflect.release();
                cyclePair();
                GameSound.SWITCH.play();
                app.equip(app.weapons.equipped());
            }
            case PARRY_RESCUE -> {
                if (simulateBreak) app.reflect.breakForPractice();
                else {
                    app.reflect.lowerForPractice();
                    GameSound.INTERACT.play();
                }
                simulateBreak = !simulateBreak;
            }
            case BATTLE_SLOT -> {
                app.weapons.slot.fillForPractice();
                GameSound.INTERACT.play();
            }
            case SNIPER_SCOPE -> { }
        }
    }

    void update(double dt, Point2D feet) {
        elapsed += dt;
        if (app.weapons.energy() < 30) app.weapons.refill();
        var g = field.getGraphicsContext2D();
        g.clearRect(0,0,544,288);
        if (drill == Drill.SNIPER_SCOPE) targets.getLast().y = 40 + 36*Math.sin(elapsed);
        if (drill == Drill.PARRY_RESCUE || drill == Drill.BATTLE_SLOT) {
            boolean parry = drill == Drill.PARRY_RESCUE;
            countdown -= dt;
            if (countdown <= 0) {
                app.battle.launchTrainingSeed(LAUNCHER,parry ? 180 : 125);
                countdown += parry ? 2.6 : 3.6;
            }
            app.battle.updateTrainingSeeds(ROOM.id(),dt,feet);
            drawLauncher(g, countdown < .45);
            for (int x = 22; x < 406; x += 10) {
                g.setFill(INK);
                g.fillRect(x, 134, 6, 3);
                g.setFill(Color.web("#FFDB82", .88));
                g.fillRect(x, 133, 6, 2);
            }
            int edge = (int) Math.round(feet.getX() + 272 + ReflectShield.RADIUS);
            g.setFill(INK);
            g.fillRect(edge - 1, 124, 4, 21);
            g.setFill(GOLD);
            g.fillRect(edge, 125, 2, 19);
            if (parry) {
                for (int offset : new int[]{13, 27}) {
                    g.setFill(INK);
                    g.fillRect(edge + offset - 1, 127, 4, 15);
                    g.setFill(offset == 13 ? CYAN : Color.web("#8CF4FF"));
                    g.fillRect(edge + offset, 128, 2, 13);
                }
            }
        }
        for (var t : targets) {
            t.flash = Math.max(0,t.flash-dt);
            int x = (int) Math.round(t.x + 272), y = (int) Math.round(t.y) + 144;
            boolean wounded = drill == Drill.SWITCH_COMBO && t == targets.getLast();
            drawPixelTarget(g, x, y, t.flash > 0, wounded);
        }
        renderBanner(feet);
    }

    private static void drawLauncher(GraphicsContext g, boolean priming) {
        // Pixel-art brass/steel seed-cannon launcher with muzzle collar and charge lamp.
        g.setFill(INK);
        g.fillRect(407, 123, 40, 22);
        g.setFill(STEEL);
        g.fillRect(409, 125, 36, 18);
        g.setFill(Color.web("#182738"));
        g.fillRect(411, 127, 32, 14);
        g.setFill(Color.web("#6D89A8"));
        g.fillRect(411, 127, 32, 2);
        // Muzzle rim on left side facing the firing lane.
        g.setFill(BRASS);
        g.fillRect(409, 125, 4, 18);
        g.setFill(GOLD);
        g.fillRect(409, 127, 2, 14);
        g.setFill(INK);
        g.fillRect(407, 130, 3, 8);
        // Charge indicator lamp.
        g.setFill(INK);
        g.fillRect(425, 130, 8, 8);
        g.setFill(priming ? Color.web("#FF869C") : CYAN);
        g.fillRect(427, 132, 4, 4);
    }

    private static void drawPixelTarget(GraphicsContext g, int cx, int cy, boolean hit, boolean wounded) {
        // Wooden-iron stand with 2px ink outline.
        g.setFill(INK);
        g.fillRect(cx - 5, cy + 8, 10, 20);
        g.fillRect(cx - 15, cy + 21, 30, 8);
        g.setFill(Color.web("#6E4638"));
        g.fillRect(cx - 3, cy + 10, 6, 16);
        g.fillRect(cx - 13, cy + 23, 26, 4);
        g.setFill(Color.web("#9A6852"));
        g.fillRect(cx - 11, cy + 23, 22, 2);
        g.setFill(BRASS);
        g.fillRect(cx - 11, cy + 25, 2, 2);
        g.fillRect(cx + 9, cy + 25, 2, 2);

        if (wounded) {
            // Place below base stand so the lower wounded target never clips the upper target's stand.
            g.setFill(INK);
            g.fillRect(cx - 17, cy + 30, 34, 8);
            g.setFill(Color.web("#26181A"));
            g.fillRect(cx - 15, cy + 32, 30, 4);
            g.setFill(Color.web("#FF785A"));
            g.fillRect(cx - 15, cy + 32, 6, 4);
            g.setFill(Color.web("#FFC0A8"));
            g.fillRect(cx - 15, cy + 32, 6, 2);
        }

        // Stepped crisp pixel-art bullseye (2px grid, zero anti-aliased oval blur).
        Color outer = hit ? GOLD : Color.web("#2B3D54");
        Color red = hit ? Color.web("#FFF2A8") : Color.web("#CE523C");
        Color cream = hit ? Color.WHITE : Color.web("#FFF1C5");
        pixelDisc(g, cx, cy, 16, INK);
        pixelDisc(g, cx, cy, 14, outer);
        pixelDisc(g, cx, cy, 12, red);
        pixelDisc(g, cx, cy, 8, cream);
        pixelDisc(g, cx, cy, 4, red);
        g.setFill(hit ? Color.WHITE : GOLD);
        g.fillRect(cx - 2, cy - 2, 4, 4);
    }

    private static void pixelDisc(GraphicsContext g, int cx, int cy, int radius, Color color) {
        g.setFill(color);
        for (int dy = -radius; dy < radius; dy += 2) {
            for (int dx = -radius; dx < radius; dx += 2) {
                int mx = dx + 1, my = dy + 1;
                if (mx * mx + my * my <= radius * radius) g.fillRect(cx + dx, cy + dy, 2, 2);
            }
        }
    }

    String telemetry(Point2D feet) {
        var gun = app.weapons.equipped();
        return switch (drill) {
            case SWITCH_COMBO -> {
                var next = app.weapons.nextUnlockedWeapon();
                var skill = SwitchCombo.route(gun,next);
                String hint = skill == SwitchCombo.Skill.RAPID ? "击中红血靶模拟击杀" : CombatManual.condition(skill);
                yield gun.displayName+" → "+next.displayName+"　"+hint+"　"+lastMove;
            }
            case PARRY_RESCUE -> {
                double time = app.battle.trainingSeedTimeToShield(feet);
                String status = app.reflect.broken() ? "恢复 "+tenths(app.reflect.breakRemaining())
                        : "盾条 "+Math.round(100*app.reflect.chargeFraction())+"%";
                yield status+"　"+(Double.isFinite(time) ? "碰盾 "+Math.round(time*1000)+"ms" : "沿线站位")
                        +"　"+defense+"　"+lastMove+"　下次"+(simulateBreak ? "破盾" : "压低");
            }
            case SNIPER_SCOPE -> "靶距 "+distance(feet,targets.getFirst())+" / "+distance(feet,targets.getLast())
                    +" px　开镜命中 "+scopedHits+"　暴击 "+crits+"　回能 +10 × "+refunds;
            case BATTLE_SLOT -> {
                var slot = app.weapons.slot;
                var prize = slot.roll() == null ? null : slot.roll().prize();
                String status;
                if (slot.full()) status = "按 "+app.router.keyLabel(InputRouter.Action.BATTLE_SLOT)+" 发动";
                else if (prize == BattleSlot.Result.MIXED) status = prize.title+" 保底　"+prize.effect;
                else if (prize != null && slot.active(prize))
                    status = prize.title+" "+tenths(slot.remaining(prize))+"　"+prize.effect;
                else status = "效果结束　踩垫再次满充";
                yield "充能 "+slot.charge()+"/100　"+status;
            }
        };
    }

    private static long distance(Point2D feet, Dummy target) {
        return Math.round(feet.distance(target.x,target.y+10));
    }

    private static String tenths(double seconds) { return Math.ceil(seconds*10)/10+"s"; }

    private void renderBanner(Point2D feet) {
        String heading = drill.title+"　　 按 "+app.router.bracketKey(InputRouter.Action.INTERACT)+" 切换演练 / Esc 返回工坊";
        String line = telemetry(feet);
        String tip = switch (drill) {
            case BATTLE_SLOT -> drill.tip.formatted(app.router.keyLabel(InputRouter.Action.BATTLE_SLOT));
            case SWITCH_COMBO, PARRY_RESCUE -> drill.tip.formatted(app.router.keyLabel(InputRouter.Action.SWITCH_WEAPON));
            case SNIPER_SCOPE -> drill.tip;
        };
        String text = heading+"\n"+tip+"\n"+line;
        if (text.equals(banner.getAccessibleText())) return;
        banner.setAccessibleText(text);
        var g = banner.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.clearRect(0, 0, HUD_W, HUD_H);
        // Chamfered V3 tactical instrument plate matching TrainingHud.
        WorkshopFramePainter.fillOctagon(g, 4, 0, HUD_W - 4, HUD_H, 8, INK);
        WorkshopFramePainter.fillOctagon(g, 6, 2, HUD_W - 6, HUD_H - 2, 6, STEEL);
        WorkshopFramePainter.fillOctagon(g, 8, 4, HUD_W - 8, HUD_H - 4, 6, NAVY);
        WorkshopFramePainter.fillOctagon(g, 10, 6, HUD_W - 10, HUD_H - 6, 4, LINING);
        for (int bx : new int[]{20, HUD_W - 40}) {
            g.setFill(GOLD);
            g.fillRect(bx, 2, 20, 2);
            g.setFill(BRASS);
            g.fillRect(bx, HUD_H - 4, 20, 2);
        }
        WorkshopFramePainter.drawSideClasps(g, 0, HUD_W - 16, HUD_H / 2 - 9);

        // Top row: 4 drill indicator diamonds + brass title + right key-hint pill.
        int drillCount = Drill.values().length;
        for (int i = 0; i < drillCount; i++) {
            int dx = 28 + i * 16;
            if (i < drillCount - 1) {
                g.setFill(RULE);
                g.fillRect(dx + 4, 17, 8, 2);
            }
            boolean active = i == drill.ordinal();
            WorkshopFramePainter.drawDiamond(g, dx, 18, active ? GOLD : RULE);
            if (active) {
                g.setFill(Color.WHITE);
                g.fillRect(dx - 1, 17, 2, 2);
            }
        }
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        g.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 16));
        shadowText(g, drill.title, 96, 18, 260, GOLD);

        String controls = app.router.bracketKey(InputRouter.Action.INTERACT) + " 切换演练 · Esc 返回工坊";
        g.setFill(INK);
        g.fillRect(426, 9, 232, 18);
        g.setFill(Color.web("#112132"));
        g.fillRect(428, 11, 228, 14);
        g.setFill(RULE);
        g.fillRect(428, 11, 228, 2);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 12));
        shadowText(g, controls, 542, 18, 222, Color.web("#CFE2F0"));

        g.setFill(RULE);
        g.fillRect(24, 30, HUD_W - 48, 2);
        g.setFill(BRASS);
        g.fillRect(HUD_W / 2 - 2, 30, 4, 2);

        // Middle row: clear tip text.
        g.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 14));
        shadowText(g, tip, HUD_W / 2.0, 46, HUD_W - 56, PAPER);

        // Bottom recessed live telemetry readout strip.
        g.setFill(INK);
        g.fillRect(24, 60, HUD_W - 48, 24);
        g.setFill(RULE);
        g.fillRect(26, 62, HUD_W - 52, 20);
        g.setFill(RECESS);
        g.fillRect(28, 64, HUD_W - 56, 16);
        g.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 14));
        shadowText(g, line, HUD_W / 2.0, 72, HUD_W - 68, CYAN);
    }

    private static void shadowText(GraphicsContext g, String text, double x, double y, double maxW, Color fill) {
        g.setFill(INK);
        g.fillText(text, x + 1, y + 1, maxW);
        g.setFill(fill);
        g.fillText(text, x, y, maxW);
    }
}
