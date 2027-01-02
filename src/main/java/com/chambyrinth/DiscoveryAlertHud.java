package com.chambyrinth;

import com.chambyrinth.GrassEnemy.EliteType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static com.chambyrinth.WorkshopFramePainter.fillOctagon;

/**
 * Kingdom Rush-inspired corner discovery badge dock.
 * New enemies, elites, bosses, firearms, and special props stack neatly as compact clickable
 * pixel-art medallions with a pulsing red-dot alert below the minimap; clicking any badge
 * opens the full pixel-framed detail popup.
 */
final class DiscoveryAlertHud extends Pane {
    static final int DOCK_WIDTH = 72;
    static final int BADGE_W = 68, BADGE_H = 76, BADGE_GAP = 8;
    static final int MAX_VISIBLE = 5;
    static final int TOP_Y = 184;
    private static final double SLIDE_IN = 0.24;
    private static final double SLIDE_OFFSET = 86;

    static final Set<RiverProp> SPECIAL_PROPS = Set.of(
            RiverProp.FLOUR, RiverProp.MUSHROOM, RiverProp.FIRE, RiverProp.POISON,
            RiverProp.BLADE, RiverProp.SPIKE, RiverProp.FERRY, RiverProp.SHUTTLE);

    enum Category {
        ENEMY("怪物图鉴", "怪物", "#D96852", "#FFB199", "#3B1B1B"),
        ELITE("精英图鉴", "精英", "#C88AF0", "#EAD0FF", "#281A38"),
        BOSS("首领图鉴", "首领", "#E8B648", "#FFF0A8", "#352614"),
        WEAPON("枪械图鉴", "枪械", "#4CCAE8", "#B4F7FF", "#142D3C"),
        PROP("道具图鉴", "场景道具", "#58C888", "#B8FAD0", "#163024");

        final String ribbon, shortTag, rim, bright, glow;
        Category(String ribbon, String shortTag, String rim, String bright, String glow) {
            this.ribbon = ribbon;
            this.shortTag = shortTag;
            this.rim = rim;
            this.bright = bright;
            this.glow = glow;
        }
    }

    record StatChip(String text, String dotColor) {}
    interface PortraitPainter { void draw(GraphicsContext g, int x, int y, int size); }
    record Card(Category category, String name, List<StatChip> stats, String summary, PortraitPainter painter) {}

    private static final Color INK = Color.web("#050A14");
    private static final Color LINING = Color.web("#0A141F", .95);
    private static final Color RIBBON_BG = Color.web("#0C1A28");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color HOVER_RIM = Color.web("#FFF0A8");
    private static final Color RED_DOT = Color.web("#E83B4B");
    private static final Color RED_HI = Color.web("#FFA6AF");
    private static final Color RED_BRIGHT = Color.web("#FF5968");

    private final String fontName;
    private final Font tagFont;
    private final EnemyArt enemyArt = new EnemyArt();
    private final Consumer<Card> onOpen;
    private final List<BadgeItem> items = new ArrayList<>();
    private final BadgeOverflow overflowBadge;
    private double clock;
    private int hoveredCount;

    DiscoveryAlertHud(String fontName, int screenWidth, int screenHeight) {
        this(fontName, screenWidth, screenHeight, ignored -> {});
    }

    DiscoveryAlertHud(String fontName, int screenWidth, int screenHeight, Consumer<Card> onOpen) {
        this.fontName = fontName;
        this.tagFont = new Font(fontName, 11);
        this.onOpen = onOpen == null ? ignored -> {} : onOpen;
        setId("discovery-alert-hud");
        setManaged(false);
        setPickOnBounds(false);
        int dockH = MAX_VISIBLE * (BADGE_H + BADGE_GAP) + 28;
        resizeRelocate(screenWidth - DOCK_WIDTH - 14, TOP_Y, DOCK_WIDTH, dockH);
        overflowBadge = new BadgeOverflow();
        overflowBadge.setVisible(false);
        getChildren().add(overflowBadge);
        setVisible(false);
    }

    void enqueueEnemy(EnemyKind kind) {
        var entry = MillStory.entry(kind);
        List<StatChip> stats = List.of(
                new StatChip("生命 " + kind.hp(false), "#FF7B8E"),
                new StatChip("攻击 " + kind.damage(false), "#FFB85C"),
                new StatChip(enemyRoleTag(kind), "#6BE4FF"));
        enqueue(new Card(Category.ENEMY, entry.name(), stats, enemyTrait(kind, entry.advice()),
                (g, x, y, size) -> BestiaryPanel.drawEnemy(g, enemyArt, kind, EliteType.NONE, x, y, size)));
    }

    void enqueueElite(EliteType type, EnemyKind baseKind) {
        var entry = MillStory.eliteEntry(type);
        List<StatChip> stats = List.of(
                new StatChip("生命 " + baseKind.hp(true), "#FF7B8E"),
                new StatChip("攻击 " + baseKind.damage(true), "#FFB85C"),
                new StatChip("精英", "#D39BFF"));
        enqueue(new Card(Category.ELITE, entry.name(), stats, entry.advice(),
                (g, x, y, size) -> BestiaryPanel.drawEnemy(g, enemyArt, baseKind, type, x, y, size)));
    }

    void enqueueBoss(boolean millBoss) {
        enqueueBoss(millBoss ? 4 : 5);
    }

    void enqueueBoss(int stage) {
        String name = switch (stage) {
            case 3 -> DealerBattle.NAME;
            case 4 -> MillBattle.NAME;
            default -> "失形之心";
        };
        List<StatChip> stats = switch (stage) {
            case 3 -> List.of(new StatChip("首领", "#FFE080"), new StatChip("打靶停轮", "#6BE4FF"));
            case 4 -> List.of(new StatChip("首领", "#FFE080"), new StatChip("弱点亮轴", "#6BE4FF"));
            default -> List.of(new StatChip("首领", "#FFE080"), new StatChip("三色形态", "#6BE4FF"));
        };
        String tip = switch (stage) {
            case 3 -> "打亮起的靶盘，让两个「故障」排在同一条线上。炸膛后打炉心，伤害翻倍。";
            case 4 -> "红圈重碾时躲开，优先打亮起的轮轴打断蓄力。";
            default -> "青影结冰、紫影留毒、金影起火，看色走位躲弹。";
        };
        enqueue(new Card(Category.BOSS, name, stats, tip,
                (g, x, y, size) -> BestiaryPanel.drawBoss(g, stage, x, y, size)));
    }

    void enqueueWeapon(WeaponState.Profile profile) {
        String dmg = profile.pellets > 1 ? profile.pellets + "×" + profile.damage : String.valueOf(profile.damage);
        String cost = profile.costQuarters % 4 == 0
                ? String.valueOf(profile.costQuarters / 4)
                : String.format(java.util.Locale.ROOT, "%.1f", profile.costQuarters / 4.0);
        int crit = (int) Math.round(profile.critChance * 100);
        List<StatChip> stats = List.of(
                new StatChip("伤害 " + dmg, "#FFB85C"),
                new StatChip("耗能 " + cost, "#6BE4FF"),
                new StatChip("暴击 " + crit + "%", "#FFE080"));
        enqueue(new Card(Category.WEAPON, profile.displayName, stats, WeaponGuidePanel.shortTrait(profile),
                (g, x, y, size) -> WeaponGuidePanel.drawWeapon(g, profile, x, y, size)));
    }

    void enqueueProp(RiverProp prop) {
        List<StatChip> stats = List.of(
                new StatChip(propTag(prop), "#6CE8A4"),
                new StatChip(propUsageTag(prop), "#FFE080"));
        enqueue(new Card(Category.PROP, prop.entry.name(), stats, propTrait(prop),
                (g, x, y, size) -> PropGuidePanel.drawItem(g, prop, x, y, size)));
    }

    void enqueue(Card card) {
        var item = new BadgeItem(card);
        items.add(item);
        getChildren().add(item);
        layoutBadges();
        setVisible(true);
    }

    boolean isHoveringBadge() {
        return isVisible() && hoveredCount > 0;
    }

    int unreadCount() {
        return items.size();
    }

    List<Card> unreadCards() {
        return items.stream().map(b -> b.card).toList();
    }

    Card pollNext() {
        if (items.isEmpty()) return null;
        BadgeItem first = items.removeFirst();
        if (first.hovered) hoveredCount = Math.max(0, hoveredCount - 1);
        getChildren().remove(first);
        layoutBadges();
        if (items.isEmpty()) setVisible(false);
        return first.card;
    }

    boolean openBadge(int index) {
        if (index < 0 || index >= items.size()) return false;
        openItem(items.get(index));
        return true;
    }

    private void openItem(BadgeItem item) {
        if (!items.remove(item)) return;
        if (item.hovered) hoveredCount = Math.max(0, hoveredCount - 1);
        getChildren().remove(item);
        layoutBadges();
        if (items.isEmpty()) setVisible(false);
        onOpen.accept(item.card);
    }

    void update(double dt, boolean visible) {
        if (!visible || items.isEmpty()) {
            setVisible(false);
            hoveredCount = 0;
            return;
        }
        setVisible(true);
        clock += dt;
        boolean pulseBright = Math.sin(clock * 5.2) > 0.15;
        int visibleCount = Math.min(items.size(), MAX_VISIBLE);
        for (int i = 0; i < visibleCount; i++) {
            items.get(i).tick(dt, pulseBright);
        }
    }

    private void layoutBadges() {
        int visibleCount = Math.min(items.size(), MAX_VISIBLE);
        for (int i = 0; i < items.size(); i++) {
            BadgeItem badge = items.get(i);
            boolean show = i < visibleCount;
            badge.setVisible(show);
            if (show) {
                badge.relocate(DOCK_WIDTH - BADGE_W, i * (BADGE_H + BADGE_GAP));
            }
        }
        int extra = items.size() - MAX_VISIBLE;
        if (extra > 0) {
            overflowBadge.setExtraCount(extra);
            overflowBadge.relocate(DOCK_WIDTH - BADGE_W, MAX_VISIBLE * (BADGE_H + BADGE_GAP));
            overflowBadge.setVisible(true);
        } else {
            overflowBadge.setVisible(false);
        }
    }

    /** Builds the centered pixel-framed detail modal shown when the player clicks a badge. */
    static OverlayPanel detailPanel(Card card, String fontName, int remainingUnread,
                                    Runnable openNext, Runnable close,
                                    java.util.function.BiFunction<String, Boolean, PauseButton> buttonFactory) {
        var panel = new OverlayPanel(card.category().ribbon, fontName, 560);
        Category cat = card.category();

        // Left portrait pedestal (96x96)
        var pedestal = new Canvas(96, 96);
        pedestal.setId("discovery-detail-portrait");
        pedestal.setMouseTransparent(true);
        var g = pedestal.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Color rim = Color.web(cat.rim);
        Color bright = Color.web(cat.bright);
        Color glow = Color.web(cat.glow);
        fillOctagon(g, 0, 0, 96, 96, 6, INK);
        fillOctagon(g, 2, 2, 94, 94, 4, rim);
        fillOctagon(g, 4, 4, 92, 92, 4, glow);
        g.setFill(bright);
        g.setGlobalAlpha(.18);
        g.fillOval(12, 12, 72, 72);
        g.setGlobalAlpha(1);
        g.fillRect(8, 8, 6, 2);
        g.fillRect(82, 8, 6, 2);
        g.fillRect(8, 86, 6, 2);
        g.fillRect(82, 86, 6, 2);
        card.painter().draw(g, 14, 14, 68);

        // Right info column: title + category tag, stat pills, full wrapped description
        var title = panel.leftLabel(card.name(), 20, "#FFE080");
        title.setId("discovery-detail-name");
        title.setMinWidth(Region.USE_PREF_SIZE);

        var catPill = detailPill(fontName, cat.shortTag, cat.bright, cat.glow, cat.rim, null);
        var head = new HBox(8, title, catPill);
        head.setAlignment(Pos.CENTER_LEFT);

        var statsRow = new HBox(6);
        statsRow.setId("discovery-detail-stats");
        statsRow.setAlignment(Pos.CENTER_LEFT);
        for (var chip : card.stats()) {
            statsRow.getChildren().add(detailPill(fontName, chip.text(), "#E8F2FA", "#0D1B2A", "#2B445E", chip.dotColor()));
        }

        var desc = panel.leftLabel(card.summary(), 15, "#E2EEF8");
        desc.setId("discovery-detail-summary");
        desc.setWrapText(true);
        desc.setLineSpacing(5);
        desc.setMaxWidth(Double.MAX_VALUE);

        var rightCol = new VBox(8, head, statsRow, desc);
        rightCol.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(rightCol, Priority.ALWAYS);

        var showcase = new HBox(16, pedestal, rightCol);
        showcase.setAlignment(Pos.CENTER_LEFT);
        panel.block(showcase, 126);

        if (remainingUnread > 0 && openNext != null) {
            panel.buttonRow(List.of(
                    buttonFactory.apply("下一条（余 " + remainingUnread + "）", false),
                    buttonFactory.apply("关闭", true)));
        } else {
            panel.button(buttonFactory.apply("关闭", true));
        }
        return panel;
    }

    private static HBox detailPill(String fontName, String text, String textColor,
                                   String bgHex, String borderHex, String dotHex) {
        var box = new HBox(5);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(2, 7, 2, 7));
        box.setStyle("-fx-background-color: " + bgHex + "; -fx-border-color: " + borderHex
                + "; -fx-border-width: 2; -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        if (dotHex != null) {
            var dot = new Canvas(5, 5);
            dot.setMouseTransparent(true);
            var dg = dot.getGraphicsContext2D();
            dg.setFill(Color.web(dotHex));
            dg.fillRect(0, 0, 5, 5);
            box.getChildren().add(dot);
        }
        var label = new Label(text);
        label.setFont(new Font(fontName, 12));
        label.setTextFill(Color.web(textColor));
        label.setMinWidth(Region.USE_PREF_SIZE);
        label.setMouseTransparent(true);
        box.getChildren().add(label);
        box.setMinWidth(Region.USE_PREF_SIZE);
        return box;
    }

    /** Single compact clickable badge: 62x62 pixel medallion + pulsing red "!" dot + pixel tag pill. */
    private final class BadgeItem extends Pane {
        final Card card;
        private final Canvas chrome = new Canvas(BADGE_W, BADGE_H);
        private final Label tag;
        private double slideAge;
        private boolean hovered;
        private boolean lastPulse;

        BadgeItem(Card card) {
            this.card = card;
            setId("discovery-badge-" + card.name());
            setManaged(false);
            setPrefSize(BADGE_W, BADGE_H);
            setCursor(Cursor.HAND);

            chrome.setMouseTransparent(true);
            chrome.getGraphicsContext2D().setImageSmoothing(false);

            tag = new Label("新图鉴");
            tag.setFont(tagFont);
            tag.setTextFill(GOLD);
            tag.setAlignment(Pos.CENTER);
            tag.setTextAlignment(TextAlignment.CENTER);
            tag.setPrefSize(BADGE_W - 4, 15);
            tag.setMaxSize(BADGE_W - 4, 15);
            tag.setMouseTransparent(true);
            tag.setStyle("-fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
            tag.relocate(2, 59);

            getChildren().addAll(chrome, tag);
            paint(false, true);
            setTranslateX(SLIDE_OFFSET);

            setOnMouseEntered(e -> {
                if (!hovered) {
                    hovered = true;
                    hoveredCount++;
                    tag.setText(shortTagName(card.name()));
                    tag.setTextFill(HOVER_RIM);
                    paint(true, lastPulse);
                }
            });
            setOnMouseExited(e -> {
                if (hovered) {
                    hovered = false;
                    hoveredCount = Math.max(0, hoveredCount - 1);
                    tag.setText("新图鉴");
                    tag.setTextFill(GOLD);
                    paint(false, lastPulse);
                }
            });
            addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    e.consume();
                    GameSound.MENU.play();
                    openItem(this);
                }
            });
        }

        void tick(double dt, boolean pulseBright) {
            if (slideAge < SLIDE_IN) {
                slideAge = Math.min(SLIDE_IN, slideAge + dt);
            }
            double rem = 1 - slideAge / SLIDE_IN;
            double slideX = SLIDE_OFFSET * rem * rem * rem;
            setTranslateX(slideX + (hovered ? -3 : 0));
            if (pulseBright != lastPulse) {
                lastPulse = pulseBright;
                paint(hovered, pulseBright);
            }
        }

        private void paint(boolean activeHover, boolean pulseBright) {
            Category cat = card.category();
            Color rim = activeHover ? HOVER_RIM : Color.web(cat.rim);
            Color bright = Color.web(cat.bright);
            Color glow = Color.web(cat.glow);

            var g = chrome.getGraphicsContext2D();
            g.clearRect(0, 0, BADGE_W, BADGE_H);

            // 1. Main pixel medallion (x=4..62, y=6..64 -> 58x58)
            fillOctagon(g, 4, 6, 62, 64, 6, INK);
            fillOctagon(g, 6, 8, 60, 62, 5, rim);
            fillOctagon(g, 8, 10, 58, 60, 4, LINING);
            fillOctagon(g, 10, 12, 56, 58, 3, glow);
            g.setFill(bright);
            g.setGlobalAlpha(activeHover ? .28 : .16);
            g.fillOval(14, 16, 38, 38);
            g.setGlobalAlpha(1);

            // Subtle corner rivets inside medallion
            g.setFill(activeHover ? HOVER_RIM : bright);
            g.fillRect(11, 13, 3, 2);
            g.fillRect(52, 13, 3, 2);
            g.fillRect(11, 55, 3, 2);
            g.fillRect(52, 55, 3, 2);

            // 2. Crisp pixel sprite centered inside medallion
            card.painter().draw(g, 13, 15, 40);

            // 3. Bottom pixel ribbon pill ("新图鉴" / hovered name)
            fillOctagon(g, 1, 57, BADGE_W - 1, BADGE_H, 3, INK);
            fillOctagon(g, 2, 58, BADGE_W - 2, BADGE_H - 1, 2, rim);
            fillOctagon(g, 3, 59, BADGE_W - 3, BADGE_H - 2, 1, RIBBON_BG);

            // 4. Top-right Kingdom Rush pulsing red dot with pixel "!" glyph
            int dx = 48, dy = 1;
            Color dotFill = pulseBright ? RED_BRIGHT : RED_DOT;
            fillOctagon(g, dx, dy, dx + 18, dy + 18, 5, INK);
            fillOctagon(g, dx + 2, dy + 2, dx + 16, dy + 16, 3, dotFill);
            // Specular highlight top-left
            g.setFill(RED_HI);
            g.fillRect(dx + 4, dy + 3, 3, 2);
            // Crisp pixel "!" inside dot
            g.setFill(Color.web("#FFF8F0"));
            g.fillRect(dx + 8, dy + 4, 2, 6);
            g.fillRect(dx + 8, dy + 12, 2, 2);
        }

        private static String shortTagName(String name) {
            return name.length() <= 4 ? name : name.substring(0, 4);
        }
    }

    /** Compact overflow pill shown below the 5th badge when > 5 unread discoveries are waiting. */
    private final class BadgeOverflow extends Pane {
        private final Canvas bg = new Canvas(BADGE_W, 22);
        private final Label text = new Label("");
        private boolean hovered;

        BadgeOverflow() {
            setId("discovery-badge-overflow");
            setManaged(false);
            setPrefSize(BADGE_W, 22);
            setCursor(Cursor.HAND);
            bg.setMouseTransparent(true);
            text.setFont(tagFont);
            text.setTextFill(GOLD);
            text.setAlignment(Pos.CENTER);
            text.setPrefSize(BADGE_W, 22);
            text.setMouseTransparent(true);
            getChildren().addAll(bg, text);
            drawBg(false);
            setOnMouseEntered(e -> {
                if (!hovered) { hovered = true; hoveredCount++; drawBg(true); }
            });
            setOnMouseExited(e -> {
                if (hovered) { hovered = false; hoveredCount = Math.max(0, hoveredCount - 1); drawBg(false); }
            });
            addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    e.consume();
                    GameSound.MENU.play();
                    if (!items.isEmpty()) openItem(items.getFirst());
                }
            });
        }

        void setExtraCount(int extra) {
            text.setText("+" + extra + " 待看");
        }

        private void drawBg(boolean active) {
            var g = bg.getGraphicsContext2D();
            g.clearRect(0, 0, BADGE_W, 22);
            fillOctagon(g, 1, 0, BADGE_W - 1, 22, 3, INK);
            fillOctagon(g, 2, 1, BADGE_W - 2, 21, 2, active ? HOVER_RIM : Color.web("#D6A03E"));
            fillOctagon(g, 3, 2, BADGE_W - 3, 20, 1, RIBBON_BG);
        }
    }

    private static String enemyRoleTag(EnemyKind kind) {
        return switch (kind) {
            case SCOUT -> "快近战";
            case RED_BUD -> "远程 2连发";
            case AXEMAN -> "远投斧";
            case BLUE_BUD -> "远程 冰冻";
            case GUARD -> "双连斩";
            case VIOLET_BUD -> "远程 留毒";
            case THORN_CANNON -> "重核炮";
            case SCAVENGER -> "偷宝怪";
            case BOAR -> "冲锋";
            case SHIELD_ORC -> "持木盾";
            case MOLE_GOBLIN -> "遁地突袭";
        };
    }

    private static String enemyTrait(EnemyKind kind, String fallback) {
        return switch (kind) {
            case SCOUT -> "移速快、紧贴追咬，边退边打或冲刺拉开。";
            case RED_BUD -> "连吐两颗种弹，挡完第一颗别急着收盾。";
            case AXEMAN -> "远距离掷飞斧，见它抬手立刻往侧面闪。";
            case BLUE_BUD -> "连吐三颗冰种能冻住人，绕掩体或冲刺躲开。";
            case GUARD -> "近身常连劈两刀，躲开第一刀别急着贴脸。";
            case VIOLET_BUD -> "四连种弹且死后留毒池，绕开或冲刺越过。";
            case THORN_CANNON -> "蓄力射高伤核弹，完美弹反能直接反杀。";
            case SCAVENGER -> "专偷地上金币与能量，吃饱钻地，趁早打爆。";
            case BOAR -> "蓄力沿尘道高速冲撞，引去撞墙或弹反破防。";
            case SHIELD_ORC -> "正面木盾挡普通弹，绕背双倍伤或狙击破盾。";
            case MOLE_GOBLIN -> "钻地到脚下冒土包预警，立刻移开并趁破土收掉。";
        };
    }

    private static String propTag(RiverProp prop) {
        return switch (prop) {
            case FLOUR -> "遮蔽视野";
            case MUSHROOM -> "连锁毒雾";
            case FIRE -> "范围爆破";
            case POISON -> "毒液陷阱";
            case BLADE -> "旋转刀片";
            case SPIKE -> "地面陷阱";
            case FERRY -> "拉杆渡船";
            case SHUTTLE -> "自动横移";
            default -> "地形掩体";
        };
    }

    private static String propUsageTag(RiverProp prop) {
        return switch (prop) {
            case FLOUR, MUSHROOM, FIRE, POISON -> "射击引爆";
            case BLADE -> "射击启动";
            case SPIKE -> "周期触发";
            case FERRY -> "按 E 交互";
            case SHUTTLE -> "自动往返";
            default -> "地形互动";
        };
    }

    private static String propTrait(RiverProp prop) {
        return switch (prop) {
            case FLOUR -> "打破扬起 5 秒粉雾，远程怪瞄不着你，近身仍需提防。";
            case MUSHROOM -> "打爆会连锁喷毒雾，等怪凑近再打，遇毒可空格冲刺越过。";
            case FIRE -> "等怪物靠近再打爆，能炸出大片高伤，自己站远些。";
            case POISON -> "打碎留毒池，把追兵引进毒里消耗，空格冲刺可免毒伤。";
            case BLADE -> "开枪拨动转轴扫击怪物，空格冲刺能无伤穿过刀片。";
            case SPIKE -> "把怪物引到地刺上，踩中前按空格冲刺可无敌躲过伤害。";
            case FERRY -> "岸边按 E 拉杆叫船，踏上甲板再按 E 开船过渠。";
            case SHUTTLE -> "自动往返对岸，等船靠岸直接走上甲板即可。";
            default -> prop.entry.advice().replace("\n", "");
        };
    }
}
