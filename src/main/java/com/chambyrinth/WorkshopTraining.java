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
import java.util.EnumSet;
import java.util.List;

import static com.chambyrinth.GuidePrompts.*;

/** The practice yard uses campaign movement, projectile, shield and enemy rules. */
final class WorkshopTraining {
    enum Step { WALK, CRATE, SWITCH_WEAPON, MACHINE, DASH, MELEE_READY, MELEE,
        BLOCK, PARRY, RANGED, PASSAGE, CHEST, SUPPLY, EXIT }

    enum Focus {
        NONE,
        WEAPON_SLOT,
        TICKET_MACHINE,
        FLAME_LINK,
        SWITCH_COMBO,
        DASH_INVINCIBLE,
        VITALS_FINITE,
        REFLECT_SHIELD,
        PARRY_TURNAROUND,
        POTION_BELT,
        TURNAROUND_SLOT
    }

    enum Area {
        RANGE("移动射击场", Step.WALK, 28, 16), MACHINE("改枪间", Step.MACHINE, 22, 14),
        MELEE("机动拉扯场", Step.DASH, 28, 18), SHIELD("试盾场", Step.BLOCK, 22, 14),
        SUPPLIES("补给站", Step.CHEST, 22, 14);

        final String title;
        final Step firstStep;
        final RoomNode room;

        Area(String title, Step firstStep, int widthTiles, int heightTiles) {
            this.title=title;
            this.firstStep=firstStep;
            var doors=new EnumMap<DoorSide,Integer>(DoorSide.class);
            if (firstStep!=Step.CHEST) doors.put(DoorSide.EAST,-3-ordinal());
            room=new RoomNode(-2-ordinal(),RoomKind.COMBAT,0,0,
                    new RoomTemplate("workshop-training-"+name(),RoomShape.RECTANGLE,widthTiles,heightTiles,List.of(),
                            new RoomTemplate.Point(-(widthTiles*8-29),0),List.of()),
                    doors);
        }

        int widthPx() { return room.template().widthTiles() * 16; }
        int heightPx() { return room.template().heightTiles() * 16; }
        int halfW() { return widthPx() / 2; }
        int halfH() { return heightPx() / 2; }
        Point2D eastDoor() { return new Point2D(halfW() - 18, 0); }

        Area next() { return values()[ordinal()+1]; }
    }

    static final Point2D EAST_DOOR=new Point2D(158,0);
    static final Point2D SHIELD_PASSAGE=new Point2D(158,22);
    static final Point2D MACHINE=new Point2D(0,0);
    static final Point2D PAD=new Point2D(-24,4), MUZZLE=new Point2D(122,-6);
    static final Point2D RANGE_SPAWN=new Point2D(-172,20);
    static final Point2D RANGE_STANCE=new Point2D(-72,20);
    static final List<SolidBounds> RANGE_CRATES=List.of(
            new SolidBounds(42,-71,21,19),
            new SolidBounds(98,-5,21,19),
            new SolidBounds(46,59,21,19));
    static final SolidBounds BOX=RANGE_CRATES.getFirst();
    static final Point2D CHEST=new Point2D(0,-6), EXIT=new Point2D(121,0);
    static final Point2D TARGET=new Point2D(132,4);
    static final SolidBounds TARGET_PLATE=new SolidBounds(118,-10,28,28);
    static final Point2D MELEE_START=new Point2D(-36,32);
    private static final List<Point2D> DASH_TARGETS=List.of(
            new Point2D(-36,-42),new Point2D(40,-42),new Point2D(40,32));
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
    final Canvas guides;
    private final String passageKey;
    private double guideClock;
    private Step paintedStep;
    private int paintedPhase, paintedTarget, paintedWindow, paintedCratesMask = -1;
    private Color paintedTone;
    private double countdown=.48;
    private double correctionTime;
    private String correction="";
    private String achievement="";
    private int dashTarget;
    private int rangeCratesRemaining = RANGE_CRATES.size();
    private final boolean[] rangeCrateCleared = new boolean[RANGE_CRATES.size()];
    private Point2D dashStart;
    private boolean armed, flying, respondNow;
    private boolean blocked;
    private boolean shotgunSelected;
    private AttachmentLesson attachments;
    private AttachmentLesson.Phase paintedLesson;
    private boolean targetCleared;
    private boolean parried;
    private boolean perfect;
    private boolean battleSlotTested;
    private Point2D dashMilestoneFx;
    private double enemyDistanceAtDash;
    private final EnumSet<Focus> dismissedFocus = EnumSet.noneOf(Focus.class);
    private boolean dashEvadedThisDash;

    WorkshopTraining(Area area, ImageView launcher, GrassBattle battle) {
        this(area,launcher,battle,new InputRouter(null));
    }

    WorkshopTraining(Area area, ImageView launcher, GrassBattle battle, InputRouter router) {
        this.area=area;
        this.router=router;
        this.step=area.firstStep;
        this.launcher=launcher;
        this.battle=battle;
        this.guides=new Canvas(area.widthPx(),area.heightPx());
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

    /** Paints handcrafted courtyard tracks, hearths and mentor lookout per training room. */
    static void decorateGround(Area area, Canvas ground) {
        var g = ground.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.save();
        int hw = area.halfW(), hh = area.halfH();
        g.translate(hw, hh);
        // Mentor's corner timber lookout deck in top-left of every training yard.
        paintTimberDeck(g, -hw + 10, -hh + 16, 48, 34);
        // Subtle brazier glow beside the master's lookout.
        g.setFill(Color.web("#f3b45b", .22));
        g.fillOval(-hw + 46, -hh + 20, 18, 14);
        g.setFill(Color.web("#2b231e"));
        g.fillRect(-hw + 52, -hh + 24, 6, 6);
        g.setFill(Color.web("#f59b42"));
        g.fillRect(-hw + 53, -hh + 25, 4, 3);
        g.setFill(Color.web("#ffe694"));
        g.fillRect(-hw + 54, -hh + 25, 2, 2);

        switch (area) {
            case RANGE -> {
                // Spacious movement-and-crosshair shooting range: stone stance strip, sightline arcs, timber crate pads.
                paintStoneStrip(g, -186, 10, 128, 20);
                paintDashStonePad(g, (int) RANGE_STANCE.getX(), (int) RANGE_STANCE.getY());
                g.setFill(Color.web("#d5c79e", .45));
                g.fillRect(-46, -86, 2, 178);
                for (int y = -76; y <= 84; y += 16) g.fillRect(-44, y, 4, 2);
                for (var box : RANGE_CRATES) {
                    int cx = (int) (box.x() + box.width() / 2.0), cy = (int) (box.y() + box.height() / 2.0);
                    paintTimberDeck(g, cx - 18, cy - 14, 36, 28);
                }
                paintTimberDeck(g, (int) TARGET.getX() - 22, (int) TARGET.getY() - 18, 44, 36);
                paintStoneStrip(g, 154, -10, 62, 20);
            }
            case MACHINE -> {
                g.setFill(Color.web("#202826", .42));
                g.fillOval(-74, -56, 148, 112);
                g.setFill(Color.web("#585a50"));
                g.fillOval(-68, -50, 136, 100);
                g.setFill(Color.web("#777565"));
                g.fillOval(-62, -45, 124, 90);
                g.setFill(Color.web("#72342c"));
                g.fillRect(-44, -28, 88, 56);
                g.setFill(Color.web("#d4a44e"));
                g.fillRect(-42, -26, 84, 2);
                g.fillRect(-42, 24, 84, 2);
                g.fillRect(-42, -26, 2, 52);
                g.fillRect(40, -26, 2, 52);
                paintStoneStrip(g, -138, -10, 74, 20);
                paintStoneStrip(g, 64, -10, 92, 20);
            }
            case MELEE -> {
                // Spacious tactical kiting arena: clean cover footings + subtle worn dirt ring (no artificial trenches).
                paintStoneStrip(g, -152, -60, 60, 16);
                paintStoneStrip(g, -40, 74, 84, 16);
                paintStoneStrip(g, 104, -56, 60, 16);
                g.setStroke(Color.web("#b9a87c", .24));
                g.setLineWidth(14);
                g.strokeOval(-128, -94, 256, 196);
                g.setStroke(Color.web("#dfd2ab", .16));
                g.setLineWidth(2);
                g.strokeOval(-128, -94, 256, 196);
                for (Point2D pad : List.of(MELEE_START, DASH_TARGETS.get(0), DASH_TARGETS.get(1), DASH_TARGETS.get(2))) {
                    g.setFill(Color.web("#d8cca2", .20));
                    g.fillOval(pad.getX() - 16, pad.getY() - 10, 32, 20);
                }
            }
            case SHIELD -> {
                paintStoneStrip(g, -48, -18, 174, 34);
                paintDashStonePad(g, (int) PAD.getX(), (int) PAD.getY());
                g.setFill(Color.web("#d4a44e", .55));
                for (int x = 8; x <= 104; x += 24) g.fillRect(x, -16, 2, 30);
                paintTimberDeck(g, 114, -26, 44, 44);
            }
            case SUPPLIES -> {
                paintStoneStrip(g, -138, -12, 112, 24);
                g.setFill(Color.web("#233229", .42));
                g.fillOval(-36, -34, 72, 56);
                g.setFill(Color.web("#747161"));
                g.fillOval(-32, -30, 64, 48);
                g.setFill(Color.web("#928d79"));
                g.fillOval(-26, -25, 52, 38);
                paintStoneStrip(g, 32, -12, 70, 24);
                g.setFill(Color.web("#24525a", .55));
                g.fillOval(92, -28, 58, 56);
                g.setStroke(Color.web("#66d9d2", .72));
                g.setLineWidth(2);
                g.strokeOval(96, -24, 50, 48);
            }
        }
        g.restore();
    }

    private static void paintTimberDeck(GraphicsContext g, int x, int y, int w, int h) {
        g.setFill(Color.web("#1c241d", .45));
        g.fillRect(x - 2, y + 2, w + 4, h + 2);
        g.setFill(Color.web("#3b2a1f"));
        g.fillRect(x, y, w, h);
        g.setFill(Color.web("#76583e"));
        g.fillRect(x + 2, y + 2, w - 4, h - 4);
        g.setFill(Color.web("#583f2c"));
        for (int py = y + 7; py < y + h - 3; py += 6) g.fillRect(x + 2, py, w - 4, 1);
        g.setFill(Color.web("#9c7a56", .65));
        g.fillRect(x + 2, y + 2, w - 4, 2);
    }

    private static void paintStoneStrip(GraphicsContext g, int x, int y, int w, int h) {
        g.setFill(Color.web("#253127", .36));
        g.fillRect(x - 2, y - 1, w + 4, h + 3);
        g.setFill(Color.web("#6e6c5c", .85));
        g.fillRect(x, y, w, h);
        g.setFill(Color.web("#8a8673", .78));
        for (int sx = x + 2; sx < x + w - 4; sx += 16) {
            int sw = Math.min(14, x + w - sx - 2);
            g.fillRect(sx, y + 2, sw, h - 4);
            g.setFill(Color.web("#4c4c40", .65));
            g.fillRect(sx + sw, y + 1, 2, h - 2);
            g.setFill(Color.web("#8a8673", .78));
        }
    }

    private static void paintDashStonePad(GraphicsContext g, int cx, int cy) {
        g.setFill(Color.web("#233029", .48));
        g.fillRect(cx - 21, cy - 13, 42, 26);
        g.setFill(Color.web("#6b6a5b"));
        g.fillRect(cx - 19, cy - 11, 38, 22);
        g.setFill(Color.web("#8e8a77"));
        g.fillRect(cx - 17, cy - 9, 34, 18);
        g.setFill(Color.web("#c7a663", .75));
        g.fillRect(cx - 17, cy - 9, 5, 2);
        g.fillRect(cx + 12, cy - 9, 5, 2);
        g.fillRect(cx - 17, cy + 7, 5, 2);
        g.fillRect(cx + 12, cy + 7, 5, 2);
    }

    private static void paintHurdleTrench(GraphicsContext g, int x, int y, int w, int h, boolean horizontal) {
        // Shallow visual water/mud obstacle ditch framed by timber curb beams — clearly shows why you dash over!
        g.setFill(Color.web("#2a221c"));
        g.fillRect(x, y, w, h);
        g.setFill(Color.web("#22494d"));
        g.fillRect(x + 2, y + 2, w - 4, h - 4);
        g.setFill(Color.web("#17363c"));
        g.fillRect(x + 4, y + 4, w - 8, h - 8);
        // Subtle water ripple highlights inside ditch
        g.setFill(Color.web("#7ec6c4", .35));
        if (horizontal) {
            for (int rx = x + 6; rx < x + w - 10; rx += 12) g.fillRect(rx, y + h / 2 - 1, 6, 2);
            // Timber curb beams on top & bottom lips
            g.setFill(Color.web("#8c6846"));
            g.fillRect(x, y, w, 3);
            g.fillRect(x, y + h - 3, w, 3);
            g.setFill(Color.web("#b48c60"));
            g.fillRect(x + 1, y, w - 2, 1);
            g.fillRect(x + 1, y + h - 3, w - 2, 1);
        } else {
            for (int ry = y + 6; ry < y + h - 10; ry += 10) g.fillRect(x + w / 2 - 2, ry, 4, 2);
            g.setFill(Color.web("#8c6846"));
            g.fillRect(x, y, 3, h);
            g.fillRect(x + w - 3, y, 3, h);
            g.setFill(Color.web("#b48c60"));
            g.fillRect(x, y + 1, 1, h - 2);
            g.fillRect(x + w - 3, y + 1, 1, h - 2);
        }
    }

    /** Returns true once all three pistol crosshair targets are shattered, unlocking the shotgun. */
    boolean rangeCrateBroken(int index) {
        if (index < 0 || index >= rangeCrateCleared.length || rangeCrateCleared[index]) return false;
        rangeCrateCleared[index] = true;
        rangeCratesRemaining--;
        if (rangeCratesRemaining <= 0) {
            boxBroken();
            return true;
        }
        if (step == Step.WALK) step = Step.CRATE;
        achievement = "手枪命中 " + (RANGE_CRATES.size() - rangeCratesRemaining) + "/" + RANGE_CRATES.size();
        return false;
    }

    int rangeCratesRemaining() { return rangeCratesRemaining; }

    void boxBroken() {
        if (step==Step.WALK || step==Step.CRATE) {
            next(Step.SWITCH_WEAPON);
            achievement = "获得霰弹枪";
        }
    }

    void weaponEquipped(WeaponState.Profile profile) {
        if (step!=Step.SWITCH_WEAPON) return;
        shotgunSelected=profile==WeaponState.Profile.SHOTGUN;
        if (shotgunSelected) dismissedFocus.add(Focus.WEAPON_SLOT);
        correctionTime=0;
    }

    void machineOpened() {
        dismissedFocus.add(Focus.TICKET_MACHINE);
    }

    boolean startAttachmentPractice(WeaponState guns, SlotMachine machine) {
        if (step != Step.MACHINE || attachments != null || !AttachmentLesson.assembled(guns, machine.lessonRecipe())) return false;
        attachments = new AttachmentLesson(guns, machine);
        return true;
    }

    boolean linkActivated(ModLink link) {
        if (step != Step.MACHINE || attachments == null || !attachments.activated(link)) return false;
        GameSound.PICKUP.play();
        feedback("点着了！再领一张券");
        return true;
    }

    void automaticFired(SwitchCombo.Move move, ShotSpec shot) {
        if (step != Step.MACHINE || attachments == null || move.skill() != SwitchCombo.Skill.BURST) return;
        if (attachments.completed(move, shot)) passage("极速点射  ·  万花筒");
        else if (shot.extras().prisms() == 0) feedback("切早了，换回霰弹枪再试");
    }

    void dismissFocus(Focus focus) {
        if (focus != null && focus != Focus.NONE) dismissedFocus.add(focus);
    }

    Focus activeFocus(Point2D feet, ReflectShield shield, WeaponState weapons) {
        return switch (step) {
            case SWITCH_WEAPON -> !shotgunSelected && !dismissedFocus.contains(Focus.WEAPON_SLOT)
                    ? Focus.WEAPON_SLOT : Focus.NONE;
            case MACHINE -> {
                if (attachments != null) {
                    yield switch (attachments.phase(feet)) {
                        case EQUIP_PISTOL, HEAT -> Focus.FLAME_LINK;
                        case SHOTGUN -> Focus.SWITCH_COMBO;
                        default -> Focus.NONE;
                    };
                }
                if (dismissedFocus.contains(Focus.TICKET_MACHINE)) yield Focus.NONE;
                if (guideClock > 0.65 && feet != null && feet.distance(MACHINE) <= 68) {
                    dismissedFocus.add(Focus.TICKET_MACHINE);
                    yield Focus.NONE;
                }
                yield Focus.TICKET_MACHINE;
            }
            case DASH -> dashTarget == 0 && !dismissedFocus.contains(Focus.DASH_INVINCIBLE)
                    ? Focus.DASH_INVINCIBLE : Focus.NONE;
            case MELEE_READY -> !dismissedFocus.contains(Focus.VITALS_FINITE)
                    ? Focus.VITALS_FINITE : Focus.NONE;
            case BLOCK -> {
                if (dismissedFocus.contains(Focus.REFLECT_SHIELD)) yield Focus.NONE;
                if ((feet != null && atPad(feet)) || (shield != null && shield.raised())) {
                    dismissedFocus.add(Focus.REFLECT_SHIELD);
                    yield Focus.NONE;
                }
                yield Focus.REFLECT_SHIELD;
            }
            case PARRY -> {
                if (!perfect || dismissedFocus.contains(Focus.PARRY_TURNAROUND)) yield Focus.NONE;
                if (feet != null && feet.distance(PAD) > 28) {
                    dismissedFocus.add(Focus.PARRY_TURNAROUND);
                    yield Focus.NONE;
                }
                yield Focus.PARRY_TURNAROUND;
            }
            case SUPPLY -> {
                if (dismissedFocus.contains(Focus.POTION_BELT)) yield Focus.NONE;
                if (weapons != null && weapons.remainingEnergy() < weapons.capacity() - 1e-6) {
                    dismissedFocus.add(Focus.POTION_BELT);
                    yield Focus.NONE;
                }
                yield Focus.POTION_BELT;
            }
            case EXIT -> !battleSlotTested && !dismissedFocus.contains(Focus.TURNAROUND_SLOT)
                    ? Focus.TURNAROUND_SLOT : Focus.NONE;
            default -> Focus.NONE;
        };
    }

    boolean targetHit(WeaponState.Profile profile) {
        if (step!=Step.SWITCH_WEAPON) return false;
        if (profile!=WeaponState.Profile.SHOTGUN) {
            feedback("按 " + router.keyLabel(InputRouter.Action.SWITCH_WEAPON) + " 换霰弹枪再试");
            return false;
        }
        targetCleared=true;
        passage("射击训练通过");
        return true;
    }

    void potionDrunk() {
        if (step!=Step.SUPPLY) return;
        dismissedFocus.add(Focus.POTION_BELT);
        next(Step.EXIT);
        achievement="能量已恢复";
    }

    void potionStillFull() {
        feedback("能量已满，朝空地开一枪");
    }

    boolean allowsBattleSlot() {
        return area == Area.SUPPLIES && step == Step.EXIT;
    }

    void battleSlotTried() {
        if (area == Area.SUPPLIES && step == Step.EXIT) {
            battleSlotTested = true;
            dismissedFocus.add(Focus.TURNAROUND_SLOT);
            achievement = "转机已发动";
        }
    }

    boolean battleSlotTested() { return battleSlotTested; }

    Point2D consumeDashMilestone() {
        var point = dashMilestoneFx;
        dashMilestoneFx = null;
        return point;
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
            dismissedFocus.add(Focus.VITALS_FINITE);
            next(Step.MELEE);
            // Larger mixed kiting encounter: 3 fast melee scouts + 2 ranged Red Buds to practice cover & dashing.
            battle.startTrainingFight(area.room.id(),EnemyKind.SCOUT,
                    List.of(new Point2D(-160,-96),new Point2D(162,-92),new Point2D(156,94)),
                    feet,10);
            for (Point2D site : List.of(new Point2D(-154,92), new Point2D(168,4))) {
                var bud = new GrassEnemy(EnemyKind.RED_BUD, false, site);
                bud.hp = 8;
                battle.addTrainingEnemy(area.room.id(), bud, feet);
            }
        } else {
            dismissedFocus.add(Focus.PARRY_TURNAROUND);
            next(Step.RANGED);
            // One returned seed is enough to clear the introductory fight.
            battle.startTrainingFight(area.room.id(),EnemyKind.RED_BUD,
                    List.of(new Point2D(98,4)),feet,EnemyKind.RED_BUD.damage(false));
        }
    }

    void fightCleared() {
        passage(area==Area.MELEE ? "拉扯实战通过" : "弹反实战通过");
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
        if (step==Step.MELEE) feedback("按"+router.keyLabel(InputRouter.Action.DASH)+"冲刺起手无敌，可直穿弹幕与攻击！");
        else if (step==Step.RANGED) feedback("先瞄准吐籽花");
        else if (step==Step.BLOCK) {
            feedback("鼠标对准靶口");
        }
    }

    void dashEvaded() {
        if (dashEvadedThisDash) return;
        if (step == Step.MELEE || step == Step.RANGED || step == Step.BLOCK || step == Step.PARRY) {
            dashEvadedThisDash = true;
            achievement = "冲刺无敌闪避！";
        }
    }

    private void feedback(String text) {
        correction=text;
        correctionTime=2.8;
    }

    void dashStarted(Point2D feet) {
        dashEvadedThisDash = false;
        dismissedFocus.add(Focus.DASH_INVINCIBLE);
        if (step==Step.DASH || step==Step.MELEE) dashStart=feet;
        if (step==Step.MELEE) enemyDistanceAtDash=nearestEnemy(feet);
    }

    private double nearestEnemy(Point2D feet) {
        return battle.enemyFeet().stream().mapToDouble(feet::distance).min().orElse(0);
    }

    void update(double dt, Point2D feet, boolean dashing, ReflectShield shield) {
        guideClock += dt;
        if (step == Step.MACHINE && attachments != null && attachments.holdChargedBurst()) {
            GameSound.PICKUP.play();
            feedback("棱镜已就绪！");
        }
        correctionTime=Math.max(0,correctionTime-dt);
        if (step==Step.WALK && feet.distance(RANGE_STANCE)<34) {
            step=Step.CRATE;
            GameSound.PICKUP.play();
            achievement="移动到位";
        }
        if (step==Step.DASH) {
            if (dashStart!=null && feet.distance(DASH_TARGETS.get(dashTarget))<=18 && feet.distance(dashStart)>=26) {
                dashStart=null;
                dashMilestoneFx = DASH_TARGETS.get(dashTarget);
                GameSound.PICKUP.play();
                if (++dashTarget==DASH_TARGETS.size()) {
                    next(Step.MELEE_READY);
                } else {
                    achievement = "第 " + dashTarget + " 段冲刺通过";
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
            case WALK -> router.movementKeys(" ")+"　走到靶位线";
            case CRATE -> "准心瞄准木箱开枪 (" + (RANGE_CRATES.size() - rangeCratesRemaining) + "/" + RANGE_CRATES.size() + ")";
            case SWITCH_WEAPON -> shotgunSelected ? "瞄准靶箱，左键试射" : "按 "+router.keyLabel(InputRouter.Action.SWITCH_WEAPON)+" 换霰弹枪";
            case MACHINE -> attachments == null ? "在改枪机上装好两件配件"
                    : attachments.hint(feet, router.keyLabel(InputRouter.Action.SWITCH_WEAPON));
            case DASH -> "按" + router.keyLabel(InputRouter.Action.DASH) + "无敌冲刺，冲到亮标";
            case MELEE_READY -> "冲刺练习完成";
            case MELEE -> router.keyLabel(InputRouter.Action.DASH) + "冲刺无敌躲弹，清光怪物";
            case BLOCK -> atPad(feet) ? "种弹靠近时，按住右键" : "站进亮框，瞄准靶口";
            case PARRY -> {
                if (perfect) yield "完美弹反成功";
                yield atPad(feet) ? "种弹进金框，点右键" : "站进地上的白框";
            }
            case RANGED -> "种弹贴近时，点右键";
            case PASSAGE -> achievement;
            case EXIT -> !battleSlotTested
                    ? "按 " + router.keyLabel(InputRouter.Action.BATTLE_SLOT) + " 试摇绝境转机"
                    : achievement.isEmpty() ? "练习完成" : achievement;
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

    String mentorTopic(Point2D feet, ReflectShield shield) {
        return switch (step) {
            case WALK -> "移动热身";
            case CRATE -> "准心手枪 " + (RANGE_CRATES.size() - rangeCratesRemaining) + "/" + RANGE_CRATES.size();
            case SWITCH_WEAPON -> shotgunSelected ? "霰弹试射" : "双枪快切";
            case MACHINE -> attachments == null ? "工坊改枪机" : attachments.topic(feet);
            case DASH -> "冲刺无敌 " + (dashTarget + 1) + "/3";
            case MELEE_READY -> "血盾与实战";
            case MELEE -> "冲刺无敌躲弹";
            case BLOCK -> "独立盾条";
            case PARRY -> parried ? "弹反实战" : "完美弹反";
            case RANGED -> "以弹反击";
            case CHEST -> "战利宝箱";
            case SUPPLY -> "腰带回能";
            case EXIT -> battleSlotTested ? "出师启程" : "绝境转机槽";
            case PASSAGE -> area.title + "通过";
        };
    }

    String mentorLine(Point2D feet, ReflectShield shield) {
        String move = router.movementKeys(" ");
        String sw = router.keyLabel(InputRouter.Action.SWITCH_WEAPON);
        String dashKey = router.keyLabel(InputRouter.Action.DASH);
        String interact = router.keyLabel(InputRouter.Action.INTERACT);
        String potion = router.keyLabel(InputRouter.Action.DRINK_POTION);
        String slotKey = router.keyLabel(InputRouter.Action.BATTLE_SLOT);
        return switch (step) {
            case WALK -> "先练移动，按 " + move + " 走到前头靶位线，顺手适应一下脚步节奏。";
            case CRATE -> "动鼠标把准心套到木箱上，点左键用手枪打碎。三个方向都打一遍，找准准心跟手的感觉（剩 "
                    + rangeCratesRemaining + " 个）。";
            case SWITCH_WEAPON -> shotgunSelected
                    ? "霰弹贴近才疼，把准心套上东边靶箱开枪。实战条件够了按 " + sw + " 快切还能出免费战技。"
                    : "三个箱子都碎了，霰弹枪归你。按 " + sw + " 换上试试——手枪中距离稳，霰弹近身扇面狠。";
            case MACHINE -> attachments == null
                    ? "走近老虎机，按 " + interact + " 打开。咱们先给手枪装两件配件。"
                    : attachments.line(feet, sw);
            case DASH -> switch (dashTarget) {
                case 0 -> "看左下和正下方的冲刺条。按住 " + router.keyLabel(DASH_KEYS.get(0)) + " 点 " + dashKey
                        + " 冲过去——起手 0.16 秒全身无敌，子弹、近战和地刺毒雾陷阱都能直接穿过，不掉血。";
                case 1 -> "等下方冲刺条转满，按 " + router.keyLabel(DASH_KEYS.get(1)) + " 加 " + dashKey
                        + " 横穿中场。起手瞬间无敌，被怪贴脸或踩陷阱直接穿过去。";
                default -> "最后一段，按 " + router.keyLabel(DASH_KEYS.get(2)) + " 加 " + dashKey
                        + " 拉回掩体旁。把冲刺无敌记牢，后面躲子弹、近战和陷阱全靠它。";
            };
            case MELEE_READY -> "看左上角的护盾和血量，挨打会扣盾，盾空就扣血。按 "
                    + interact + " 放怪，借石掩体和 " + dashKey + " 无敌冲刺边退边打。";
            case MELEE -> "别站着硬扛。按 " + dashKey + " 冲刺起手无敌，能直接穿过红芽子弹和斥候近身砍，绕石掩体边退边清。";
            case BLOCK -> atPad(feet)
                    ? "种弹飞来时按住右键挡住，盾条空了要等 7 秒恢复。"
                    : "看左侧亮起的浅蓝竖条，这是独立盾条，不耗枪能。站进地上亮框，瞄准靶口，按住右键接弹。";
            case PARRY -> {
                if (perfect)
                    yield "看左侧转机槽，刚才的完美弹反加了 10 点还回了盾。按 " + interact + " 放吐籽花练实战。";
                if (parried)
                    yield "弹反成了。按 " + interact + " 放吐籽花练实战，弹反后 " + CombatManual.SWITCH_SECONDS + " 秒内按 " + sw + " 还能接快切反击。";
                if (shield != null && shield.broken())
                    yield "盾碎了别急，等左侧盾条 7 秒恢复完再试。弹反轻点右键就行，别一直按着。";
                yield atPad(feet)
                        ? "光挡不够，等种弹进金框那一瞬轻点右键。完美弹反能高伤弹回，还给左侧转机槽 +10（每房最多 2 次）。"
                        : "站回地上亮框，看准金色窗口轻点右键，练一下完美弹反。";
            }
            case RANGED -> "盯着吐籽花的种弹，贴近时鼠标指着它轻点右键弹回去，一发就能放倒。";
            case CHEST -> "清完战斗房常掉宝箱。走近按 " + interact + " 打开，先拿瓶能量药放身上。";
            case SUPPLY -> "看左下角亮起的药水槽。能量满时不会浪费，先朝空地开一枪，再按 " + potion + " 喝药回能。";
            case EXIT -> battleSlotTested
                    ? "摇出三连有特殊效果，没凑齐也能清掉弹幕、回满护盾。去东边传送门按 " + interact + " 进 1-1，帮老麦找阿禾吧。"
                    : "战斗老虎机不用券。完美弹反、2血以下杀怪、机关连杀都能给转机槽充能。已经攒满 100 了，按 " + slotKey + " 摇一把！";
            case PASSAGE -> switch (area) {
                case RANGE -> "移动、准心和换枪都顺手了。进东门去改枪间，看看我那台“转机”。";
                case MACHINE -> "手枪自动连射是「极速点射」，多出的三束光是「万花筒」。实战中，霰弹枪近身命中后要在 " + CombatManual.SWITCH_SECONDS + " 秒内切枪。";
                case MELEE -> "躲弹和拉扯都稳了，群怪困不住你。进东门试盾场，教你举盾和弹反。";
                case SHIELD -> "弹反和转机充能都上手了。进最后一间补给站，试完绝境转机就能出发。";
                case SUPPLIES -> "收拾妥当就去东边传送门出发吧。";
            };
        };
    }

    private Point2D nextRangeCrateCenter() {
        for (int i = 0; i < RANGE_CRATES.size(); i++) {
            if (!rangeCrateCleared[i]) {
                var b = RANGE_CRATES.get(i);
                return new Point2D(b.x() + b.width() / 2.0, b.y() + b.height() / 2.0);
            }
        }
        return TARGET;
    }

    private int cratesMask() {
        int mask = 0;
        for (int i = 0; i < rangeCrateCleared.length; i++) if (!rangeCrateCleared[i]) mask |= 1 << i;
        return mask;
    }

    private Point2D attachmentTarget(Point2D feet) {
        return attachments == null || attachments.phase(feet) == AttachmentLesson.Phase.REFIT
                ? MACHINE : AttachmentLesson.TARGET;
    }

    void drawGuide(Point2D feet, DashState dash, Label marker) {
        Point2D target=switch(step) {
            case WALK -> RANGE_STANCE;
            case CRATE -> nextRangeCrateCenter();
            case SWITCH_WEAPON -> shotgunSelected ? TARGET : feet;
            case DASH -> DASH_TARGETS.get(dashTarget);
            case MELEE_READY -> feet;
            case PARRY -> readyForFight() ? feet : null;
            case MACHINE -> attachmentTarget(feet);
            case CHEST -> CHEST;
            case EXIT -> EXIT;
            case PASSAGE -> area==Area.SHIELD ? SHIELD_PASSAGE : area.eastDoor();
            default -> null;
        };
        drawGround(feet, dash, target);
        marker.setVisible(target!=null);
        if (target==null) return;
        String interact = "按 "+router.keyLabel(InputRouter.Action.INTERACT)+" ";
        String key=switch(step) {
            case WALK -> "靶位线";
            case CRATE -> "左键射击";
            case SWITCH_WEAPON -> shotgunSelected ? "左键射击" : "按 "+router.keyLabel(InputRouter.Action.SWITCH_WEAPON)+" 换枪";
            case DASH -> router.keyLabel(DASH_KEYS.get(dashTarget))+" ＋ "+router.keyLabel(InputRouter.Action.DASH)
                    +"   "+(dashTarget+1)+"/3";
            case MELEE_READY -> interact+"开始实战";
            case PARRY -> interact+"继续";
            case MACHINE -> {
                if (attachments == null) yield interact+"打开改枪机";
                yield switch (attachments.phase(feet)) {
                    case EQUIP_PISTOL, SHOTGUN, SWITCH -> "按 "+router.keyLabel(InputRouter.Action.SWITCH_WEAPON)+" 换枪";
                    case HEAT, CHARGE -> "按住左键";
                    case REFIT -> interact+"打开改枪机";
                    case CLOSE_IN -> "贴近靶子";
                };
            }
            case CHEST -> interact+"开宝箱";
            case EXIT -> interact+"进入 1-1";
            case PASSAGE -> passageKey;
            default -> "";
        };
        marker.setText(key);
        marker.setLayoutX(target.getX());
        int lift=switch (step) {
            case WALK -> 30;
            case DASH -> 26;
            case MELEE_READY, PARRY -> 52;
            case SWITCH_WEAPON -> shotgunSelected ? 48 : 44;
            case PASSAGE -> 27;
            case MACHINE -> target.equals(MACHINE) ? 74 : 44;
            default -> 44;
        };
        marker.setLayoutY(target.getY()-lift);
    }

    private void drawGround(Point2D feet, DashState dash, Point2D target) {
        int phase = switch (step) {
            case WALK, CRATE, SWITCH_WEAPON, MACHINE, DASH, PASSAGE, BLOCK, PARRY -> (int) (guideClock * 12) % 12;
            default -> 0;
        };
        if (step == Step.PARRY && perfect) phase = -1;
        int window = step == Step.PARRY && !perfect && atPad(feet) ? parryX(feet) : NO_WINDOW;
        Color tone = switch (step) {
            case DASH -> dash.cooldownRemaining() > 1e-9 ? DIM : CYAN;
            case BLOCK, PARRY -> respondNow ? GOLD : armed ? BRASS : SILVER;
            default -> null;
        };
        int mask = area == Area.RANGE ? cratesMask() : 0;
        var lesson = step == Step.MACHINE && attachments != null ? attachments.phase(feet) : null;
        if (step == paintedStep && phase == paintedPhase && dashTarget == paintedTarget
                && window == paintedWindow && tone == paintedTone && mask == paintedCratesMask
                && lesson == paintedLesson) return;
        paintedLesson = lesson;
        paintedStep = step;
        paintedPhase = phase;
        paintedTarget = dashTarget;
        paintedWindow = window;
        paintedTone = tone;
        paintedCratesMask = mask;

        var g = guides.getGraphicsContext2D();
        g.clearRect(0, 0, guides.getWidth(), guides.getHeight());
        g.save();
        g.translate(area.halfW(), area.halfH());
        switch (step) {
            case WALK -> {
                for (int i = 0; i < 4; i++) arrow(g, -148 + 18 * i, RANGE_STANCE.getY(), 1, 0, i, GOLD);
                drawPad(g, RANGE_STANCE, GOLD);
            }
            case CRATE -> {
                for (int i = 0; i < RANGE_CRATES.size(); i++) {
                    if (rangeCrateCleared[i]) continue;
                    var b = RANGE_CRATES.get(i);
                    drawAimReticle(g, b.x() + b.width() / 2.0, b.y() + b.height() / 2.0, GOLD);
                }
            }
            case SWITCH_WEAPON -> {
                if (shotgunSelected) drawAimReticle(g, TARGET.getX(), TARGET.getY(), CYAN);
            }
            case PASSAGE -> {
                double startX = area.halfW() - 84;
                for (int i = 0; i < 5; i++) arrow(g, startX + 16 * i, target.getY(), 1, 0, i, GREEN);
            }
            case MACHINE -> {
                if (target.equals(MACHINE)) break;
                drawAimReticle(g, target.getX(), target.getY(), lesson == AttachmentLesson.Phase.SWITCH ? GREEN : GOLD);
                if (lesson == AttachmentLesson.Phase.CLOSE_IN || lesson == AttachmentLesson.Phase.CHARGE)
                    drawPad(g, AttachmentLesson.STANCE, CYAN);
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

    private void drawAimReticle(GraphicsContext g, double cx, double cy, Color color) {
        double pulse = 1.5 * Math.sin(paintedPhase * Math.PI / 6);
        double r = 18 + pulse;
        g.save();
        g.setStroke(INK);
        g.setLineWidth(3);
        g.strokeOval(cx - r, cy - r * 0.72, r * 2, r * 1.44);
        g.setStroke(color);
        g.setLineWidth(1.5);
        g.strokeOval(cx - r, cy - r * 0.72, r * 2, r * 1.44);
        g.setFill(color);
        g.fillRect(cx - r - 4, cy - 1, 5, 2);
        g.fillRect(cx + r - 1, cy - 1, 5, 2);
        g.fillRect(cx - 1, cy - r * 0.72 - 4, 2, 5);
        g.fillRect(cx - 1, cy + r * 0.72 - 1, 2, 5);
        g.restore();
    }

    private void drawDash(GraphicsContext g, Point2D target, Color tone) {
        Point2D from = dashTarget == 0 ? MELEE_START : DASH_TARGETS.get(dashTarget - 1);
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
