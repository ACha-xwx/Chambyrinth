package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import com.chambyrinth.RunEconomy.OfferKind;
import com.chambyrinth.RunEconomy.Potion;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/** Rebuild the framed page when a purchase or exchange changes its contents. */
final class EconomyPanel {
    static final String SHOP_ID = "economy-shop";
    private static final String PAPER = "#E2EEF8", MUTED = "#ADC5DA", GOLD = "#FFE080", CYAN = "#58E6FF";
    private static final Color BRASS = Color.web("#D6A03E"), STEEL = Color.web("#365280");
    private static final int LEFT = 44, SHOP_WIDTH = 740, CHEST_WIDTH = 640;
    private static final Image STOCK = new Image(Objects.requireNonNull(
            EconomyPanel.class.getResource("/art/economy/stock.png"), "stock.png").toExternalForm());
    private static final Image TICKET_ICON = new Image(Objects.requireNonNull(
            EconomyPanel.class.getResource("/art/economy/ticket-icon.png"), "ticket-icon.png").toExternalForm());

    static Image ticketSprite() { return TICKET_ICON; }

    private final String font;
    private final Runnable changed, close;
    private final VBox root = new VBox();
    private final RunEconomy run;
    private String feedback = "";
    private OfferKind activeCategory = OfferKind.POTION;
    private PauseButton enterTarget;

    private EconomyPanel(RunEconomy run, Runnable changed, Runnable close, String font) {
        this.run = run;
        this.changed = changed;
        this.close = close;
        this.font = font;
        root.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
            KeyCode key = event.getCode();
            if ((key == KeyCode.LEFT || key == KeyCode.RIGHT) && GameUi.moveFocus(root, key == KeyCode.LEFT)) {
                event.consume();
            }
        });
    }

    static VBox shop(RunEconomy run, RunEconomy.Shop shop, Runnable changed, Runnable close, String font) {
        var panel = new EconomyPanel(run, changed, close, font);
        panel.root.setId(SHOP_ID);
        for (var item : shop.goods) run.discover(item.mod());
        panel.root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            // A held Enter must never approve the confirmation opened by that same key.
            if (event.getCode() == KeyCode.ENTER && event.getTarget() instanceof PauseButton button) {
                panel.enterTarget = button;
                event.consume();
                return;
            }
            if (event.getCode() != KeyCode.TAB || event.isControlDown() || event.isAltDown()) return;
            event.consume();
            var categories = categories(shop);
            int next = categories.indexOf(panel.activeCategory) + (event.isShiftDown() ? -1 : 1);
            var category = categories.get(Math.floorMod(next, categories.size()));
            if (category != panel.activeCategory) GameSound.MENU.play();
            panel.switchCategory(shop, category);
        });
        panel.root.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() != KeyCode.ENTER) return;
            event.consume();
            var pressed = panel.enterTarget;
            panel.enterTarget = null;
            if (pressed != null && pressed == event.getTarget()) pressed.fire();
        });
        panel.shopView(shop, OfferKind.POTION, -1);
        return panel.root;
    }

    private String switchKey = "[Q]";

    static VBox chest(RunEconomy run, RunEconomy.Chest chest, Runnable changed, Runnable close, String font) {
        return chest(run,chest,changed,close,font,new InputRouter(null));
    }

    static VBox chest(RunEconomy run, RunEconomy.Chest chest, Runnable changed, Runnable close, String font, InputRouter router) {
        var panel = new EconomyPanel(run, changed, close, font);
        panel.switchKey = router.bracketKey(InputRouter.Action.SWITCH_WEAPON);
        panel.chestView(chest);
        return panel.root;
    }

    static VBox passives(RunEconomy run, int stage, String floorLabel, Runnable changed, Runnable close, String font) {
        var panel = new EconomyPanel(run, changed, close, font);
        panel.passiveView(stage, floorLabel);
        return panel.root;
    }

    static ImageView icon(int index, int size) {
        var image = new ImageView(STOCK);
        image.setViewport(new Rectangle2D(index * 24, 0, 24, 24));
        image.setFitWidth(size);
        image.setFitHeight(size);
        image.setSmooth(false);
        return image;
    }

    private static Canvas ticketBadge(int size) {
        var badge = WorkshopFramePainter.partBadge(Color.web(CYAN), size);
        int draw = 48;
        int offset = (size - draw) / 2;
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.drawImage(TICKET_ICON, 0, 0, 24, 24, offset, offset, draw, draw);
        return badge;
    }

    static String passiveColor(RunEconomy.Passive passive) {
        return switch (passive.icon) {
            case 7, 8, 13, 15 -> CYAN;
            case 11, 14 -> "#FF5A7A";
            default -> "#F69E50";
        };
    }

    static Canvas passiveBadge(RunEconomy.Passive passive, int size) {
        var badge = WorkshopFramePainter.partBadge(Color.web(passiveColor(passive)), size);
        int scale = Math.max(1, (size - 12) / 24);
        int draw = 24 * scale;
        int offset = (size - draw) / 2;
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.drawImage(STOCK, passive.icon * 24, 0, 24, 24, offset, offset, draw, draw);
        return badge;
    }

    static Canvas weaponBadge(WeaponState.Profile weapon, int size) {
        if (weapon == null) return WorkshopFramePainter.partBadge(null, size);
        var badge = WorkshopFramePainter.partBadge(Color.web(GOLD), size);
        Image sprite = PixelArt.weaponSprite(weapon);
        int[] crop = opaqueBounds(sprite);
        int sx = crop[0], sy = crop[1], sw = crop[2], sh = crop[3];
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        double max = size - 12;
        double scale = Math.min(max / sw, max / sh);
        if (scale >= 2) scale = Math.floor(scale);
        else if (scale > 1 && sw >= 24) scale = 1;
        int w = (int) Math.round(sw * scale);
        int h = (int) Math.round(sh * scale);
        g.drawImage(sprite, sx, sy, sw, sh, (size - w) / 2, (size - h) / 2, w, h);
        return badge;
    }

    private static int[] opaqueBounds(Image image) {
        int iw = (int) Math.round(image.getWidth()), ih = (int) Math.round(image.getHeight());
        PixelReader reader = image.getPixelReader();
        if (reader == null || iw <= 0 || ih <= 0) return new int[]{0, 0, Math.max(1, iw), Math.max(1, ih)};
        int minX = iw, minY = ih, maxX = -1, maxY = -1;
        for (int y = 0; y < ih; y++) {
            for (int x = 0; x < iw; x++) {
                if ((reader.getArgb(x, y) >>> 24) > 0) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        return maxX < minX ? new int[]{0, 0, iw, ih} : new int[]{minX, minY, maxX - minX + 1, maxY - minY + 1};
    }

    private static Node badge(ImageView image, int size, String accent) {
        var holder = new StackPane(WorkshopFramePainter.partBadge(Color.web(accent), size), image);
        holder.setMouseTransparent(true);
        return holder;
    }

    private static Node potionBadge(Potion potion) {
        var bottle = icon(potion.icon, potion.large() ? 48 : 24);
        bottle.setAccessibleText(potion.title);
        String color = switch (potion) {
            case LIFE_SMALL, LIFE_LARGE, POWER -> "#FF5A7A";
            case STRIDE, DASH -> "#8CEB9A";
            default -> CYAN;
        };
        return badge(bottle, 52, color);
    }

    private PauseButton button(String title, Tier tier, int width, int height, Runnable action) {
        return button(title, tier, width, height, Decoration.NONE, action);
    }

    private PauseButton button(String title, Tier tier, int width, int height, Decoration decoration, Runnable action) {
        var button = new PauseButton(title, font, tier, width, height, decoration, null, action);
        // Rebuilding a shelf under a stationary pointer synthesizes enter events.
        // Let actual pointer motion (handled by PauseButton) transfer keyboard focus.
        button.setOnMouseEntered(null);
        button.setFont(new Font(font, height <= 32 ? 14 : 16));
        return button;
    }

    private static Label centered(Label label) {
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(TextAlignment.CENTER);
        return label;
    }

    private static Label copy(PauseSubmenu page, String text, int size, String color) {
        var label = page.label(text, size, color);
        label.setWrapText(true);
        label.setLineSpacing(2);
        return label;
    }

    private void display(PauseSubmenu page, String keys) {
        display(page, keys, null);
    }

    private void display(PauseSubmenu page, String keys, PauseButton refresh) {
        int width = (int) page.getPrefWidth() - 2 * LEFT;
        int textWidth = width - (refresh == null ? 166 : 326);
        int y = (int) page.getPrefHeight() - 76;
        page.rule(LEFT, y, width);
        if (!feedback.isEmpty()) {
            page.place(page.label(feedback, 16, CYAN), LEFT, y + 12, textWidth, 40);
        } else if (!keys.isEmpty()) {
            page.guide(keys, LEFT, y + 22, textWidth);
        }
        if (refresh != null) page.place(refresh, LEFT + width - 310, y + 12, 148, 40);
        var back = button("返回", Tier.STANDARD, 150, 40, Decoration.ESC, close);
        page.place(back, LEFT + width - 150, y + 12, 150, 40);
        page.focusArrows();
        root.getChildren().setAll(page);
        if (root.getScene() != null) {
            GameUi.focusFirst(page);
            GameUi.reveal(page);
        }
    }

    private static List<OfferKind> categories(RunEconomy.Shop shelf) {
        var kinds = EnumSet.of(OfferKind.POTION);
        for (var item : shelf.goods) kinds.add(item.kind());
        return List.copyOf(kinds);
    }

    private void switchCategory(RunEconomy.Shop shelf, OfferKind category) {
        if (activeCategory != category) feedback = "";
        shopView(shelf, category, -1);
    }

    private void shopView(RunEconomy.Shop shelf, OfferKind requested, int selected) {
        var categories = categories(shelf);
        var category = categories.contains(requested) ? requested : categories.getFirst();
        activeCategory = category;
        var items = new ArrayList<Integer>();
        for (int i = 0; i < shelf.goods.size(); i++) {
            if (shelf.goods.get(i).kind() == category) items.add(i);
        }
        int credit = run.shopCredit(shelf);
        int creditHeight = credit > 0 ? 26 : 0;
        int cardHeight = category == OfferKind.PART ? 196 : 146;
        int rows = (items.size() + 1) / 2;
        int height = 208 + creditHeight + rows * (cardHeight + 14) + (selected < 0 ? 0 : 78);
        var page = new PauseSubmenu(SHOP_WIDTH, height, 118, "草坪补给铺", font);
        page.recess(LEFT, 56, 652, 42);
        CombatNavigationHud.coin(page.g, 68, 76);
        page.place(page.label("金币  " + run.vitals.coins(), 16, GOLD), 84, 56, 124, 42);
        if (category == OfferKind.POTION && run.carried() != null)
            page.place(page.label("随身  " + run.slotText(), 15, MUTED), 196, 56, 166, 42);
        if (credit > 0) {
            String hint = "本店可抵 " + credit + " 金币（结账优先抵扣）";
            page.place(centered(page.label(hint, 14, CYAN)), LEFT, 104, 652, creditHeight);
        }

        // Put payment first in the focus order as soon as the confirmation row is visible.
        if (selected >= 0) {
            var item = shelf.goods.get(selected);
            int y = height - 156;
            String message = item.mod() != null ? modReceipt(item.mod())
                    : "换入 " + item.title() + "，" + run.slotText() + " 留在柜台";
            PauseFramePainter.drawRecessedBox(page.g, LEFT, y, 652, 64, BRASS);
            page.place(copy(page, message, 14, GOLD), 62, y + 8, 350, 48);
            int due = item.coinsDue(credit);
            String pay = due == 0 ? "抵扣 " + item.price() + " 金币" : "支付 " + due + " 金币";
            var payment = button(pay, Tier.PRIMARY, 154, 38,
                    () -> finishPurchase(shelf, selected));
            String details = item.mod()==null ? message : message+"。"+run.partDetails(item.mod());
            payment.setAccessibleHelp(credit > 0 ? details + "，抵扣 " + (item.price() - due) + " 金币" : details);
            page.place(payment, 422, y + 12, 154, 38);
            page.place(button("取消", Tier.STANDARD, 94, 38,
                    () -> shopView(shelf, category, -1)), 586, y + 12, 94, 38);
        }

        for (int i = 0; i < items.size(); i++) {
            int x = LEFT + i % 2 * 334, y = 114 + creditHeight + i / 2 * (cardHeight + 14);
            int index = items.get(i);
            offerCard(page, shelf, index, x, y, cardHeight, index == selected, credit);
        }
        int x = 684;
        for (var kind : categories.reversed()) {
            boolean active = kind == category;
            int width = kind == OfferKind.PART ? 106 : 94;
            x -= width;
            var tab = button(kind.title, active ? Tier.BRASS : Tier.STANDARD, width, 30,
                    () -> switchCategory(shelf, kind));
            tab.setAccessibleText(kind.title + (active ? "（当前分类）" : ""));
            page.place(tab, x, 62, width, 30);
            if (active) {
                var underline = new Rectangle(width - 16, 2, Color.web(GOLD));
                underline.setMouseTransparent(true);
                page.place(underline, x + 8, 94, width - 16, 2);
            }
            x -= 10;
        }
        PauseButton refresh = null;
        if (run.canRefresh(shelf)) {
            refresh = button("免费刷新 (" + shelf.freeRefreshes + ")", Tier.BRASS, 148, 40, () -> {
                if (!run.refreshShop(shelf)) return;
                for (var item : shelf.goods) run.discover(item.mod());
                feedback = "货架已刷新";
                changed.run();
                shopView(shelf, category, -1);
            });
        }
        display(page, "Tab 切换分类    方向键选购", refresh);
    }

    private void offerCard(PauseSubmenu page, RunEconomy.Shop shelf,
                           int index, int x, int y, int height, boolean selected, int credit) {
        var item = shelf.goods.get(index);
        Potion left = shelf.leftAt(index);
        Potion potion = left != null ? left : item.potion();
        var mod = item.mod();
        boolean sold = shelf.sold(index) && left == null;
        int due = item.coinsDue(credit);
        boolean disabled = sold || left == null && run.vitals.coins() < due;
        String price = due == 0 ? "全额抵扣 " + item.price() + " 金币" : due + " 金币";
        if (due > 0 && due < item.price()) price += " + 抵扣 " + (item.price() - due);
        String caption = sold ? "售罄"
                : (disabled ? "金币不足 " : "购买 ") + price;
        if (left != null) caption = run.carried() == null ? "取回药水" : "交换随身药";
        var buy = button(caption, Tier.OFFER, 286, 36, () -> {
            feedback = "";
            if (left != null) {
                if (run.retrieveBottle(shelf, index)) {
                    feedback = "已取回 " + left.title;
                    changed.run();
                    shopView(shelf, OfferKind.POTION, -1);
                }
            } else if (mod != null || potion != null && run.carried() != null) {
                shopView(shelf, item.kind(), index);
            } else {
                finishPurchase(shelf, index);
            }
        });
        buy.setDisable(disabled);
        var name = page.label(potion != null ? potion.title : item.title(), 18, disabled ? "#829EB8" : PAPER);
        card(page, x, y, 318, height, name, buy, selected, null);
        Node art = potion != null ? potionBadge(potion) : mod != null ? PauseSubmenu.partBadge(mod, 52)
                : ticketBadge(52);
        if (disabled) art.setOpacity(.52);
        page.place(art, x + 14, y + 14, 52, 52);
        String description = potion != null ? potion.description() : mod != null ? run.partDetails(mod) : "改枪机摇奖 1 次";
        if (left != null) description = "寄放：" + description;
        buy.setAccessibleText(caption + "，" + name.getText());
        buy.setAccessibleHelp(description);
        if (mod != null) {
            name.setMinWidth(Region.USE_PREF_SIZE);
            var spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            var compat = page.label(mod.weaponLabel().isEmpty() ? "全武器通用" : mod.weaponLabel(), 12,
                    disabled ? "#6E89A3" : MUTED);
            compat.setMinWidth(Region.USE_PREF_SIZE);
            var titleRow = new HBox(6, name, spacer, compat);
            titleRow.setAlignment(Pos.CENTER_LEFT);
            page.place(titleRow, x + 78, y + 10, 226, 24);
            var tags = modTags(page, mod);
            if (disabled) tags.setOpacity(.62);
            page.place(tags, x + 78, y + 36, 226, 24);
            var effect = copy(page, run.partDescription(mod), 14, disabled ? "#829EB8" : "#D6E6F4");
            effect.setAlignment(Pos.TOP_LEFT);
            page.place(effect, x + 78, y + 63, 226, height - 115);
        } else {
            page.place(name, x + 78, y + 10, 226, 24);
            var effect = copy(page, description, 14, disabled ? "#829EB8" : MUTED);
            effect.setAlignment(Pos.TOP_LEFT);
            page.place(effect, x + 78, y + 40, 226, height - 92);
        }
        page.place(buy, x + 16, y + height - 48, 286, 36);
    }

    private static Label modTag(PauseSubmenu page, String text, String textColor, String borderColor) {
        var tag = page.label(text, 12, textColor);
        tag.setMinWidth(Region.USE_PREF_SIZE);
        tag.setPadding(new Insets(1, 6, 1, 6));
        tag.setStyle("-fx-background-color: #0D1A25; -fx-border-color: " + borderColor
                + "; -fx-border-width: 2;"
                + " -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        return tag;
    }

    private static HBox modTags(PauseSubmenu page, WeaponMod mod) {
        String qColor = switch (mod.quality) {
            case TOP -> GOLD;
            case RARE -> CYAN;
            case COMMON -> "#ADC5DA";
            case FLAWED -> "#FF869C";
        };
        var row = new HBox(5,
                modTag(page, mod.quality.label, qColor, qColor),
                modTag(page, mod.theme.name, mod.theme.color, mod.theme.color),
                modTag(page, mod.slot.name + "槽", "#CFE2F0", "#52739B"));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void finishPurchase(RunEconomy.Shop shelf, int index) {
        var item = shelf.goods.get(index);
        boolean store = item.mod()!=null && run.storeOnly(item.mod());
        boolean bought = run.purchase(shelf, index, true);
        feedback = bought ? (store ? "已入库 " : "已购入 ") + item.title() : "无法购买，请核对金币和现有配装";
        if (bought) {
            GameSound.PURCHASE.play();
            changed.run();
        }
        shopView(shelf, item.kind(), -1);
    }

    private String modReceipt(WeaponMod mod) {
        if (run.storeOnly(mod)) return mod.name+" 将收入库存，保留当前配装";
        var old = run.replacedBy(mod);
        var next = run.switchFor(mod);
        String action = next != null ? "切至" + next.displayName + "，"
                : mod.weaponLabel().isEmpty() ? "" : mod.weaponLabel() + " ";
        return action + mod.slot.name + "槽装入" + mod.name + (old == null ? "" : "，收纳" + old.name);
    }

    static void abilityIcon(javafx.scene.canvas.GraphicsContext g, RunEconomy.Passive passive, int x, int y, int size) {
        g.drawImage(STOCK, passive.icon * 24, 0, 24, 24, x, y, size, size);
    }

    private void passiveView(int stage, String floorLabel) {
        var page = new PauseSubmenu(SHOP_WIDTH, 464, 154, "能力老虎机", font);
        String prompt = floorLabel + "    三选一，本局生效，不耗券";
        page.place(centered(page.label(prompt, 16, GOLD)), LEFT, 58, 652, 36);
        for (int x : new int[]{124, 616}) WorkshopFramePainter.drawDiamond(page.g, x, 75, BRASS);
        var choices = run.passives(stage);
        if (choices.isEmpty()) {
            page.place(centered(page.label("本层能力已领取", 18, CYAN)), LEFT, 110, 652, 266);
        }
        int x = LEFT;
        for (var passive : choices) {
            var choose = button("领取", Tier.OFFER, 174, 36, () -> {
                if (run.choose(stage, passive)) {
                    GameSound.ABILITY.play();
                    changed.run();
                    close.run();
                }
            });
            choose.setAccessibleText("领取 " + passive.title);
            choose.setAccessibleHelp(passive.effect + "，本层只能领取一项");
            var name = centered(page.label(passive.title, 20, PAPER));
            var accent = Color.web(passiveColor(passive));
            card(page, x, 110, 206, 266, name, choose, false, accent);
            page.place(passiveBadge(passive, 80), x + 62, 128, 80, 80);
            page.place(name, x + 10, 210, 186, 28);
            var effect = centered(copy(page, formatPassiveEffect(passive.effect, Font.font(font, 14)), 14, "#C6DCEF"));
            effect.setAlignment(Pos.TOP_CENTER);
            effect.setLineSpacing(4);
            page.place(effect, x + 6, 256, 194, 68);
            page.place(choose, x + 16, 326, 174, 36);
            x += 224;
        }
        display(page, "← → 选择    Enter 领取");
    }

    static String formatPassiveEffect(String effect, Font font) {
        var measure = new Text();
        measure.setFont(font);
        var out = new StringBuilder();
        for (String line : effect.replace("，", "\n").replace("（", "\n（").split("\n")) {
            if (line.isEmpty()) continue;
            if (!out.isEmpty()) out.append('\n');
            measure.setText(line);
            if (measure.getLayoutBounds().getWidth() <= 190) {
                out.append(line);
                continue;
            }
            int split = semanticSplit(line);
            if (split > 0 && split < line.length()) {
                out.append(line, 0, split).append('\n').append(line.substring(split).stripLeading());
            } else {
                out.append(line);
            }
        }
        return out.toString();
    }

    private static int semanticSplit(String line) {
        for (String cue : new String[]{"等于", "时", "药水"}) {
            int idx = line.indexOf(cue);
            if (idx > 0 && idx + cue.length() < line.length()) return idx + cue.length();
        }
        return -1;
    }

    private static void card(PauseSubmenu page, int x, int y, int width, int height, Label name,
                             PauseButton action, boolean pending, Color abilityAccent) {
        var art = new Canvas(width, height);
        var g = art.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Runnable paint = () -> {
            boolean focused = action.isFocused();
            Color rim = focused ? Color.web(GOLD) : pending ? BRASS : Color.web("#304A6A");
            Color face = Color.web(focused ? "#162B3E" : action.isDisabled() ? "#0A141F" : "#0E1B29");
            WorkshopFramePainter.fillOctagon(g, 0, 0, width, height, 8, Color.web("#050A14"));
            WorkshopFramePainter.fillOctagon(g, 2, 2, width - 2, height - 2, 6, rim);
            WorkshopFramePainter.fillOctagon(g, 4, 4, width - 4, height - 4, 4, face);
            if (focused) {
                g.setFill(Color.web("#BADAF8"));
                g.fillRect(8, 6, width - 16, 2);
                if (abilityAccent != null) {
                    g.setFill(Color.web("#BADAF8", .09));
                    for (int i = 0; i < 98; i += 2) {
                        g.fillRect(104 - i, 8 + i, 14, 2);
                        g.fillRect(124 - i, 8 + i, 6, 2);
                    }
                }
            }
            if (abilityAccent != null) {
                name.setTextFill(Color.web(focused ? GOLD : PAPER));
                PauseFramePainter.drawRule(g, 22, 132, width - 44);
                WorkshopFramePainter.drawDiamond(g, width / 2, 133, abilityAccent);
            }
        };
        paint.run();
        if (!action.isDisabled()) {
            art.setCursor(Cursor.HAND);
            art.setOnMouseMoved(event -> action.requestFocus());
            art.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY) action.fire();
            });
            action.focusedProperty().addListener(observable -> paint.run());
        }
        page.place(art, x, y, width, height);
    }

    private void chestView(RunEconomy.Chest chest) {
        String title = switch (chest.kind) {
            case NORMAL -> "补给宝箱";
            case ELITE -> "精英宝箱";
            case BOSS -> "草坪首领宝箱";
        };
        // Show every drop once. Weapons have their own row with the switch key.
        var receipts = chest.receipts.stream()
                .filter(text -> chest.weapon == null || !text.equals("获得武器 " + chest.weapon.displayName)).toList();
        int bottleHeight = chest.waiting == Potion.POWER || run.carried() == Potion.POWER ? 102 : 84;
        int potionBlock = chest.waiting != null ? bottleHeight + 52 : chest.lastTaken != null ? 94 : 0;
        int partBlock = chest.part != null ? 152 : chest.receivedPart != null ? 84 : 0;
        boolean replacing = chest.weapon != null && !chest.weaponTaken;
        int weaponBlock = chest.weapon == null ? 0 : replacing ? 92 : 60;
        int rewards = potionBlock + partBlock + weaponBlock;
        int topInset = receipts.isEmpty() ? 58 : 86;
        int height = Math.max(216, topInset + rewards + 76);
        var page = new PauseSubmenu(CHEST_WIDTH, height, 110, title, font);
        if (!receipts.isEmpty()) {
            var summary = centered(page.label(String.join("     ", receipts), rewards == 0 ? 20 : 16, GOLD));
            page.place(summary, LEFT, rewards == 0 ? 54 : 52, 552, rewards == 0 ? 76 : 26);
        }

        int y = topInset;
        if (chest.waiting != null) {
            int top = y;
            potionCard(page, LEFT, top, 268, bottleHeight, "箱内药水", chest.waiting, true);
            potionCard(page, 328, top, 268, bottleHeight, "随身药槽", run.carried(), false);
            int actionY = top + bottleHeight + 8;
            String take = run.carried() == null ? "收入药槽" : "换入药槽并留下旧药";
            var exchange = button(take, Tier.PRIMARY, 356, 36, () -> {
                if (run.exchangeBottle(chest)) {
                    feedback = "已换入 " + chest.lastTaken.title;
                    changed.run();
                    chestView(chest);
                }
            });
            exchange.setAccessibleHelp("换入" + chest.waiting.title
                    + (run.carried() == null ? "" : "，" + run.slotText() + "留在箱内"));
            page.place(exchange, LEFT, actionY, 356, 36);
            page.place(button("留在箱内", Tier.STANDARD, 184, 36, close), 412, actionY, 184, 36);
        } else if (chest.lastTaken != null) {
            potionCard(page, LEFT, y, 552, 84, "已领取", chest.lastTaken, true);
        }
        y += potionBlock;
        if (chest.part != null) {
            int top = y;
            var mod = chest.part;
            PauseFramePainter.drawRecessedBox(page.g, LEFT, top, 552, 142, STEEL);
            page.place(PauseSubmenu.partBadge(mod, 48), 60, top + 18, 48, 48);
            var titleName = page.label(mod.name, 16, PAPER);
            titleName.setMinWidth(Region.USE_PREF_SIZE);
            var tags = modTags(page, mod);
            var spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            var compat = page.label(mod.weaponLabel().isEmpty() ? "全武器通用" : mod.weaponLabel(), 12, MUTED);
            compat.setMinWidth(Region.USE_PREF_SIZE);
            var headRow = new HBox(6, titleName, tags, spacer, compat);
            headRow.setAlignment(Pos.CENTER_LEFT);
            page.place(headRow, 120, top + 6, 458, 24);
            String message = modReceipt(mod);
            page.place(copy(page, message, 13, GOLD), 120, top + 31, 458, 18);
            String details=run.partDetails(mod);
            page.place(copy(page, run.partDescription(mod), 13, PAPER), 120, top + 50, 458, 42);
            var install = button(run.storeOnly(mod) ? "收入库存" : "确认安装", Tier.PRIMARY, 254, 36, () -> resolve(chest, true));
            install.setAccessibleHelp(message + "。" + details);
            page.place(install, 60, top + 94, 254, 36);
            var discard = button("永久放弃改件", Tier.DANGER, 254, 36, () -> resolve(chest, false));
            discard.setAccessibleText("永久放弃 " + mod.name);
            discard.setAccessibleHelp(details);
            page.place(discard, 326, top + 94, 254, 36);
        } else if (chest.receivedPart != null) {
            int top = y;
            var mod = chest.receivedPart;
            PauseFramePainter.drawRecessedBox(page.g, LEFT, top, 552, 78, STEEL);
            page.place(PauseSubmenu.partBadge(mod, 48), 60, top + 15, 48, 48);
            var titleName = page.label(mod.name, 16, PAPER);
            titleName.setMinWidth(Region.USE_PREF_SIZE);
            var tags = modTags(page, mod);
            var spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            var statusTag = modTag(page, "已领取", GOLD, "#845A20");
            var headRow = new HBox(6, titleName, tags, spacer, statusTag);
            headRow.setAlignment(Pos.CENTER_LEFT);
            page.place(headRow, 120, top + 8, 458, 24);
            page.place(copy(page, run.partDescription(mod), 13, PAPER), 120, top + 34, 458, 38);
        }
        y += partBlock;
        if (replacing) {
            PauseFramePainter.drawRecessedBox(page.g, LEFT, y, 552, 84, BRASS);
            String prompt = "发现"+chest.weapon.displayName+"，已携带两把枪。换下的枪本局不再掉落，配件退回库存。";
            page.place(copy(page,prompt,14,GOLD),60,y+8,520,24);
            int x = 60;
            for (var old : run.carriedWeapons()) {
                var replace=button("换下"+old.displayName,Tier.STANDARD,164,36,()->{
                    if(run.replaceWeapon(chest,old)) {
                        feedback="已换下"+old.displayName+"，原配件已收回";
                        changed.run();
                        chestView(chest);
                    }
                });
                replace.setAccessibleHelp(prompt);
                page.place(replace,x,y+36,164,36);
                x+=176;
            }
            page.place(button("放弃新枪",Tier.DANGER,164,36,()->{
                if (run.declineWeapon(chest)) {
                    changed.run();
                    chestView(chest);
                }
            }),412,y+36,164,36);
        } else if (chest.weapon != null) {
            PauseFramePainter.drawRecessedBox(page.g, LEFT, y, 552, 52, BRASS);
            page.place(weaponBadge(chest.weapon, 40), 60, y + 6, 40, 40);
            page.place(page.label("获得武器", 14, GOLD), 112, y, 72, 52);
            page.place(page.label(chest.weapon.displayName, 18, PAPER), 192, y, 180, 52);
            var hint = page.label(run.carriedWeapons().contains(chest.weapon) ? switchKey+" 切换武器" : "已换下", 14, MUTED);
            hint.setAlignment(Pos.CENTER_RIGHT);
            page.place(hint, 382, y, 196, 52);
        }
        display(page, "");
    }

    private void resolve(RunEconomy.Chest chest, boolean install) {
        run.resolvePart(chest, install);
        changed.run();
        chestView(chest);
    }

    private static void potionCard(PauseSubmenu page, int x, int y, int width, int height,
                                   String title, Potion potion, boolean highlighted) {
        PauseFramePainter.drawRecessedBox(page.g, x, y, width, height, highlighted ? BRASS : STEEL);
        page.place(page.label(title, 12, highlighted ? GOLD : MUTED), x + 74, y + 6, width - 88, 16);
        page.place(page.label(potion == null ? "空" : potion.title, 18, PAPER), x + 74, y + 22, width - 88, 22);
        if (potion != null) {
            page.place(potionBadge(potion), x + 12, y + ((height - 52) / 2 & ~1), 52, 52);
            String effect = potion.rooms == 0 ? potion.effect : potion.effect + "（" + potion.rooms + " 房）";
            page.place(copy(page, effect, 12, MUTED), x + 74, y + 45, width - 88, height - 51);
        }
    }
}
