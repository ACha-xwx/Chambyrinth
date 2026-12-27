package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;

/** The player's health, shield, and temporary statuses on the logical 2 px HUD grid. */
final class CombatVitalsHud extends Canvas {
    static final int WIDTH = 254, HEIGHT = 94;
    private static final int TRACK_X = 2, TRACK_Y = 30, TRACK_WIDTH = 246;
    private static final int CRYSTAL_X = 2, CRYSTAL_Y = 50, CRYSTAL_PITCH = 24;
    private static final double HIT_DURATION = .22, SHARD_DURATION = .40;

    private static final Color INK = Color.web("#050A14");
    private static final Color SHADOW = Color.web("#050A14", .84);
    private static final Color TROUGH = Color.web("#0A1021");
    private static final Color BEVEL = Color.web("#2E4665");
    private static final Color MIDNIGHT = Color.web("#152641");
    private static final Color WHITE = Color.web("#F7F9FF");
    private static final Color MUTED = Color.web("#829FC2");
    private static final Color GOLD = Color.web("#C9963F");
    private static final Color GOLD_LIGHT = Color.web("#FFE294");
    private static final Color RED_HI = Color.web("#F9748D");
    private static final Color RED = Color.web("#D83E62");
    private static final Color RED_MID = Color.web("#B6274E");
    private static final Color RED_DARK = Color.web("#6A1535");
    private static final Color PINK = Color.web("#FFC7D5");
    private static final Color POISON_HI = Color.web("#B6FFAB");
    private static final Color POISON = Color.web("#55D873");
    private static final Color POISON_MID = Color.web("#319455");
    private static final Color POISON_DARK = Color.web("#1D513C");
    private static final Color ICE_WHITE = Color.web("#E7FDFF");
    private static final Color ICE_HI = Color.web("#9EF4FF");
    private static final Color ICE = Color.web("#5ADEEF");
    private static final Color ICE_MID = Color.web("#259CC0");
    private static final Color ICE_DARK = Color.web("#236480");
    private static final Color STATUS_DARK = Color.web("#081520", .91);

    private static final String[] HEART = {
            ".KKK...KKK..",
            "KWWRK.KHRRK.",
            "KWHHRKRHHRK.",
            "KHHHRRRRRDK.",
            "KRRRRRRRDMK.",
            ".KRRRRRDMK..",
            "..KRRRDMK...",
            "...KRDMK....",
            "....KDK.....",
            ".....K......"
    };
    private static final String[] FEATHER = {
            ".....KKK.", "....KWWK.", "...KWWGK.", "..KWWGK..", ".KWWGK...", "KWWGK....", "KGGK.....", "KKK......"
    };
    private static final Color[] HEART_PALETTE = {INK, PINK, RED_HI, RED, RED_MID, RED_DARK};
    private static final Color[] FEATHER_PALETTE = {INK, GOLD_LIGHT, GOLD};
    private static final String HEART_KEYS = "KWHRDM";
    private static final String FEATHER_KEYS = "KWG";

    // Each inset describes one 2px-tall run of the shield crystal silhouette.
    private static final int[] CRYSTAL_INSETS = {8, 4, 2, 0, 0, 0, 2, 4, 8};
    private static final int CRYSTAL_WIDTH = 20;

    private final GraphicsContext g = getGraphicsContext2D();
    private final Font largeFont;
    private final Font smallFont;
    private final VisualOptions options;
    private final Text measure = new Text();
    private final List<PrismShard> shards = new ArrayList<>();
    private double clock, hitRemaining;
    private int previousHealth = -1, previousShield = -1;

    CombatVitalsHud(String fontFamily, VisualOptions options) {
        super(WIDTH, HEIGHT);
        this.options = options;
        largeFont = new Font(fontFamily, 24);
        smallFont = new Font(fontFamily, 12);
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.TOP);
        setId("hud-vitals");
        setMouseTransparent(true);
    }

    void render(double dt, PlayerVitals vitals, double freezeRemaining, RunEconomy economy) {
        clock += dt;
        hitRemaining = Math.max(0, hitRemaining - dt);
        shards.removeIf(shard -> clock - shard.started() >= SHARD_DURATION);
        int capacity = vitals.shieldCapacity();
        int oldShield = Math.min(previousShield, capacity);
        if (previousHealth >= 0 && (vitals.health() < previousHealth || vitals.shield() < oldShield)) {
            hitRemaining = HIT_DURATION;
        }
        for (int i = Math.max(0, vitals.shield()); i < oldShield; i++) burstCrystal(i, capacity);
        previousHealth = vitals.health();
        previousShield = vitals.shield();

        double flash = options.get(VisualOptions.Channel.FLASH);
        double warning = (.5 + .5 * Math.sin(clock * 8)) * flash;
        boolean critical = vitals.health() <= 2;
        boolean poisoned = vitals.poison() >= 0;
        g.clearRect(0, 0, WIDTH, HEIGHT);
        drawHeart(vitals, critical, warning, flash);
        drawHealthTrack(vitals, critical, poisoned, warning);
        drawShield(vitals, capacity);
        drawShards();
        drawStatuses(vitals, freezeRemaining, economy.hudDoses());
    }

    private void drawHeart(PlayerVitals vitals, boolean critical, double warning, double flash) {
        double hit = hitRemaining / HIT_DURATION;
        int shake = grid(4 * hit * options.get(VisualOptions.Channel.SHAKE)
                * Math.sin((HIT_DURATION - hitRemaining) * 58));
        int x = 4 + shake, y = 2;
        stamp(HEART, HEART_KEYS, HEART_PALETTE, x + 2, y + 2, INK, 1);
        stamp(HEART, HEART_KEYS, HEART_PALETTE, x, y, null, 1);
        if (critical && warning > 0) {
            stamp(HEART, HEART_KEYS, HEART_PALETTE, x, y, PINK, warning * .28);
        }
        if (hit > 0 && flash > 0) {
            stamp(HEART, HEART_KEYS, HEART_PALETTE, x, y, WHITE, hit * flash * .9);
        }
        String current = padded(vitals.health());
        String maximum = "/" + padded(vitals.maxHealth());
        int textX = 34, textY = 0;
        drawText(current, textX, textY, largeFont, critical ? PINK.interpolate(WHITE, warning) : WHITE, true);
        int maximumX = textX + textWidth(current, largeFont);
        drawText(maximum, maximumX, textY, largeFont, MUTED, true);
        if (vitals.lastStandAvailable()) drawLastStand(maximumX + textWidth(maximum, largeFont) + 12);
    }

    private void drawLastStand(int x) {
        x = evenCeil(x);
        chamfer(x + 2, 6, 64, 20, 4, SHADOW);
        chamfer(x, 4, 64, 20, 4, GOLD);
        chamfer(x + 2, 6, 60, 16, 2, TROUGH);
        rect(x + 6, 4, 34, 2, GOLD_LIGHT);
        stamp(FEATHER, FEATHER_KEYS, FEATHER_PALETTE, x + 4, 6, null, 1);
        drawText("不屈", x + 26, 8, smallFont, GOLD_LIGHT, false);
    }

    private void drawHealthTrack(PlayerVitals vitals, boolean critical, boolean poisoned, double warning) {
        int x = TRACK_X, y = TRACK_Y;
        chamfer(x + 2, y + 2, TRACK_WIDTH, 16, 4, SHADOW);
        chamfer(x, y, TRACK_WIDTH, 16, 4, INK);
        Color rail = critical ? BEVEL.interpolate(RED_HI, .34 + warning * .46) : BEVEL;
        rect(x + 4, y + 2, TRACK_WIDTH - 8, 2, rail);
        rect(x + 4, y + 12, TRACK_WIDTH - 8, 2, MIDNIGHT);
        rect(x + 2, y + 4, 2, 8, critical ? GOLD.interpolate(RED_HI, warning) : GOLD);
        rect(x + TRACK_WIDTH - 4, y + 4, 2, 8, GOLD);

        int slots = Math.max(1, vitals.maxHealth());
        int slotWidth = (TRACK_WIDTH - 8 - (slots - 1) * 4) / slots / 2 * 2;
        for (int i = 0; i < slots; i++) {
            int slotX = x + 4 + i * (slotWidth + 4);
            boolean lit = i < vitals.health();
            drawHealthCell(slotX, y + 2, slotWidth, lit, i == vitals.health() - 1, poisoned, warning);
        }
    }

    private void drawHealthCell(int x, int y, int width, boolean lit, boolean leading,
                                boolean poisoned, double warning) {
        if (!lit) {
            chamfer(x, y, width, 12, 2, TROUGH);
            rect(x + 2, y, width - 4, 2, MIDNIGHT);
            rect(grid(x + width / 2.0), y + 4, 2, 4, MIDNIGHT);
            return;
        }
        Color top = poisoned ? POISON.interpolate(POISON_HI, warning) : RED_HI;
        Color upper = poisoned ? POISON : RED;
        Color lower = poisoned ? POISON_MID : RED_MID;
        rect(x + 2, y, width - 4, 2, top);
        rect(x, y + 2, width, 4, upper);
        rect(x, y + 6, width, 4, lower);
        rect(x + 2, y + 10, width - 4, 2, poisoned ? POISON_DARK : RED_DARK);
        int streak = grid(width * .28);
        for (int row = 0; row < 5; row++) {
            int offset = streak + 8 - row * 2;
            if (offset + 4 <= width - 2) {
                rect(x + offset, y + row * 2, 4, 2, row < 2 ? (poisoned ? POISON_HI : PINK) : top);
            }
        }
        if (leading) rect(x + width - 2, y + 2, 2, 8, poisoned ? POISON_HI : PINK);
    }

    private int crystalPitch(int capacity) {
        return Math.min(CRYSTAL_PITCH, (WIDTH - CRYSTAL_X - 42) / Math.max(1, capacity) / 2 * 2);
    }

    private void drawShield(PlayerVitals vitals, int capacity) {
        int pitch = crystalPitch(capacity);
        boolean recharging = vitals.shieldRecharging();
        double progress = vitals.shieldRechargeFraction();
        for (int i = 0; i < capacity; i++) {
            boolean fills = i == vitals.shield() && recharging;
            drawCrystal(CRYSTAL_X + i * pitch, CRYSTAL_Y, i < vitals.shield() ? 1 : fills ? progress : 0, fills);
        }
        String count = vitals.shield() + "/" + capacity;
        int countX = CRYSTAL_X + capacity * pitch + 2;
        int countWidth = evenCeil(textWidth(count, smallFont)) + 12;
        chamfer(countX, CRYSTAL_Y, countWidth, 18, 4, INK);
        rect(countX + 6, CRYSTAL_Y + 14, countWidth - 12, 2, MIDNIGHT);
        drawText(count, countX + 6, CRYSTAL_Y + 2, smallFont, ICE_WHITE, false);
    }

    private void drawCrystal(int x, int y, double fill, boolean recharging) {
        int firstFilledRow = 8 - (int) Math.round(fill * 7);
        for (int row = 0; row < CRYSTAL_INSETS.length; row++) {
            int inset = CRYSTAL_INSETS[row];
            rect(x + inset + 2, y + row * 2 + 2, CRYSTAL_WIDTH - inset * 2, 2, SHADOW);
        }
        for (int row = 0; row < CRYSTAL_INSETS.length; row++) {
            int inset = CRYSTAL_INSETS[row];
            int left = x + inset;
            int top = y + row * 2;
            int width = CRYSTAL_WIDTH - inset * 2;
            rect(left, top, width, 2, INK);
            if (row == 0 || row == 8) continue;
            int inside = width - 4;
            if (row < firstFilledRow) {
                rect(left + 2, top, inside, 2, row == 2 ? MIDNIGHT : TROUGH);
                continue;
            }
            boolean meniscus = recharging && row == firstFilledRow;
            Color facet = meniscus ? ICE_WHITE : row < 4 ? ICE_HI : row < 6 ? ICE : ICE_MID;
            Color shaded = meniscus ? ICE_HI : row >= 6 ? ICE_DARK : ICE_MID;
            rect(left + 2, top, inside, 2, shaded);
            int innerFacet = Math.min(inside, row < 4 ? 6 : 8);
            rect(left + 2, top, innerFacet, 2, facet);
            if (fill == 1 && row == 2) rect(left + 4, top, 2, 2, ICE_WHITE);
        }
        if (recharging && options.get(VisualOptions.Channel.LIGHT) > 0) {
            double light = options.get(VisualOptions.Channel.LIGHT);
            g.setGlobalAlpha(light * (.42 + .48 * (.5 + .5 * Math.sin(clock * 10))));
            rect(x + 8, y - 4, 2, 2, ICE_WHITE);
            rect(x + 12, y - 2, 2, 2, ICE);
            g.setGlobalAlpha(1);
        }
    }

    private void burstCrystal(int index, int capacity) {
        int count = (int) Math.ceil(8 * options.get(VisualOptions.Channel.PARTICLES));
        int x = CRYSTAL_X + index * crystalPitch(capacity) + 10;
        for (int i = 0; i < count; i++) {
            double velocityX = (i % 2 == 0 ? 1 : -1) * (20 + i * 7);
            double velocityY = -32 - (i * 13 % 47);
            shards.add(new PrismShard(x, CRYSTAL_Y + 8, velocityX, velocityY, (i < 2 ? 4 : 2), clock));
        }
    }

    private void drawShards() {
        double visibility = options.get(VisualOptions.Channel.PARTICLES);
        for (var shard : shards) {
            double age = clock - shard.started();
            double fade = 1 - age / SHARD_DURATION;
            int x = grid(shard.x() + shard.velocityX() * age);
            int y = grid(shard.y() + shard.velocityY() * age + 160 * age * age);
            g.setGlobalAlpha(visibility * fade);
            rect(x + 2, y + 2, shard.size(), shard.size(), INK);
            rect(x, y, shard.size(), shard.size(), shard.size() == 4 ? ICE_WHITE : ICE);
        }
        g.setGlobalAlpha(1);
    }

    private void drawStatuses(PlayerVitals vitals, double freezeRemaining, List<RunEconomy.HudDose> doses) {
        if (vitals.poison() < 0 && freezeRemaining <= 0 && doses.isEmpty()) return;
        var statuses = new ArrayList<StatusChip>(doses.size() + 2);
        if (vitals.poison() >= 0) {
            statuses.add(new StatusChip("中毒 " + seconds(vitals.poison()), POISON_HI, POISON_MID,
                    vitals.poison() / vitals.poisonDuration(), StatusIcon.POISON));
        }
        if (freezeRemaining > 0) {
            statuses.add(new StatusChip("冰冻 " + seconds(freezeRemaining), ICE_WHITE, ICE_MID, 0, StatusIcon.ICE));
        }
        for (var dose : doses) {
            String title = dose.potion().title;
            String shortName = title.substring(0, title.length() - 1);
            String count = dose.active() ? Integer.toString(dose.battlesRemaining()) : "待" + dose.battlesRemaining();
            statuses.add(new StatusChip(shortName + count + "战", dose.active() ? GOLD_LIGHT : MUTED,
                    dose.active() ? GOLD : BEVEL, 0, StatusIcon.POTION));
        }
        int totalWidth = 2;
        for (var status : statuses) totalWidth += statusWidth(status, false) + 4;
        boolean wrap = totalWidth > WIDTH;
        int x = 2, y = wrap ? 70 : 72, height = wrap ? 12 : 18;
        int columns = wrap ? (statuses.size() + 1) / 2 : statuses.size();
        int maxCompactWidth = (WIDTH - columns * 4) / columns / 2 * 2;
        for (int i = 0; i < statuses.size(); i++) {
            var status = statuses.get(i);
            int width = statusWidth(status, wrap);
            if (wrap) width = Math.min(width, maxCompactWidth);
            if (i == columns) {
                x = 2;
                y += height;
            }
            drawStatusChip(status, x, y, width, height, wrap);
            x += width + 4;
        }
    }

    private int statusWidth(StatusChip status, boolean compact) {
        int padding = compact ? 10 : 22;
        if (status.icon() == StatusIcon.POISON) padding += 4;
        return evenCeil(textWidth(status.title(), smallFont) + padding);
    }

    private void drawStatusChip(StatusChip status, int x, int y, int width, int height, boolean compact) {
        int padding = !compact && status.icon() == StatusIcon.POISON ? 2 : 0;
        height += padding * 2;
        chamfer(x, y, width, height, compact ? 2 : 4, status.edge());
        chamfer(x + 2, y + 2, width - 4, height - 4, 2, STATUS_DARK);
        if (compact) {
            rect(x + 4, y + 4, 2, 4, status.ink());
        } else {
            drawStatusIcon(status.icon(), x + 6 + padding, y + 4 + padding, status.ink(), status.edge());
            if (status.progress() > 0) {
                int run = Math.min(width - 12, grid((width - 12) * status.progress()));
                rect(x + 6, y + height - 4, run, 2, status.ink());
            }
        }
        int textX = (compact ? 8 : 18) + padding;
        int textY = (compact ? 0 : 2) + padding;
        drawText(status.title(), x + textX, y + textY, smallFont, status.ink(),
                false, width - textX - 2);
    }

    private void drawStatusIcon(StatusIcon icon, int x, int y, Color light, Color dark) {
        switch (icon) {
            case POISON -> {
                rect(x + 4, y, 2, 2, light);
                rect(x + 2, y + 2, 4, 2, dark);
                rect(x, y + 4, 8, 4, dark);
                rect(x + 2, y + 4, 2, 2, light);
            }
            case ICE -> {
                rect(x + 4, y, 2, 10, light);
                rect(x, y + 4, 10, 2, light);
                rect(x + 2, y + 2, 6, 6, dark);
                rect(x + 4, y + 4, 2, 2, light);
            }
            case POTION -> {
                rect(x + 2, y, 4, 2, light);
                rect(x + 2, y + 2, 4, 2, dark);
                rect(x, y + 4, 8, 4, dark);
                rect(x + 2, y + 4, 2, 2, light);
            }
        }
    }

    private void stamp(String[] art, String keys, Color[] palette, int x, int y, Color tint, double opacity) {
        g.setGlobalAlpha(opacity);
        for (int row = 0; row < art.length; row++) {
            for (int col = 0; col < art[row].length(); col++) {
                int index = keys.indexOf(art[row].charAt(col));
                if (index >= 0 && (tint == null || index > 0 || tint == INK)) {
                    rect(x + col * 2, y + row * 2, 2, 2, tint == null ? palette[index] : tint);
                }
            }
        }
        g.setGlobalAlpha(1);
    }

    private void drawText(String value, int x, int y, Font font, Color color, boolean outlined) {
        drawText(value, x, y, font, color, outlined, WIDTH - x - 2);
    }

    private void drawText(String value, int x, int y, Font font, Color color, boolean outlined, int maxWidth) {
        g.setFont(font);
        g.setFill(INK);
        if (outlined) {
            g.fillText(value, x - 2, y, maxWidth);
            g.fillText(value, x, y - 2, maxWidth);
            g.fillText(value, x + 2, y, maxWidth);
        }
        g.fillText(value, x + 2, y + 2, maxWidth);
        g.setFill(color);
        g.fillText(value, x, y, maxWidth);
    }

    private int textWidth(String value, Font font) {
        measure.setFont(font);
        measure.setText(value);
        return (int) Math.ceil(measure.getLayoutBounds().getWidth());
    }

    private void chamfer(int x, int y, int width, int height, int cut, Color color) {
        rect(x + cut, y, width - 2 * cut, 2, color);
        if (cut == 4) rect(x + 2, y + 2, width - 4, height - 4, color);
        rect(x, y + cut, width, height - 2 * cut, color);
        rect(x + cut, y + height - 2, width - 2 * cut, 2, color);
    }

    private void rect(int x, int y, int width, int height, Color color) {
        g.setFill(color);
        g.fillRect(x, y, width, height);
    }

    private static int grid(double value) { return (int) Math.round(value / 2) * 2; }
    private static int evenCeil(int value) { return (value + 1) / 2 * 2; }
    private static String padded(int number) { return number < 10 ? "0" + number : Integer.toString(number); }
    private static String seconds(double time) {
        int tenth = (int) Math.ceil(Math.max(0, time) * 10 - 1e-9);
        return tenth / 10 + "." + tenth % 10 + "s";
    }

    private enum StatusIcon { POISON, ICE, POTION }
    private record StatusChip(String title, Color ink, Color edge, double progress, StatusIcon icon) {}
    private record PrismShard(int x, int y, double velocityX, double velocityY, int size, double started) {}
}
