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
    private static final List<String> DASH_KEYS=List.of("W","D","S");
    private static final double PRACTICE_SPEED=230;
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
        if (step==Step.MELEE) feedback("被追近时，按空格拉开距离");
        else if (step==Step.RANGED) feedback("先瞄准吐籽花");
        else if (step==Step.BLOCK) {
            feedback(shield.overheated() ? "松开右键复位"
                    : "鼠标对准靶口");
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
        if (perfect) return;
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

    String hint(Point2D feet) {
        return switch(step) {
            case WALK -> "W A S D　走到木箱旁";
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
            case SUPPLY -> "按 F 喝能量药";
        };
    }

    String feedbackText(ReflectShield shield) {
        if (step==Step.PASSAGE || step==Step.EXIT) return "";
        if (step==Step.PARRY && !perfect && shield.overheated()) return "松开右键";
        return !achievement.isEmpty() ? achievement : correctionTime>0 ? correction : "";
    }

    boolean showAchievement() { return !achievement.isEmpty(); }

    void drawGuide(Point2D feet, DashState dash, Label marker) {
        var g=guides.getGraphicsContext2D();
        g.clearRect(0,0,guides.getWidth(),guides.getHeight());
        g.save();
        g.translate(176,112);
        boolean fightPrompt=readyForFight();
        Point2D target=switch(step) {
            case WALK, CRATE -> new Point2D(-57,-6);
            case SWITCH_WEAPON -> shotgunSelected ? TARGET : feet;
            case DASH -> DASH_TARGETS.get(dashTarget);
            case MELEE_READY -> feet;
            case PARRY -> fightPrompt ? feet : null;
            case MACHINE -> MACHINE;
            case CHEST -> CHEST;
            case EXIT -> EXIT;
            case PASSAGE -> area==Area.SHIELD ? SHIELD_PASSAGE : EAST_DOOR;
            default -> null;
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
        if (step==Step.BLOCK || step==Step.PARRY && !perfect) {
            g.setFill(Color.web(respondNow ? "#fff1a8" : armed ? "#d7a26a" : "#a39371",.86));
            for (int x=step==Step.PARRY ? (int)PAD.getX() : -148;x<MUZZLE.getX();x+=12)
                g.fillRect(x,MUZZLE.getY(),5,2);
            drawPad(g,PAD,Color.web(respondNow ? "#ffe29a" : "#e4f4df"));
            if (step==Step.PARRY && atPad(feet)) drawParryWindow(g,feet);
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

        marker.setVisible(target!=null);
        if (target==null) return;
        String key=switch(step) {
            case WALK -> "木箱";
            case CRATE -> "左键射击";
            case SWITCH_WEAPON -> shotgunSelected ? "左键射击" : "按 Q 换枪";
            case DASH -> DASH_KEYS.get(dashTarget)+" ＋ 空格   "+(dashTarget+1)+"/"+DASH_TARGETS.size();
            case MELEE_READY -> "按 E 开始实战";
            case PARRY -> "按 E 继续";
            case MACHINE -> "按 E 打开改枪机";
            case CHEST -> "按 E 开宝箱";
            case EXIT -> "按 E 进入 1-1";
            case PASSAGE -> "前往"+area.next().title+" →";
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
        boolean interactPrompt=fightPrompt || step==Step.MACHINE || step==Step.CHEST || step==Step.EXIT;
        marker.setStyle(interactPrompt ? "-fx-background-color: #FFE080; -fx-text-fill: #050A14; -fx-padding: 2 6;"
                : "-fx-background-color: rgba(12,24,34,.94); -fx-text-fill: #FFE080; -fx-padding: 2 6;");
    }

    private void drawParryWindow(javafx.scene.canvas.GraphicsContext g, Point2D feet) {
        // The seed travels horizontally. Show the distance it covers in one perfect-parry window.
        double y=MUZZLE.getY();
        double offsetY=y-(feet.getY()-10);
        double radius=ReflectShield.RADIUS;
        double x=Math.floor(feet.getX()+Math.sqrt(radius*radius-offsetY*offsetY));
        double width=Math.ceil(PRACTICE_SPEED*ReflectShield.PERFECT_WINDOW);
        g.setFill(Color.web("#ffe29a",.22));
        g.fillRect(x,y-8,width,16);
        g.setStroke(Color.web("#ffe29a"));
        g.setLineWidth(2);
        g.strokeRect(x,y-8,width,16);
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
