package com.chambyrinth;

import com.chambyrinth.GrassEnemy.EliteType;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;

import java.util.Arrays;
import java.util.Random;
import java.util.Set;

final class BestiaryPanel extends FieldGuidePanel {
    private static final double[] SLIME_PHASE = {0.0, 0.35, 0.68};
    private static final int[] SLIME_ORDER = {0, 2, 1};
    private static Image[] cachedSlimeIdle;

    private final EnemyArt art = new EnemyArt();
    private final int stage;
    private final Set<String> knownEnemies;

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
        this(font, stage, (Set<String>) null, journal, depart);
    }

    BestiaryPanel(String font, int stage, PlayerProfile profile, Runnable journal, Runnable depart) {
        this(font, stage, profile == null ? null : profile.enemies, journal, depart);
    }

    BestiaryPanel(String font, int stage, Set<String> knownEnemies, Runnable journal, Runnable depart) {
        super(font, "怪物图鉴   1-" + stage, journal, depart, "本关新怪物", "普通怪物", "精英怪物");
        this.stage = stage;
        this.knownEnemies = knownEnemies;
        display(0);
    }

    private boolean isKnown(EnemyKind kind, EliteType type) {
        if (knownEnemies == null) return true;
        if (kind == null) return knownEnemies.contains(ChambyrinthApp.bossKey(stage));
        if (type != EliteType.NONE) return knownEnemies.contains(type.name());
        return knownEnemies.contains(kind.name());
    }

    @Override
    void populate(int tab) {
        if (tab == 2) {
            var elites = Arrays.stream(EliteType.values()).filter(t -> t != EliteType.NONE).toList();
            for (var type : elites) {
                if (isKnown(EnemyKind.RED_BUD, type)) {
                    addCard(MillStory.eliteEntry(type), Badge.elite(), animatedEnemy(art, EnemyKind.RED_BUD, type));
                } else {
                    addLockedCard("尚未遭遇，遇见后自动解锁。", Badge.locked(),
                            (g, x, y, size) -> drawEnemySilhouette(g, art, EnemyKind.RED_BUD, type, x, y, size));
                }
            }
            return;
        }
        var kinds = tab == 0 ? GrassRoster.introduced(stage) : GrassRoster.available(stage);
        boolean boss = tab == 0 && (stage == 3 || stage == 4 || stage == 5);
        for (var kind : kinds) {
            if (isKnown(kind, EliteType.NONE)) {
                addCard(MillStory.entry(kind), Badge.normal(), animatedEnemy(art, kind, EliteType.NONE));
            } else {
                addLockedCard("尚未遭遇，遇见后自动解锁。", Badge.locked(),
                        (g, x, y, size) -> drawEnemySilhouette(g, art, kind, EliteType.NONE, x, y, size));
            }
        }
        if (boss) {
            if (isKnown(null, EliteType.NONE)) {
                var bossEntry = switch (stage) {
                    case 3 -> new MillStory.Entry(DealerBattle.NAME, "机灵出的考题。打亮盘停轮，中排凑出两个「故障」就会炸膛。半血后斜线也算。");
                    case 4 -> new MillStory.Entry(MillBattle.NAME, "躲开红圈，打中发亮的轮轴就能打断重碾。");
                    default -> new MillStory.Entry(SlimeIntroduction.NAME, "青色结冰，紫色带毒，金色起火。");
                };
                addCard(bossEntry, Badge.boss(), animatedBoss(stage));
            } else {
                addLockedCard("尚未交手，遭遇首领后自动解锁。", Badge.locked(),
                        (g, x, y, size) -> drawBossSilhouette(g, stage, x, y, size));
            }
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

    /** Living Boss portrait: Thousand-Hand Dealer (stage 3), Millstone (stage 4), or tri-Slime (stage 5). */
    static Portrait animatedBoss(int stage) {
        if (stage == 3) {
            return new Portrait() {
                @Override public void draw(GraphicsContext g, int x, int y, int size) {
                    drawAnimated(g, x, y, size, 0);
                }
                @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                    double safe = PauseSubmenu.sanitizeClock(clock);
                    g.save();
                    g.translate(x, y);
                    g.scale(size / 120.0, size / 120.0);
                    DealerBattle.drawPortrait(g, safe, false);
                    g.restore();
                }
                @Override public boolean animated() { return true; }
            };
        }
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

    static void drawBoss(GraphicsContext g, boolean millBoss, int x, int y, int size) {
        drawBoss(g, millBoss ? 4 : 5, x, y, size);
    }

    static void drawBoss(GraphicsContext g, int stage, int x, int y, int size) {
        g.save();
        g.translate(x, y);
        g.scale(size / 120., size / 120.);
        if (stage == 3) DealerBattle.drawPortrait(g, 0, false);
        else if (stage == 4) MillBattle.drawModel(g, 0, false, false);
        else for (int i : new int[]{0, 2, 1})
            g.drawImage(SlimeBattle.sheet(i, "Idle"), 14, 8, 36, 40, 34 * i - 8, i == 1 ? 46 : 0, 68, 76);
        g.restore();
    }

    static void drawEnemySilhouette(GraphicsContext g, EnemyArt art, EnemyKind kind, EliteType type, int x, int y, int size) {
        if (type == EliteType.TWIN_HEART) {
            var crimson = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            var azure = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
            GrassEnemy.bindTwins(crimson, azure);
            var ls = art.createSprite(crimson);
            var rs = art.createSprite(azure);
            var lc = ls.getViewport();
            var rc = rs.getViewport();
            var lSil = darkSilhouette("elite:TWIN_L", ls.getImage(), (int) lc.getMinX() + 8, (int) lc.getMinY(), 48, 48);
            var rSil = darkSilhouette("elite:TWIN_R", rs.getImage(), (int) rc.getMinX() + 8, (int) rc.getMinY(), 48, 48);
            double twinSize = size * .64;
            double top = y + (size - twinSize) * .55;
            g.setImageSmoothing(false);
            g.drawImage(lSil, x + 1, top, twinSize, twinSize);
            g.drawImage(rSil, x + size - twinSize - 1, top, twinSize, twinSize);
            return;
        }
        var mob = new GrassEnemy(kind, type, Point2D.ZERO, new Random(0));
        var sprite = art.createSprite(mob);
        var clip = sprite.getViewport();
        String key = type != EliteType.NONE ? "elite:" + type.name() : "enemy:" + kind.name();
        int sx, sy, sw, sh;
        if (mob.isScavenger()) {
            sx = (int) clip.getMinX() + 16; sy = (int) clip.getMinY() + 13; sw = 32; sh = 32;
        } else {
            int crop = mob.vineElite || mob.supportElite || mob.vortexElite ? 64 : mob.elite ? 48 : 40;
            sx = (int) clip.getMinX() + (64 - crop) / 2;
            sy = (int) clip.getMinY() + (crop == 40 ? 6 : 0);
            sw = crop; sh = crop;
        }
        var sil = darkSilhouette(key, sprite.getImage(), sx, sy, sw, sh);
        drawFitted(g, sil, x, y, size, .86);
    }

    static void drawBossSilhouette(GraphicsContext g, int stage, int x, int y, int size) {
        if (stage == 3) {
            var sil = darkSilhouette("boss:DEALER", DealerBattle.idleSheet(), 0, 0, DealerBattle.CELL_W, DealerBattle.CELL_H);
            drawFitted(g, sil, x, y, size, .92);
            return;
        }
        if (stage == 4) {
            double cx = x + size / 2.0, cy = y + size / 2.0, r = size * 0.36;
            g.setFill(Color.web("#2D4866"));
            g.fillOval(cx - r - 2, cy - r - 2, (r + 2) * 2, (r + 2) * 2);
            g.setFill(Color.web("#060A10"));
            g.fillOval(cx - r, cy - r, r * 2, r * 2);
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5 - Math.PI / 2;
                double ox = cx + Math.cos(a) * (r * 0.92), oy = cy + Math.sin(a) * (r * 0.92);
                g.setFill(Color.web("#2D4866"));
                g.fillRect(ox - 6, oy - 6, 12, 12);
                g.setFill(Color.web("#060A10"));
                g.fillRect(ox - 4, oy - 4, 8, 8);
            }
            return;
        }
        g.save();
        g.translate(x, y);
        g.scale(size / 120., size / 120.);
        for (int i : new int[]{0, 2, 1}) {
            var sil = darkSilhouette("boss:SLIME_" + i, SlimeBattle.sheet(i, "Idle"), 14, 8, 36, 40);
            g.drawImage(sil, 34 * i - 8, i == 1 ? 46 : 0, 68, 76);
        }
        g.restore();
    }
}
