package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import java.util.EnumMap;
import java.util.List;

/** The practice yard uses campaign movement, projectile, shield and enemy rules. */
final class WorkshopTraining {
    enum Step { WALK, CRATE, SWITCH_WEAPON, MACHINE, DASH, MELEE_READY, MELEE,
        BLOCK, PARRY, RANGED, RANGED_RETRY, PASSAGE, CHEST, SUPPLY, EXIT }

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
    private static final List<String> DASH_KEYS=List.of("W","D","S");
    private static final double PRACTICE_SPEED=230;
    private static final double PARRY_CUE_SECONDS=.25;
    final Area area;
    Step step;
    private final ImageView launcher;
    private final GrassBattle battle;
    final Canvas guides = new Canvas(352,224);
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
    private boolean battleParry;
    private double enemyDistanceAtDash;

    WorkshopTraining(Area area, ImageView launcher, GrassBattle battle) {
        this.area=area;
        this.step=area.firstStep;
        this.launcher=launcher;
        this.battle=battle;
        guides.setMouseTransparent(true);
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
            feedback("这个靶用霰弹枪试射 · 按 Q 或 2");
            return false;
        }
        targetCleared=true;
        passage("霰弹命中 · 改枪间已开门");
        return true;
    }

    void potionDrunk() {
        if (step!=Step.SUPPLY) return;
        next(Step.EXIT);
        achievement="能量已恢复";
    }

    void potionStillFull() {
        feedback("能量已满 · 朝空地试射一发，再按 F");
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
        return step==Step.MELEE_READY || step==Step.PARRY && parried || step==Step.RANGED_RETRY;
    }

    void startFight(Point2D feet) {
        if (area==Area.MELEE) {
            next(Step.MELEE);
            battle.startTrainingFight(area.room.id(),EnemyKind.SCOUT,
                    List.of(new Point2D(-112,-66),new Point2D(113,-65),new Point2D(109,65)),feet);
        } else {
            next(Step.RANGED);
            battleParry=false;
            battle.startTrainingFight(area.room.id(),EnemyKind.RED_BUD,
                    List.of(new Point2D(106,-65),new Point2D(98,4),new Point2D(103,61)),feet);
        }
    }

    boolean fightCleared() {
        if (step==Step.RANGED && !battleParry) {
            next(Step.RANGED_RETRY);
            return false;
        }
        passage(area==Area.MELEE ? "近战通过 · 前往试盾场" : "弹反实战通过 · 补给站已开门");
        return true;
    }

    void absorbed() {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.PARRY || step==Step.RANGED && !battleParry)
            feedback("挡住了 · 等种弹靠近再点右键，就能弹回去");
    }

    void reflected(ReflectShield.ContactResult result) {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.RANGED && !battleParry) {
            battleParry=true;
            achievement="实战弹反成功 · 清理剩下的吐籽花";
        }
        if (step==Step.PARRY) {
            parried=true;
            perfect |= result.perfect();
            correctionTime=0;
            achievement=perfect ? "完美弹反成功 · 按 E 准备实战"
                    : "弹反成功 · 按 E 准备实战";
        }
    }

    void hit(ReflectShield shield) {
        if (step==Step.MELEE) feedback("让矮墙挡住兽人，等它绕过来");
        else if (step==Step.RANGED && !battleParry) feedback("先站稳朝一朵花瞄准，种弹靠近再点右键");
        else if (step==Step.BLOCK || step==Step.PARRY) {
            feedback(shield.overheated() ? "松开右键复位，等下一发"
                    : "鼠标对准靶口，种弹靠近再举盾");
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
        correctionTime=Math.max(0,correctionTime-dt);
        if (step==Step.WALK && feet.distance(-58,2)<58) step=Step.CRATE;
        if (step==Step.DASH) {
            if (dashStart!=null && feet.distance(DASH_TARGETS.get(dashTarget))<=18 && feet.distance(dashStart)>=26) {
                dashStart=null;
                GameSound.PICKUP.play();
                if (++dashTarget==DASH_TARGETS.size()) {
                    next(Step.MELEE_READY);
                    achievement="三个落点已通过";
                }
            }
            if (!dashing) dashStart=null;
            return;
        }
        if (step==Step.MELEE && dashStart!=null && !dashing) {
            if (enemyDistanceAtDash<=65 && nearestEnemy(feet)>=enemyDistanceAtDash+24)
                achievement="冲刺拉开距离 · 可以回身射击";
            dashStart=null;
        }
        if (step!=Step.BLOCK && step!=Step.PARRY) return;

        if (flying) {
            flying=battle.updateTrainingSeeds(area.room.id(),dt,feet);
            respondNow=atPad(feet) && battle.trainingSeedTimeToShield(feet)
                    <= (step==Step.PARRY ? PARRY_CUE_SECONDS : .42);
            if (!flying) {
                if (step==Step.BLOCK && blocked) {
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
        if (!armed) {
            if (!atPad(feet) || shield.raised() || shield.overheated()) return;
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

    String hint() {
        return switch(step) {
            case WALK -> "W A S D　走到木箱旁";
            case CRATE -> "左键　瞄准木箱射击";
            case SWITCH_WEAPON -> shotgunSelected ? "左键　用霰弹枪打铜靶" : "Q　切到霰弹枪";
            case MACHINE -> "E　打开老虎机，装上一件改件";
            case DASH -> "方向键 ＋ 空格　冲到下一处亮标";
            case MELEE_READY -> "E　查看近战目标";
            case MELEE -> "绕墙拉扯，冲刺拉开距离";
            case BLOCK -> "等种弹飞来，再按住右键";
            case PARRY -> "种弹靠近时，轻点右键";
            case RANGED -> "对准来弹，靠近时轻点右键";
            case RANGED_RETRY -> "E　再练一次实战弹反";
            case PASSAGE -> "沿亮起的土路，穿过东门";
            case CHEST -> "E　打开练习宝箱";
            case SUPPLY -> "F　喝能量药";
            case EXIT -> "E　传送到草坪 1-1";
        };
    }

    String detail() {
        return switch (step) {
            case SWITCH_WEAPON -> shotgunSelected ? "靠近铜靶再试射" : "1 手枪　2 霰弹枪";
            case MACHINE -> "投入练习券 → 看中奖线 → 安装改件";
            case DASH -> "用 W A S D 选方向 · 冷却条满了再冲刺";
            case MELEE -> "让兽人绕墙，再回身射击";
            case BLOCK -> "站在亮框里，鼠标对准靶口";
            case PARRY -> "瞄准靶口 · 种弹快碰到盾面时可完美弹反";
            case RANGED -> "先弹回一发种弹，再清理吐籽花";
            case RANGED_RETRY -> "成功弹回一发种弹即可完成弹反目标";
            default -> "";
        };
    }

    String feedbackText() {
        return !achievement.isEmpty() ? achievement : correctionTime>0 ? correction : "";
    }

    boolean showAchievement() { return !achievement.isEmpty(); }

    void drawGuide(Point2D feet, DashState dash, Label marker) {
        var g=guides.getGraphicsContext2D();
        g.clearRect(0,0,guides.getWidth(),guides.getHeight());
        g.save();
        g.translate(176,112);
        Point2D target=switch(step) {
            case WALK, CRATE -> new Point2D(-57,-6);
            case SWITCH_WEAPON -> shotgunSelected ? TARGET : feet;
            case DASH -> DASH_TARGETS.get(dashTarget);
            case BLOCK, PARRY -> PAD;
            case MACHINE -> MACHINE;
            case PASSAGE -> area==Area.SHIELD ? SHIELD_PASSAGE : EAST_DOOR;
            case MELEE_READY, MELEE, RANGED, RANGED_RETRY, SUPPLY -> null;
            case CHEST -> CHEST;
            case EXIT -> EXIT;
        };
        if (area==Area.RANGE) drawRangeTarget(g);
        if (step==Step.PASSAGE) {
            g.setFill(Color.web("#bff8d1"));
            double y=target.getY();
            for (int x=92;x<=162;x+=16) g.fillPolygon(
                    new double[]{x,x+7,x},new double[]{y-5,y,y+5},3);
        }
        if (step==Step.DASH) {
            for (int i=0; i<dashTarget; i++) drawPad(g,DASH_TARGETS.get(i),Color.web("#81c7a2",.72));
        }
        if (step==Step.WALK) {
            g.setFill(Color.web("#f8e1a8"));
            for (int x=-126;x<=-66;x+=20) g.fillPolygon(
                    new double[]{x,x+7,x},new double[]{52,56,60},3);
            for (int y=40;y>=22;y-=18) g.fillPolygon(
                    new double[]{-62,-57,-52},new double[]{y,y-6,y},3);
        }
        if (step==Step.BLOCK || step==Step.PARRY) {
            g.setFill(Color.web(respondNow ? "#fff1a8" : armed ? "#d7a26a" : "#a39371",.86));
            for (int x=-148;x<120;x+=12) g.fillRect(x,-6,5,2);
            drawPad(g,PAD,Color.web(respondNow ? "#ffe29a" : "#e4f4df"));
        }
        if (step==Step.DASH) {
            Point2D from=dashTarget==0 ? PAD : DASH_TARGETS.get(dashTarget-1);
            Color beacon=dash.cooldownRemaining()>1e-9 ? Color.web("#93a797") : Color.web("#bff8ea");
            g.setFill(beacon);
            for (double t : new double[]{.30,.51,.72}) {
                Point2D at=from.add(target.subtract(from).multiply(t));
                g.save();
                g.translate(at.getX(),at.getY());
                g.rotate(Math.toDegrees(Math.atan2(target.getY()-from.getY(),target.getX()-from.getX())));
                g.fillPolygon(new double[]{-4,4,-4},new double[]{-4,0,4},3);
                g.restore();
            }
            drawPad(g,from,Color.web("#829c86"));
            drawPad(g,target,beacon);
        }
        g.restore();

        marker.setVisible(target!=null && !(step==Step.BLOCK && blocked));
        if (target==null) return;
        String key=switch(step) {
            case WALK -> "木箱";
            case CRATE -> "左键";
            case SWITCH_WEAPON -> shotgunSelected ? "试射靶 · 左键" : "Q 换枪";
            case DASH -> "空格 ＋ "+DASH_KEYS.get(dashTarget)+"   "+(dashTarget+1)+"/"+DASH_TARGETS.size();
            case BLOCK, PARRY -> "站在这里";
            case MACHINE -> "E 改枪";
            case PASSAGE -> "前往"+area.next().title+" →";
            case CHEST, EXIT -> "E";
            default -> "";
        };
        marker.setText(key);
        marker.setLayoutX(target.getX());
        int lift=switch (step) {
            case DASH -> 26;
            case BLOCK, PARRY -> 69;
            case SWITCH_WEAPON -> shotgunSelected ? 57 : 44;
            case PASSAGE -> 27;
            case MACHINE -> 54;
            default -> 44;
        };
        marker.setLayoutY(target.getY()-lift);
        marker.setStyle(respondNow ? "-fx-background-color: #ffe29a; -fx-text-fill: #22251f; -fx-padding: 1 5;"
                : "-fx-background-color: #26372e; -fx-text-fill: #fff1c7; -fx-padding: 1 5;");
    }

    private void drawRangeTarget(javafx.scene.canvas.GraphicsContext g) {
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

    private static void drawPad(javafx.scene.canvas.GraphicsContext g, Point2D at,Color color) {
        g.setFill(color.deriveColor(0,1,1,.20));
        g.fillRect(at.getX()-16,at.getY()-9,32,18);
        g.setFill(color);
        for (int x : new int[]{-16,16}) for (int y : new int[]{-9,9}) {
            g.fillRect(at.getX()+x-2,at.getY()+y,5,2);
            g.fillRect(at.getX()+x,at.getY()+y-2,2,5);
        }
    }
}
