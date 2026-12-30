package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Fixed beside the reserve weapon, between the attachment slots and the potion. */
final class SwitchPrompt extends Canvas {
    private static final int W = 134, H = 36;
    private static final Color INK = Color.web("#050A14");
    private static final Color FACE = Color.web("#0A1524", .96);
    private static final Color RULE = Color.web("#1D3248");
    private static final Color PERFECT = Color.web("#FFE080"), PERFECT_RIM = Color.web("#D6A03E");
    private static final Color QUICK = Color.web("#58E6FF"), QUICK_RIM = Color.web("#365280");
    private static final Color PAPER = Color.web("#EDF7FD");

    private String lastHeader;
    private SwitchCombo.Skill lastSkill;
    private boolean lastPerfect;

    SwitchPrompt(String font) {
        super(W, H);
        relocate(58, 284);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        var g = getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setFont(Font.font(font, 11));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
    }

    void update(WeaponState guns) {
        update(guns, "Q");
    }

    void update(WeaponState guns, String switchKey) {
        var combo = guns.combos;
        var next = guns.nextUnlockedWeapon();
        var option = combo.preview(guns.equipped(), next);
        var move = option != null ? option : combo.active() != null ? combo.active() : combo.feedback();
        if (move == null) {
            lastHeader = null;
            lastSkill = null;
            setVisible(false);
            setAccessibleText(null);
            return;
        }
        String key = option != null ? "[" + switchKey + "] " : "";
        String state = "";
        if (option == null && combo.active() == move && move.automaticRounds() == 0)
            state = move.sustained() ? "  生效中" : "  下一枪";
        var skill = move.skill();
        boolean perfect = move.perfect();
        String header = key + move.grade() + state;
        if (isVisible() && header.equals(lastHeader) && skill == lastSkill && perfect == lastPerfect) return;
        lastHeader = header;
        lastSkill = skill;
        lastPerfect = perfect;

        Color accent = perfect ? PERFECT : QUICK;
        Color rim = perfect ? PERFECT_RIM : QUICK_RIM;

        var g = getGraphicsContext2D();
        g.clearRect(0, 0, W, H);
        // Stepped V3 cut-corner plaque matching CombatLoadoutHud.
        WorkshopFramePainter.fillOctagon(g, 0, 0, W, H, 4, INK);
        WorkshopFramePainter.fillOctagon(g, 2, 2, W - 2, H - 2, 2, rim);
        g.setFill(FACE);
        g.fillRect(4, 4, W - 8, H - 8);
        // Top highlight bar + left accent stripe + divider rule.
        g.setFill(accent);
        g.fillRect(6, 2, W - 12, 2);
        g.fillRect(2, 6, 2, H - 12);
        g.setFill(RULE);
        g.fillRect(6, 17, W - 12, 1);

        // Header line: grade / key prompt.
        shadowText(g, header, 68, 10, 122, accent);

        // Route row (y=19..32): source weapon/shield -> target weapon + skill title.
        if (skill.from == null) {
            drawMiniShield(g, 12, 20, accent);
        } else {
            CodexPanel.drawTrimmedCrisp(g, PixelArt.weaponSprite(skill.from), 7, 20, 24, 12, 1);
        }
        drawArrow(g, 33, 25, accent);
        CodexPanel.drawTrimmedCrisp(g, PixelArt.weaponSprite(skill.to), 44, 20, 24, 12, 1);
        shadowText(g, skill.title, 100, 26, 58, PAPER);

        setAccessibleText(key + move.label() + state);
        setVisible(true);
    }

    private static void drawMiniShield(GraphicsContext g, int x, int y, Color color) {
        // 12x12 crisp mini parry shield strictly inside y=20..32 (zero bottom clipping).
        g.setFill(INK);
        g.fillRect(x, y, 12, 8);
        g.fillRect(x + 2, y + 8, 8, 2);
        g.fillRect(x + 4, y + 10, 4, 2);
        g.setFill(color);
        g.fillRect(x + 2, y + 2, 8, 6);
        g.fillRect(x + 4, y + 8, 4, 2);
        g.setFill(Color.web("#E2FAFF"));
        g.fillRect(x + 3, y + 2, 6, 2);
    }

    private static void drawArrow(GraphicsContext g, int x, int y, Color color) {
        // Crisp 2px pixel right-pointing arrow -> with full 1px ink outline including tip.
        g.setFill(INK);
        g.fillRect(x - 1, y, 11, 4);
        g.fillRect(x + 4, y - 2, 4, 8);
        g.setFill(color);
        g.fillRect(x, y + 1, 7, 2);
        g.fillRect(x + 5, y - 1, 2, 6);
        g.fillRect(x + 7, y + 1, 2, 2);
    }

    private static void shadowText(GraphicsContext g, String text, double x, double y, double maxW, Color fill) {
        g.setFill(INK);
        g.fillText(text, x + 1, y + 1, maxW);
        g.setFill(fill);
        g.fillText(text, x, y, maxW);
    }
}
