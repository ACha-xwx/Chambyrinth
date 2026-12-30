package com.chambyrinth;

import com.chambyrinth.GrassEnemy.EliteType;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;

import java.util.Arrays;
import java.util.Random;

final class BestiaryPanel extends FieldGuidePanel {
    private static final double[] SLIME_PHASE = {0.0, 0.35, 0.68};
    private static final int[] SLIME_ORDER = {0, 2, 1};
    private static Image[] cachedSlimeIdle;

    private final EnemyArt art = new EnemyArt();
    private final int stage;

    private static Image[] slimeIdleSheets() {
        if (cachedSlimeIdle == null) {
            cachedSlimeIdle = new Image[]{
                    SlimeBattle.sheet(0, "Idle"),
                    SlimeBattle.sheet(1, "Idle"),
                    SlimeBattle.sheet(2, "Idle")
            };
        }
        return cachedSlimeIdle;
    }

    BestiaryPanel(String font, int stage, Runnable journal, Runnable depart) {
        super(font, "怪物手记   1-" + stage, journal, depart, "本关新怪物", "普通怪物", "精英怪物");
        this.stage = stage;
        display(0);
    }

    @Override
    void populate(int tab) {
        if (tab == 2) {
            var elites = Arrays.stream(EliteType.values()).filter(t -> t != EliteType.NONE).toList();
            for (var type : elites) {
                addCard(MillStory.eliteEntry(type), Badge.elite(), animatedEnemy(art, EnemyKind.RED_BUD, type));
            }
            return;
        }
        var kinds = tab == 0 ? GrassRoster.introduced(stage) : GrassRoster.available(stage);
        boolean boss = tab == 0 && (stage == 4 || stage == 5);
        for (var kind : kinds) {
            addCard(MillStory.entry(kind), Badge.normal(), animatedEnemy(art, kind, EliteType.NONE));
        }
        if (boss) {
            var bossEntry = stage == 4
                    ? new MillStory.Entry(MillBattle.NAME, "躲开红圈，打中发亮的轮轴就能打断重碾。")
                    : new MillStory.Entry(SlimeIntroduction.NAME, "青色结冰，紫色带毒，金色起火。");
            addCard(bossEntry, Badge.boss(), animatedBoss(stage));
        }
    }

    /** Reusable zero-allocation living portrait driven by the species' real Idle sprite frames. */
    static Portrait animatedEnemy(EnemyArt art, EnemyKind kind, EliteType type) {
        if (type == EliteType.TWIN_HEART) {
            var crimson = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            var azure = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            GrassEnemy.bindTwins(crimson, azure);
            var leftSprite = art.createSprite(crimson);
            var rightSprite = art.createSprite(azure);
            return new Portrait() {
                @Override public void draw(GraphicsContext g, int x, int y, int size) {
                    drawAnimated(g, x, y, size, 0);
                }
                @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                    double safe = PauseSubmenu.sanitizeClock(clock);
                    crimson.time = safe;
                    azure.time = safe + 0.35;
                    art.draw(leftSprite, crimson);
                    art.draw(rightSprite, azure);
                    drawTwinPair(g, leftSprite, rightSprite, x, y, size, safe);
                }
                @Override public boolean animated() { return true; }
            };
        }
        var mob = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
        var sprite = art.createSprite(mob);
        return new Portrait() {
            @Override public void draw(GraphicsContext g, int x, int y, int size) {
                drawAnimated(g, x, y, size, 0);
            }
            @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                mob.time = PauseSubmenu.sanitizeClock(clock);
                art.draw(sprite, mob);
                drawSingleSprite(g, mob, sprite, x, y, size);
            }
            @Override public boolean animated() { return true; }
        };
    }

    /** Living Boss portrait: reverse-rotating Millstone wheel (stage 4) or staggered tri-Slime idle (stage 5). */
    static Portrait animatedBoss(int stage) {
        if (stage == 4) {
            return new Portrait() {
                @Override public void draw(GraphicsContext g, int x, int y, int size) {
                    drawAnimated(g, x, y, size, 0);
                }
                @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                    double safe = PauseSubmenu.sanitizeClock(clock);
                    g.save();
                    g.translate(x, y);
                    g.scale(size / 120.0, size / 120.0);
                    MillBattle.drawModel(g, -safe * 2.15, false, false);
                    g.restore();
                }
                @Override public boolean animated() { return true; }
            };
        }
        Image[] sheets = slimeIdleSheets();
        return new Portrait() {
            @Override public void draw(GraphicsContext g, int x, int y, int size) {
                drawAnimated(g, x, y, size, 0);
            }
            @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                double safe = PauseSubmenu.sanitizeClock(clock);
                g.save();
                g.translate(x, y);
                g.scale(size / 120.0, size / 120.0);
                for (int i : SLIME_ORDER) {
                    int cols = Math.max(1, (int) (sheets[i].getWidth() / 64));
                    int col = Math.floorMod((int) (safe * 5.2 + SLIME_PHASE[i] * cols), cols);
                    g.drawImage(sheets[i], col * 64 + 14, 8, 36, 40, 34 * i - 8, i == 1 ? 46 : 0, 68, 76);
                }
                g.restore();
            }
            @Override public boolean animated() { return true; }
        };
    }

    static void drawEnemy(GraphicsContext g, EnemyArt art, EnemyKind kind, EliteType type, int x, int y, int size) {
        if (type == EliteType.TWIN_HEART) {
            var crimson = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            var azure = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            GrassEnemy.bindTwins(crimson, azure);
            drawTwinPair(g, art.createSprite(crimson), art.createSprite(azure), x, y, size, 0);
            return;
        }
        var mob = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
        drawSingleSprite(g, mob, art.createSprite(mob), x, y, size);
    }

    private static void drawTwinPair(GraphicsContext g, ImageView leftSprite, ImageView rightSprite,
                                     int x, int y, int size, double clock) {
        var lc = leftSprite.getViewport();
        var rc = rightSprite.getViewport();
        double twinSize = size * .72;
        double top = y + (size - twinSize) * .62;
        g.drawImage(leftSprite.getImage(), lc.getMinX() + 8, lc.getMinY(), 48, 48, x - 2, top, twinSize, twinSize);
        g.drawImage(rightSprite.getImage(), rc.getMinX() + 8, rc.getMinY(), 48, 48, x + size - twinSize + 2, top, twinSize, twinSize);
        double pulse = 0.72 + 0.28 * Math.sin(clock * 6.0);
        double hy = top + twinSize * (29.0 / 48.0);
        double hx1 = x - 2 + twinSize * (24.0 / 48.0);
        double hx2 = x + size - twinSize + 2 + twinSize * (24.0 / 48.0);
        g.setStroke(Color.web("#ff5284", .85 * pulse));
        g.setLineWidth(3.0);
        g.strokeLine(hx1, hy - 1.2, hx2, hy - 1.2);
        g.setStroke(Color.web("#38deff", .85 * pulse));
        g.strokeLine(hx1, hy + 1.2, hx2, hy + 1.2);
        g.setStroke(Color.web("#fffdf4", .95));
        g.setLineWidth(1.4);
        g.strokeLine(hx1, hy, hx2, hy);
    }

    private static void drawSingleSprite(GraphicsContext g, GrassEnemy mob, ImageView sprite, int x, int y, int size) {
        var clip = sprite.getViewport();
        if (mob.isScavenger()) {
            g.drawImage(sprite.getImage(), clip.getMinX() + 16, clip.getMinY() + 13, 32, 32, x, y, size, size);
            return;
        }
        int crop = mob.vineElite || mob.supportElite || mob.vortexElite ? 64 : mob.elite ? 48 : 40;
        g.drawImage(sprite.getImage(), clip.getMinX() + (64 - crop) / 2,
                clip.getMinY() + (crop == 40 ? 6 : 0), crop, crop, x, y, size, size);
    }

    static void drawBoss(GraphicsContext g, int stage, int x, int y, int size) {
        g.save();
        g.translate(x, y);
        g.scale(size / 120., size / 120.);
        if (stage == 4) MillBattle.drawModel(g, 0, false, false);
        else for (int i : new int[]{0, 2, 1})
            g.drawImage(SlimeBattle.sheet(i, "Idle"), 14, 8, 36, 40, 34 * i - 8, i == 1 ? 46 : 0, 68, 76);
        g.restore();
    }
}
