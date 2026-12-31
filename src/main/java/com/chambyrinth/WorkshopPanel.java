package com.chambyrinth;

import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.stage.Window;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.function.IntSupplier;

/** A physical machine keeps its result; this view only animates the reveal. */
final class WorkshopPanel {
    static final String ID="workshop-panel";
    private static final String BRASS="#ffe080", PAPER="#eef2e8", MUTED="#9ab4ae";
    private static final double PANEL_WIDTH=1120, PANEL_HEIGHT=688;

    private final SlotMachine machine;
    private final WeaponState weapons;
    private final IntSupplier tickets;
    private final Runnable spend,changed;
    private final String font;
    private final VBox root=new VBox();
    private final WorkshopSlotView slotView;
    private final HBox slots=new HBox(6);
    private final VBox choices=new VBox(8);
    private final ScrollPane rewardScroll=new ScrollPane(choices);
    private final EnumSet<KeyCode> heldActivationKeys=EnumSet.noneOf(KeyCode.class);
    private final EventHandler<KeyEvent> releaseActivation=event->{
        if(heldActivationKeys.remove(event.getCode())) event.consume();
    };
    private final ChangeListener<Boolean> windowFocus=(property,previous,focused)->{
        if(!focused) heldActivationKeys.clear();
    };
    private final ChangeListener<Window> windowChanged=(property,previous,window)->observeWindow(previous,window);
    private final ChangeListener<Node> rewardFocus=(property,previous,focused)->revealFocusedReward(focused,false);
    private final Button prizesTab, inventoryTab;
    private Button forgeTab, bet;
    private boolean forgeOpen;
    private final java.util.List<WeaponMod> materials = new java.util.ArrayList<>();
    private boolean inventoryOpen, pendingSettlement, jackpotBadge;
    private final Label status,ticketCount,badge,resonanceLabel,receipt;
    private final Button weaponLabel;
    private final Button spin,closeButton,help,switchGun;
    private final Canvas frameBg;
    private final VBox right;

    static VBox create(SlotMachine machine,WeaponState weapons,IntSupplier tickets,Runnable spendTicket,
                       Runnable onChanged,Runnable close,String fontFamily) {
        return create(machine,weapons,tickets,spendTicket,onChanged,close,fontFamily,null);
    }

    static VBox create(SlotMachine machine,WeaponState weapons,IntSupplier tickets,Runnable spendTicket,
                       Runnable onChanged,Runnable close,String fontFamily,VisualOptions visualOptions) {
        return new WorkshopPanel(machine,weapons,tickets,spendTicket,onChanged,close,fontFamily,visualOptions).root;
    }

    private WorkshopPanel(SlotMachine machine,WeaponState weapons,IntSupplier tickets,Runnable spend,Runnable changed,
                          Runnable close,String font,VisualOptions visualOptions) {
        this.machine=machine;
        this.weapons=weapons;
        this.tickets=tickets;
        this.spend=spend;
        this.changed=changed;
        this.font=font;

        root.setId(ID);
        GameUi.theme(root);
        root.getStyleClass().add("workshop-panel");
        root.setPrefSize(PANEL_WIDTH,PANEL_HEIGHT);
        root.setMaxSize(Region.USE_PREF_SIZE,Region.USE_PREF_SIZE);

        badge=label("",13,BRASS);
        badge.getStyleClass().add("workshop-pill");
        badge.setMouseTransparent(true);
        ticketCount=label("",13,PAPER);
        ticketCount.getStyleClass().addAll("workshop-pill","workshop-tickets");
        var ticketGraphic=new ImageView(EconomyPanel.ticketSprite());
        ticketGraphic.setViewport(new Rectangle2D(2,4,20,16));
        ticketGraphic.setFitWidth(20);
        ticketGraphic.setFitHeight(16);
        ticketGraphic.setSmooth(false);
        ticketCount.setGraphic(ticketGraphic);
        ticketCount.setGraphicTextGap(5);
        help=button("奖池说明",this::showRules,false);
        help.setId("workshop-help");
        help.getStyleClass().add("workshop-help");
        help.setFont(Font.font(font,14));
        fixedHeight(help,26);
        switchGun=button("",this::switchWeapon,false);
        switchGun.setId("workshop-switch-weapon");
        switchGun.getStyleClass().add("workshop-help");
        switchGun.setFont(Font.font(font,14));
        fixedHeight(switchGun,26);
        var origin=label(machine.theme==null ? "转机  ·  六系晶芯" : "印记显形  ·  "+machine.theme.name+"老虎机",
                16,machine.theme==null ? BRASS : machine.theme.color);
        var header = machine.strategy == null ? new HBox(6, switchGun, origin, gap(), ticketCount, help)
                : new HBox(6, gap(), switchGun, origin, ticketCount, help);
        if (machine.strategy != null) {
            origin.visibleProperty().bind(switchGun.visibleProperty().not());
            origin.managedProperty().bind(origin.visibleProperty());
        }
        header.setAlignment(Pos.CENTER_RIGHT);
        fixedHeight(header,26);

        slotView=new WorkshopSlotView(machine,visualOptions,font);
        slotView.setId("workshop-cabinet");
        slotView.setFocusTraversable(true);
        slotView.setSpinAction(this::spin);
        var tip=new Tooltip();
        tip.setFont(Font.font(font,14));
        tip.setShowDelay(javafx.util.Duration.millis(200));
        help.setTooltip(tip);
        help.setOnMouseExited(e->tip.hide());
        help.focusedProperty().addListener((obs,old,focused)->{
            if(!focused) tip.hide();
        });

        spin=button(machine.spinLabel(),this::spin,true);
        spin.setId("workshop-spin");
        spin.getStyleClass().add("workshop-spin");
        int plateWidth=WorkshopSlotView.WOOD_WIDTH*WorkshopSlotView.SCALE;
        fixedWidth(spin,plateWidth);
        fixedHeight(spin,44);

        var rivets=new HBox(rivet(),gap(),rivet());
        rivets.setPadding(new Insets(0,16,0,16));
        rivets.setAlignment(Pos.CENTER);
        rivets.setMouseTransparent(true);
        var pressPlate=new StackPane(spin,rivets);
        fixedWidth(pressPlate,plateWidth);
        fixedHeight(pressPlate,44);
        pressPlate.setTranslateX(WorkshopSlotView.WOOD_CENTER_X-WorkshopSlotView.WIDTH/2.0);
        var hangingMachine=new StackPane(slotView,badge);
        StackPane.setAlignment(badge,Pos.TOP_LEFT);
        var cabinet=new VBox(6,hangingMachine,pressPlate);
        cabinet.setAlignment(Pos.TOP_CENTER);
        fixedWidth(cabinet,552);

        status=label("",13,MUTED);
        status.getStyleClass().add("workshop-pill");
        prizesTab=button("中奖配件",()->selectInventory(false),true);
        inventoryTab=button("我的配件",()->selectInventory(true),false);
        prizesTab.getStyleClass().add("workshop-tab");
        inventoryTab.getStyleClass().add("workshop-tab");
        var tabs=new HBox(8,prizesTab,inventoryTab,gap(),status);
        if (machine.strategy != null) {
            forgeTab = button("熔炉锻造", () -> {
                forgeOpen = true;
                inventoryOpen = false;
                refresh();
                rewardScroll.setVvalue(0);
            }, false);
            forgeTab.setId("workshop-forge");
            forgeTab.getStyleClass().add("workshop-tab");
            tabs.getChildren().add(2, forgeTab);
            for (var tab : java.util.List.of(prizesTab, inventoryTab, forgeTab)) {
                tab.setFont(Font.font(font, 14));
            }
            slotView.strategyActions(this::lockCell, this::nudge);
        }
        tabs.setAlignment(Pos.BOTTOM_LEFT);
        fixedHeight(tabs,34);
        tabs.setViewOrder(-1);
        HBox.setMargin(status,new Insets(0,4,5,0));

        slots.setId("workshop-slots");
        HBox.setHgrow(slots,Priority.ALWAYS);
        fixedHeight(slots,38);
        weaponLabel=button("",this::switchWeapon,false);
        weaponLabel.setId("workshop-current-weapon");
        weaponLabel.setAlignment(Pos.CENTER);
        weaponLabel.setFont(Font.font(font,12));
        weaponLabel.setPadding(new Insets(0,2,0,2));
        weaponLabel.getStyleClass().add("workshop-weapon");
        weaponLabel.setAccessibleHelp("点击切换至下一把已拥有的枪械");
        fixedWidth(weaponLabel,96);
        fixedHeight(weaponLabel,38);
        var assembly=new HBox(8,weaponLabel,slots);
        assembly.setId("workshop-loadout");
        assembly.getStyleClass().add("workshop-loadout");
        assembly.setAlignment(Pos.CENTER_LEFT);
        assembly.setPadding(new Insets(6));
        fixedHeight(assembly,52);

        rewardScroll.setId("workshop-list");
        choices.setPadding(new Insets(6));
        choices.setMinWidth(0);
        rewardScroll.setFitToWidth(true);
        rewardScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rewardScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rewardScroll.getStyleClass().add("workshop-scroll");
        fixedHeight(rewardScroll,446);

        var tabbedList=new VBox(-2,tabs,rewardScroll);
        resonanceLabel=label("",12,"#b7df78");
        fixedHeight(resonanceLabel,20);
        right=new VBox(header,tabbedList,resonanceLabel,assembly);
        VBox.setMargin(header,new Insets(0,0,6,0));
        fixedWidth(right,486);
        var main=new HBox(14,cabinet,right);
        fixedHeight(main,600);

        receipt=label("",15,PAPER);
        receipt.setWrapText(true);
        receipt.setMinWidth(0);
        receipt.setMaxWidth(Double.MAX_VALUE);
        closeButton=button(machine.freeMachine()?"返回房间":"返回工坊",close,false);
        closeButton.getStyleClass().add("workshop-close");
        fixedHeight(closeButton,36);
        var footer=new HBox(12,receipt,gap(),closeButton);
        footer.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(footer,36);

        var body=new VBox(2,main,footer);
        body.setPadding(new Insets(28,38,22,30));
        body.setPrefSize(PANEL_WIDTH,PANEL_HEIGHT);

        frameBg=new Canvas();
        frameBg.setId("workshop-frame");
        frameBg.setManaged(false);
        frameBg.setMouseTransparent(true);
        frameBg.getGraphicsContext2D().setImageSmoothing(false);
        var overlay=overlay(PANEL_WIDTH,PANEL_HEIGHT);
        var beamOverlay=overlay(PANEL_WIDTH,PANEL_HEIGHT);
        beamOverlay.setBlendMode(BlendMode.ADD);
        var stage=new StackPane(frameBg,body,overlay,beamOverlay);
        if (machine.strategy != null) {
            bet = button("过载×2", () -> {
                if (machine.strategy.toggleOverclock(tickets.getAsInt())) strategyChanged("");
                else receipt.setText("当前锁格无法同时满足染池与双线，请先解锁");
            }, false);
            bet.setId("workshop-overclock");
            bet.setManaged(false);
            bet.setAlignment(Pos.CENTER);
            bet.setFont(Font.font(font, 14));
            bet.getStyleClass().add("workshop-overclock");
            bet.setAccessibleHelp("消耗两张券，保底两线，顶级权重翻倍");
            bet.setTooltip(new Tooltip("消耗 2 张改枪券：保底 2 条连线，顶级配件权重翻倍"));
            bet.resizeRelocate(472, 586, 94, 44);
            stage.getChildren().add(bet);
        }
        stage.setPrefSize(PANEL_WIDTH,PANEL_HEIGHT);
        stage.setMinSize(PANEL_WIDTH,PANEL_HEIGHT);
        stage.setMaxSize(PANEL_WIDTH,PANEL_HEIGHT);
        frameBg.widthProperty().bind(stage.widthProperty());
        frameBg.heightProperty().bind(stage.heightProperty());
        frameBg.widthProperty().addListener((property,oldWidth,width)->drawFrame());
        frameBg.heightProperty().addListener((property,oldHeight,height)->drawFrame());
        slotView.bindOverlay(overlay,rewardScroll,beamOverlay,status);
        slotView.setRevealProgress(age->{
            double fade=Math.min(1,age/.16);
            right.setOpacity(1-.28*fade*(2-fade));
        });
        VBox.setVgrow(stage,Priority.ALWAYS);
        root.getChildren().add(stage);

        root.addEventFilter(MouseEvent.MOUSE_PRESSED,event->{
            if(event.getButton()==MouseButton.PRIMARY) dismissCelebration();
        });
        root.addEventFilter(KeyEvent.KEY_PRESSED,this::activate);
        root.sceneProperty().addListener((o,old,next)->{
            if(old!=null) {
                old.removeEventFilter(KeyEvent.KEY_RELEASED,releaseActivation);
                old.windowProperty().removeListener(windowChanged);
                old.focusOwnerProperty().removeListener(rewardFocus);
                observeWindow(old.getWindow(),null);
                help.getTooltip().hide();
                slotView.stop();
                settleSpin();
            }
            if(next!=null) {
                next.addEventFilter(KeyEvent.KEY_RELEASED,releaseActivation);
                next.windowProperty().addListener(windowChanged);
                next.focusOwnerProperty().addListener(rewardFocus);
                observeWindow(null,next.getWindow());
            }
            right.setOpacity(1);
            if(next!=null) refresh();
        });
        refresh();
        Parent first = !spin.isDisabled() ? spin : machine.prizes().isEmpty() ? closeButton : choices;
        GameUi.navigation(root,false,first);
    }

    private void activate(KeyEvent event) {
        var key=event.getCode();
        boolean preview=key==KeyCode.F9 && Boolean.getBoolean("chambyrinth.demoJackpot");
        if(!preview && key!=KeyCode.ENTER && key!=KeyCode.SPACE) return;
        boolean busy=pendingSettlement || slotView.isSpinning();
        var target=event.getTarget();
        if(!busy && !preview && target instanceof Button button && !heldActivationKeys.contains(key)
                && revealFocusedReward(button,true)) {
            heldActivationKeys.add(key);
            event.consume();
            return;
        }
        if(key==KeyCode.SPACE && !busy && !heldActivationKeys.contains(key)
                && target!=slotView && target!=spin && target!=closeButton) return;
        event.consume();
        // Auto-repeat can arrive after settlement with a different focused control.
        if(!heldActivationKeys.add(key) || busy && (preview || target!=closeButton)) return;
        if(preview) {
            lockPedal();
            slotView.previewJackpotForTest(()->{
                right.setOpacity(1);
                refreshSpinControls();
                jackpotBadge=true;
                renderStatus();
            });
            drawFrame();
            slotView.requestFocus();
        } else if(target==slotView) {
            spin.fire();
        } else if(target instanceof Button button) {
            button.fire();
        }
    }

    private void observeWindow(Window previous,Window window) {
        heldActivationKeys.clear();
        if(previous!=null) previous.focusedProperty().removeListener(windowFocus);
        if(window!=null) window.focusedProperty().addListener(windowFocus);
    }

    private boolean revealFocusedReward(Node focused,boolean onlyIfActionClipped) {
        Node card=focused;
        while(card!=null && card.getParent()!=choices) card=card.getParent();
        if(card==null) return false;
        rewardScroll.layout();
        double viewport=rewardScroll.getViewportBounds().getHeight();
        double scrollRange=choices.getHeight()-viewport;
        if(viewport<=0 || scrollRange<=0) return false;
        double top=rewardScroll.getVvalue()*scrollRange;
        if(onlyIfActionClipped) {
            var action=choices.sceneToLocal(focused.localToScene(focused.getLayoutBounds()));
            if(action.getMinY()>=top-1 && action.getMaxY()<=top+viewport+1) return false;
        }
        var bounds=card.getBoundsInParent();
        if(bounds.getMinY()<top) rewardScroll.setVvalue(bounds.getMinY()/scrollRange);
        else if(bounds.getMaxY()>top+viewport) rewardScroll.setVvalue((bounds.getMaxY()-viewport)/scrollRange);
        return true;
    }

    private static void fixedHeight(Region region,double height) {
        region.setMinHeight(height);
        region.setPrefHeight(height);
        region.setMaxHeight(height);
    }
    private static void fixedWidth(Region region,double width) {
        region.setMinWidth(width);
        region.setPrefWidth(width);
        region.setMaxWidth(width);
    }
    private static Canvas overlay(double width,double height) {
        var canvas=new Canvas(width,height);
        canvas.setMouseTransparent(true);
        canvas.getGraphicsContext2D().setImageSmoothing(false);
        return canvas;
    }
    private static Region rivet() {
        var rivet=new Region();
        rivet.getStyleClass().add("workshop-rivet");
        fixedWidth(rivet,5);
        fixedHeight(rivet,5);
        return rivet;
    }
    private static Region gap() {
        var region=new Region();
        HBox.setHgrow(region,Priority.ALWAYS);
        return region;
    }
    /** The brass reader and three contacts sit on the forward face of the source furnace. */
    static void circuit(javafx.scene.Group fixture,double width,double height,WeaponState weapons) {
        var face=(Canvas)fixture.getChildren().stream().filter(n->"workshop-contacts".equals(n.getId()))
                .findFirst().orElse(null);
        if(face==null) {
            face=new Canvas(21,8);
            face.getGraphicsContext2D().setImageSmoothing(false);
            face.setId("workshop-contacts");
            face.setTranslateX(Math.floor((width-21)/2));
            face.setTranslateY(height-10);
            face.setMouseTransparent(true);
            fixture.getChildren().add(face);
        }
        var g=face.getGraphicsContext2D();
        g.setFill(Color.web("#a38355"));g.fillRect(0,0,21,8);
        g.setFill(Color.web("#26312e"));g.fillRect(1,1,19,6);
        for(var slot:WeaponMod.Slot.values()) {
            var mod=weapons.installed(slot);
            int x=3+slot.ordinal()*6;
            g.setFill(Color.web(mod==null?"#617268":mod.theme.color));
            g.fillRect(x,3,3,2);
            if(mod!=null){g.fillRect(x+1,2,1,4);g.fillRect(x+3,3,2,1);}
        }
    }
    private Label label(String value,int size,String color) {
        var label=new Label(value);
        label.setFont(Font.font(font,size));
        label.setTextFill(Color.web(color));
        label.setMinWidth(0);
        return label;
    }
    private static String qualityColor(WeaponMod.Quality quality) {
        return switch(quality) {
            case COMMON -> "#c7d1c1";
            case RARE -> "#88d9ef";
            case TOP -> "#f1c96b";
            case FLAWED -> "#e49389";
        };
    }
    private Button button(String title,Runnable fn,boolean primary) {
        var button=new Button(title);
        button.setFont(Font.font(font,16));
        GameUi.button(button,primary);
        button.setOnAction(e -> fn.run());
        return button;
    }
    private void strategyChanged(String message) {
        receipt.setText(message);
        receipt.setTooltip(null);
        changed.run();
        refresh();
    }

    private void lockCell(int cell) {
        var s = machine.strategy;
        if (!s.toggleLock(cell)) {
            receipt.setText("最多锁三格，请为染池留出一条连线");
            return;
        }
        strategyChanged("下转锁格费用  " + s.lockCost() + "G" + (s.coins() < s.lockCost() ? "  ·  金币不足" : ""));
    }

    private void nudge(int col, int direction) {
        var before = machine.winningLines();
        if (!machine.strategy.nudge(col, direction, weapons)) {
            receipt.setText("每转仅可拨轮一次，请先解锁并检查金币");
            return;
        }
        var fresh = machine.winningLines().stream().filter(line -> !before.contains(line)).toList();
        selectInventory(false);
        machine.onSpin.run();
        strategyChanged("拨轮完成  ·  新增 " + fresh.size() + " 条连线");
        slotView.showNudge(fresh);
    }

    private void renderForge() {
        var s = machine.strategy;
        int activeRecipe = materials.size() == 3 ? 3 : materials.size() == 2
                ? (materials.getFirst().theme == materials.getLast().theme ? 1 : 2) : 0;

        var guideTitle = label("熔炉配方", 14, BRASS);
        guideTitle.setMinWidth(Region.USE_PREF_SIZE);
        var guideHead = new HBox(8, guideTitle, gap());
        guideHead.setAlignment(Pos.CENTER_LEFT);
        if (!s.setup().isEmpty()) {
            var setupPill = label("下转 · " + s.setup().trim(), 12, BRASS);
            setupPill.getStyleClass().add("workshop-forge-setup");
            setupPill.setMinWidth(Region.USE_PREF_SIZE);
            guideHead.getChildren().add(setupPill);
        }
        var guide = new VBox(5, guideHead,
                forgeRecipeRow("同源染池", "#d6a03e", "同系 2 件 → 下转保底该系连线", activeRecipe == 1),
                forgeRecipeRow("异源提纯", "#58e6ff", "异系 2 件 → 下转升一档 · 双优保顶级", activeRecipe == 2),
                forgeRecipeRow("废铁重铸", "#7de89a", "任意 3 件 → 立即获得改枪券 +1", activeRecipe == 3));
        GameUi.card(guide);
        guide.getStyleClass().add("workshop-forge-panel");

        var slotStrip = new HBox(8);
        slotStrip.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < 3; i++) {
            if (i < materials.size()) {
                int index = i;
                var picked = materials.get(i);
                var slot = button("", () -> {
                    materials.remove(index);
                    renderList();
                    focusReward();
                }, false);
                slot.getStyleClass().addAll("workshop-forge-slot", "workshop-forge-slot-filled");
                slot.setGraphic(crispModBadge(picked, 44));
                slot.setAlignment(Pos.CENTER);
                slot.setAccessibleText("移出熔炉材料 " + picked.name);
                slot.setTooltip(new Tooltip(picked.name + "（点击移出熔炉）"));
                fixedWidth(slot, 48);
                fixedHeight(slot, 48);
                slotStrip.getChildren().add(slot);
            } else {
                var pip = label("+", 16, "#4f6d80");
                var empty = new StackPane(pip);
                empty.getStyleClass().addAll("workshop-forge-slot", "workshop-forge-slot-empty");
                fixedWidth(empty, 48);
                fixedHeight(empty, 48);
                slotStrip.getChildren().add(empty);
            }
        }

        String recipe = materials.size() < 2 ? "选择材料" : materials.size() == 3 ? "废铁重铸"
                : materials.getFirst().theme == materials.getLast().theme ? "同源染池" : "异源提纯";
        boolean ready = materials.size() >= 2;
        var melt = button(recipe, () -> {
            if (s.forge(weapons, materials)) {
                materials.clear();
                strategyChanged(recipe + "  ·  " + (recipe.equals("废铁重铸") ? "改枪券 +1" : s.setup()));
                rewardScroll.setVvalue(0);
                focusReward();
            } else receipt.setText("请检查库存、已有炉效和锁格位置");
        }, true);
        melt.setId("forge-melt");
        melt.getStyleClass().add("workshop-card-action");
        if (ready) melt.getStyleClass().add("workshop-forge-ready");
        melt.setFont(Font.font(font, 14));
        melt.setMinWidth(Region.USE_PREF_SIZE);
        fixedHeight(melt, 32);
        melt.setDisable(!ready);

        var clear = button("清空", () -> { materials.clear(); renderList(); focusReward(); }, false);
        clear.getStyleClass().add("workshop-card-secondary");
        clear.setFont(Font.font(font, 14));
        clear.setMinWidth(Region.USE_PREF_SIZE);
        fixedHeight(clear, 32);
        clear.setDisable(materials.isEmpty());

        var crucibleTop = new HBox(8, slotStrip, gap(), melt, clear);
        crucibleTop.setAlignment(Pos.CENTER_LEFT);
        String summaryText = materials.isEmpty()
                ? "点击下方库存投入 2 或 3 件材料，可重复投入同款"
                : String.join("  +  ", materials.stream().map(m -> m.name).toList())
                + (ready ? "  →  " + recipe + "就绪" : "  ·  再选 1~2 件");
        var summary = label(summaryText, 12, ready ? BRASS : MUTED);
        summary.setWrapText(true);
        summary.setMaxWidth(Double.MAX_VALUE);
        var crucible = new VBox(6, crucibleTop, summary);
        GameUi.card(crucible);
        crucible.getStyleClass().add("workshop-forge-crucible");
        if (ready) crucible.getStyleClass().add("workshop-forge-crucible-ready");

        choices.getChildren().addAll(guide, crucible);
        if (weapons.reserveSize() == 0) {
            var emptyNote = label("暂无库存，可从「我的配件」卸下改件", 13, MUTED);
            emptyNote.setWrapText(true);
            var emptyBox = new VBox(emptyNote);
            emptyBox.setAlignment(Pos.CENTER);
            GameUi.card(emptyBox);
            emptyBox.getStyleClass().add("workshop-part-card");
            choices.getChildren().add(emptyBox);
            return;
        }
        choices.getChildren().add(label("库存材料  ·  " + weapons.reserveSize() + " 件", 13, BRASS));
        for (var mod : WeaponMod.values()) {
            int available = weapons.reserveCount(mod);
            if (available == 0) continue;
            int used = java.util.Collections.frequency(materials, mod);
            int left = available - used;
            var iconSlot = crispModBadge(mod, 44);
            var name = label(mod.name, 15, PAPER);
            name.setMinWidth(Region.USE_PREF_SIZE);
            var themePill = label(mod.theme.name, 11, mod.theme.color);
            themePill.getStyleClass().add("workshop-forge-pill");
            themePill.setStyle("-fx-text-fill: " + mod.theme.color + "; -fx-border-color: " + mod.theme.color + ";");
            themePill.setMinWidth(Region.USE_PREF_SIZE);
            var qualityPill = label(mod.quality.label, 11, qualityColor(mod.quality));
            qualityPill.getStyleClass().add("workshop-quality");
            qualityPill.setStyle("-fx-text-fill: " + qualityColor(mod.quality) + "; -fx-border-color: "
                    + qualityColor(mod.quality) + ";");
            qualityPill.setMinWidth(Region.USE_PREF_SIZE);
            var title = new HBox(6, name, themePill, qualityPill);
            title.setAlignment(Pos.CENTER_LEFT);
            var stock = label(mod.slot.name + "槽 · 库存 ×" + left + (used > 0 ? " · 已投入 ×" + used : ""),
                    12, used > 0 ? BRASS : MUTED);
            stock.setWrapText(true);
            var details = new VBox(3, title, stock);
            details.setAlignment(Pos.CENTER_LEFT);
            details.setMinWidth(0);
            HBox.setHgrow(details, Priority.ALWAYS);

            boolean exhausted = left <= 0;
            var add = button(exhausted ? "已投入" : "投入", () -> {
                materials.add(mod);
                renderList();
                focusReward();
            }, !exhausted && materials.size() < 3);
            add.setId("forge-" + mod.name());
            add.getStyleClass().add(exhausted ? "workshop-card-secondary" : "workshop-card-action");
            add.setFont(Font.font(font, 14));
            add.setMinWidth(Region.USE_PREF_SIZE);
            fixedHeight(add, 30);
            add.setDisable(exhausted || materials.size() >= 3);
            add.setAccessibleText((exhausted ? "已投入 " : "投入 ") + mod.name + "，剩余 " + left + " 件");
            add.setAccessibleHelp(mod.theme.name + "流派 · " + mod.quality.label + " · " + mod.slot.name + "槽");

            var row = new HBox(9, iconSlot, details, add);
            row.setAlignment(Pos.CENTER_LEFT);
            GameUi.card(row);
            row.getStyleClass().addAll("workshop-part-card", "workshop-forge-item");
            if (used > 0) row.getStyleClass().add("workshop-forge-item-used");
            choices.getChildren().add(row);
        }
    }

    private HBox forgeRecipeRow(String name, String accent, String desc, boolean active) {
        var tag = label(name, 11, active ? BRASS : accent);
        tag.getStyleClass().add("workshop-forge-pill");
        tag.setStyle("-fx-text-fill: " + (active ? BRASS : accent) + "; -fx-border-color: "
                + (active ? BRASS : accent) + ";");
        tag.setMinWidth(Region.USE_PREF_SIZE);
        var text = label(desc, 12, active ? PAPER : MUTED);
        text.setWrapText(true);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);
        var row = new HBox(8, tag, text);
        row.setAlignment(Pos.CENTER_LEFT);
        if (active) row.getStyleClass().add("workshop-forge-recipe-active");
        return row;
    }

    private static StackPane crispModBadge(WeaponMod mod, int badgeSize) {
        var icon = new Canvas(32, 32);
        var g = icon.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.drawImage(ModArt.icon(mod), 0, 0, 32, 32);
        var slot = new StackPane(WorkshopFramePainter.partBadge(Color.web(mod.theme.color), badgeSize), icon);
        fixedWidth(slot, badgeSize);
        fixedHeight(slot, badgeSize);
        return slot;
    }

    private void spin() {
        if(pendingSettlement || slotView.isSpinning() || spin.isDisabled()) return;
        int[] before=new int[9];
        for(int i=0;i<before.length;i++) before[i]=machine.cell(i);
        int available = tickets.getAsInt();
        int cost = machine.strategy != null && machine.strategy.overclock() ? 2 : 1;
        if(!machine.spin(weapons,available,spend)) return;
        // Model settlement is immediate for checkpoints. Show only the stake until reveal.
        int displayed = machine.strategy == null ? tickets.getAsInt() : available - cost;
        machine.onSpin.run();
        pendingSettlement=true;
        jackpotBadge=false;
        spin.setText(machine.spinLabel());
        refreshBadge();
        inventoryOpen=false;
        forgeOpen=false;
        materials.clear();
        if (bet != null) {
            bet.setDisable(true);
            forgeTab.setDisable(true);
        }
        rewardScroll.setVvalue(0);
        receipt.setText("");
        receipt.setTooltip(null);
        help.getTooltip().hide();
        help.setDisable(true);
        switchGun.setDisable(true);
        lockPedal();
        choices.setDisable(true);
        prizesTab.setDisable(true);
        inventoryTab.setDisable(true);
        slots.setDisable(true);
        status.setVisible(true);
        status.setText("摇奖中");
        drawFrame();
        refreshWallet(displayed);
        slotView.startSpin(before,this::settleSpin);
        slotView.refresh(displayed,false);
        slotView.requestFocus();
    }

    private void settleSpin() {
        if(!pendingSettlement) return;
        pendingSettlement=false;
        right.setOpacity(1);
        changed.run();
        if(root.getScene()!=null) {
            jackpotBadge=machine.isJackpot();
            refresh();
            rewardScroll.setVvalue(0);
            focusReward();
        }
    }

    private void lockPedal() {
        spin.disarm();
        spin.setDisable(true);
    }

    private void refresh() {
        refreshWallet(tickets.getAsInt());
        if (bet != null) {
            forgeTab.setDisable(machine.guidedWorkshop());
            if (tickets.getAsInt() < 2 && machine.strategy.overclock()) machine.strategy.toggleOverclock(tickets.getAsInt());
            boolean active = machine.strategy.overclock();
            boolean disabled = machine.guidedWorkshop() || tickets.getAsInt() < 2;
            bet.setDisable(disabled);
            bet.setText(active ? "已加注 2券" : "过载×2");
            GameUi.button(bet, active);
            bet.getStyleClass().remove("workshop-overclock-active");
            if (active) bet.getStyleClass().add("workshop-overclock-active");
            bet.getTooltip().setText(disabled
                    ? "改枪券不足 2 张，无法开启过载"
                    : active ? "过载已开启：消耗 2 张改枪券，保底 2 条连线，顶级权重翻倍"
                    : "消耗 2 张改枪券：保底 2 条连线，顶级配件权重翻倍");
        }
        refreshSpinControls();
        help.setDisable(false);
        String rules=slotView.rulesText();
        help.setAccessibleHelp(rules);
        help.getTooltip().setText(rules);
        choices.setDisable(false);
        prizesTab.setDisable(false);
        inventoryTab.setDisable(false);
        slots.setDisable(false);
        refreshBadge();
        refreshSlots();
        updateTabs();
        renderList();
        if (machine.guidedWorkshop()) {
            boolean done = AttachmentLesson.assembled(weapons, machine.lessonRecipe());
            closeButton.setText(done ? "去试射" : "返回改枪间");
            receipt.setTooltip(null);
            receipt.setText(done ? "师父：装好了！点「去试射」，试试右边的红心靶。"
                    : !machine.prizes().isEmpty() ? "师父：点配件下方的按钮，把两件都装上。"
                    : tickets.getAsInt() > 0 ? "师父：点左下方的「投入 1 张券」。练习券和配件只在教程里用。"
                    : "师父：还缺配件？先退出，再打开改枪机，我给你补张练习券。");
        }
    }

    private void refreshSpinControls() {
        spin.setText(machine.spinLabel());
        int stock=machine.poolSize(weapons);
        boolean canSpin=!pendingSettlement && !slotView.isSpinning() && !machine.exhausted()
                && (machine.freeMachine() || tickets.getAsInt()>0) && stock>0
                && (machine.strategy == null || machine.strategy.canSpin(tickets.getAsInt()));
        spin.setDisable(!canSpin);
        slotView.setAccessibleHelp(spin.getText());
        slotView.setPoolSize(stock);
        slotView.refresh(tickets.getAsInt(),canSpin);
    }
    private void refreshWallet(int displayed) {
        ticketCount.setVisible(!machine.freeMachine());
        ticketCount.setManaged(!machine.freeMachine());
        ticketCount.setText("改枪券  "+displayed);
    }

    private void showRules() {
        if(help.isDisabled() || help.getScene()==null) return;
        if(help.getTooltip().isShowing()) return;
        var bounds=help.localToScreen(help.getBoundsInLocal());
        if(bounds!=null) help.getTooltip().show(help,bounds.getMaxX()-380,bounds.getMaxY()+4);
    }

    private void switchWeapon() {
        weapons.select(weapons.nextUnlockedWeapon());
        receipt.setTooltip(null);
        receipt.setText("正在改装  "+weapons.equipped().displayName+"    每把枪的三个槽位独立");
        changed.run();
        refresh();
        rewardScroll.setVvalue(0);
    }

    private void refreshBadge() {
        boolean guaranteed=machine.guaranteed();
        var theme=machine.theme;
        String setup = machine.strategy == null ? "" : machine.strategy.setup();
        boolean active=guaranteed || theme!=null || !setup.isEmpty();
        badge.setVisible(active);
        badge.setManaged(active);
        if (machine.guidedWorkshop()) {
            badge.setText("练习机  ·  " + (AttachmentLesson.assembled(weapons, machine.lessonRecipe()) ? "装配完成" : "指定配件"));
            return;
        }
        if(active) {
            String accent=theme == null ? BRASS : theme.color;
            badge.setText(!setup.isEmpty() ? setup : guaranteed?"下一转保底三连":theme.name+"专属");
            badge.setTextFill(Color.web(accent));
            badge.setStyle("-fx-border-color: "+accent+";");
        }
    }

    private void refreshSlots() {
        switchGun.setVisible(weapons.canSwitchWeapon());
        switchGun.setManaged(weapons.canSwitchWeapon());
        switchGun.setDisable(!weapons.canSwitchWeapon());
        switchGun.setText("切换至"+weapons.nextUnlockedWeapon().displayName);
        weaponLabel.setDisable(!weapons.canSwitchWeapon());
        weaponLabel.setAccessibleText("当前武器  "+weapons.equipped().displayName
                + (weapons.canSwitchWeapon() ? "，点击切换至"+weapons.nextUnlockedWeapon().displayName : ""));
        slots.getChildren().clear();
        for(var slot:WeaponMod.Slot.values()) {
            var mod=weapons.installed(slot);
            String accent=mod==null?"#53645a":mod.theme.color;
            var chip=button("",()->selectInventory(true),false);
            chip.getStyleClass().add("workshop-slot-chip");
            chip.setAccessibleText(slot.name+"槽  "+(mod==null?"空槽":mod.name));
            if (mod!=null) chip.setAccessibleHelp(mod.detailsFor(weapons.equipped()));
            chip.setStyle("-workshop-slot-accent: "+accent+";");
            var marker=new Region();
            marker.getStyleClass().add("workshop-slot-marker");
            fixedWidth(marker,6);
            fixedHeight(marker,6);
            var title=label(slot.name,12,MUTED);
            title.setMinWidth(Region.USE_PREF_SIZE);
            var part=label(mod==null?"空槽":mod.name,13,mod==null?MUTED:PAPER);
            part.setMinWidth(Region.USE_PREF_SIZE);
            var content=new HBox(4,marker,title,gap(),part);
            content.setAlignment(Pos.CENTER_LEFT);
            content.setMaxWidth(Double.MAX_VALUE);
            chip.setGraphic(content);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.setMinWidth(0);
            chip.setPrefWidth(0);
            chip.setMaxWidth(Double.MAX_VALUE);
            fixedHeight(chip,38);
            HBox.setHgrow(chip,Priority.ALWAYS);
            slots.getChildren().add(chip);
        }
        weaponLabel.setText("◆ "+profileName(weapons.equipped()));
        var text=new StringBuilder();
        for (var theme:WeaponMod.Theme.values()) {
            int count=weapons.resonanceCount(theme);
            if(text.length()>0) text.append("  ");
            text.append(theme.name).append(' ').append(count).append("/3");
        }
        resonanceLabel.setText("共鸣  "+text);
    }

    private void selectInventory(boolean open) {
        forgeOpen = false;
        materials.clear();
        inventoryOpen=open;
        updateTabs();
        renderList();
        rewardScroll.setVvalue(0);
        GameUi.reveal(choices);
    }
    private void updateTabs() {
        if (forgeTab != null) {
            GameUi.button(forgeTab, forgeOpen);
            fixedHeight(forgeTab, forgeOpen ? 34 : 31);
        }
        GameUi.button(prizesTab,!inventoryOpen && !forgeOpen);
        GameUi.button(inventoryTab,inventoryOpen);
        fixedHeight(prizesTab,inventoryOpen || forgeOpen ?31:34);
        fixedHeight(inventoryTab,inventoryOpen?34:31);
        int count=machine.prizes().size();
        prizesTab.setText(count==0?"中奖配件":"中奖配件  "+count);
    }
    private void renderList() {
        choices.getChildren().clear();
        renderStatus();
        if (forgeOpen) {
            renderForge();
            return;
        }
        if(inventoryOpen) {
            for(var slot:WeaponMod.Slot.values()) {
                var mod=weapons.installed(slot);
                if(mod!=null) choices.getChildren().add(ownedCard(mod,true));
            }
            var reserve=weapons.reserveMods();
            if(!reserve.isEmpty()) {
                choices.getChildren().add(label("已收纳  ·  "+weapons.reserveSize()+" 件",16,BRASS));
                for(var mod:WeaponMod.values()) {
                    if(reserve.contains(mod)) choices.getChildren().add(ownedCard(mod,false));
                }
            }
            if(choices.getChildren().isEmpty()) emptyList("尚未安装配件");
            return;
        }
        var offers=machine.prizes();
        if (machine.guidedWorkshop()) {
            if (offers.isEmpty()) {
                showLessonPlan();
                return;
            }
            choices.getChildren().add(label(machine.lessonRecipe() == ModLink.FLAME
                    ? "第一轮  ·  把两件配件都装到手枪上" : "第二轮  ·  给两把枪各装一件", 17, BRASS));
        }
        if(offers.isEmpty()) {
            String next=machine.exhausted()?"免费次数已用完":!machine.hasAvailablePart(weapons)?"暂无适用配件":
                    !machine.freeMachine() && tickets.getAsInt()<1?"改枪券不足":
                    machine.spins()==0?"三枚相同符号连线，赢取配件":"暂无待领取配件";
            emptyList(next);
        }
        offers.stream().sorted(Comparator.comparingInt(SlotMachine.Prize::spin).reversed()
                        .thenComparingInt(SlotMachine.Prize::line))
                .forEach(prize->choices.getChildren().add(prizeCard(prize)));
    }
    private void showLessonPlan() {
        boolean ready = AttachmentLesson.assembled(weapons, machine.lessonRecipe());
        var plan = new VBox(18);
        plan.setId("training-loadout");
        plan.setAlignment(Pos.CENTER_LEFT);
        plan.setPadding(new Insets(20));
        plan.setPrefHeight(414);
        boolean first = machine.lessonRecipe() == ModLink.FLAME;
        plan.getChildren().add(label((first ? "1 / 2  ·  " : "2 / 2  ·  ") + machine.lessonRecipe().title, 21, BRASS));
        for (var mod : machine.lessonRecipe().parts) {
            boolean fitted = AttachmentLesson.fitted(weapons, mod);
            String title = AttachmentLesson.gunFor(mod).displayName + "  ·  " + mod.name;
            var description = new VBox(4, label(title, 18, PAPER),
                    label(AttachmentLesson.effect(mod), 16, MUTED));
            var row = new HBox(12, crispModBadge(mod, WorkshopFramePainter.PART_BADGE_SIZE), description,
                    gap(), label(fitted ? "已安装" : mod.slot.name + "槽", 15, fitted ? mod.theme.color : BRASS));
            row.setAlignment(Pos.CENTER_LEFT);
            plan.getChildren().add(row);
        }
        String intro = first ? "投一张券，摇出两件配件，都装到手枪上。"
                : "这回两把枪各装一件。换下的蜂群齐射会放进库存。";
        String result = first ? "两件配件都装在手枪上了。连续开火，等枪管一热，蜂群弹也能点着目标。"
                : "已换好霰弹枪。先靠近靶子，按住左键打到靶圈变绿。";
        var tip = label(ready ? result : intro, 17, PAPER);
        tip.setWrapText(true);
        plan.getChildren().add(tip);
        choices.getChildren().add(plan);
    }

    private void emptyList(String message) {
        var empty=new VBox(label(message,17,MUTED));
        empty.setAlignment(Pos.CENTER);
        empty.setPrefHeight(418);
        choices.getChildren().add(empty);
    }

    private void renderStatus() {
        boolean jackpot=jackpotBadge || machine.isJackpot();
        String text=pendingSettlement?"摇奖中":forgeOpen || inventoryOpen || machine.spins()==0?"":
                jackpot?"九宫全同 · 八线":machine.winningLines().isEmpty()?"未连线":
                        "本转 "+machine.winningLines().size()+" 条三连";
        status.setText(text);
        status.setVisible(!text.isEmpty());
        drawFrame();
    }
    private void drawFrame() {
        boolean spinning=pendingSettlement || slotView.isSpinning();
        WorkshopFramePainter.draw(frameBg.getGraphicsContext2D(),frameBg.getWidth(),frameBg.getHeight(),
                machine.title(),font,spinning,!spinning && (jackpotBadge || machine.isJackpot()));
    }
    private void dismissCelebration() {
        slotView.dismissCelebration();
        if(jackpotBadge) {
            jackpotBadge=false;
            renderStatus();
        }
    }
    private VBox prizeCard(SlotMachine.Prize prize) {
        var mod=prize.mod();
        var required=machine.guidedWorkshop() ? AttachmentLesson.gunFor(mod) : weapons.compatibleProfile(mod);
        var previous=weapons.installed(required,mod.slot);
        boolean store=required==null || previous==mod;
        String action=store?"收入库存":required!=weapons.equipped()?"切枪安装":previous==null?"安装":"替换";
        if (machine.guidedWorkshop()) action = "装到" + required.displayName;
        var pick=button(action,()->{
            if(machine.install(prize,weapons)) {
                if(store) received("已入库  "+mod.name,mod);
                else installed(mod,previous);
            }
        },true);
        pick.setId("install-"+mod.name());
        pick.getStyleClass().add("workshop-card-action");
        var skip=button("永久放弃",()->{
            machine.discard(prize);
            dismissCelebration();
            receipt.setText("已放弃  "+mod.name);
            receipt.setTooltip(null);
            refresh();
            focusReward();
        },false);
        skip.getStyleClass().addAll("workshop-card-secondary", "workshop-card-discard");
        skip.setAccessibleText("永久放弃 "+mod.name);
        String context=store?"保留当前配装":required.displayName+" · "+mod.slot.name+"槽"
                +(previous==null?"":" · 收纳「"+previous.name+"」");
        var position=label(context,14,MUTED);
        if(previous!=null && !store) position.setTooltip(new Tooltip(previous.name+"\n"+previous.detailsFor(required)+"\n替换后收入「我的配件」。"));
        position.setWrapText(true);
        var actions=new HBox(8,position,gap(),pick);
        if (!machine.guidedWorkshop()) actions.getChildren().add(skip);
        if (machine.strategy != null && !machine.guidedWorkshop()) {
            boolean canReroll = machine.strategy.canReroll(prize, weapons);
            var reroll = button("重摇 4G", () -> {
                if (machine.strategy.reroll(prize, weapons)) {
                    strategyChanged("已重摇  ·  消耗 4 金");
                    focusReward();
                }
            }, false);
            reroll.getStyleClass().addAll("workshop-card-secondary", "workshop-card-reroll");
            reroll.setAccessibleText("重摇 " + mod.name + " 4 金");
            String rerollReason = canReroll
                    ? "消耗 4 金重摇一件不降级的未拥有配件（每件限一次）"
                    : machine.strategy.coins() < 4 ? "金币不足（需要 4G）" : "本件已重摇或暂无可替换配件";
            reroll.setAccessibleHelp(rerollReason);
            reroll.setTooltip(new Tooltip(rerollReason));
            reroll.setDisable(!canReroll);
            actions.getChildren().add(3, reroll);
            position.setText(store ? "收入库存" : required.displayName + " · " + mod.slot.name + "槽");
            for (var control : java.util.List.of(reroll, pick, skip)) {
                control.setFont(Font.font(font, 14));
                control.setMinWidth(Region.USE_PREF_SIZE);
            }
        }
        actions.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(actions,30);
        String origin="第 "+prize.spin()+" 转 · "+prize.lineName()+" · "+mod.theme.name;
        pick.setAccessibleText(action+" "+mod.name+"，"+context);
        pick.setAccessibleHelp(mod.detailsFor(required)+"。"+origin);
        pick.setTooltip(new Tooltip(origin+"\n"+mod.detailsFor(required)
                +(previous==null || store?"":"\n收纳 "+previous.name+" · "+previous.descriptionFor(required))));
        var card=partCard(mod,required,mod.weaponLabel().isEmpty()?"全武器通用":mod.weaponLabel());
        card.setId("prize-"+mod.name());
        card.setUserData(prize);
        card.getStyleClass().add("workshop-prize-card");
        card.getChildren().add(actions);
        card.setMinHeight(Region.USE_PREF_SIZE);
        return card;
    }
    private VBox ownedCard(WeaponMod mod,boolean installed) {
        var compatible=mod.weaponLabel().isEmpty()?"全武器通用":mod.weaponLabel();
        var card=partCard(mod,installed ? weapons.equipped() : weapons.compatibleProfile(mod),
                (installed?"":"库存 ×"+weapons.reserveCount(mod)+" · ")+compatible);
        card.setId((installed?"equipped-":"reserve-")+mod.name());
        if(installed) {
            var gun=weapons.equipped();
            var remove=button("卸下",()->{
                if(weapons.equipped()==gun && weapons.installed(mod.slot)==mod && weapons.uninstall(mod.slot))
                    received("已卸下并收回  "+mod.name,mod);
            },false);
            remove.setDisable(machine.guidedWorkshop());
            remove.setAccessibleText("卸下 "+mod.name);
            remove.setAccessibleHelp(mod.detailsFor(gun));
            remove.getStyleClass().add("workshop-card-secondary");
            var row=new HBox(8,label(gun.displayName+" · "+mod.slot.name+"槽 · 已生效",14,MUTED),gap(),remove);
            row.setAlignment(Pos.CENTER_LEFT);
            card.getChildren().add(row);
        } else {
            var target=weapons.compatibleProfile(mod);
            var replacement=weapons.installed(target,mod.slot);
            boolean available=target!=null && replacement!=mod;
            var restore=button(target==null?"无适用枪械":replacement==mod?"已安装":
                    target==weapons.equipped()?"重新安装":"切枪安装",()->{
                if(weapons.installFromReserve(mod)) installed(mod,replacement);
            },true);
            restore.setDisable(machine.guidedWorkshop() || !available);
            restore.setAccessibleText(restore.getText()+" "+mod.name);
            restore.setAccessibleHelp(mod.detailsFor(target)+(!available || replacement==null?"":"，将收纳 "+replacement.name));
            restore.getStyleClass().add("workshop-card-action");
            String message=target==null?"保留在库存":target.displayName+" · "+mod.slot.name+"槽"
                    +(replacement==null?"空闲":replacement==mod?"已装备同款":" · 将收纳 "+replacement.name);
            var row=new HBox(8,label(message,13,MUTED),gap(),restore);
            row.setAlignment(Pos.CENTER_LEFT);
            fixedHeight(row,30);
            card.getChildren().add(row);
        }
        card.setMinHeight(Region.USE_PREF_SIZE);
        return card;
    }
    private VBox partCard(WeaponMod mod,WeaponState.Profile target,String meta) {
        var iconSlot=crispModBadge(mod,WorkshopFramePainter.PART_BADGE_SIZE);

        var name=label(mod.name,18,PAPER);
        var quality=label(mod.quality.label,12,qualityColor(mod.quality));
        quality.getStyleClass().add("workshop-quality");
        quality.setStyle("-fx-text-fill: "+qualityColor(mod.quality)+"; -fx-border-color: "
                +qualityColor(mod.quality)+";");
        var origin=label(meta,12,MUTED);
        origin.setTextAlignment(TextAlignment.RIGHT);
        var title=new HBox(8,name,quality,gap(),origin);
        title.setAlignment(Pos.CENTER_LEFT);
        var effect=label(machine.guidedWorkshop() ? AttachmentLesson.effect(mod)
                : mod.theme.name+"流派 · "+mod.slot.name+"槽 · "+mod.descriptionFor(target),
                machine.guidedWorkshop() ? 16 : 14, PAPER);
        effect.setWrapText(true);
        var details=new VBox(3,title,effect);
        details.setAlignment(Pos.CENTER_LEFT);
        details.setMinWidth(0);
        HBox.setHgrow(details,Priority.ALWAYS);
        var head=new HBox(9,iconSlot,details);
        head.setAlignment(Pos.CENTER_LEFT);
        head.setMinHeight(62);

        var separator=new Region();
        separator.setMinHeight(1);
        separator.setMaxHeight(1);
        separator.getStyleClass().add("workshop-card-separator");
        var card=new VBox(4,head,separator);
        GameUi.card(card);
        card.getStyleClass().add("workshop-part-card");
        return card;
    }
    private void installed(WeaponMod mod,WeaponMod previous) {
        GameSound.MOD_INSTALLED.play();
        received("已安装  "+mod.name+(previous==null?"":"    已收纳  "+previous.name),mod);
    }
    private void received(String message,WeaponMod mod) {
        dismissCelebration();
        var target = mod.supports(weapons.equipped()) ? weapons.equipped() : weapons.compatibleProfile(mod);
        receipt.setText(message+"    "+mod.theme.name+"流派 · "+mod.descriptionFor(target));
        receipt.setTooltip(new Tooltip(mod.detailsFor(target)));
        changed.run();
        refresh();
        focusReward();
    }
    private static String profileName(WeaponState.Profile profile) {
        return profile.displayName;
    }
    private void focusReward() {
        if (forgeOpen) {
            if (weapons.reserveSize() > 0) GameUi.focusFirst(choices);
            else forgeTab.requestFocus();
        } else if(inventoryOpen ? !weapons.reserveMods().isEmpty() : !machine.prizes().isEmpty())
            GameUi.focusFirst(choices);
        else if(!spin.isDisabled()) spin.requestFocus();
        else closeButton.requestFocus();
    }
}
