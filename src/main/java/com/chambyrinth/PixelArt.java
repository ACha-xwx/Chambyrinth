package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.Objects;
import java.util.Random;

final class PixelArt {
    // Timber starts at row 14 of the 40 px horizontal tile, drawn 64 world pixels tall.
    static final int HORIZONTAL_BRIDGE_DECK_TOP = 23;
    private final Image bush = load("bush/Bush_blue_flowers1.png");
    private final Image tree = load("tree/Tree1.png");
    private final Image mossTree = load("meadow/Moss_tree1.png");
    private final Image stump = load("meadow/Broken_tree1.png");
    private final Image fern = load("meadow/Fern1_1.png");
    private final Image lowBush = load("meadow/Bush_simple2_2.png");
    private final Image icons = load("hud/Icons.png");
    final javafx.scene.ImageCursor pointer = cursor("0027", 2, 1);
    final javafx.scene.ImageCursor aim = cursor("0057", 7.5, 7.5);
    final javafx.scene.ImageCursor hand = cursor("0058", 6, 1);
    final javafx.scene.ImageCursor adjust = cursor("0001", 7.5, 7.5);
    final javafx.scene.ImageCursor inspect = cursor("0006", 7, 7);
    private final Image pistol = load("gun/4_1.png");
    private final Image shotgun = load("gun/8_1.png");
    private final Image smg = load("gun/6_1.png");
    private final Image smgIcon = load("gun/6_2.png");

    Image weapon(WeaponState.Profile profile) {
        return switch (profile) {
            case PISTOL, EMERGENCY -> pistol;
            case SHOTGUN -> shotgun;
            case SMG -> smg;
        };
    }

    Image weaponIcon(WeaponState.Profile profile) {
        return profile == WeaponState.Profile.SMG ? smgIcon : weapon(profile);
    }

    private javafx.scene.ImageCursor cursor(String id, double hotspotX, double hotspotY) {
        return new javafx.scene.ImageCursor(load("cursor/tile_" + id + ".png"), hotspotX, hotspotY);
    }

    private final Image mapIcons = load("map/tilemap_packed.png");
    private final Image plant = load("plant/Plant1_Idle_with_shadow.png");
    private final Image orc = load("orc/orc1_idle_with_shadow.png");
    private final Image slime = load("slime/Slime1_Idle_with_shadow.png");
    private final Image masonry = load("home/walls_floor.png");
    private final Image furniture = load("home/Interior.png");
    private final Image vendingMachine = load("meadow/vending-machine.png");
    final Image grass = load("home/ground_grass_details.png");
    final Image paving = load("workshop/Walls_interior.png");
    private final Image forge = load("workshop/Forge.png");
    private final Image tools = load("workshop/Interior_objects.png");
    final Image residentIdle = load("resident/Unarmed_Idle_with_shadow.png");
    final Image residentWalk = load("resident/Unarmed_Walk_with_shadow.png");
    final Image masterIdle = load("workshop/Master_Idle.png");
    final Image masterWork = load("workshop/Master.png");
    private final Image bridge = load("bridges/Bridges.png");
    private final Image nearRailTile = extractNearRail();
    private final Image stone = load("meadow/moss-rock.png");
    private final Image chest = load("meadow/reward-chests.png");
    private final Image portal = load("portal/portal_idle_transparent.gif");

    ImageView icon(String icon) {
        int[] pos = switch (icon) {
            case "♥" -> new int[]{80, 0};
            case "◆" -> new int[]{16, 128};
            case "ϟ" -> new int[]{32, 144};
            case "◈" -> new int[]{16, 144};
            default -> new int[]{48, 128};
        };
        return crop(icons, pos[0], pos[1], 16, 16, 24, 24);
    }

    void mapMarker(GraphicsContext g, com.chambyrinth.map.RoomKind kind, double x, double y, int size) {
        int column = switch (kind) {
            case CHEST -> 1;
            case ELITE -> 3;
            case SHOP -> 4;
            case EXIT -> 2;
            default -> -1;
        };
        if (column >= 0) g.drawImage(mapIcons, column * 8, 24, 8, 8, Math.round(x - size / 2.0),
                Math.round(y - size / 2.0), size, size);
    }

    private Image load(String file) {
        return new Image(Objects.requireNonNull(getClass().getResource("/art/" + file), file).toExternalForm());
    }

    void indoorTile(GraphicsContext g, int x, int y, boolean workshop, boolean wood, Random random) {
        if (wood) {
            g.drawImage(paving, 144, 16 * Math.floorMod(y / 16, 4), 16, 16, x, y, 16, 16);
        } else if (workshop) {
            g.drawImage(paving, 240, 144 + random.nextInt(2) * 16, 16, 16, x, y, 16, 16);
        } else {
            g.drawImage(masonry, 112 + random.nextInt(2) * 16, 64 + random.nextInt(2) * 16, 16, 16, x, y, 16, 16);
        }
    }

    private final Image houseDoor = load("home/Doors_windows_animation.png");
    private final Image shopDoor = load("workshop/Doors_windows_animations.png");

    Image doorSheet(boolean workshop) {
        return workshop ? shopDoor : houseDoor;
    }

    Canvas indoorWall(IndoorPlan plan, IndoorPlan.Wall wall, int height) {
        boolean side = wall.kind() == IndoorPlan.Kind.SIDE;
        boolean face = wall.kind() == IndoorPlan.Kind.FACE;
        boolean workshop = plan == IndoorPlan.WORKSHOP;
        Canvas canvas = new Canvas(side ? IndoorPlan.THICKNESS : wall.length(), height);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Image sheet = workshop ? paving : masonry;
        if (side) {
            for (int y = 0; y < height; y += 16) {
                int span = Math.min(16, height - y);
                g.drawImage(sheet, 48, 16, 4, span, 0, y, 4, span);
            }
        } else {
            for (int x = 0; x < wall.length(); x += 16) {
                int span = Math.min(16, wall.length() - x);
                if (face || wall.kind() == IndoorPlan.Kind.DOOR) {
                    int sx = workshop ? 32 + x % 64 : 52;
                    if (workshop && wall.y() == -128 && x >= 112 && x < 160)
                        sx = 96 + x - 112;
                    g.drawImage(sheet, sx, workshop ? 128 : 0, span, height, x, 0, span, height);
                } else {
                    g.drawImage(sheet, 52, 0, span, 4, x, 0, span, 4);
                }
            }
            if (face && plan == IndoorPlan.HOME && wall.y() == -160) {
                for (int x : new int[]{52, 114})
                    g.drawImage(masonry, 87, 67, 16, 20, x, 14, 16, 20);
            }
        }
        return canvas;
    }

    Canvas bridge(int length, boolean horizontal) {
        Canvas canvas = new Canvas(horizontal ? length : 64, horizontal ? 64 : length);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        // One stone sill spans each wall footprint. Timber begins at the outside face.
        for (int end : new int[]{0, length - 16}) {
            for (int cross = 0; cross < 64; cross += 16) {
                int x = horizontal ? end : cross;
                int y = horizontal ? cross : end;
                g.drawImage(masonry, 112, 64, 16, 16, x, y, 16, 16);
            }
            // Cap both rail ends with stone shoulders across the full wall footprint.
            for (int cross : new int[]{0, 56}) {
                int x = horizontal ? end : cross, y = horizontal ? cross : end;
                int w = horizontal ? 16 : 8;
                int h = !horizontal ? 16 : cross == 0 ? HORIZONTAL_BRIDGE_DECK_TOP : 8;
                g.setFill(Color.web("#817e70"));
                g.fillRect(x, y, w, h);
                g.setFill(Color.web("#aaa58d"));
                g.fillRect(x + 1, y + 1, w - 2, h - 3);
                g.setFill(Color.web("#d3caae"));
                g.fillRect(x + 1, y + 1, w - 2, 1);
            }
        }
        for (int offset = 16; offset < length - 16; offset += 32) {
            int span = Math.min(32, length - 16 - offset);
            // Native transparent margins and posts are part of each repeating section.
            if (horizontal) g.drawImage(bridge, 312, 354, span, 40, offset, 0, span, 64);
            else g.drawImage(bridge, 223, 366, 33, span, 0, offset, 64, span);
        }
        return canvas;
    }

    void drawBridgeSection(GraphicsContext g,int x,int y) {
        g.drawImage(bridge,312,354,32,40,x,y,32,32);
    }

    ImageView meadowObstacle(com.chambyrinth.map.RoomTemplate.Obstacle obstacle) {
        return switch (obstacle.kind()) {
            case TREE -> ((obstacle.x() ^ obstacle.y()) & 1) == 0 ? fixture("tree")
                    : crop(mossTree,33,26,61,71,61,71);
            case STUMP -> crop(stump,5,1,23,28,23,28);
            case ROCK -> {
                int width=obstacle.width()*16+6;
                yield crop(stone,0,0,38,26,width,(width*7)/10);
            }
        };
    }

    ImageView meadowShrub(int variant) {
        return switch (variant) {
            case 0 -> crop(fern,12,14,40,34,30,26);
            case 1 -> crop(lowBush,6,5,21,22,21,22);
            default -> crop(bush,15,15,35,36,24,25);
        };
    }

    // Trace the near rail's dark top outline in the horizontal bridge tile.
    // Its raised post and the gaps between pickets have different heights.
    private Image extractNearRail() {
        var pixels = bridge.getPixelReader();
        int outline = pixels.getArgb(312 + 15, 354 + 23);
        var tile = new WritableImage(32, 40);
        for (int x = 0; x < 32; x++) {
            int y = 23;
            while (y < 40 && pixels.getArgb(312 + x, 354 + y) != outline) y++;
            if (y < 40) tile.getPixelWriter().setPixels(x, y, 1, 40 - y, pixels, 312 + x, 354 + y);
        }
        return tile;
    }

    Canvas bridgeNearRail(int length) {
        Canvas rail = new Canvas(length, 64);
        var g = rail.getGraphicsContext2D();
        g.setImageSmoothing(false);
        // Same scale, repeat origin and stone-sill clearance as the deck below.
        for (int offset = 16; offset < length - 16; offset += 32) {
            int span = Math.min(32, length - 16 - offset);
            g.drawImage(nearRailTile, 0, 0, span, 40, offset, 0, span, 64);
        }
        return rail;
    }

    ImageView fixture(String id) {
        return switch (id) {
            case "改枪老虎机" -> crop(forge, 8, 14, 46, 78, 46, 78);
            case "bush" -> crop(bush, 15, 15, 35, 36, 35, 36);
            case "tree" -> crop(tree, 33, 25, 62, 74, 62, 74);
            case "plant" -> crop(plant, 12, 12, 40, 40, 40, 40);
            case "orc" -> crop(orc, 8, 10, 42, 40, 42, 40);
            case "slime" -> crop(slime, 20, 16, 28, 30, 48, 52);
            case "bed" -> crop(furniture, 50, 0, 24, 39, 36, 58);
            case "shelf" -> crop(furniture, 164, 80, 26, 45, 39, 67);
            case "商店" -> crop(vendingMachine, 0, 0, 52, 64, 52, 64);
            case "table" -> crop(furniture, 8, 145, 65, 56, 78, 67);
            case "精英房" -> crop(furniture, 0, 144, 74, 56, 56, 42);
            case "试射靶" -> crop(tools, 114, 262, 60, 44, 60, 44);
            case "pantry" -> crop(furniture, 6, 85, 51, 55, 61, 66);
            case "stairs" -> crop(furniture, 2, 9, 43, 59, 43, 59);
            case "crates" -> crop(furniture, 53, 49, 26, 24, 32, 30);
            case "harvest-mark", "rotor-note" -> {
                Image mark = load("room-study/"+id+".png");
                int width = (int)mark.getWidth(), height = (int)mark.getHeight();
                yield crop(mark, 0, 0, width, height, width, height);
            }
            case "weapon-rack" -> crop(furniture, 146, 136, 34, 32, 42, 40);
            case "display-counter" -> crop(tools, 15, 4, 163, 25, 155, 24);
            case "display-end" -> crop(tools, 58, 70, 36, 58, 32, 52);
            case "nightstand" -> crop(furniture, 84, 36, 26, 38, 31, 46);
            case "plant-pot" -> crop(furniture, 8, 375, 16, 17, 24, 26);
            case "home-rug" -> {
                ImageView rug = crop(furniture, 12, 280, 90, 79, 144, 126);
                // Four separate tile swatches share the corners of the rug's atlas rectangle.
                rug.setClip(new javafx.scene.shape.Polygon(24, 0, 120, 0, 144, 24, 144, 102,
                        120, 126, 24, 126, 0, 102, 0, 24));
                yield rug;
            }
            case "low-table" -> crop(furniture, 117, 176, 39, 35, 47, 42);
            case "chair-left" -> crop(furniture, 13, 208, 11, 24, 14, 30);
            case "chair-right" -> crop(furniture, 41, 208, 11, 24, 14, 30);
            case "bed-rug" -> crop(furniture, 126, 297, 52, 62, 65, 78);
            case "coal" -> crop(tools, 166, 201, 40, 43, 40, 43);
            case "supply-shelf" -> crop(tools, 12, 131, 36, 53, 36, 53);
            case "stock" -> crop(tools, 8, 331, 52, 43, 52, 43);
            case "shop-mat" -> crop(tools, 6, 397, 53, 30, 80, 45);
            case "宝箱" -> crop(chest, 0, 0, 36, 36, 36, 36);
            case "首领宝箱" -> crop(chest, 0, 36, 36, 36, 36, 36);
            case "传送门" -> crop(portal, 0, 0, (int) portal.getWidth(), (int) portal.getHeight(),
                    com.chambyrinth.map.MeadowLayout.PORTAL_WIDTH, com.chambyrinth.map.MeadowLayout.PORTAL_HEIGHT);
            default -> crop(masonry, 114, 93, 30, 34, 36, 42);
        };
    }

    void showOpenedChest(ImageView view) {
        // Each row is a chest style. The open frame sits beside the closed frame.
        view.setViewport(new Rectangle2D(36, view.getViewport().getMinY(), 36, 36));
    }

    private ImageView crop(Image sheet, int x, int y, int w, int h, int width, int height) {
        ImageView view = new ImageView(sheet);
        view.setViewport(new Rectangle2D(x, y, w, h));
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setSmooth(false);
        return view;
    }
}
