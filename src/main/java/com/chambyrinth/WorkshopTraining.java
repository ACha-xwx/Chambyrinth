package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import java.util.EnumMap;
import java.util.List;

import static com.chambyrinth.GuidePrompts.*;

/** The practice yard uses campaign movement, projectile, shield and enemy rules. */
final class WorkshopTraining {
    enum Step { WALK, CRATE, SWITCH_WEAPON, MACHINE, DASH, MELEE_READY, MELEE,
        BLOCK, PARRY, RANGED, PASSAGE, CHEST, SUPPLY, EXIT }

    enum Area {
        RANGE("配枪坪", Step.WALK), MACHINE("改枪间", Step.MACHINE),
        MELEE("绕墙练习场", Step.DASH), SHIELD("试盾场", Step.BLOCK),
        SUPPLIES("补给站", Step.CHEST);

        final String title;
        final Step firstStep;
        final RoomNode room;

        Area(String title, Step firstStep) {
            this.title=title;
            this.firstStep=firstStep;
            var doors=new EnumMap<DoorSide,Integer>(DoorSide.class);
            if (firstStep!=Step.CHEST) doors.put(DoorSide.EAST,-3-ordinal());
            room=new RoomNode(-2-ordinal(),RoomKind.COMBAT,0,0,
                    new RoomTemplate("workshop-training-"+name(),RoomShape.RECTANGLE,22,14,List.of(),
                            new RoomTemplate.Point(-147,0),List.of()),
                    doors);
        }

        Area next() { return values()[ordinal()+1]; }
    }

    static final Point2D EAST_DOOR=new Point2D(158,0);
    static final Point2D SHIELD_PASSAGE=new Point2D(158,22);
    static final Point2D MACHINE=new Point2D(0,0);
    static final Point2D PAD=new Point2D(-24,4), MUZZLE=new Point2D(122,-6);
    static final SolidBounds BOX=new SolidBounds(-68,-9,21,19);
    static final Point2D CHEST=new Point2D(0,-6), EXIT=new Point2D(121,0);
    static final Point2D TARGET=new Point2D(12,-12);
    static final SolidBounds TARGET_PLATE=new SolidBounds(6,-18,12,12);
    private static final List<Point2D> DASH_TARGETS=List.of(
            new Point2D(-24,-68),new Point2D(50,-68),new Point2D(50,4));
    private static final Point2D CRATE_MARKER = new Point2D(-57, -6);
    private final InputRouter router;
    private static final List<InputRouter.Action> DASH_KEYS = List.of(InputRouter.Action.MOVE_W,
            InputRouter.Action.MOVE_D,InputRouter.Action.MOVE_S);
    private static final Color DIM = Color.web("#6E94C6");
    private static final Color WINDOW_FILL = Color.web("#FFE080", .22);
    private static final int NO_WINDOW = Integer.MIN_VALUE;
    private static final double PRACTICE_SPEED=230;
    final Area area;
    Step step;
    private final ImageView launcher;
    private final GrassBattle battle;
    final Canvas guides = new Canvas(352,224);
    private final String passageKey;
    private double guideClock;
    private Step paintedStep;
    private int paintedPhase, paintedTarget, paintedWindow;
    private Color paintedTone;
    private double countdown=.48;
    private double correctionTime;
    private String correction="";
    private String achievement="";
    private int dashTarget;
    private Point2D dashStart;
    private boolean armed, flying, respondNow;
    private boolean blocked;
    private boolean shotgunSelected;
    private boolean targetCleared;
    private boolean parried;
    private boolean perfect;
    private double enemyDistanceAtDash;

    WorkshopTraining(Area area, ImageView launcher, GrassBattle battle) {
        this(area,launcher,battle,new InputRouter(null));
    }

    WorkshopTraining(Area area, ImageView launcher, GrassBattle battle, InputRouter router) {
        this.area=area;
        this.router=router;
        this.step=area.firstStep;
        this.launcher=launcher;
        this.battle=battle;
        passageKey = area == Area.SUPPLIES ? "" : "前往" + area.next().title + " →";
        guides.setMouseTransparent(true);
        guides.getGraphicsContext2D().setImageSmoothing(false);
    }

    static void markGround(Canvas ground) {
        var g=ground.getGraphicsContext2D();
        g.save();
        g.translate(176,112);
        g.setFill(Color.web("#ad9567"));
        g.fillRect(-35,-1,22,12);
        g.setFill(Color.web("#e6d39c"));
        for(int x : new int[]{-35,-17}) for(int y : new int[]{-1,8}) g.fillRect(x,y,4,3);
        var earth=new java.util.Random(17);
        for(int i=0;i<190;i++) {
            int x=earth.nextInt(7), y=earth.nextInt(29);
            if ((x-3)*(x-3)*12+(y-14)*(y-14)>200) continue;
            g.setFill(Color.web(i%3==0?"#9c8055":i%3==1?"#7f6b46":"#695d41"));
            g.fillRect(-162+x*2,-34+y*2,3,3);
        }
        g.restore();
    }

    void boxBroken() {
        if (step==Step.WALK || step==Step.CRATE) next(Step.SWITCH_WEAPON);
    }

    void weaponEquipped(WeaponState.Profile profile) {
        if (step!=Step.SWITCH_WEAPON) return;
        shotgunSelected=profile==WeaponState.Profile.SHOTGUN;
        correctionTime=0;
    }

    boolean targetHit(WeaponState.Profile profile) {
        if (step!=Step.SWITCH_WEAPON) return false;
        if (profile!=WeaponState.Profile.SHOTGUN) {
            feedback("铜靶需要霰弹枪");
            return false;
        }
        targetCleared=true;
        passage("霰弹命中");
        return true;
    }

    void potionDrunk() {
        if (step!=Step.SUPPLY) return;
        next(Step.EXIT);
        achievement="能量已恢复";
    }

    void potionStillFull() {
        feedback("能量已满，朝空地开一枪");
    }

    boolean passedEastDoor(double playerX) {
        return step==Step.PASSAGE && playerX>=area.room.template().widthTiles()*8+6;
    }

    void passage(String message) {
        next(Step.PASSAGE);
        GameSound.PICKUP.play();
        achievement=message;
    }

    private void next(Step next) {
        battle.clearSeeds();
        step=next;
        countdown=.48;
        armed=false;
        flying=false;
        respondNow=false;
        correctionTime=0;
        achievement="";
        if (launcher!=null) launcher.setTranslateY(0);
    }

    void skipToBriefing() {
        next(area==Area.MELEE ? Step.MELEE_READY : Step.PARRY);
        if (area==Area.SHIELD) parried=true;
    }

    boolean readyForFight() {
        return step==Step.MELEE_READY || step==Step.PARRY && parried;
    }

    void startFight(Point2D feet) {
        // The briefing can close between ticks, while the previous parry window is still painted.
        guides.getGraphicsContext2D().clearRect(0, 0, guides.getWidth(), guides.getHeight());
        if (area==Area.MELEE) {
            next(Step.MELEE);
            battle.startTrainingFight(area.room.id(),EnemyKind.SCOUT,
                    List.of(new Point2D(-112,-66),new Point2D(113,-65),new Point2D(109,65)),
                    feet,EnemyKind.SCOUT.hp(false));
        } else {
            next(Step.RANGED);
            // One returned seed is enough to clear the introductory fight.
            battle.startTrainingFight(area.room.id(),EnemyKind.RED_BUD,
                    List.of(new Point2D(98,4)),feet,EnemyKind.RED_BUD.damage(false));
        }
    }

    void fightCleared() {
        passage(area==Area.MELEE ? "近战实战通过" : "弹反实战通过");
    }

    void absorbed() {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.PARRY) feedback("按早了，再等一下");
        else if (step==Step.RANGED)
            feedback("挡住了，试着点按右键");
    }

    void reflected(ReflectShield.ContactResult result) {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.PARRY) {
            parried=true;
            perfect |= result.perfect();
            correctionTime=0;
            achievement=perfect ? "" : "弹反成功";
        }
    }

    void hit(ReflectShield shield) {
        if (step==Step.MELEE) feedback("被追近时，按"+router.keyLabel(InputRouter.Action.DASH)+"拉开距离");
        else if (step==Step.RANGED) feedback("先瞄准吐籽花");
        else if (step==Step.BLOCK) {
            feedback("鼠标对准靶口");
        }
    }

    private void feedback(String text) {
        correction=text;
        correctionTime=2.8;
    }

    void dashStarted(Point2D feet) {
        if (step==Step.DASH || step==Step.MELEE) dashStart=feet;
        if (step==Step.MELEE) enemyDistanceAtDash=nearestEnemy(feet);
    }

    private double nearestEnemy(Point2D feet) {
        return battle.enemyFeet().stream().mapToDouble(feet::distance).min().orElse(0);
    }

    void update(double dt, Point2D feet, boolean dashing, ReflectShield shield) {
        guideClock += dt;
        correctionTime=Math.max(0,correctionTime-dt);
        if (step==Step.WALK && feet.distance(-58,2)<58) step=Step.CRATE;
        if (step==Step.DASH) {
            if (dashStart!=null && feet.distance(DASH_TARGETS.get(dashTarget))<=18 && feet.distance(dashStart)>=26) {
                dashStart=null;
                GameSound.PICKUP.play();
                if (++dashTarget==DASH_TARGETS.size()) {
                    next(Step.MELEE_READY);
                }
            }
            if (!dashing) dashStart=null;
            return;
        }
        if (step==Step.MELEE && dashStart!=null && !dashing) {
            if (enemyDistanceAtDash<=65 && nearestEnemy(feet)>=enemyDistanceAtDash+24)
                achievement="已拉开距离";
            dashStart=null;
        }
        if (step!=Step.BLOCK && step!=Step.PARRY) return;

        if (flying) {
            flying=battle.updateTrainingSeeds(area.room.id(),dt,feet);
            respondNow=step==Step.BLOCK && atPad(feet) && battle.trainingSeedTimeToShield(feet)<=.42;
            if (!flying) {
                if (step==Step.BLOCK && blocked) {
                    shield.reset();
                    next(Step.PARRY);
                    achievement="格挡成功";
                }
                else {
                    armed=false;
                    countdown=.38;
                }
            }
            return;
        }
        if (perfect || shield.broken() || shield.releasing()) return;
        if (!armed) {
            if (!atPad(feet) || (step == Step.PARRY && shield.raised())) return;
            armed=true;
            GameSound.WARNING.play();
        }
        countdown-=dt;
        launcher.setTranslateY(-4);
        if (countdown>0) return;
        launcher.setTranslateY(0);
        battle.launchTrainingSeed(MUZZLE,PRACTICE_SPEED);
        GameSound.PISTOL.play();
        flying=true;
    }

    private boolean atPad(Point2D feet) {
        return Math.abs(feet.getX()-PAD.getX())<=24 && Math.abs(feet.getY()-PAD.getY())<=8;
    }

    String section() {
        return (area.ordinal()+1)+" / "+Area.values().length+"　"+area.title;
    }

    String hint(Point2D feet) {
        return switch(step) {
            case WALK -> router.movementKeys(" ")+"　走到木箱旁";
            case CRATE -> "瞄准木箱";
            case SWITCH_WEAPON -> shotgunSelected ? "瞄准铜靶" : "换成霰弹枪";
            case MACHINE -> "给枪装一件改件";
            case DASH -> "冲到下一处亮标";
            case MELEE_READY -> "冲刺练习完成";
            case MELEE -> "绕墙，找机会回身射击";
            case BLOCK -> atPad(feet) ? "种弹靠近时，按住右键" : "站进亮框，瞄准靶口";
            case PARRY -> {
                if (perfect) yield "完美弹反成功";
                yield atPad(feet) ? "种弹进金框，点右键" : "站进地上的白框";
            }
            case RANGED -> "种弹贴近时，点右键";
            case PASSAGE -> achievement;
            case EXIT -> achievement.isEmpty() ? "练习完成" : achievement;
            case CHEST -> "领取能量药";
            case SUPPLY -> "按 "+router.keyLabel(InputRouter.Action.DRINK_POTION)+" 喝能量药";
        };
    }

    String feedbackText(ReflectShield shield) {
        if (step==Step.PASSAGE || step==Step.EXIT) return "";
        if ((step==Step.BLOCK || step==Step.PARRY) && shield.broken()) return "护盾破损 · 冷却中";
        if (step==Step.PARRY && !perfect && !flying && shield.parryWindowExpired()) return "松开右键";
        return !achievement.isEmpty() ? achievement : correctionTime>0 ? correction : "";
    }

    boolean isAchievement(String feedback) { return !achievement.isEmpty() && achievement.equals(feedback); }

    void drawGuide(Point2D feet, DashState dash, Label marker) {
        Point2D target=switch(step) {
            case WALK, CRATE -> CRATE_MARKER;
            case SWITCH_WEAPON -> shotgunSelected ? TARGET : feet;
            case DASH -> DASH_TARGETS.get(dashTarget);
            case MELEE_READY -> feet;
            case PARRY -> readyForFight() ? feet : null;
            case MACHINE -> MACHINE;
            case CHEST -> CHEST;
            case EXIT -> EXIT;
            case PASSAGE -> area==Area.SHIELD ? SHIELD_PASSAGE : EAST_DOOR;
            default -> null;
        };
        drawGround(feet, dash, target);
        marker.setVisible(target!=null);
        if (target==null) return;
        String interact = "按 "+router.keyLabel(InputRouter.Action.INTERACT)+" ";
        String key=switch(step) {
            case WALK -> "木箱";
            case CRATE -> "左键射击";
            case SWITCH_WEAPON -> shotgunSelected ? "左键射击" : "按 "+router.keyLabel(InputRouter.Action.SWITCH_WEAPON)+" 换枪";
            case DASH -> router.keyLabel(DASH_KEYS.get(dashTarget))+" ＋ "+router.keyLabel(InputRouter.Action.DASH)
                    +"   "+(dashTarget+1)+"/3";
            case MELEE_READY -> interact+"开始实战";
            case PARRY -> interact+"继续";
            case MACHINE -> interact+"打开改枪机";
            case CHEST -> interact+"开宝箱";
            case EXIT -> interact+"进入 1-1";
            case PASSAGE -> passageKey;
            default -> "";
        };
        marker.setText(key);
        marker.setLayoutX(target.getX());
        int lift=switch (step) {
            case DASH -> 26;
            case MELEE_READY, PARRY -> 52;
            case SWITCH_WEAPON -> shotgunSelected ? 57 : 44;
            case PASSAGE -> 27;
            case MACHINE -> 74;
            default -> 44;
        };
        marker.setLayoutY(target.getY()-lift);
    }

    private void drawGround(Point2D feet, DashState dash, Point2D target) {
        int phase = switch (step) {
            case WALK, CRATE, DASH, PASSAGE, BLOCK, PARRY -> (int) (guideClock * 12) % 12;
            default -> 0;
        };
        if (step == Step.PARRY && perfect) phase = -1;
        int window = step == Step.PARRY && !perfect && atPad(feet) ? parryX(feet) : NO_WINDOW;
        Color tone = switch (step) {
            case DASH -> dash.cooldownRemaining() > 1e-9 ? DIM : CYAN;
            case BLOCK, PARRY -> respondNow ? GOLD : armed ? BRASS : SILVER;
            default -> null;
        };
        if (step == paintedStep && phase == paintedPhase && dashTarget == paintedTarget
                && window == paintedWindow && tone == paintedTone) return;
        paintedStep = step;
        paintedPhase = phase;
        paintedTarget = dashTarget;
        paintedWindow = window;
        paintedTone = tone;

        var g = guides.getGraphicsContext2D();
        g.clearRect(0, 0, guides.getWidth(), guides.getHeight());
        g.save();
        g.translate(176, 112);
        if (area == Area.RANGE) drawRangeTarget(g);
        switch (step) {
            case WALK, CRATE -> {
                if (step == Step.WALK) {
                    for (int i = 0; i < 4; i++) arrow(g, -126 + 20 * i, 56, 1, 0, i, GOLD);
                }
                arrow(g, -57, 40, 0, -1, 4, GOLD);
                arrow(g, -57, 22, 0, -1, 5, GOLD);
            }
            case PASSAGE -> {
                for (int i = 0; i < 5; i++) arrow(g, 92 + 16 * i, target.getY(), 1, 0, i, GREEN);
            }
            case DASH -> drawDash(g, target, tone);
            case BLOCK, PARRY -> {
                if (!perfect) {
                    g.setFill(tone);
                    g.setGlobalAlpha(.72);
                    for (int x = step == Step.PARRY ? (int) PAD.getX() : -148; x < MUZZLE.getX(); x += 12)
                        g.fillRect(x, MUZZLE.getY(), 5, 2);
                    g.setGlobalAlpha(1);
                    drawPad(g, PAD, respondNow ? GOLD : ICE);
                    if (window != NO_WINDOW) drawParryWindow(g, window);
                }
            }
            default -> { }
        }
        g.restore();
    }

    private void drawDash(GraphicsContext g, Point2D target, Color tone) {
        Point2D from = dashTarget == 0 ? PAD : DASH_TARGETS.get(dashTarget - 1);
        double dx = Math.signum(target.getX() - from.getX()), dy = Math.signum(target.getY() - from.getY());
        // Clear the player's head going north, and the destination's keycap going south.
        int first = dy < 0 ? 34 : dy > 0 ? 16 : 24;
        for (int i = 0; i < 3; i++) {
            int distance = first + i * (dy > 0 ? 8 : 10);
            arrow(g, from.getX() + dx * distance, from.getY() + dy * distance, dx, dy, i, tone);
        }
        for (int i = 0; i < dashTarget - 1; i++) drawPad(g, DASH_TARGETS.get(i), GREEN);
        drawPad(g, from, dashTarget == 0 ? STEEL : GREEN);
        drawPad(g, target, tone);
    }

    private void arrow(GraphicsContext g, double x, double y, double dx, double dy, int index, Color color) {
        g.save();
        // Cardinal transforms only. One world pixel becomes two screen pixels at floor zoom.
        g.transform(dx, dy, -dy, dx, Math.round(x), Math.round(y));
        g.setFill(INK);
        for (int row = -4; row <= 4; row++) g.fillRect(-1 - (Math.abs(row) + 1) / 2, row - 1, 4, 3);
        double wave = .5 + .5 * Math.cos((paintedPhase - index * 3) * Math.PI / 6);
        g.setFill(color);
        g.setGlobalAlpha(color == DIM ? .65 : .68 + .32 * wave);
        for (int row = -4; row <= 4; row++) g.fillRect(-(Math.abs(row) + 1) / 2, row, 2, 1);
        if (color != DIM && wave > .5) {
            g.setFill(SPARK);
            g.setGlobalAlpha(2 * wave - 1);
            for (int row = -4; row <= 4; row++) g.fillRect(-(Math.abs(row) + 1) / 2, row, 2, 1);
        }
        g.restore();
    }

    private static int parryX(Point2D feet) {
        // The seed travels horizontally. Show the distance it covers in one perfect-parry window.
        double offsetY = MUZZLE.getY() - (feet.getY() - 10);
        return (int) Math.floor(feet.getX() + Math.sqrt(ReflectShield.RADIUS * ReflectShield.RADIUS - offsetY * offsetY));
    }

    private static void drawParryWindow(GraphicsContext g, int x) {
        int y = (int) MUZZLE.getY();
        int width = (int) Math.ceil(PRACTICE_SPEED * ReflectShield.PERFECT_WINDOW);
        int mid = x + width / 2;
        g.setFill(INK);
        g.fillRect(x - 3, y - 11, width + 6, 22);
        g.clearRect(x, y - 8, width, 16);
        g.setFill(WINDOW_FILL);
        g.fillRect(x, y - 8, width, 16);
        g.setFill(BRASS);
        g.fillRect(x - 2, y - 10, 2, 20);
        g.fillRect(x + width, y - 10, 2, 20);
        for (int sign = -1; sign <= 1; sign += 2) {
            int rail = y + sign * 9;
            g.setFill(GOLD);
            g.fillRect(x - 2, rail - 1, width + 4, 2);
            g.setFill(INK);
            g.fillRect(mid - 2, rail - 3, 5, 6);
            g.setFill(ICE);
            g.fillRect(mid - 1, rail - 2, 3, 4);
        }
    }

    private void drawRangeTarget(GraphicsContext g) {
        double x=TARGET.getX(), y=TARGET.getY();
        g.setFill(Color.web("#66513a"));
        g.fillRect(x-2,y,4,12);
        g.setFill(Color.web("#4b4537"));
        g.fillRect(x-9,y-8,18,16);
        g.setFill(Color.web(targetCleared ? "#72bd9e" : "#c99357"));
        g.fillRect(x-7,y-6,14,12);
        g.setFill(Color.web(targetCleared ? "#c6f6c2" : "#ffe1a1"));
        g.fillRect(x-3,y-3,6,6);
    }

    private void drawPad(GraphicsContext g, Point2D at, Color color) {
        g.save();
        g.translate(at.getX(), at.getY());
        g.setGlobalAlpha(.18);
        WorkshopFramePainter.fillOctagon(g, -20, -12, 20, 12, 4, color);
        g.setGlobalAlpha(1);
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dy = -1; dy <= 1; dy += 2) {
                g.save();
                g.scale(dx, dy);
                g.setFill(INK);
                g.fillRect(10, 9, 9, 4);
                g.fillRect(17, 3, 4, 8);
                g.setFill(color);
                g.fillRect(11, 10, 7, 2);
                g.fillRect(18, 4, 2, 6);
                g.fillRect(17, 9, 2, 2);
                g.restore();
            }
        }
        double pulse = .5 + .5 * Math.sin(paintedPhase * Math.PI / 6);
        for (int y = -3; y <= 3; y++) {
            int half = 3 - Math.abs(y);
            g.setFill(INK);
            g.fillRect(-half, y, 2 * half + 1, 1);
            if (half > 0) {
                g.setFill(color);
                g.setGlobalAlpha(.55 + .45 * pulse);
                g.fillRect(1 - half, y, 2 * half - 1, 1);
                g.setGlobalAlpha(1);
            }
        }
        g.restore();
    }
}
