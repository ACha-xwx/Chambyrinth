package com.chambyrinth;

import com.chambyrinth.WorkshopTraining.Focus;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.ArrayList;
import java.util.List;

import static com.chambyrinth.WorkshopFramePainter.fillOctagon;

/**
 * Full-screen tutorial spotlight that dims the rest of the viewport while keeping
 * the referenced HUD instrument(s) and the workshop master card brightly lit,
 * framed with an animated pixel highlight box and a concise structured callout.
 */
final class TrainingSpotlightOverlay extends Pane {
    private static final Color INK = Color.web("#050A14");
    private static final Color LINING = Color.web("#0A141F", .96);
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color MINT = Color.web("#69ED98");
    private static final Color ROSE = Color.web("#FF9CA8");
    private static final Color WHITE = Color.web("#F4FCFF");
    private static final Color BODY = Color.web("#E2EEF8");
    private static final Color RULE = Color.web("#263E52");
    private static final Color FOOTER_BG = Color.web("#112636");

    private static final double DIM_ALPHA = 0.72;
    private static final double FADE_IN_RATE = 6.0;
    private static final double FADE_OUT_RATE = 5.5;

    record HighlightBox(double x, double y, double w, double h, Color accent) {}
    private record LineSpec(String text, Color color, int size) {}
    private record Spec(List<HighlightBox> targets, double cardX, double cardY, double cardW,
                        double arrowY, Color accent, String title, List<LineSpec> lines, String footer) {}

    private final int screenWidth, screenHeight;
    private final String fontName;
    private final Canvas veil;
    private final Pane calloutCard = new Pane();
    private final Canvas cardChrome = new Canvas(460, 280);
    private final Label titleLabel = new Label();
    private final Label footerLabel = new Label();
    private final VBox linesBox = new VBox(5);

    private Focus activeFocus = Focus.NONE;
    private Focus renderedFocus = Focus.NONE;
    private Spec renderedSpec;
    private double clock;
    private double fade;
    private double lastMachineX = Double.NaN, lastMachineY = Double.NaN;

    TrainingSpotlightOverlay(String fontName, int screenWidth, int screenHeight) {
        this.fontName = fontName;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        setId("training-spotlight");
        setManaged(false);
        setMouseTransparent(true);
        resize(screenWidth, screenHeight);

        veil = new Canvas(screenWidth, screenHeight);
        veil.setManaged(false);
        veil.setMouseTransparent(true);
        veil.getGraphicsContext2D().setImageSmoothing(false);

        calloutCard.setId("training-spotlight-card");
        calloutCard.setManaged(false);
        calloutCard.setMouseTransparent(true);
        cardChrome.setManaged(false);
        cardChrome.setMouseTransparent(true);
        cardChrome.getGraphicsContext2D().setImageSmoothing(false);

        titleLabel.setManaged(false);
        titleLabel.setFont(new Font(fontName, 18));
        titleLabel.setWrapText(false);
        footerLabel.setManaged(false);
        footerLabel.setFont(new Font(fontName, 14));
        footerLabel.setTextFill(GOLD);
        footerLabel.setAlignment(Pos.CENTER);

        linesBox.setManaged(false);
        linesBox.setMouseTransparent(true);
        linesBox.setFillWidth(true);
        calloutCard.getChildren().addAll(cardChrome, titleLabel, linesBox, footerLabel);

        getChildren().addAll(veil, calloutCard);
        setVisible(false);
    }

    Focus activeFocus() { return activeFocus; }
    Focus renderedFocus() { return renderedFocus; }
    String calloutTitle() { return titleLabel.getText(); }

    void update(double dt, WorkshopTraining training, Point2D feet, ReflectShield shield,
                WeaponState weapons, InputRouter router, Point2D machineScreen, boolean visible) {
        if (!visible || training == null) {
            activeFocus = Focus.NONE;
            fade = 0;
            setVisible(false);
            return;
        }
        clock += Math.max(0, dt);
        Focus target = training.activeFocus(feet, shield, weapons);
        activeFocus = target;
        if (target != Focus.NONE) {
            boolean machineMoved = target == Focus.TICKET_MACHINE && machineScreen != null
                    && (Math.abs(machineScreen.getX() - lastMachineX) > 2
                    || Math.abs(machineScreen.getY() - lastMachineY) > 2);
            if (target != renderedFocus || machineMoved) {
                renderedFocus = target;
                if (machineScreen != null) {
                    lastMachineX = machineScreen.getX();
                    lastMachineY = machineScreen.getY();
                }
                renderedSpec = buildSpec(target, router == null ? new InputRouter(null) : router, machineScreen);
                rebuildCard(renderedSpec);
            }
            fade = Math.min(1.0, fade + Math.max(dt, 0.016) * FADE_IN_RATE);
        } else {
            fade = Math.max(0.0, fade - Math.max(dt, 0.016) * FADE_OUT_RATE);
            if (fade <= 0.001) {
                renderedFocus = Focus.NONE;
                renderedSpec = null;
                setVisible(false);
                return;
            }
        }
        setVisible(true);
        calloutCard.setOpacity(fade);
        drawVeil();
    }

    private Spec buildSpec(Focus focus, InputRouter router, Point2D machineScreen) {
        int lx = 16;
        int ly = screenHeight - 16 - CombatLoadoutHud.HEIGHT;
        String dashKey = router.keyLabel(InputRouter.Action.DASH);
        String swKey = router.keyLabel(InputRouter.Action.SWITCH_WEAPON);
        String interactKey = router.keyLabel(InputRouter.Action.INTERACT);
        String potionKey = router.keyLabel(InputRouter.Action.DRINK_POTION);
        String slotKey = router.keyLabel(InputRouter.Action.BATTLE_SLOT);
        double meterX = (screenWidth - 328) / 2.0;
        double meterY = screenHeight - 74;

        return switch (focus) {
            case WEAPON_SLOT -> new Spec(
                    List.of(new HighlightBox(lx - 2, ly + 214, 170, 104, GOLD)),
                    214, ly + 178, 356, ly + 264, GOLD,
                    "武器槽",
                    List.of(
                            new LineSpec("• 按 [" + swKey + "] 或 [1]/[2] 切手枪和霰弹枪", BODY, 15),
                            new LineSpec("• 手枪打中距稳，霰弹贴近伤害高", BODY, 15)
                    ),
                    "按 [" + swKey + "] 换上霰弹枪"
            );
            case TICKET_MACHINE -> {
                var boxes = new ArrayList<HighlightBox>();
                boxes.add(new HighlightBox(128, 110, 114, 44, CYAN));
                if (machineScreen != null) {
                    boxes.add(new HighlightBox(machineScreen.getX() - 74, machineScreen.getY() - 102, 148, 156, GOLD));
                }
                yield new Spec(
                        boxes,
                        266, 66, 368, 132, GOLD,
                        "改枪券与“转机”",
                        List.of(
                                new LineSpec("左上角是改枪券，投一张就能摇一次。", BODY, 15),
                                new LineSpec("三个相同图案连成一线，就能拿到配件。", BODY, 15)
                        ),
                        "走近改枪机按 [" + interactKey + "]"
                );
            }
            case FLAME_LINK -> new Spec(
                    List.of(new HighlightBox(lx, ly + 204, 196, 112, GOLD)),
                    224, ly + 101, 370, ly + 250, GOLD,
                    "同枪联动  ·  燃烧蜂群",
                    List.of(new LineSpec("「蜂群齐射」每枪多打出三枚蜂群弹。", BODY, 15),
                            new LineSpec("配上「空燃比」，枪管一热，蜂群弹就能点火。", GOLD, 15)),
                    "用手枪瞄准红心靶，按住左键"
            );
            case SWITCH_COMBO -> new Spec(
                    List.of(new HighlightBox(lx, ly + 204, 196, 118, GOLD)),
                    224, ly + 101, 376, ly + 270, GOLD,
                    "切枪连携技  ·  极速点射",
                    List.of(new LineSpec("先换回霰弹枪，靠近靶子再开火。", BODY, 15),
                            new LineSpec("等靶圈变绿，再切回手枪。", GOLD, 15)),
                    "按 [" + swKey + "] 换上霰弹枪"
            );
            case DASH_INVINCIBLE -> new Spec(
                    List.of(
                            new HighlightBox(lx + 80, ly + 142, 118, 44, CYAN),
                            new HighlightBox(meterX, meterY, 328, 54, CYAN)
                    ),
                    236, ly + 64, 442, ly + 164, CYAN,
                    dashKey + "冲刺（起手无敌）",
                    List.of(
                            new LineSpec("• 方向键加 [" + dashKey + "] 冲刺，起手 0.16 秒全身无敌", GOLD, 15),
                            new LineSpec("• 子弹、近战劈砍、地刺毒雾陷阱都能直接穿过，不掉血", BODY, 15),
                            new LineSpec("• 冷却 1.2 秒，下方冲刺条转满就能再冲", BODY, 15)
                    ),
                    "按住 [" + router.keyLabel(InputRouter.Action.MOVE_W) + "] + [" + dashKey + "] 冲向北边亮标"
            );
            case VITALS_FINITE -> new Spec(
                    List.of(new HighlightBox(14, 14, CombatVitalsHud.WIDTH + 4, CombatVitalsHud.HEIGHT + 2, ROSE)),
                    296, 78, 392, 86, ROSE,
                    "护盾与生命",
                    List.of(
                            new LineSpec("• 蓝色护盾先扛伤，脱战 5 秒自动回满", BODY, 15),
                            new LineSpec("• 护盾空了就会掉血，血空一样会倒", GOLD, 15),
                            new LineSpec("• 遇弹幕或被围时，按 [" + dashKey + "] 借冲刺无敌脱身", BODY, 15)
                    ),
                    "按 [" + interactKey + "] 开始实战"
            );
            case REFLECT_SHIELD -> new Spec(
                    List.of(
                            new HighlightBox(lx + 33, ly, 21, 194, CYAN),
                            new HighlightBox(lx + 84, ly + 91, 106, 26, CYAN),
                            new HighlightBox(meterX, meterY, 328, 54, CYAN)
                    ),
                    234, ly + 12, 448, ly + 104, CYAN,
                    "独立弹反盾条",
                    List.of(
                            new LineSpec("• 左侧这条浅蓝竖条是独立盾条，不耗枪能", GOLD, 15),
                            new LineSpec("• 按住 [右键] 举盾挡弹，耗尽破盾要等 7 秒冷却", BODY, 15),
                            new LineSpec("• 种弹贴脸时轻点 [右键] 完美弹反，反弹、回1盾、转机+10", BODY, 15)
                    ),
                    "站进亮框或按 [右键] 练盾"
            );
            case PARRY_TURNAROUND -> new Spec(
                    List.of(
                            new HighlightBox(lx + 56, ly, 20, 194, GOLD),
                            new HighlightBox(lx + 84, ly + 117, 106, 26, GOLD)
                    ),
                    234, ly + 36, 442, ly + 130, GOLD,
                    "转机槽 +10",
                    List.of(
                            new LineSpec("• 左侧亮起的是转机槽，刚才的完美弹反加了 10 点", GOLD, 15),
                            new LineSpec("• 每房靠完美弹反最多充能 2 次，同时回 1 点护盾", BODY, 15),
                            new LineSpec("• 攒满 100 就能摇战斗老虎机，下间补给站带你试", BODY, 15)
                    ),
                    "按 [" + interactKey + "] 进入弹反实战"
            );
            case POTION_BELT -> new Spec(
                    List.of(
                            new HighlightBox(lx - 2, ly + 306, 196, 50, MINT),
                            new HighlightBox(lx + 2, ly, 24, 200, GOLD)
                    ),
                    234, ly + 184, 384, ly + 328, MINT,
                    "腰带药水槽",
                    List.of(
                            new LineSpec("• 捡到的药水挂在左下角，按 [" + potionKey + "] 直接喝", BODY, 15),
                            new LineSpec("• 能量满时不浪费药，先朝空地开一枪再喝", BODY, 15)
                    ),
                    "开一枪后按 [" + potionKey + "] 喝药"
            );
            case TURNAROUND_SLOT -> new Spec(
                    List.of(
                            new HighlightBox(lx + 56, ly, 20, 194, GOLD),
                            new HighlightBox(lx + 84, ly + 117, 106, 26, GOLD)
                    ),
                    234, ly - 44, 448, ly + 130, GOLD,
                    "绝境转机槽",
                    List.of(
                            new LineSpec("【怎么攒满 100】", CYAN, 15),
                            new LineSpec("• 完美弹反 +10（每房最多 2 次）", BODY, 15),
                            new LineSpec("• 2血以下杀怪 +5，1血且0盾杀怪 +20", BODY, 15),
                            new LineSpec("• 5秒内用地图机关连杀 +10", BODY, 15),
                            new LineSpec("【满槽怎么用】", GOLD, 15),
                            new LineSpec("• 战斗中按 [" + slotKey + "] 摇战斗老虎机，剩 1 血时自动触发", BODY, 15),
                            new LineSpec("• 三连出强效，混搭也能清弹并回满护盾", BODY, 15)
                    ),
                    "已帮你灌满 100，按 [" + slotKey + "] 摇一把试试"
            );
            case NONE -> null;
        };
    }

    private void rebuildCard(Spec spec) {
        if (spec == null) return;
        double w = spec.cardW();
        double innerW = w - 32;
        titleLabel.setText(spec.title());
        titleLabel.setTextFill(spec.accent());
        titleLabel.setMinSize(innerW, 24);
        titleLabel.setPrefSize(innerW, 24);
        titleLabel.setMaxSize(innerW, 24);
        titleLabel.resizeRelocate(16, 12, innerW, 24);

        linesBox.getChildren().clear();
        double bodyHeight = 0;
        for (var line : spec.lines()) {
            var lbl = new Label(line.text());
            lbl.setFont(new Font(fontName, line.size()));
            lbl.setTextFill(line.color());
            lbl.setWrapText(true);
            lbl.setLineSpacing(3.0);
            lbl.setMinWidth(innerW);
            lbl.setPrefWidth(innerW);
            lbl.setMaxWidth(innerW);
            linesBox.getChildren().add(lbl);
            int charsPerLine = Math.max(12, (int) Math.floor(innerW / (line.size() * 0.94)));
            int rows = Math.max(1, (int) Math.ceil(displayUnits(line.text()) / charsPerLine));
            bodyHeight += rows * (line.size() + 6) + 5;
        }

        double footerInnerH = 26;
        double h = Math.ceil(54 + bodyHeight + 48);
        double cardY = Math.clamp(spec.cardY(), 16, screenHeight - h - 16);

        calloutCard.resizeRelocate(spec.cardX(), cardY, w, h);
        cardChrome.setWidth(w);
        cardChrome.setHeight(h);
        drawCardChrome(cardChrome.getGraphicsContext2D(), (int) w, (int) h, spec.accent());

        linesBox.resizeRelocate(16, 50, innerW, h - 98);
        footerLabel.setText(spec.footer());
        footerLabel.setMinSize(w - 36, footerInnerH);
        footerLabel.setPrefSize(w - 36, footerInnerH);
        footerLabel.setMaxSize(w - 36, footerInnerH);
        footerLabel.resizeRelocate(18, h - 38, w - 36, footerInnerH);
    }

    private static double displayUnits(String text) {
        double units = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            units += c <= 0x7F ? 0.56 : 1.0;
        }
        return units;
    }

    private void drawCardChrome(GraphicsContext g, int w, int h, Color accent) {
        g.clearRect(0, 0, w, h);
        fillOctagon(g, 0, 0, w, h, 8, INK);
        fillOctagon(g, 2, 2, w - 2, h - 2, 6, accent);
        fillOctagon(g, 4, 4, w - 4, h - 4, 6, LINING);
        for (int x : new int[]{14, w - 30}) {
            g.setFill(WHITE);
            g.fillRect(x, 2, 16, 2);
            g.setFill(BRASS);
            g.fillRect(x, h - 4, 16, 2);
        }
        g.setFill(RULE);
        g.fillRect(14, 42, w - 28, 2);
        g.setFill(accent);
        g.fillRect(14, 42, 56, 2);

        int footerTop = h - 40;
        fillOctagon(g, 12, footerTop, w - 12, h - 10, 4, RULE);
        fillOctagon(g, 14, footerTop + 2, w - 14, h - 12, 3, FOOTER_BG);
    }

    private void drawVeil() {
        var g = veil.getGraphicsContext2D();
        g.clearRect(0, 0, screenWidth, screenHeight);
        if (renderedSpec == null || fade <= 0.001) return;

        // Live aiming and projectile effects must remain legible during both trials.
        double dim = switch (renderedFocus) {
            case FLAME_LINK, SWITCH_COMBO -> .23;
            default -> DIM_ALPHA;
        };
        g.setFill(Color.rgb(4, 9, 18, dim * fade));
        g.fillRect(0, 0, screenWidth, screenHeight);

        // Keep the bottom-right Workshop Master dialogue panel 100% bright and readable.
        int mentorX = screenWidth - TrainingMentorPanel.WIDTH - 16;
        int mentorY = screenHeight - TrainingMentorPanel.HEIGHT - 16;
        g.clearRect(mentorX - 2, mentorY - 2, TrainingMentorPanel.WIDTH + 4, TrainingMentorPanel.HEIGHT + 4);

        // Punch crisp transparent windows over every spotlighted HUD target.
        for (var box : renderedSpec.targets()) {
            g.clearRect(Math.floor(box.x()), Math.floor(box.y()), Math.ceil(box.w()), Math.ceil(box.h()));
        }

        double pulse = 0.5 + 0.5 * Math.sin(clock * 6.0);
        int expand = (int) Math.round(pulse);

        // Subtle warm brass halo on the mentor box.
        g.setGlobalAlpha(0.75 * fade);
        g.setStroke(GOLD);
        g.setLineWidth(2);
        g.strokeRect(mentorX - 3, mentorY - 3, TrainingMentorPanel.WIDTH + 6, TrainingMentorPanel.HEIGHT + 6);

        // Animated pixel focus frames & corner brackets around each spotlighted HUD box.
        g.setGlobalAlpha(fade);
        for (var box : renderedSpec.targets()) {
            boolean nearMentor = box.x() + box.w() > mentorX - 16 && box.y() + box.h() > mentorY - 16;
            boolean tight = nearMentor || hasCloseNeighbor(box, renderedSpec.targets());
            drawFocusFrame(g, (int) Math.floor(box.x()), (int) Math.floor(box.y()),
                    (int) Math.ceil(box.w()), (int) Math.ceil(box.h()), box.accent(), tight ? 0 : expand, pulse, !tight);
        }

        // Crisp pixel connector arrow from the Callout Card left edge straight to the primary target.
        if (!renderedSpec.targets().isEmpty()) {
            var anchor = renderedSpec.targets().getFirst();
            // Prefer the right-most left-HUD box (e.g. status plaque) as arrow tip when multiple left boxes exist.
            for (var box : renderedSpec.targets()) {
                if (box.x() + box.w() < calloutCard.getLayoutX()
                        && box.x() + box.w() > anchor.x() + anchor.w()) {
                    anchor = box;
                }
            }
            double tipX = anchor.x() + anchor.w() + 4;
            double cardLeft = calloutCard.getLayoutX();
            if (cardLeft > tipX + 8) {
                double y = Math.clamp(renderedSpec.arrowY(),
                        calloutCard.getLayoutY() + 18,
                        calloutCard.getLayoutY() + calloutCard.getHeight() - 18);
                int ay = (int) Math.round(y);
                int x1 = (int) Math.round(tipX + 6);
                int x2 = (int) Math.round(cardLeft);
                g.setFill(INK);
                g.fillRect(x1, ay - 3, x2 - x1, 6);
                g.setFill(renderedSpec.accent());
                g.fillRect(x1, ay - 1, x2 - x1, 2);
                // Left-pointing chevron head touching the focus box.
                for (int i = 0; i < 6; i++) {
                    int px = (int) Math.round(tipX) + i;
                    g.setFill(INK);
                    g.fillRect(px - 1, ay - i - 2, 3, i * 2 + 4);
                    g.setFill(i < 2 ? WHITE : renderedSpec.accent());
                    g.fillRect(px, ay - i, 2, Math.max(2, i * 2));
                }
            }
        }
        g.setGlobalAlpha(1);
    }

    private static boolean hasCloseNeighbor(HighlightBox box, List<HighlightBox> all) {
        for (var other : all) {
            if (other == box) continue;
            double gapX = Math.max(0, Math.max(other.x() - (box.x() + box.w()), box.x() - (other.x() + other.w())));
            double gapY = Math.max(0, Math.max(other.y() - (box.y() + box.h()), box.y() - (other.y() + other.h())));
            if (gapX < 14 && gapY < 14) return true;
        }
        return false;
    }

    private static void drawFocusFrame(GraphicsContext g, int x, int y, int w, int h,
                                       Color accent, int expand, double pulse, boolean outerBrackets) {
        // Inner snug rim
        g.setFill(INK);
        g.fillRect(x - 3, y - 3, w + 6, 2);
        g.fillRect(x - 3, y + h + 1, w + 6, 2);
        g.fillRect(x - 3, y - 1, 2, h + 2);
        g.fillRect(x + w + 1, y - 1, 2, h + 2);

        Color rim = accent.interpolate(WHITE, 0.25 + 0.45 * pulse);
        g.setFill(rim);
        g.fillRect(x - 2, y - 2, w + 4, 2);
        g.fillRect(x - 2, y + h, w + 4, 2);
        g.fillRect(x - 2, y, 2, h);
        g.fillRect(x + w, y, 2, h);

        if (!outerBrackets) {
            // Crisp corner jewels directly on the rim when adjacent HUD cutouts sit close together
            g.setFill(WHITE);
            g.fillRect(x - 2, y - 2, 4, 2);
            g.fillRect(x - 2, y - 2, 2, 4);
            g.fillRect(x + w - 2, y - 2, 4, 2);
            g.fillRect(x + w, y - 2, 2, 4);
            g.fillRect(x - 2, y + h, 4, 2);
            g.fillRect(x - 2, y + h - 2, 2, 4);
            g.fillRect(x + w - 2, y + h, 4, 2);
            g.fillRect(x + w, y + h - 2, 2, 4);
            return;
        }

        // Breathing L-shaped corner brackets outside the frame
        int bx = x - 5 - expand;
        int by = y - 5 - expand;
        int bw = w + 10 + expand * 2;
        int bh = h + 10 + expand * 2;
        int arm = Math.min(10, Math.max(6, Math.min(w, h) / 3));
        drawCornerBracket(g, bx, by, 1, 1, arm, rim);
        drawCornerBracket(g, bx + bw, by, -1, 1, arm, rim);
        drawCornerBracket(g, bx, by + bh, 1, -1, arm, rim);
        drawCornerBracket(g, bx + bw, by + bh, -1, -1, arm, rim);
    }

    private static void drawCornerBracket(GraphicsContext g, int cx, int cy, int dx, int dy, int arm, Color color) {
        int hx = dx > 0 ? cx : cx - arm;
        int hy = dy > 0 ? cy : cy - 2;
        int vx = dx > 0 ? cx : cx - 2;
        int vy = dy > 0 ? cy : cy - arm;
        g.setFill(INK);
        g.fillRect(hx - 1, hy - 1, arm + 2, 4);
        g.fillRect(vx - 1, vy - 1, 4, arm + 2);
        g.setFill(color);
        g.fillRect(hx, hy, arm, 2);
        g.fillRect(vx, vy, 2, arm);
    }
}
