package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.animation.AnimationTimer;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;

/** V3 river briefing journal with living river atmosphere, milestone beacon, dossier card and animated pedestals. */
final class StoryPanel extends PauseSubmenu {
    private static final double ANIM_STEP_SECONDS = 0.08;
    private static final Color INK = Color.web("#050A14");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color GOLD_FLASH = Color.web("#FFF4C2");
    private static final Color GOLD_SPARK = Color.web("#FFF8D4");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color CYAN_CORE = Color.web("#E6FDFF");
    private static final Color MUTED_NODE = Color.web("#2C455F");
    private static final Color MUTED_LINK = Color.web("#2B435B");
    private static final Color MUTED_CORE = Color.web("#0C1824");
    private static final Color CAPTION_BLUE = Color.web("#9EC4DC");
    private static final Color WHITE = Color.web("#FFFFFF");
    private static final Color BOSS_SPARK = Color.web("#FF7890");
    private static final Color BOSS_EMBER = Color.web("#FF889C");

    private static final int[][] RIPPLES = {
            {54, 154, 22, 0}, {168, 168, 28, 1}, {292, 160, 20, 2}, {404, 174, 24, 3},
            {112, 188, 26, 4}, {246, 196, 30, 5}, {366, 190, 22, 6}, {444, 204, 18, 7}
    };
    private static final int[][] FIREFLIES = {{76, 98, 0}, {182, 74, 1}, {278, 112, 2}, {364, 82, 3}, {446, 118, 4}};

    private record SpecimenSlot(String name, FieldGuidePanel.Portrait portrait, boolean boss,
                                int x, int y, int w, int h, int plateY, int drawX, int drawY, int drawSize) {}

    private final int stage;
    private final VisualOptions visuals;
    private final Font milestoneFont;
    private final Canvas riverFxCanvas = new Canvas(512, 220);
    private final Canvas milestoneCanvas = new Canvas(172, 58);
    private final Canvas folioCanvas = new Canvas(520, 108);
    private final Canvas showcaseCanvas = new Canvas(400, 138);
    private final List<SpecimenSlot> slots = new ArrayList<>();
    private final AnimationTimer animTimer;
    private long lastNanos = -1;
    private double clock;
    private double lastPaintedClock = -1;

    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable guide, Runnable props) {
        this(font, stage, river, page, question, reply, depart, papers, count, () -> {}, guide, props, new InputRouter(null), null);
    }

    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable guide, Runnable props, InputRouter router) {
        this(font, stage, river, page, question, reply, depart, papers, count, () -> {}, guide, props, router, null);
    }

    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable guide, Runnable props,
               InputRouter router, VisualOptions visuals) {
        this(font, stage, river, page, question, reply, depart, papers, count, () -> {}, guide, props, router, visuals);
    }

    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable weapons, Runnable guide, Runnable props,
               InputRouter router, VisualOptions visuals) {
        super(1024, 594, 190, "运粮河图鉴   1-" + stage, font);
        this.stage = stage;
        this.visuals = visuals;
        this.milestoneFont = Font.font(font, 12);
        setId("river-briefing");
        g.setImageSmoothing(false);

        // Left-top river illustration plate with living water-ripple glints, river fireflies & brass brackets.
        recess(42, 62, 520, 296);
        g.drawImage(river, 46, 66, 512, 288);
        PauseFramePainter.drawCornerBrackets(g, 50, 70, 504, 280, BRASS);
        g.setFill(Color.rgb(6, 15, 28, .86));
        g.fillRect(46, 286, 512, 68);
        g.setFill(Color.web("#D6A03E", .52));
        g.fillRect(46, 286, 512, 2);
        riverFxCanvas.setMouseTransparent(true);
        place(riverFxCanvas, 46, 66, 512, 220);
        place(label(page.title(), 26, "#FFE080"), 62, 297, 316, 46);

        milestoneCanvas.setMouseTransparent(true);
        place(milestoneCanvas, 382, 291, 172, 58);

        // Left-mid archival journal folio box (switches bookmark tint cleanly between page 1 and page 2).
        folioCanvas.setMouseTransparent(true);
        place(folioCanvas, 42, 366, 520, 108);
        paintFolio(false);
        var narrative = text(page.story(), 16, "#E2EEF8", 60, 372, 482, 96, 5);

        // Right-top landmark, objective & route dossier card.
        section("航向 · " + page.landmark(), 582, 62, 400, "#FFE080");
        recess(582, 86, 400, 126);
        g.setFill(Color.web("#0D1926"));
        g.fillRect(586, 90, 392, 118);
        WorkshopFramePainter.drawDiamond(g, 599, 112, GOLD_HI);
        text(page.mission(), 17, "#FFF2CE", 612, 93, 360, 38, 4);
        g.setFill(Color.web("#1D3348"));
        g.fillRect(594, 136, 376, 2);
        drawWaypointChevron(595, 154);
        text(router.storyKeys(page.route()), 15, "#D8EAF8", 612, 140, 360, 66, 3);

        // Right-bottom living newcomer & boss specimen pedestals (static bays painted once on main frame).
        section("本关新遇", 582, 219, 400, "#58E6FF");
        var newcomers = GrassRoster.introduced(stage);
        var art = new EnemyArt();
        record RawSpec(String name, FieldGuidePanel.Portrait portrait, boolean boss) {}
        var raw = new ArrayList<RawSpec>();
        for (var kind : newcomers) {
            raw.add(new RawSpec(MillStory.entry(kind).name(),
                    BestiaryPanel.animatedEnemy(art, kind, GrassEnemy.EliteType.NONE), false));
        }
        boolean hasBoss = stage == 3 || stage == 4 || stage == 5;
        if (hasBoss) {
            String bossTitle = stage == 3 ? DealerBattle.NAME : stage == 4 ? MillBattle.NAME : SlimeIntroduction.NAME;
            raw.add(new RawSpec(bossTitle,
                    BestiaryPanel.animatedBoss(stage), true));
        }
        PauseFramePainter.drawTagPill(g, hasBoss ? "含首领" : raw.size() + " 种敌情", font, 982, 217,
                hasBoss ? Color.web("#2A121C") : Color.web("#102232"),
                hasBoss ? BRASS : Color.web("#3E6288"),
                hasBoss ? Color.web("#FF90A4") : Color.web("#9AD2F0"));

        buildAndPaintStaticSpecimens(raw.size(), i -> raw.get(i).name(), i -> raw.get(i).portrait(), i -> raw.get(i).boss());
        showcaseCanvas.setMouseTransparent(true);
        place(showcaseCanvas, 582, 248, 400, 138);

        place(action("枪械图鉴", Tier.BRASS, 124, weapons), 582, 394, 124, 48);
        place(action("怪物图鉴", Tier.BRASS, 124, guide), 720, 394, 124, 48);
        place(action("道具图鉴", Tier.BRASS, 124, props), 858, 394, 124, 48);

        // Bottom control bar + crisp pixel keycap cues with collision-safe width budgeting.
        rule(42, 482, 940);
        var go = action("出发", Tier.PRIMARY, 202, depart);
        go.setId("river-depart");
        place(go, 772, 513, 202, 48);

        var secondPage = new SimpleBooleanProperty(false);
        var turnPage = action("1/2  下一页", Tier.BRASS, 152, () -> secondPage.set(!secondPage.get()));
        secondPage.addListener((obs, old, second) -> {
            paintFolio(second);
            narrative.setText(second ? "「" + question + "」\n老麦：" + router.storyKeys(reply) : page.story());
            narrative.setTextFill(Color.web(second ? "#FFE6A8" : "#E2EEF8"));
            turnPage.setText(second ? "2/2  上一页" : "1/2  下一页");
            GameUi.reveal(narrative);
        });
        place(turnPage, 48, 513, 152, 48);

        var bag = action("纸条  " + count, Tier.STANDARD, 152, papers);
        bag.setDisable(count == 0);
        place(bag, 214, 513, 152, 48);

        drawFooterKeyCues(router.keyLabel(InputRouter.Action.STORY_JOURNAL));

        animTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos < 0) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min((now - lastNanos) / 1e9, 0.05);
                lastNanos = now;
                clock += dt;
                if (clock - lastPaintedClock >= ANIM_STEP_SECONDS) {
                    renderAt(clock);
                }
            }
        };
        bindAnimation(this, animTimer, () -> true, () -> lastNanos = -1, null);

        renderAt(0);
        focusArrows(true);
    }

    private void buildAndPaintStaticSpecimens(int count, java.util.function.IntFunction<String> names,
                                              java.util.function.IntFunction<FieldGuidePanel.Portrait> portraits,
                                              java.util.function.IntPredicate bosses) {
        if (count == 0) return;
        int gap = count <= 2 ? 20 : count == 3 ? 12 : 8;
        int w = count == 1 ? 186 : (((400 - (count - 1) * gap) / count) & ~1);
        int totalW = count * w + (count - 1) * gap;
        int startX = ((400 - totalW) / 2) & ~1;
        int h = 132;
        int y = 4;
        Font plateFont = Font.font(font, count >= 4 ? 12 : 14);

        for (int i = 0; i < count; i++) {
            boolean boss = bosses.test(i);
            int x = startX + i * (w + gap);
            int plateY = y + h - 28;
            int drawSize = Math.min(w - 22, 82);
            int dx = x + (w - drawSize) / 2;
            int dy = y + 8 + ((plateY - (y + 10)) - drawSize) / 2;
            slots.add(new SpecimenSlot(names.apply(i), portraits.apply(i), boss, x, y, w, h, plateY, dx, dy, drawSize));

            // Paint static bay frame, nameplate and boss crown once onto the parent canvas (zero per-frame RadialGradient GC).
            int gx = 582 + x, gy = 248 + y, gPlateY = 248 + plateY;
            Color rim = boss ? BRASS : Color.web("#365476");
            Color glow = boss ? Color.web("#E04E6C") : Color.web("#58AEE0");
            PauseFramePainter.drawPortraitBay(g, gx, gy, w, h, rim, glow, boss);

            g.setFill(INK);
            g.fillRect(gx + 4, gPlateY - 2, w - 8, 2);
            g.setFill(boss ? Color.web("#24121C", .92) : Color.web("#0B1724", .92));
            g.fillRect(gx + 4, gPlateY, w - 8, 24);
            g.setFill(boss ? Color.web("#D6A03E", .65) : Color.web("#2C4866", .75));
            g.fillRect(gx + 6, gPlateY, w - 12, 2);

            g.setFont(plateFont);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.setFill(INK);
            g.fillText(names.apply(i), gx + w / 2.0 + 1, gPlateY + 13, w - 14);
            g.setFill(boss ? GOLD_HI : Color.web("#E2EEF8"));
            g.fillText(names.apply(i), gx + w / 2.0, gPlateY + 12, w - 14);
        }
    }

    private void paintFolio(boolean second) {
        var fg = folioCanvas.getGraphicsContext2D();
        fg.setImageSmoothing(false);
        fg.clearRect(0, 0, 520, 108);
        PauseFramePainter.drawFolioPaper(fg, 0, 0, 520, 108,
                second ? Color.web("#FFCA74") : BRASS, true);
    }

    private void drawWaypointChevron(int x, int y) {
        g.setFill(INK);
        g.fillRect(x, y, 8, 10);
        g.setFill(CYAN);
        g.fillRect(x, y + 1, 2, 2);
        g.fillRect(x + 2, y + 3, 2, 4);
        g.fillRect(x + 4, y + 4, 2, 2);
        g.fillRect(x, y + 7, 2, 2);
    }

    private void drawFooterKeyCues(String journalKey) {
        int cueY = 525;
        int leftLimit = 384;
        int rightLimit = 760;
        int w1 = PauseFramePainter.measureKeyCue("Esc", "跳过", font);
        int w2 = PauseFramePainter.measureKeyCue(journalKey, "查看图鉴", font);
        int gap = 22;
        if (leftLimit + w1 + gap + w2 > rightLimit) gap = 10;
        int startX = leftLimit;
        if (startX + w1 + gap + w2 <= rightLimit) {
            int drawn1 = PauseFramePainter.drawKeyCue(g, "Esc", "跳过", font, startX, cueY);
            PauseFramePainter.drawKeyCue(g, journalKey, "查看图鉴", font, startX + drawn1 + gap, cueY);
        } else if (startX + w1 <= rightLimit) {
            int shortW2 = PauseFramePainter.measureKeyCue(journalKey, "图鉴", font);
            int drawn1 = PauseFramePainter.drawKeyCue(g, "Esc", "跳过", font, startX, cueY);
            if (startX + drawn1 + 10 + shortW2 <= rightLimit) {
                PauseFramePainter.drawKeyCue(g, journalKey, "图鉴", font, startX + drawn1 + 10, cueY);
            }
        }
    }

    /** Deterministic pixel animation frame (river ripples/fireflies + milestone beacon + living specimen pedestals). */
    void renderAt(double seconds) {
        double safe = sanitizeClock(seconds);
        clock = safe;
        lastPaintedClock = safe;
        paintRiverAtmosphere(safe);
        paintMilestoneChain(safe);
        paintSpecimens(safe);
    }

    /** Crisp 2px pixel water-glint ripples & drifting warm river fireflies over the upper river illustration. */
    private void paintRiverAtmosphere(double seconds) {
        var rg = riverFxCanvas.getGraphicsContext2D();
        rg.setImageSmoothing(false);
        rg.clearRect(0, 0, 512, 220);

        double light = visualFactor(visuals, VisualOptions.Channel.LIGHT);
        double particles = visualFactor(visuals, VisualOptions.Channel.PARTICLES);
        if (light > 0) {
            for (int[] r : RIPPLES) {
                double cycle = (seconds * 0.55 + r[3] * 0.19) % 1.0;
                int rx = (r[0] + 2 * (int) Math.round(cycle * 32 / 2.0)) % 472 + 12;
                double alpha = Math.sin(cycle * Math.PI) * 0.72 * light;
                if (alpha < 0.08) continue;
                rg.setFill(Color.web("#BCEEFF", alpha));
                rg.fillRect(rx, r[1], r[2], 2);
                rg.setFill(Color.web("#FFFFFF", alpha * 0.9));
                rg.fillRect(rx + 4, r[1], Math.max(4, r[2] - 12), 2);
            }
        }

        if (particles > 0) {
            for (int[] b : FIREFLIES) {
                double t = seconds * 0.65 + b[2] * 1.27;
                int fx = b[0] + 2 * (int) Math.round(Math.sin(t * 1.3) * 14 / 2.0);
                int fy = b[1] + 2 * (int) Math.round(Math.cos(t * 1.7) * 10 / 2.0);
                double glow = (0.45 + 0.55 * (0.5 + 0.5 * Math.sin(seconds * 4.4 + b[2] * 2.1))) * particles;
                Color halo = b[2] % 2 == 0 ? Color.web("#FFE080", glow * 0.42) : Color.web("#78E8FF", glow * 0.38);
                Color core = b[2] % 2 == 0 ? Color.color(GOLD_SPARK.getRed(), GOLD_SPARK.getGreen(), GOLD_SPARK.getBlue(), glow)
                        : Color.color(CYAN_CORE.getRed(), CYAN_CORE.getGreen(), CYAN_CORE.getBlue(), glow);
                rg.setFill(halo);
                rg.fillRect(fx - 2, fy, 6, 2);
                rg.fillRect(fx, fy - 2, 2, 6);
                rg.setFill(core);
                rg.fillRect(fx, fy, 2, 2);
            }
        }
    }

    private void paintMilestoneChain(double seconds) {
        var mg = milestoneCanvas.getGraphicsContext2D();
        mg.setImageSmoothing(false);
        mg.clearRect(0, 0, 172, 58);

        mg.setFont(milestoneFont);
        mg.setTextAlign(TextAlignment.RIGHT);
        mg.setTextBaseline(VPos.TOP);
        String cap = "航程  " + stage + " / 5";
        mg.setFill(INK);
        mg.fillText(cap, 165, 5);
        mg.setFill(CAPTION_BLUE);
        mg.fillText(cap, 164, 4);

        double flash = visualFactor(visuals, VisualOptions.Channel.FLASH);
        int y = 32;
        int startX = 20;
        int pitch = 34;
        double wavePos = (seconds * 1.45) % Math.max(1.0, stage + 0.8);
        for (int i = 0; i < 4; i++) {
            int lx = startX + i * pitch + 5;
            int linkLen = pitch - 10;
            mg.setFill(INK);
            mg.fillRect(lx, y - 2, linkLen, 6);
            boolean reached = i + 1 < stage;
            mg.setFill(reached ? BRASS : MUTED_LINK);
            mg.fillRect(lx, y, linkLen, 2);
            if (reached && flash > 0) {
                double local = wavePos - (i + 0.35);
                if (local > 0 && local < 0.75) {
                    int px = lx + 2 * (int) Math.round((local / 0.75) * (linkLen - 6) / 2.0);
                    mg.setFill(GOLD_SPARK);
                    mg.fillRect(px, y, 6, 2);
                }
            }
        }
        double pulse = (0.5 + 0.5 * Math.sin(seconds * 5.2)) * flash;
        for (int i = 0; i < 5; i++) {
            int cx = startX + i * pitch;
            int idx = i + 1;
            mg.setFill(INK);
            mg.fillRect(cx - 6, y - 6, 12, 12);
            double nodeWave = Math.max(0, 1.0 - Math.abs(wavePos - i) * 1.6) * flash;
            if (idx < stage) {
                WorkshopFramePainter.drawDiamond(mg, cx, y, BRASS.interpolate(GOLD_FLASH, nodeWave * 0.85));
                mg.setFill(nodeWave > 0.35 ? WHITE : GOLD_HI);
                mg.fillRect(cx - 1, y - 1, 2, 2);
            } else if (idx == stage) {
                if (flash > 0) {
                    double ringCycle = (seconds * 1.15) % 1.0;
                    int rad = 6 + 2 * (int) Math.round(ringCycle * 10 / 2.0);
                    double ringA = Math.clamp((1.0 - ringCycle * 0.85) * flash, 0.0, 1.0);
                    Color beacon = Color.web("#58E6FF", ringA);
                    mg.setFill(beacon);
                    mg.fillRect(cx - rad, y - 2, 4, 4);
                    mg.fillRect(cx + rad - 4, y - 2, 4, 4);
                    mg.fillRect(cx - 2, y - rad, 4, 4);
                    mg.fillRect(cx - 2, y + rad - 4, 4, 4);
                    mg.fillRect(cx - rad / 2 - 1, y - rad / 2 - 1, 2, 2);
                    mg.fillRect(cx + rad / 2 - 1, y - rad / 2 - 1, 2, 2);
                    mg.fillRect(cx - rad / 2 - 1, y + rad / 2 - 1, 2, 2);
                    mg.fillRect(cx + rad / 2 - 1, y + rad / 2 - 1, 2, 2);
                }
                Color ring = CYAN.interpolate(WHITE, Math.max(pulse * 0.5, nodeWave));
                mg.setFill(Color.web("#58E6FF", Math.clamp(0.35 + 0.35 * Math.max(pulse, nodeWave), 0.0, 1.0)));
                mg.fillRect(cx - 7, y - 7, 14, 14);
                WorkshopFramePainter.drawDiamond(mg, cx, y, GOLD_HI);
                mg.setFill(ring);
                mg.fillRect(cx - 2, y - 2, 4, 4);
            } else {
                WorkshopFramePainter.drawDiamond(mg, cx, y, MUTED_NODE);
                mg.setFill(MUTED_CORE);
                mg.fillRect(cx - 1, y - 1, 2, 2);
            }
        }
    }

    private void paintSpecimens(double seconds) {
        var sg = showcaseCanvas.getGraphicsContext2D();
        sg.setImageSmoothing(false);
        sg.clearRect(0, 0, 400, 138);
        double particles = visualFactor(visuals, VisualOptions.Channel.PARTICLES);

        for (var slot : slots) {
            sg.save();
            sg.beginPath();
            sg.rect(slot.x() + 4, slot.y() + 4, slot.w() - 8, slot.plateY() - slot.y() - 6);
            sg.clip();
            if (slot.boss() && particles > 0) {
                int bx = slot.x() + slot.w() / 2;
                int by = slot.y() + (slot.plateY() - slot.y()) / 2;
                for (int k = 0; k < 4; k++) {
                    double a = seconds * 2.1 + k * (Math.PI / 2.0);
                    int gx = bx + 2 * (int) Math.round(Math.cos(a) * 34 / 2.0);
                    int gy = by + 2 * (int) Math.round(Math.sin(a) * 28 / 2.0);
                    Color c = k % 2 == 0 ? GOLD_HI : BOSS_SPARK;
                    sg.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), 0.82 * particles));
                    sg.fillRect(gx - 2, gy - 2, 4, 4);
                }
                for (int e = 0; e < 3; e++) {
                    double cyc = (seconds * 0.72 + e * 0.33) % 1.0;
                    int ex = slot.x() + 16 + e * Math.max(18, (slot.w() - 36) / 2);
                    int ey = slot.plateY() - 8 - 2 * (int) Math.round(cyc * (slot.plateY() - slot.y() - 22) / 2.0);
                    Color c = e % 2 == 0 ? BOSS_EMBER : GOLD_HI;
                    sg.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), Math.sin(cyc * Math.PI) * 0.85 * particles));
                    sg.fillRect(ex, ey, 2, 4);
                }
            }
            slot.portrait().drawAnimated(sg, slot.drawX(), slot.drawY(), slot.drawSize(), seconds);
            sg.restore();
        }
    }

    private Label text(String value, int size, String color, int x, int y, int w, int h, int spacing) {
        var line = label(value, size, color);
        line.setWrapText(true);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setLineSpacing(spacing);
        place(line, x, y, w, h);
        return line;
    }

    private PauseButton action(String title, Tier tier, int w, Runnable callback) {
        return new PauseButton(title, font, tier, w, 48, Decoration.NONE, null, callback);
    }
}
