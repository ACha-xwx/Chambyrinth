package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.Locale;

/** The left combat controls share a fixed 2px grid and the gameplay clock. */
final class CombatLoadoutHud extends Group {
    static final int WIDTH = 196, HEIGHT = 354;

    private static final int CELL = 2;
    private static final int ENERGY_X = 4, ENERGY_BOTTOM = 194;
    private static final int ENERGY_DEPTH = 14;
    private static final int REFLECT_X = 38, REFLECT_WIDTH = 12, REFLECT_TOP = 24, REFLECT_BOTTOM = 190;
    private static final int SLOT_X = 60;
    private static final Color MINT = Color.web("#70E3DC"), READY = Color.web("#FFD27C");
    private static final String[] SLOT_ICON = {
            "..KKKKKK..", ".KWWWWWHK.", "KHHFFFFFMK", "KFKKKKKKFK", "KFWFWFWFMK",
            "KFWFWFWFMK", "KFKKKKKKFK", "KMFFFFFMDK", ".KMMMMMDK.", "..KKKKKK.."
    };
    private static final int BADGE_TOP = 2, BADGE_SIZE = 20;
    private static final int DASH_X = 102, DASH_Y = 164, DASH_RADIUS = 18;
    private static final double TURN = Math.PI * 2;
    private static final Color INK = Color.web("#050A14");
    private static final Color NAVY = Color.web("#0C1728", .93);
    private static final Color STEEL = Color.web("#375274");
    private static final Color SILVER = Color.web("#A5C2DD");
    private static final Color WHITE = Color.web("#EDF7FD");
    private static final Color GOLD = Color.web("#F6BC50");
    private static final Color GOLD_LIGHT = Color.web("#FFE49A");
    private static final Color AMBER = Color.web("#BA612B");
    private static final Color CYAN = Color.web("#4BE0F6");
    private static final Color CYAN_DARK = Color.web("#16415A");
    private static final Color REFLECT_STANDBY = Color.web("#327789");
    private static final Color REFLECT_STANDBY_RIM = Color.web("#528C9F");
    private static final Color ICE = Color.web("#8ADCFF");
    private static final Color ICE_DARK = Color.web("#254D78");
    private static final Color RED = Color.web("#FF7B92");
    private static final Color RESERVE_ORANGE = Color.web("#E07C2E");
    private static final Color MUTE = Color.web("#91A6C7");
    private static final Color DIM = Color.web("#17253F");
    private static final String[] BOLT_ICON = {
            "....KKKK..",
            "...KWHFK..",
            "..KWHFFK..",
            ".KWHFFKKKK",
            "KWHFFFFMDK",
            "KKKKFFMDK.",
            "...KFFDK..",
            "..KFFDK...",
            ".KMDKK....",
            "..KK......"
    };
    private static final String[] SHIELD_ICON = {
            ".KKKKKKKK.",
            "KRWWWWWWRK",
            "KRMHWWFMRK",
            "KRMHWWFMRK",
            "KRMHWWFMRK",
            ".KRMFFMRK.",
            ".KRMDDMRK.",
            "..KRMMRK..",
            "...KRRK...",
            "....KK...."
    };
    private static final BadgeTones BOLT_NORMAL = new BadgeTones("#FFFCE4", "#FFE49A", "#CC802C", "#8A481A");
    private static final BadgeTones BOLT_EXTENDED = new BadgeTones("#F4FEFF", "#B6F6FF", "#269CC6", "#165C86");
    private static final BadgeTones BOLT_RESERVE = new BadgeTones("#FFECBA", "#FFBC5C", "#B05220", "#6E2C14");
    private static final BadgeTones BOLT_EMERGENCY = new BadgeTones("#FFEEF2", "#FF92A6", "#A82444", "#68142E");
    private static final BadgeTones SHIELD_STANDBY = new BadgeTones("#DEFAFF", "#70CCE0", "#225E78", "#143C56");
    private static final BadgeTones SHIELD_RAISED = new BadgeTones("#FFFFFF", "#DAFDFF", "#2CB6E0", "#167AAC");
    private static final BadgeTones SHIELD_DEPLETED = new BadgeTones("#FFB1C4", "#FF557F", "#991E49", "#40132F");
    private static final Color SHIELD_STANDBY_FACE = Color.web("#3A8AA0"), SHIELD_STANDBY_EDGE = Color.web("#92B6D6");
    private static final Color SHIELD_RAISED_FACE = Color.web("#58E6FF"), SHIELD_RAISED_EDGE = Color.web("#F0FAFF");
    private static final Color SHIELD_DEPLETED_FACE = Color.web("#631831"), SHIELD_DEPLETED_EDGE = Color.web("#FF7B92");
    private static final WeaponMod.Slot[] MOD_SLOTS = WeaponMod.Slot.values();
    private static final Image POTIONS = new Image(CombatLoadoutHud.class
            .getResource("/art/economy/stock.png").toExternalForm());

    private final Canvas canvas = new Canvas(WIDTH, HEIGHT);
    private final Rectangle energyAnchor = new Rectangle(14, 102, 4, 4);
    private final GraphicsContext brush = canvas.getGraphicsContext2D();
    private final PixelArt art;
    private final Font energyFont;
    private final Font labelFont;
    private double clock;
    private String readout = "";
    private final java.util.Queue<ModLink> discoveries=new java.util.ArrayDeque<>();
    private double discoveryTime;
    private String discoveryText;

    void discover(ModLink link) { discoveries.add(link); }

    private record BadgeTones(Color white, Color highlight, Color mid, Color dark) {
        BadgeTones(String white, String highlight, String mid, String dark) {
            this(Color.web(white), Color.web(highlight), Color.web(mid), Color.web(dark));
        }
    }

    private final InputRouter router;

    CombatLoadoutHud(String fontFamily, PixelArt art) {
        this(fontFamily,art,new InputRouter(null));
    }

    CombatLoadoutHud(String fontFamily, PixelArt art, InputRouter router) {
        this.router = router;
        this.art = art;
        energyFont = new Font(fontFamily, 16);
        labelFont = new Font(fontFamily, 12);
        setId("hud-equipment");
        setMouseTransparent(true);
        setAccessibleRole(AccessibleRole.TEXT);
        energyAnchor.setId("hud-energy-anchor");
        energyAnchor.setFill(Color.TRANSPARENT);
        energyAnchor.setManaged(false);
        canvas.setId("hud-equipment-art");
        brush.setImageSmoothing(false);
        brush.setFont(labelFont);
        brush.setTextBaseline(VPos.TOP);
        getChildren().addAll(canvas, energyAnchor);
    }

    Node energyAnchor() { return energyAnchor; }

    void update(double dt, WeaponState weapons, ReflectShield reflect, DashState dash,
                RunEconomy economy, PlayerVitals vitals, boolean frozen, boolean workshop,
                VisualOptions options) {
        update(dt, weapons, reflect, dash, economy, vitals, frozen, workshop, options, economy.inBattle());
    }

    void update(double dt, WeaponState weapons, ReflectShield reflect, DashState dash,
                RunEconomy economy, PlayerVitals vitals, boolean frozen, boolean workshop,
                VisualOptions options, boolean inBattle) {
        clock = (clock + dt) % 2;
        brush.clearRect(0, 0, WIDTH, HEIGHT);
        double energy = weapons.remainingEnergy();
        boolean emergency = !workshop && !weapons.canAfford(economy.saving());
        String amount = DamageNumbers.format(energy) + "/" + weapons.capacity();
        String cost = workshop ? "试射免费" : emergency ? "应急弹" : "耗能 " + weapons.shotCostText(economy.saving()) + "/发";
        if (weapons.storedRounds() > 0) cost = "逆转 " + weapons.storedRounds() + "/6";
        if (weapons.chamberTime() > 0) cost = "燃室 " + DamageNumbers.format(Math.ceil(weapons.chamberTime()*10)/10) + "秒";
        else if (emergency && weapons.active(WeaponMod.Slot.ACTION) == WeaponMod.LAST_CHAMBER) {
            if (vitals.shield() > 0) cost = "重按耗1盾";
            else if (vitals.health() > 1) cost = "重按耗1血";
        }
        double flash = options.get(VisualOptions.Channel.FLASH);
        drawEnergy(energy / weapons.capacity(), weapons.capacity() > WeaponState.CAPACITY, emergency, amount, cost, flash);

        boolean sniper = weapons.equipped() == WeaponState.Profile.SNIPER;
        String secondary = sniper ? "按住右键开镜，左键射击" : "右键盾 " + drawReflect(reflect);
        if (sniper) {
            plaque(84, 92, 106, 24, STEEL);
            words("按住右键开镜", 92, 98, WHITE);
        }
        String slotText = drawTurnaround(weapons.slot, inBattle, flash);
        String dashText = drawDash(dash.cooldownProgress(), frozen);
        String potionText = drawEquipment(weapons, economy, vitals);
        String resonanceText = drawResonances(economy);
        String summary = "能量 " + amount + " " + cost + "，" + secondary + "，" + slotText + "，" + router.keyLabel(InputRouter.Action.DASH) + " "
                + dashText + "，" + weapons.equipped().displayName
                + (weapons.canSwitchWeapon() ? "，"+router.keyLabel(InputRouter.Action.SWITCH_WEAPON)+" 换枪" : "") + (economy.carried() == null ? "，药槽空" :  "，"+router.keyLabel(InputRouter.Action.DRINK_POTION)+" " + potionText)
                + resonanceText + drawShootingTalents(weapons.shootingStatus()) + drawDiscovery(dt);
        if (!summary.equals(readout)) {
            readout = summary;
            setAccessibleText(summary);
        }
    }

    private String drawDiscovery(double dt) {
        discoveryTime=Math.max(0,discoveryTime-dt);
        if (discoveryTime==0) {
            if (discoveries.isEmpty()) return "";
            discoveryText="发现联动  ·  "+discoveries.remove().title;
            discoveryTime=2;
        }
        brush.save();
        brush.setGlobalAlpha(Math.min(1,discoveryTime/.25));
        plaque(0,200,174,20,GOLD);
        centeredWords(discoveryText,87,204,160,GOLD_LIGHT);
        brush.restore();
        return "，"+discoveryText;
    }

    private String drawShootingTalents(ShootingTalents.Status status) {
        // The two passive picks fit below the energy and shield readouts.
        var lines = new java.util.ArrayList<String>(2);
        if (status.quickShots() > 0)
            lines.add("快枪手 " + (status.quickShots() == 5 ? "下一枪 +2" : status.quickShots() + "/5"));
        if (status.readyDamage() > 0) lines.add("蓄势待发 +" + DamageNumbers.format(status.readyDamage()));
        if (status.momentumPercent() > 0) lines.add("越战越勇 +" + status.momentumPercent() + "%");
        if (status.criticalTime() > 0)
            lines.add("精准打击 " + DamageNumbers.format(Math.ceil(status.criticalTime() * 10) / 10) + "s");
        if (status.focusDamage() > 0) lines.add("火力压制 +" + DamageNumbers.format(status.focusDamage()));
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            int y = i == 0 ? 52 : 72;
            rect(84, y, 106, 18, NAVY);
            rect(84, y + 2, CELL, 14, GOLD);
            words(lines.get(i), 90, y + 2, GOLD_LIGHT);
        }
        return lines.isEmpty() ? "" : "，" + String.join("，", lines);
    }

    private void drawEnergy(double fraction, boolean extended, boolean emergency, String amount,
                            String cost, double flash) {
        int count = extended ? 10 : 8;
        int pitch = extended ? 16 : 20;
        int baseY = extended ? 198 : ENERGY_BOTTOM;
        boolean reserve = fraction <= .25;
        Color crystal = emergency ? RED.interpolate(GOLD_LIGHT, pulse() * flash * .35)
                : reserve ? RESERVE_ORANGE : extended ? CYAN : GOLD;
        Color shine = emergency ? RED : reserve ? GOLD : extended ? ICE : GOLD_LIGHT;
        BadgeTones badge = emergency ? BOLT_EMERGENCY : reserve ? BOLT_RESERVE : extended ? BOLT_EXTENDED : BOLT_NORMAL;
        drawBadge(BOLT_ICON, ENERGY_X + 2, badge, crystal, INK);
        Color shade = crystal.interpolate(INK, .36);
        for (int index = 0; index < count; index++) {
            int y = baseY - 30 - index * pitch;
            double fill = Math.clamp(fraction * count - index, 0, 1);
            for (int column = 0; column < 12; column++) {
                int x = ENERGY_X + column * CELL;
                int stepY = y + 22 - column * CELL;
                rect(x, stepY, CELL, ENERGY_DEPTH, INK);
                if (column == 0 || column == 11) continue;
                boolean lit = column <= Math.ceil(fill * 10);
                rect(x, stepY + 2, CELL, ENERGY_DEPTH - 4, lit ? crystal : DIM);
                rect(x, stepY + 2, CELL, CELL, lit ? shine : STEEL);
                if (lit) rect(x, stepY + ENERGY_DEPTH - 4, CELL, CELL, shade);
            }
        }
        if (emergency) rect(ENERGY_X + 2, baseY + 4, 8, CELL, crystal);
        plaque(84, 6, 106, 44, emergency ? crystal : extended ? ICE : GOLD);
        brush.setFont(energyFont);
        words(amount, 92, 12, shine);
        brush.setFont(labelFont);
        words(cost, 92, 32, emergency ? crystal : extended ? ICE : GOLD_LIGHT);
    }

    private String drawReflect(ReflectShield reflect) {
        boolean raised = reflect.raised();
        boolean standby = !raised && !reflect.broken();
        boolean warning = reflect.broken() || reflect.chargeFraction() < .25;
        Color reflectColor = warning ? RED : raised ? CYAN : ICE;
        int badgeX = REFLECT_X + (REFLECT_WIDTH - BADGE_SIZE) / 2;
        if (raised) {
            drawBadge(SHIELD_ICON, badgeX, SHIELD_RAISED, SHIELD_RAISED_FACE, SHIELD_RAISED_EDGE);
        } else if (warning) {
            drawBadge(SHIELD_ICON, badgeX, SHIELD_DEPLETED, SHIELD_DEPLETED_FACE, SHIELD_DEPLETED_EDGE);
        } else {
            drawBadge(SHIELD_ICON, badgeX, SHIELD_STANDBY, SHIELD_STANDBY_FACE, SHIELD_STANDBY_EDGE);
        }
        Color fill = warning ? RED : standby ? REFLECT_STANDBY : CYAN;
        Color rim = warning ? RED : standby ? REFLECT_STANDBY_RIM : ICE;
        drawMeter(REFLECT_X, reflect.meterFraction(), fill, rim, raised ? WHITE : rim);
        String percent = Math.round(reflect.chargeFraction() * 100) + "%";
        boolean ready = standby && !reflect.mirror() && !reflect.releasing() && !reflect.recovering();
        String state = reflect.broken() ? "破盾 " + Math.ceil(reflect.breakRemaining() * 10 - 1e-9) / 10 + "s"
                : reflect.mirror() ? "三镜面" : raised ? "举盾 " + percent
                : reflect.releasing() ? "收盾中" : reflect.recovering() ? "缓充 " + percent : "[右键] 举盾";
        plaque(84, 92, 106, 24, warning || raised ? reflectColor : STEEL);
        words(state, 92, 98, reflectColor);
        if (reflect.broken()) return state + (reflect.mirror() ? " 三镜面" : "");
        if (ready) return "就绪 " + percent;
        return reflect.mirror() || reflect.releasing() ? state + " " + percent : state;
    }

    private void drawMeter(int x, double fraction, Color fill, Color rim, Color cap) {
        int inner = REFLECT_BOTTOM - REFLECT_TOP - 4;
        rect(x, REFLECT_TOP, REFLECT_WIDTH, inner + 4, INK);
        rect(x + 2, REFLECT_TOP + 2, 8, inner, DIM);
        int height = Math.min(inner, (int) Math.ceil(fraction * inner / CELL) * CELL);
        if (height <= 0) return;
        int top = REFLECT_BOTTOM - height - 2;
        rect(x + 4, top, 4, height, fill);
        rect(x + 4, top, CELL, height, rim);
        rect(x + 2, top, 8, CELL, cap);
    }

    private String drawTurnaround(BattleSlot slot, boolean inBattle, double flash) {
        boolean ready = inBattle && slot.full();
        double fraction = (double) slot.charge() / BattleSlot.CAPACITY;
        Color accent = ready ? READY : MINT;
        String status = ready ? router.bracketKey(InputRouter.Action.BATTLE_SLOT)+" 摇转机" : "转机 " + slot.charge() + "/" + BattleSlot.CAPACITY;
        for (var prize : BattleSlot.SYMBOLS) {
            if (!slot.active(prize)) continue;
            fraction = slot.remaining(prize) / prize.seconds;
            accent = Color.web(prize.theme.color);
            status = prize.title + " " + (int) Math.ceil(slot.remaining(prize)) + "秒" + (ready ? " "+router.bracketKey(InputRouter.Action.BATTLE_SLOT) : "");
            break;
        }
        if (slot.showingResult()) {
            var prize = slot.roll().prize();
            status = prize.title + (prize == BattleSlot.Result.MIXED ? " 保底" : " 三连");
        }
        Color rim = accent.interpolate(WHITE, .3 + (ready ? .6 * pulse() * flash : 0));
        drawBadge(SLOT_ICON, SLOT_X - 4, SHIELD_STANDBY, accent, rim);
        drawMeter(SLOT_X, fraction, accent, rim, WHITE);
        Color text = ready || slot.showingResult() ? READY : accent;
        plaque(84, 118, 106, 24, text);
        centeredWords(status, 137, 124, 96, text);
        return status;
    }

    private void drawBadge(String[] pixels, int left, BadgeTones tones, Color face, Color edge) {
        drawBadge(brush, pixels, left, BADGE_TOP, tones, face, edge);
    }

    static void drawShieldBadge(GraphicsContext g, int left, int top, boolean low, Color rim) {
        drawBadge(g, SHIELD_ICON, left, top, low ? SHIELD_DEPLETED : SHIELD_RAISED,
                low ? SHIELD_DEPLETED_FACE : SHIELD_RAISED_FACE, rim);
    }

    private static void drawBadge(GraphicsContext g, String[] pixels, int left, int top,
                                  BadgeTones tones, Color face, Color edge) {
        for (int row = 0; row < pixels.length; row++) {
            for (int col = 0; col < pixels[row].length(); col++) {
                Color fill = switch (pixels[row].charAt(col)) {
                    case 'K' -> INK;
                    case 'R' -> edge;
                    case 'W' -> tones.white();
                    case 'H' -> tones.highlight();
                    case 'F' -> face;
                    case 'M' -> tones.mid();
                    case 'D' -> tones.dark();
                    default -> null;
                };
                if (fill != null) {
                    g.setFill(fill);
                    g.fillRect(left + col * CELL, top + row * CELL, CELL, CELL);
                }
            }
        }
    }

    private String drawDash(double progress, boolean frozen) {
        boolean ready = progress >= 1;
        Color rim = frozen ? ICE : ready ? CYAN : STEEL;
        double angle = progress * TURN;
        double rayX = Math.sin(angle), rayY = -Math.cos(angle);
        for (int dy = -DASH_RADIUS; dy <= DASH_RADIUS; dy += CELL) {
            for (int dx = -DASH_RADIUS; dx <= DASH_RADIUS; dx += CELL) {
                int radius = Math.abs(dx) + Math.abs(dy);
                if (radius > DASH_RADIUS) continue;
                Color pixel;
                if (radius == DASH_RADIUS) {
                    pixel = INK;
                } else if (radius == DASH_RADIUS - CELL) {
                    pixel = rim;
                } else if (frozen) {
                    pixel = (dx + dy) % 4 == 0 ? ICE_DARK : NAVY;
                } else {
                    boolean swept = ready || progress > 0 && clockAngle(dx, dy) <= angle;
                    pixel = swept ? ((dx + dy) % 4 == 0 ? CYAN : CYAN_DARK) : NAVY;
                    // Draw the single 2px-wide ray above the fill and under the fixed center glyph.
                    if (!ready && dx * rayX + dy * rayY > 3 && Math.abs(dx * rayY - dy * rayX) < 1.1) {
                        pixel = WHITE;
                    }
                }
                rect(DASH_X + dx - 1, DASH_Y + dy - 1, CELL, CELL, pixel);
            }
        }
        if (frozen) {
            rect(DASH_X - 4, DASH_Y - 6, 8, 6, ICE);
            rect(DASH_X - 2, DASH_Y - 4, 4, 4, INK);
            rect(DASH_X - 6, DASH_Y, 12, 8, ICE);
            rect(DASH_X, DASH_Y + 2, 2, 4, INK);
        } else {
            drawDashChevrons(brush, DASH_X, DASH_Y, ready ? WHITE : CYAN);
            rect(DASH_X, DASH_Y - 16, 2, 2, WHITE);
        }
        int percentage = Math.min(99, (int) (progress * 100 + 1e-9));
        String state = frozen ? "冰冻锁定" : ready ? "冲刺 就绪"
                : String.format(Locale.ROOT, "冲刺 %02d%%", percentage);
        plaque(122, 154, 72, 24, frozen ? ICE : ready ? CYAN : STEEL);
        centeredWords(ready && !frozen ? router.keyLabel(InputRouter.Action.DASH)+"冲刺" : state, 158, 160, 62, frozen ? ICE : WHITE);
        return state;
    }

    private static double clockAngle(double x, double y) {
        double angle = Math.atan2(x, -y);
        return angle < 0 ? angle + TURN : angle;
    }

    static void drawDashChevrons(GraphicsContext g, int centerX, int y, Color color) {
        for (int x = centerX - 8; x <= centerX; x += 8) {
            g.setFill(INK);
            g.fillRect(x, y - 6, 4, 4);
            g.fillRect(x + 2, y - 4, 4, 4);
            g.fillRect(x + 4, y - 2, 4, 4);
            g.fillRect(x + 2, y, 4, 4);
            g.fillRect(x, y + 2, 4, 4);
            g.setFill(color);
            g.fillRect(x + 2, y - 4, CELL, CELL);
            g.fillRect(x + 4, y - 2, CELL, CELL);
            g.fillRect(x + 2, y, CELL, CELL);
        }
    }

    private String drawEquipment(WeaponState weapons, RunEconomy economy, PlayerVitals vitals) {
        var equipped = weapons.equipped();
        int centerX = 46, centerY = 254;
        diamond(centerX, centerY, 30, GOLD_LIGHT, NAVY);
        rect(centerX - 1, centerY - 25, CELL, CELL, WHITE);
        rect(centerX - 1, centerY + 23, CELL, CELL, AMBER);
        if (weapons.canSwitchWeapon()) keyWords(InputRouter.Action.SWITCH_WEAPON,5,220,34,GOLD_LIGHT);
        words(equipped.displayName, 90, 248, WHITE);
        drawGun(equipped, centerX, centerY, true);
        slotGem(66, 236, weapons.installed(MOD_SLOTS[0]), equipped);
        slotGem(78, 254, weapons.installed(MOD_SLOTS[1]), equipped);
        slotGem(66, 272, weapons.installed(MOD_SLOTS[2]), equipped);

        int otherX = 20;
        for (var profile : WeaponState.WEAPONS) {
            if (profile == equipped || !weapons.unlocked(profile)) continue;
            diamond(otherX, 298, 18, STEEL, NAVY);
            drawGun(profile, otherX, 298, false);
            otherX += 52;
        }

        var potion = economy.carried();
        boolean blocked = potion != null && (potion.life() ? vitals.health() == vitals.maxHealth() && vitals.poison() < 0
                : potion.rooms == 0 && weapons.energy() == weapons.capacity());
        boolean pending = potion != null && potion.rooms > 0 && !economy.inBattle();
        Color potionColor = potion == null || blocked ? MUTE : pending ? SILVER : RED;
        diamond(centerX, 330, 20, potionColor, NAVY);
        if (potion != null) {
            brush.setGlobalAlpha(blocked ? .5 : 1);
            brush.drawImage(POTIONS, potion.icon * 24, 0, 24, 24, centerX - 12, 318, 24, 24);
            brush.setGlobalAlpha(1);
            keyWords(InputRouter.Action.DRINK_POTION,2,332,30,potionColor);
        }
        String state = potion == null ? "空槽" : blocked ? "已满" : pending ? "×1 下一战" : "×1";
        String bottle = potion == null ? "空槽" : potion.title + (blocked ? " 已满" : pending ? " 下一战" : "");
        words(bottle, 67, 333, potionColor);
        return potion == null ? state : potion.title + " " + state;
    }

    private String drawResonances(RunEconomy economy) {
        var counts=economy.resonanceCounts();
        var active=new java.util.ArrayList<WeaponMod.Theme>();
        for (var theme:WeaponMod.Theme.values())
            if (counts.get(theme)>=WeaponState.RESONANCE_PARTS) active.add(theme);
        if (active.isEmpty()) return "";
        int index=0;
        for (var theme:active) {
            int x=78+(index%2)*58;
            int y=186+(index/2)*14;
            Color color=Color.web(theme.color);
            ModArt.drawThemeMotif(brush,theme,x+3,y+6,7,color);
            words(theme.name,x+9,y,color);
            index++;
        }
        return "，已激活共鸣 " + String.join("、",active.stream().map(theme->theme.name).toList());
    }

    private void drawGun(WeaponState.Profile profile, int x, int y, boolean primary) {
        Image sprite = art.weaponIcon(profile);
        double scale = primary
                ? profile == WeaponState.Profile.SMG ? 1 : profile == WeaponState.Profile.SNIPER ? 1.35 : 2
                : profile == WeaponState.Profile.SMG ? .5 : profile == WeaponState.Profile.SNIPER ? .72 : 1;
        int width = (int) Math.ceil(sprite.getWidth() * scale);
        int height = (int) Math.ceil(sprite.getHeight() * scale);
        brush.drawImage(sprite, x - width / 2, y - height / 2, width, height);
    }

    private void slotGem(int x, int y, WeaponMod mod, WeaponState.Profile profile) {
        Color jewel = mod == null ? STEEL : Color.web(mod.theme.color);
        if (mod != null && !mod.supports(profile)) jewel = jewel.interpolate(INK, .5);
        diamond(x, y, 8, jewel, mod == null ? DIM : jewel.interpolate(INK, .36));
        if (mod != null) ModArt.drawThemeMotif(brush,mod.theme,x,y,5,jewel.interpolate(WHITE,.65));
    }

    private void diamond(int x, int y, int radius, Color rim, Color face) {
        for (int offset = -radius; offset <= radius; offset += CELL) {
            int half = radius - Math.abs(offset);
            int left = x - 1 - half;
            int rowWidth = half * 2 + CELL;
            rect(left, y + offset - 1, rowWidth, CELL, INK);
            if (half < CELL) continue;
            rect(left + 2, y + offset - 1, rowWidth - 4, CELL, rim);
            if (half >= 4) rect(left + 4, y + offset - 1, rowWidth - 8, CELL, face);
        }
    }

    private void plaque(int x, int y, int width, int height, Color rim) {
        rect(x + 2, y, width - 4, height, INK);
        rect(x, y + 2, width, height - 4, INK);
        rect(x + 2, y + 2, width - 4, height - 4, NAVY);
        rect(x + 4, y + 2, width - 8, CELL, rim);
        rect(x + 2, y + 4, CELL, height - 8, rim);
        rect(x + width - 4, y + height - 14, CELL, 10, STEEL);
        rect(x + 4, y + height - 4, width - 8, CELL, STEEL);
    }

    private double pulse() { return .5 + .5 * Math.sin(clock * TURN * 2); }

    private void keyWords(InputRouter.Action action,int x,int y,int width,Color color) {
        var key = router.bracketKey(action);
        brush.setFill(INK);
        brush.fillText(key,x+2,y+2,width);
        brush.setFill(color);
        brush.fillText(key,x,y,width);
    }

    private void words(String text, double x, double y, Color color) {
        brush.setFill(INK);
        brush.fillText(text, x + 2, y + 2);
        brush.setFill(color);
        brush.fillText(text, x, y);
    }

    private void centeredWords(String text, double centerX, double y, double maxWidth, Color color) {
        brush.setTextAlign(TextAlignment.CENTER);
        brush.setFill(INK);
        brush.fillText(text, centerX + 2, y + 2, maxWidth);
        brush.setFill(color);
        brush.fillText(text, centerX, y, maxWidth);
        brush.setTextAlign(TextAlignment.LEFT);
    }

    private void rect(int x, int y, int width, int height, Color color) {
        brush.setFill(color);
        brush.fillRect(x, y, width, height);
    }
}
