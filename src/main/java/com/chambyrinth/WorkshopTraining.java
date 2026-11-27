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
    enum Step { WALK, CRATE, DASH, BLOCK, PARRY, FIGHT, CHEST, EXIT }
    static final RoomNode ROOM = new RoomNode(-2,RoomKind.COMBAT,0,0,
            new RoomTemplate("workshop-training",RoomShape.RECTANGLE,22,14,List.of(),
                    new RoomTemplate.Point(-147,55),List.of()),new EnumMap<>(DoorSide.class));
    static final Point2D PAD=new Point2D(-24,4), MUZZLE=new Point2D(122,-6);
    static final SolidBounds BOX=new SolidBounds(-68,-9,21,19);
    static final Point2D CHEST=new Point2D(95,-52), EXIT=new Point2D(148,-74);
    static final SolidBounds COVER=new SolidBounds(14,31,60,11);
    private static final List<Point2D> DASH_TARGETS=List.of(
            new Point2D(-24,-68),new Point2D(50,-68),new Point2D(50,4));
    private static final List<String> DASH_KEYS=List.of("W","D","S");
    private static final double PRACTICE_SPEED=230;
    private static final double PARRY_CUE_SECONDS=.25;
    Step step=Step.WALK;
    private final ImageView launcher;
    private final GrassBattle battle;
    final Canvas guides = new Canvas(352,224);
    private double countdown=.48;
    private double correctionTime;
    private String correction="";
    private int dashTarget;
    private Point2D dashStart;
    private boolean armed, flying, respondNow;
    private boolean blocked;
    private boolean parried;
    private boolean perfect;

    WorkshopTraining(ImageView launcher,GrassBattle battle) {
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
        if (step==Step.WALK || step==Step.CRATE) next(Step.DASH);
    }

    void skipDrill() {
        switch (step) {
            case DASH -> next(Step.BLOCK);
            case BLOCK -> next(Step.PARRY);
            default -> { }
        }
    }

    private void next(Step next) {
        battle.clearSeeds();
        step=next;
        countdown=.48;
        armed=false;
        flying=false;
        respondNow=false;
        correctionTime=0;
        launcher.setTranslateY(0);
    }

    void startFight(Point2D feet) {
        next(Step.FIGHT);
        battle.startTrainingFight(ROOM.id(),new Point2D(-102,-63),new Point2D(111,-59),feet);
    }

    void absorbed() {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.PARRY) feedback("挡住了，等弹贴到盾面前再点右键");
    }

    void reflected(ReflectShield.ContactResult result) {
        if (step==Step.BLOCK) blocked=true;
        if (step==Step.PARRY) {
            parried=true;
            perfect |= result.perfect();
            feedback(result.perfect() ? "完美弹反！按 E 查看实战提示"
                    : "成功弹反！继续练完美弹反，或按 E 查看实战提示");
        }
    }

    void hit(ReflectShield shield) {
        if (step==Step.FIGHT) feedback("绕矮墙甩开兽人，再用冲刺拉开距离");
        else if (step==Step.BLOCK || step==Step.PARRY) {
            feedback(shield.overheated() ? "松开右键复位，等下一发"
                    : "鼠标对准靶口，种弹靠近再举盾");
        }
    }

    private void feedback(String text) {
        correction=text;
        correctionTime=1.1;
    }

    void dashStarted(Point2D feet) {
        if (step==Step.DASH) dashStart=feet;
    }

    void update(double dt, Point2D feet, boolean dashing, ReflectShield shield) {
        correctionTime=Math.max(0,correctionTime-dt);
        if (step==Step.WALK && feet.distance(-58,2)<58) step=Step.CRATE;
        if (step==Step.DASH) {
            if (dashStart!=null && feet.distance(DASH_TARGETS.get(dashTarget))<=18 && feet.distance(dashStart)>=26) {
                dashStart=null;
                GameSound.PICKUP.play();
                if (++dashTarget==DASH_TARGETS.size()) next(Step.BLOCK);
            }
            if (!dashing) dashStart=null;
            return;
        }
        if (step!=Step.BLOCK && step!=Step.PARRY) return;

        if (flying) {
            flying=battle.updateTrainingSeeds(ROOM.id(),dt,feet);
            respondNow=atPad(feet) && battle.trainingSeedTimeToShield(feet)
                    <= (step==Step.PARRY ? PARRY_CUE_SECONDS : .42);
            if (!flying) {
                if (step==Step.BLOCK && blocked) next(Step.PARRY);
                else {
                    armed=false;
                    countdown=.38;
                }
            }
            return;
        }
        if (!armed) {
            if (correctionTime>0 || !atPad(feet) || shield.raised() || shield.overheated()) return;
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

    String hint(Point2D feet, DashState dash, ReflectShield shield) {
        if (correctionTime>0) return correction;
        return switch(step) {
            case WALK -> "W A S D 移动，跟着箭头到木箱";
            case CRATE -> "鼠标瞄准木箱，点左键";
            case DASH -> dash.cooldownRemaining()>1e-9
                    ? "冲刺冷却中，等进度条充满"
                    : "按方向键和空格，冲到下一块亮标";
            case BLOCK -> shield.overheated() ? "盾已收起，松开右键复位" : respondNow
                    ? "鼠标朝靶口，按住右键挡弹" : atPad(feet)
                    ? "盾朝鼠标方向，等种弹靠近" : "走到亮框，面向右边靶口";
            case PARRY -> {
                if (shield.overheated()) yield "松开右键复位 · E 查看实战提示";
                if (respondNow) yield "弹贴到盾面前的瞬间点右键 · E 查看实战提示";
                if (perfect) yield "完美弹反已完成 · E 查看实战提示";
                if (parried) yield "试试再晚一点举盾 · E 查看实战提示";
                yield "贴盾前举盾可弹反，最后一瞬可完美弹反 · E 查看实战提示";
            }
            case FIGHT -> "绕墙躲近战 · 冲刺拉开距离或横闪 · 右键迎着来弹";
            case CHEST -> "走近宝箱，按 E 打开";
            case EXIT -> "到东门按 E，进入草坪 1-1";
        };
    }

    void drawGuide(Point2D feet, DashState dash, Label marker) {
        var g=guides.getGraphicsContext2D();
        g.clearRect(0,0,guides.getWidth(),guides.getHeight());
        g.save();
        g.translate(176,112);
        Point2D target=switch(step) {
            case WALK, CRATE -> new Point2D(-57,-6);
            case DASH -> DASH_TARGETS.get(dashTarget);
            case BLOCK, PARRY -> PAD;
            case FIGHT -> null;
            case CHEST -> CHEST;
            case EXIT -> EXIT;
        };
        if (step==Step.WALK) {
            g.setFill(Color.web("#f8e1a8"));
            for (int x=-126;x<=-66;x+=20) g.fillPolygon(
                    new double[]{x,x+7,x},new double[]{52,56,60},3);
            for (int y=40;y>=22;y-=18) g.fillPolygon(
                    new double[]{-62,-57,-52},new double[]{y,y-6,y},3);
        }
        if (step==Step.BLOCK || step==Step.PARRY) {
            g.setFill(Color.web(flying || armed ? "#ffe1a1" : "#bea784",.86));
            for (int x=-148;x<120;x+=12) g.fillRect(x,-6,5,2);
            drawPad(g,PAD,Color.web("#e4f4df"));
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
            case DASH -> "空格 ＋ "+DASH_KEYS.get(dashTarget)+"   "+(dashTarget+1)+"/"+DASH_TARGETS.size();
            case BLOCK -> respondNow ? "按住右键" : atPad(feet) ? "瞄准靶口 →" : "格挡站位";
            case PARRY -> respondNow ? "准备点右键" : "弹反练习";
            case CHEST, EXIT -> "E";
            default -> "";
        };
        marker.setText(key);
        marker.setLayoutX(target.getX());
        int lift=step==Step.DASH ? 26 : step==Step.BLOCK || step==Step.PARRY ? 69 : 44;
        marker.setLayoutY(target.getY()-lift);
        marker.setStyle(respondNow ? "-fx-background-color: #ffe29a; -fx-text-fill: #22251f; -fx-padding: 1 5;"
                : "-fx-background-color: #26372e; -fx-text-fill: #fff1c7; -fx-padding: 1 5;");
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
