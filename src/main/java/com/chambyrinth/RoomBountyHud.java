package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.Map;

/**
 * Pure 2px-grid sculpted pixel-art Room Bounty HUD (368 x 54) for Stage combat & elite rooms.
 * Displays a bespoke 38x38 octagonal objective medallion, bold concise telemetry, live segmented
 * pip / countdown / heart bar, and a right-side Ticket Vault reusing {@link EconomyPanel#ticketSprite()},
 * plus a 3-second golden-emerald settlement ceremony gated by {@link VisualOptions}.
 */
final class RoomBountyHud extends Canvas {
    static final int WIDTH = 368, HEIGHT = 54;
    static final double SETTLEMENT_SECONDS = 3.0;
    private static final double URGENT_SECONDS = 8.0;
    private static final int BAR_X = 56, BAR_W = 212, DIVIDER_X = 276, VAULT_X = 284, VAULT_W = 74;

    // Sculpted frame & interior palette (matching Chambyrinth V3/V4 pixel-craft language)
    private static final Color INK = Color.web("#050A18");
    private static final Color BG_ACTIVE = Color.web("#0B1526", .95);
    private static final Color BG_MET = Color.web("#0B1C22", .95);
    private static final Color BG_COMPLETED = Color.web("#0D211C", .96);
    private static final Color BG_FAILED = Color.web("#141520", .93);
    private static final Color BG_VAULT = Color.web("#091120");
    private static final Color WELL_DARK = Color.web("#060D1A");
    private static final Color TROUGH_BG = Color.web("#071020");
    private static final Color TROUGH_EMPTY = Color.web("#111E36");
    private static final Color TROUGH_TICK = Color.web("#1D3050");

    private static final Color RIM_GOLD = Color.web("#D6A03E");
    private static final Color RIM_GOLD_HI = Color.web("#FFE080");
    private static final Color RIM_GOLD_DARK = Color.web("#7E521C");
    private static final Color RIM_CYAN = Color.web("#58E6FF");
    private static final Color RIM_URGENT = Color.web("#FF6B42");
    private static final Color RIM_URGENT_HI = Color.web("#FFC888");
    private static final Color RIM_URGENT_DARK = Color.web("#8E281C");
    private static final Color RIM_EMERALD = Color.web("#4CD47E");
    private static final Color RIM_EMERALD_HI = Color.web("#B8FFD0");
    private static final Color RIM_EMERALD_DARK = Color.web("#1E7644");
    private static final Color RIM_FAIL = Color.web("#8E4252");
    private static final Color RIM_FAIL_HI = Color.web("#C27482");
    private static final Color RIM_FAIL_DARK = Color.web("#462430");

    // Text colors
    private static final Color WHITE = Color.web("#F5F9FF");
    private static final Color GOLD_TEXT = Color.web("#FFE080");
    private static final Color CYAN_TEXT = Color.web("#86EEFF");
    private static final Color EMERALD_TEXT = Color.web("#9CFFB8");
    private static final Color URGENT_TEXT = Color.web("#FFB088");
    private static final Color FAIL_TEXT = Color.web("#D68C98");
    private static final Color MUTED_TEXT = Color.web("#96AAC4");

    // 3-band meter fill palettes
    private static final Color[] FILL_CYAN = {Color.web("#C8FDFF"), Color.web("#46CCE8"), Color.web("#1B78A6")};
    private static final Color[] FILL_AMBER = {Color.web("#FFF2AE"), Color.web("#EAA838"), Color.web("#985A18")};
    private static final Color[] FILL_URGENT = {Color.web("#FFC0AE"), Color.web("#EC4B3C"), Color.web("#921D22")};
    private static final Color[] FILL_HEART = {Color.web("#FFAEB8"), Color.web("#DE3B54"), Color.web("#88182E")};
    private static final Color[] FILL_EMERALD = {Color.web("#D2FFE0"), Color.web("#50DC84"), Color.web("#1F884A")};
    private static final Color[] FILL_FAIL = {Color.web("#74525C"), Color.web("#4E323C"), Color.web("#2E1D26")};
    private static final Color SHEEN_HI = Color.web("#FFFFFF", .65);
    private static final Color SHEEN_LO = Color.web("#FFF2B8", .35);
    private static final Color SLASH_FAIL = Color.web("#FF6272");
    private static final Color FAIL_NUM = Color.web("#A8606E");
    private static final Color REWARD_EARNED_NUM = WHITE.interpolate(GOLD_TEXT, .35);

    // 4 bespoke 11x11 (-> 22x22 px) objective emblems strictly on the 2px pixel grid
    private static final String[][] KIND_ICONS = {
        // PERFECT_PARRY — Broad-shouldered classic heater shield with cyan-white cross gleam
        {
            ".KKKKKKKKK.",
            "KGGYYYYYGGK",
            "KGCCWWICCGK",
            "KGCWWWWCCGK",
            "KGCCWWCCCGK",
            "KGCCWWCCCGK",
            ".KCCCCCCCK.",
            "..KGCCCGK..",
            "...KGCGK...",
            "....KGK....",
            ".....K.....",
        },
        // TRAP_KILL — Toothed steel circular saw blade over 3 upward crimson-steel floor spikes
        {
            "...K.K.K...",
            "..KMLMLMK..",
            ".KMSSSSSMK.",
            "KMSWKKKWSMK",
            ".KMSSSSSMK.",
            "..KMLMLMK..",
            "...KKKKK...",
            "..K..K..K..",
            ".KRKKRKKRK.",
            "KRpKRpKRpRK",
            "KKKKKKKKKKK",
        },
        // SPEED_CLEAR — Gilded hourglass with electric cyan & gold falling sand
        {
            ".KKKKKKKKK.",
            ".KYYYYYYYK.",
            "..KGCWCGK..",
            "...KCCCK...",
            "....KYK....",
            "....KCK....",
            "...KCYCK...",
            "..KGCYCGK..",
            ".KGGGGGGGK.",
            ".KKKKKKKKK.",
            "...........",
        },
        // NO_HEALTH_LOSS — Faceted gleaming ruby heart
        {
            "...........",
            "..KK...KK..",
            ".KRRK.KRRK.",
            "KRpWRKRRRRK",
            "KRRRRRRRRRK",
            "KRRRRRRRRRK",
            ".KRRRRRRRK.",
            "..KRRRRRK..",
            "...KRRRK...",
            "....KRK....",
            ".....K.....",
        },
    };

    private static final Map<Character, Color> ICON_PALETTE = Map.ofEntries(
            Map.entry('K', INK), Map.entry('W', Color.web("#F8FEFF")),
            Map.entry('I', Color.web("#C8FDFF")), Map.entry('C', Color.web("#4EE0FF")),
            Map.entry('Y', Color.web("#FFE484")), Map.entry('G', Color.web("#D6A03E")),
            Map.entry('R', Color.web("#E43B4E")), Map.entry('p', Color.web("#FFA4B4")),
            Map.entry('L', Color.web("#DCEBFF")), Map.entry('M', Color.web("#90B0D4")),
            Map.entry('S', Color.web("#506C92")));

    private static final int[][] SPARKLE_ANCHORS = {{176, 22}, {196, 20}, {346, 26}};

    private record IconTile(Image normal, Image coldGray) {}

    private static final class Tiles {
        static final IconTile[] ICONS = {
                bakeIcon(KIND_ICONS[0]),
                bakeIcon(KIND_ICONS[1]),
                bakeIcon(KIND_ICONS[2]),
                bakeIcon(KIND_ICONS[3]),
        };
    }

    enum Phase { HIDDEN, ACTIVE, URGENT, OBJECTIVE_MET, FAILED, SETTLED_EARNED, SETTLED_MISSED }

    private final GraphicsContext g;
    private final Text measure = new Text();
    private final Font titleFont, tagFont, numFont;
    private VisualOptions visuals;

    private Phase phase = Phase.HIDDEN;
    private RoomBounty.Kind shownKind = RoomBounty.Kind.PERFECT_PARRY;
    private int shownProgress, shownTarget = 1, shownReward = 1;
    private double shownElapsed, shownTimeLimit;
    private double clock, settlementRemaining;
    private String cachedPill = "", cachedHint = "";
    private int cachedPillW, cachedHintW;
    private boolean dirty = true;

    RoomBountyHud(String fontFamily) {
        this(fontFamily, null);
    }

    RoomBountyHud(String fontFamily, VisualOptions visuals) {
        super(WIDTH, HEIGHT);
        this.visuals = visuals;
        g = getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.TOP);
        titleFont = Font.font(fontFamily, 14);
        tagFont = Font.font(fontFamily, 12);
        numFont = Font.font(fontFamily, 16);
        setId("bounty-hud");
        setMouseTransparent(true);
        setVisible(false);
        managedProperty().bind(visibleProperty());
    }

    void setVisuals(VisualOptions visuals) { this.visuals = visuals; }

    Phase currentPhase() { return phase; }

    /** Updates and paints a live active room bounty without modifying RoomBounty state. */
    void showActive(RoomBounty bounty, double dt) {
        if (bounty == null) {
            tickIdle(dt);
            return;
        }
        boolean fresh = phase == Phase.HIDDEN || phase == Phase.SETTLED_EARNED || phase == Phase.SETTLED_MISSED;
        if (fresh) clock = 0;
        clock += sanitizeDt(dt);
        settlementRemaining = 0;
        RoomBounty.Kind kind = bounty.kind();
        int progress = bounty.progress(), target = bounty.target(), reward = bounty.rewardTickets();
        double elapsed = bounty.elapsed(), timeLimit = bounty.timeLimit();

        Phase next;
        if (bounty.failed()) {
            next = Phase.FAILED;
        } else if ((kind == RoomBounty.Kind.PERFECT_PARRY || kind == RoomBounty.Kind.TRAP_KILL)
                && progress >= target) {
            next = Phase.OBJECTIVE_MET;
        } else if (kind == RoomBounty.Kind.SPEED_CLEAR && Math.max(0, timeLimit - elapsed) <= URGENT_SECONDS) {
            next = Phase.URGENT;
        } else {
            next = Phase.ACTIVE;
        }

        boolean changed = dirty || !isVisible() || next != phase || kind != shownKind
                || progress != shownProgress || target != shownTarget || reward != shownReward
                || elapsed != shownElapsed || timeLimit != shownTimeLimit;
        boolean animated = next == Phase.URGENT || next == Phase.OBJECTIVE_MET
                || (next == Phase.ACTIVE && (kind == RoomBounty.Kind.SPEED_CLEAR || kind == RoomBounty.Kind.NO_HEALTH_LOSS));
        phase = next;
        shownKind = kind;
        shownProgress = progress;
        shownTarget = target;
        shownReward = reward;
        shownElapsed = elapsed;
        shownTimeLimit = timeLimit;

        if (changed) setAccessibleText(accessibleSummary());
        setVisible(true);
        if (changed || animated) {
            dirty = false;
            render();
        }
    }

    /** Triggers the 3-second completion or missed-objective settlement banner when a room clears. */
    void showSettlement(RoomBounty bounty, boolean earned) {
        if (bounty == null) {
            clear();
            return;
        }
        shownKind = bounty.kind();
        shownProgress = bounty.progress();
        shownTarget = bounty.target();
        shownReward = bounty.rewardTickets();
        shownElapsed = bounty.elapsed();
        shownTimeLimit = bounty.timeLimit();
        clock = 0;
        settlementRemaining = SETTLEMENT_SECONDS;
        phase = earned ? Phase.SETTLED_EARNED : Phase.SETTLED_MISSED;
        dirty = false;
        setAccessibleText(accessibleSummary());
        setVisible(true);
        render();
    }

    /** Advances any active settlement countdown while no room bounty is running; hides when expired. */
    void tickIdle(double dt) {
        double safe = sanitizeDt(dt);
        if (settlementRemaining > 0) {
            clock += safe;
            settlementRemaining = Math.max(0, settlementRemaining - safe);
            if (settlementRemaining > 0) {
                setVisible(true);
                render();
                return;
            }
        }
        if (phase != Phase.HIDDEN) {
            phase = Phase.HIDDEN;
            dirty = true;
            setAccessibleText("");
            setVisible(false);
            g.clearRect(0, 0, WIDTH, HEIGHT);
        }
    }

    void clear() {
        settlementRemaining = 0;
        clock = 0;
        phase = Phase.HIDDEN;
        dirty = true;
        setAccessibleText("");
        setVisible(false);
        g.clearRect(0, 0, WIDTH, HEIGHT);
    }

    String accessibleSummary() {
        return switch (phase) {
            case HIDDEN -> "";
            case SETTLED_EARNED -> "悬赏完成：" + kindTitle(shownKind) + "（改枪券 +" + shownReward + "）";
            case SETTLED_MISSED -> "悬赏未完成：" + kindTitle(shownKind);
            case FAILED -> "悬赏失败：" + kindTitle(shownKind);
            case OBJECTIVE_MET -> "悬赏已达标：" + kindTitle(shownKind) + "（清房领券）";
            case ACTIVE, URGENT -> "房间悬赏：" + kindTitle(shownKind) + " " + statusHint();
        };
    }

    static String kindTitle(RoomBounty.Kind kind) {
        return switch (kind) {
            case PERFECT_PARRY -> "精准转机";
            case TRAP_KILL -> "借力打力";
            case SPEED_CLEAR -> "疾风清场";
            case NO_HEALTH_LOSS -> "滴血不沾";
        };
    }

    private double remainingSeconds() {
        return Math.max(0, shownTimeLimit - shownElapsed);
    }

    private String statusHint() {
        return switch (phase) {
            case SETTLED_EARNED -> "悬赏完成";
            case SETTLED_MISSED -> "未达标";
            case FAILED -> shownKind == RoomBounty.Kind.SPEED_CLEAR ? "超时"
                    : shownKind == RoomBounty.Kind.NO_HEALTH_LOSS ? "已受损" : "失败";
            case OBJECTIVE_MET -> "已达标";
            default -> switch (shownKind) {
                case PERFECT_PARRY, TRAP_KILL -> shownProgress + "/" + shownTarget;
                case SPEED_CLEAR -> Math.max(0, (int) Math.ceil(remainingSeconds())) + "s";
                case NO_HEALTH_LOSS -> "满血";
            };
        };
    }

    private void render() {
        g.clearRect(0, 0, WIDTH, HEIGHT);
        if (phase == Phase.HIDDEN) return;

        double flashStrength = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.FLASH);
        double particleStrength = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.PARTICLES);
        double pulse = (.5 + .5 * Math.sin(clock * 10.0)) * flashStrength;
        boolean failed = phase == Phase.FAILED || phase == Phase.SETTLED_MISSED;
        boolean earned = phase == Phase.SETTLED_EARNED;
        boolean met = phase == Phase.OBJECTIVE_MET;
        boolean urgent = phase == Phase.URGENT;

        // Smooth fade-out only during the final 0.35s of settlement
        double alpha = (earned || phase == Phase.SETTLED_MISSED) && settlementRemaining < 0.35
                ? Math.clamp(settlementRemaining / 0.35, 0, 1) : 1.0;
        g.setGlobalAlpha(alpha);

        // 1. Sculpted 2px-chamfered octagonal bounty plaque frame
        Color bg = earned ? BG_COMPLETED : met ? BG_MET : failed ? BG_FAILED : BG_ACTIVE;
        Color rim = earned ? RIM_EMERALD.interpolate(RIM_GOLD_HI, .35 + .45 * pulse)
                : met ? RIM_EMERALD
                : urgent ? RIM_URGENT.interpolate(RIM_URGENT_HI, .30 + .50 * pulse)
                : failed ? RIM_FAIL : RIM_GOLD;
        Color rimHi = earned ? RIM_GOLD_HI
                : met ? RIM_EMERALD_HI
                : urgent ? RIM_URGENT_HI
                : failed ? RIM_FAIL_HI : RIM_GOLD_HI;
        Color rimDark = earned ? RIM_EMERALD_DARK
                : met ? RIM_EMERALD_DARK
                : urgent ? RIM_URGENT_DARK
                : failed ? RIM_FAIL_DARK : RIM_GOLD_DARK;

        drawChamferedBox(0, 0, WIDTH, HEIGHT, INK, rim, rimHi, rimDark, bg);

        // 4 corner rivets & subtle left accent bar + vertical divider before reward vault
        Color rivet = failed ? RIM_FAIL_HI : earned || met ? RIM_EMERALD_HI : RIM_GOLD_HI;
        fill(rivet, 6, 6, 2, 2);
        fill(rivet, WIDTH - 8, 6, 2, 2);
        fill(rivet, 6, HEIGHT - 8, 2, 2);
        fill(rivet, WIDTH - 8, HEIGHT - 8, 2, 2);
        fill(earned ? RIM_EMERALD_HI : urgent ? RIM_URGENT : failed ? RIM_FAIL : RIM_CYAN, 2, 10, 2, HEIGHT - 20);
        for (int y = 10; y <= HEIGHT - 12; y += 4) {
            fill(y % 8 == 2 ? rimHi : rimDark, DIVIDER_X, y, 2, 2);
        }

        // 2. Left 38x38 Octagonal Objective Medallion (x=10..47, y=8..45)
        drawMedallion(10, 8, rim, rimHi, failed, earned, met, pulse);

        // 3. Center Row 1: Beveled 42x20 state pill + aligned Objective Title + Bold 14px compact telemetry
        String pillLabel = switch (phase) {
            case SETTLED_EARNED -> "完成";
            case SETTLED_MISSED -> "未成";
            case FAILED -> "失败";
            case OBJECTIVE_MET -> "达标";
            case URGENT -> "紧急";
            default -> "悬赏";
        };
        Color pillRim = earned ? RIM_EMERALD : met ? RIM_EMERALD : urgent ? RIM_URGENT : failed ? RIM_FAIL : RIM_GOLD;
        Color pillText = earned ? RIM_GOLD_HI : met ? EMERALD_TEXT : urgent ? URGENT_TEXT : failed ? FAIL_TEXT : GOLD_TEXT;
        drawTagPill(BAR_X, 8, 42, 20, pillRim, pillText, pillLabel);

        text(kindTitle(shownKind), 104, 11, titleFont, failed ? MUTED_TEXT : WHITE);

        String hint = statusHint();
        if (!hint.equals(cachedHint)) {
            cachedHint = hint;
            cachedHintW = textWidth(hint, titleFont);
        }
        Color hintColor = earned ? EMERALD_TEXT
                : met ? EMERALD_TEXT
                : urgent ? URGENT_TEXT
                : failed ? FAIL_TEXT
                : shownKind == RoomBounty.Kind.NO_HEALTH_LOSS ? GOLD_TEXT : CYAN_TEXT;
        text(hint, BAR_X + BAR_W - cachedHintW, 11, titleFont, hintColor);

        // 4. Center Row 2: Sculpted pixel progress / countdown / vitality bar (x=56..268, y=32..44)
        drawProgressBar(BAR_X, 32, BAR_W, 12, failed, earned, met, urgent, flashStrength);

        // 5. Right Reward Ticket Vault (x=284..358, y=8..45)
        drawRewardVault(VAULT_X, 8, VAULT_W, 38, rim, rimHi, rimDark, failed, earned, pulse);

        // 6. Celebration diagonal sheen & rising 2px pixel sparkles during Completed settlement!
        if (earned && flashStrength > 0) {
            drawCompletionSheen(flashStrength);
        }
        if (earned && particleStrength > 0) {
            drawCompletionSparkles(particleStrength);
        }
        g.setGlobalAlpha(1);
    }

    private void drawMedallion(int x, int y, Color rim, Color rimHi, boolean failed, boolean earned, boolean met, double pulse) {
        int s = 38;
        // Chamfered 2px-stepped octagonal housing
        fill(INK, x + 4, y, s - 8, s);
        fill(INK, x + 2, y + 2, s - 4, s - 4);
        fill(INK, x, y + 4, s, s - 8);
        fill(rim, x + 6, y + 2, s - 12, s - 4);
        fill(rim, x + 4, y + 4, s - 8, s - 8);
        fill(rim, x + 2, y + 6, s - 4, s - 12);
        fill(rimHi, x + 8, y + 2, s - 16, 2);
        fill(WELL_DARK, x + 6, y + 4, s - 12, s - 8);
        fill(WELL_DARK, x + 4, y + 6, s - 8, s - 12);

        if (earned || met) {
            fill(RIM_EMERALD.interpolate(RIM_GOLD_HI, .5 * pulse), x + 8, y + 4, s - 16, 2);
        }

        IconTile icon = Tiles.ICONS[shownKind.ordinal()];
        g.drawImage(failed ? icon.coldGray() : icon.normal(), x + 8, y + 8);

        if (failed) {
            // High-contrast dark-backed 2px coral-crimson cross over failed medallion
            for (int i = 0; i < 8; i++) {
                fill(INK, x + 10 + i * 2, y + 12 + i * 2, 4, 2);
                fill(INK, x + 24 - i * 2, y + 12 + i * 2, 4, 2);
            }
            for (int i = 0; i < 8; i++) {
                fill(SLASH_FAIL, x + 10 + i * 2, y + 10 + i * 2, 2, 2);
                fill(SLASH_FAIL, x + 24 - i * 2, y + 10 + i * 2, 2, 2);
            }
        } else if (earned) {
            // Tiny golden victory corner glints
            fill(RIM_GOLD_HI, x + 4, y + 4, 2, 2);
            fill(RIM_GOLD_HI, x + s - 6, y + 4, 2, 2);
            fill(RIM_EMERALD_HI, x + 4, y + s - 6, 2, 2);
            fill(RIM_EMERALD_HI, x + s - 6, y + s - 6, 2, 2);
        }
    }

    private void drawTagPill(int x, int y, int w, int h, Color rim, Color textColor, String label) {
        // 2px chamfered metallic rim over dark plaque (interior w-4 x h-4 = 38x16 gives >=2px clear vertical & >=6px horizontal padding!)
        fill(rim, x + 2, y, w - 4, h);
        fill(rim, x, y + 2, w, h - 4);
        fill(WELL_DARK, x + 2, y + 2, w - 4, h - 4);
        if (!label.equals(cachedPill)) {
            cachedPill = label;
            cachedPillW = textWidth(label, tagFont);
        }
        int tx = x + (w - cachedPillW) / 2;
        int ty = y + (h - 12) / 2; // 12px Fusion Pixel centered cleanly at y+4 inside y+2..y+17
        g.setFont(tagFont);
        g.setFill(INK);
        g.fillText(label, tx + 1, ty + 1);
        g.setFill(textColor);
        g.fillText(label, tx, ty);
    }

    private void drawProgressBar(int x, int y, int w, int h, boolean failed, boolean earned, boolean met,
                                 boolean urgent, double flashStrength) {
        fill(INK, x, y, w, h);
        int ix = x + 2, iy = y + 2, iw = w - 4, ih = h - 4; // 208 x 8 interior
        fill(TROUGH_BG, ix, iy, iw, ih);

        if (earned) {
            drawBands(ix, iy, iw, ih, FILL_EMERALD);
            drawSheenBand(ix, iy, iw, ih, clock * 1.4, flashStrength);
            return;
        }
        if (failed) {
            drawBands(ix, iy, iw, ih, FILL_FAIL);
            return;
        }

        switch (shownKind) {
            case PERFECT_PARRY, TRAP_KILL -> {
                int segments = Math.max(1, shownTarget);
                Color[] palette = met ? FILL_EMERALD : FILL_CYAN;
                if (segments > 16) {
                    int fillW = 2 * (int) Math.round((iw * Math.clamp((double) shownProgress / segments, 0, 1)) / 2.0);
                    if (fillW > 0) drawBands(ix, iy, fillW, ih, palette);
                } else {
                    int gap = 4;
                    int segW = ((iw - gap * (segments - 1)) / segments) & ~1;
                    for (int i = 0; i < segments; i++) {
                        int sx = ix + i * (segW + gap);
                        int sw = (i == segments - 1) ? (ix + iw - sx) : segW;
                        if (i < shownProgress) {
                            drawBands(sx, iy, sw, ih, palette);
                            fill(WHITE, sx + sw - 2, iy, 2, ih);
                        } else {
                            fill(TROUGH_EMPTY, sx, iy, sw, ih);
                            if (sw >= 6) fill(TROUGH_TICK, sx + 2, iy + 2, sw - 4, 2);
                        }
                    }
                }
                if (met) drawSheenBand(ix, iy, iw, ih, clock, flashStrength);
            }
            case SPEED_CLEAR -> {
                double ratio = shownTimeLimit <= 0 ? 0 : Math.clamp(remainingSeconds() / shownTimeLimit, 0, 1);
                int fillW = 2 * (int) Math.round((iw * ratio) / 2.0);
                Color[] palette = urgent ? FILL_URGENT : ratio <= 0.5 ? FILL_AMBER : FILL_CYAN;
                if (fillW > 0) {
                    drawBands(ix, iy, fillW, ih, palette);
                    fill(palette[0], ix + Math.max(0, fillW - 2), iy, 2, ih);
                }
                // 5-second vertical notch ticks along the 30s track
                if (shownTimeLimit >= 10) {
                    int steps = (int) Math.round(shownTimeLimit / 5.0);
                    for (int s = 1; s < steps; s++) {
                        int tx = ix + 2 * (int) Math.round((iw * s / (double) steps) / 2.0);
                        fill(INK, tx, iy + 2, 2, ih - 4);
                    }
                }
            }
            case NO_HEALTH_LOSS -> {
                drawBands(ix, iy, iw, ih, FILL_HEART);
                drawSheenBand(ix, iy, iw, ih, clock * 0.65, flashStrength);
            }
        }
    }

    private void drawBands(int x, int y, int w, int h, Color[] colors) {
        if (w <= 0) return;
        fill(colors[0], x, y, w, 2);
        fill(colors[1], x, y + 2, w, Math.max(2, h - 4));
        fill(colors[2], x, y + h - 2, w, 2);
    }

    private void drawSheenBand(int x, int y, int w, int h, double t, double flashStrength) {
        if (flashStrength <= 0 || w <= 0) return;
        int topX = 2 * (int) Math.round(((t % 2.4) / 2.4) * (w + h) / 2.0);
        for (int sy = 0; sy < h; sy += 2) {
            int left = Math.max(0, topX - sy);
            int right = Math.min(w, topX - sy + 8);
            if (right > left) fill(sy < 4 ? SHEEN_HI : SHEEN_LO, x + left, y + sy, right - left, 2);
        }
    }

    private void drawRewardVault(int x, int y, int w, int h, Color rim, Color rimHi, Color rimDark,
                                 boolean failed, boolean earned, double pulse) {
        drawChamferedBox(x, y, w, h, INK,
                failed ? RIM_FAIL_DARK : earned ? RIM_GOLD.interpolate(RIM_GOLD_HI, .4 + .5 * pulse) : rimDark,
                failed ? RIM_FAIL : rimHi, rimDark, BG_VAULT);

        double prevAlpha = g.getGlobalAlpha();
        if (failed) g.setGlobalAlpha(prevAlpha * 0.35);

        int bounce = (earned && clock < 0.45) ? -2 * (int) Math.round(Math.sin((clock / 0.45) * Math.PI)) : 0;
        g.drawImage(EconomyPanel.ticketSprite(), x + 6, y + 8 + bounce, 24, 24);

        String rewardLabel = "+" + shownReward;
        Color numColor = failed ? FAIL_NUM : earned ? REWARD_EARNED_NUM : GOLD_TEXT;
        int maxNumW = w - 43;
        g.setFont(numFont);
        g.setFill(INK);
        g.fillText(rewardLabel, x + 37, y + 13 + bounce, maxNumW);
        g.setFill(numColor);
        g.fillText(rewardLabel, x + 35, y + 11 + bounce, maxNumW);

        g.setGlobalAlpha(prevAlpha);
        if (failed) {
            // Crisp 45-degree 2px slash strictly confined over the 24x24 ticket icon (keeps +1 clean!)
            for (int i = 0; i < 10; i++) {
                fill(INK, x + 8 + i * 2, y + 10 + i * 2, 2, 2);
            }
            for (int i = 0; i < 10; i++) {
                fill(SLASH_FAIL, x + 8 + i * 2, y + 8 + i * 2, 2, 2);
            }
        }
    }

    private void drawCompletionSheen(double flashStrength) {
        if (clock > 1.2) return;
        double progress = clock / 1.2;
        int sx = 2 * (int) Math.round((progress * (WIDTH + 80) - 40) / 2.0);
        double prev = g.getGlobalAlpha();
        g.setGlobalAlpha(prev * 0.32 * flashStrength * (1.0 - progress));
        for (int y = 4; y < HEIGHT - 4; y += 2) {
            int rawLeft = sx - ((y / 2) & ~1);
            int left = Math.max(4, rawLeft);
            int right = Math.min(WIDTH - 4, rawLeft + 16);
            if (right > left) fill(RIM_GOLD_HI, left, y, right - left, 2);
        }
        g.setGlobalAlpha(prev);
    }

    private void drawCompletionSparkles(double particleStrength) {
        // Crisp dark-outlined 6x6 pixel cross-stars strictly inside clear open zones (never clipping borders/bars!)
        int count = Math.min(SPARKLE_ANCHORS.length, Math.max(1, (int) Math.round(SPARKLE_ANCHORS.length * particleStrength)));
        double prev = g.getGlobalAlpha();
        for (int i = 0; i < count; i++) {
            double phaseT = (clock * 1.15 + i * 0.31) % 1.0;
            int sx = SPARKLE_ANCHORS[i][0];
            int sy = SPARKLE_ANCHORS[i][1] - 2 * (int) Math.round(phaseT * 4.0);
            g.setGlobalAlpha(prev * (1.0 - 0.75 * phaseT));
            Color col = (i & 1) == 0 ? RIM_GOLD_HI : RIM_EMERALD_HI;
            fill(INK, sx - 4, sy, 10, 2);
            fill(INK, sx, sy - 4, 2, 10);
            fill(col, sx - 2, sy, 6, 2);
            fill(col, sx, sy - 2, 2, 6);
            fill(WHITE, sx, sy, 2, 2);
        }
        g.setGlobalAlpha(prev);
    }

    private void drawChamferedBox(int x, int y, int w, int h, Color ink, Color rim, Color rimHi, Color rimDark, Color fill) {
        fill(ink, x + 4, y, w - 8, h);
        fill(ink, x + 2, y + 2, w - 4, h - 4);
        fill(ink, x, y + 4, w, h - 8);
        fill(rim, x + 6, y + 2, w - 12, h - 4);
        fill(rim, x + 4, y + 4, w - 8, h - 8);
        fill(rim, x + 2, y + 6, w - 4, h - 12);
        fill(rimHi, x + 8, y + 2, w - 16, 2);
        fill(rimDark, x + 8, y + h - 4, w - 16, 2);
        fill(fill, x + 6, y + 6, w - 12, h - 12);
        fill(fill, x + 4, y + 8, w - 8, h - 16);
    }

    private int textWidth(String content, Font font) {
        measure.setText(content);
        measure.setFont(font);
        return (int) Math.ceil(measure.getLayoutBounds().getWidth());
    }

    private void text(String content, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setFill(INK);
        g.fillText(content, x + 2, y + 2);
        g.setFill(color);
        g.fillText(content, x, y);
    }

    private void fill(Color color, double x, double y, double w, double h) {
        g.setFill(color);
        g.fillRect(x, y, w, h);
    }

    private static double sanitizeDt(double dt) {
        return Double.isFinite(dt) && dt > 0 ? Math.min(dt, 0.25) : 0;
    }

    private static IconTile bakeIcon(String[] rows) {
        int h = rows.length, w = rows[0].length();
        var normal = new WritableImage(w * 2, h * 2);
        var gray = new WritableImage(w * 2, h * 2);
        var pw = normal.getPixelWriter();
        var gw = gray.getPixelWriter();
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) {
                char ch = rows[r].charAt(c);
                if (ch == '.') continue;
                Color col = ICON_PALETTE.get(ch);
                double luma = col.grayscale().getRed();
                Color cold = Color.color(luma * .74, luma * .78, luma * .86);
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        pw.setColor(c * 2 + dx, r * 2 + dy, col);
                        gw.setColor(c * 2 + dx, r * 2 + dy, cold);
                    }
                }
            }
        }
        return new IconTile(normal, gray);
    }
}
