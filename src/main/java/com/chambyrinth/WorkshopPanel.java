package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.function.IntSupplier;

/** A physical machine keeps its result; this view only animates the reveal. */
final class WorkshopPanel {
    private static final String BRASS="#ffe080", PAPER="#eef2e8", MUTED="#9ab4ae";
    private static final String DEFAULT_RECEIPT="点击拉杆或踏板摇奖  ·  悬停机顶书本查看奖池  ·  返回后可到工坊试射靶测试";
    private static final double PANEL_WIDTH=1024, PANEL_HEIGHT=640;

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
    private final Region turboCapture=new Region();
    private final Button prizesTab, inventoryTab;
    private boolean inventoryOpen, pendingSettlement, jackpotBadge;
    private final Label status,ticketCount,spinCount,badge,weaponLabel,receipt;
    private final Button spin,closeButton;
    private final Canvas frameBg;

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

        root.setId("workshop-panel");
        GameUi.theme(root);
        root.getStyleClass().add("workshop-panel");
        root.setPrefSize(PANEL_WIDTH,PANEL_HEIGHT);
        root.setMaxSize(Region.USE_PREF_SIZE,Region.USE_PREF_SIZE);

        badge=label("",13,BRASS);
        badge.getStyleClass().add("workshop-pill");
        ticketCount=label("",13,PAPER);
        ticketCount.getStyleClass().addAll("workshop-pill","workshop-tickets");
        spinCount=label("",13,MUTED);
        spinCount.getStyleClass().add("workshop-pill");
        var header=new HBox(8,badge,gap(),ticketCount,spinCount);
        header.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(header,24);

        slotView=new WorkshopSlotView(machine,visualOptions,font);
        slotView.setId("workshop-cabinet");
        slotView.setFocusTraversable(true);
        slotView.setSpinAction(this::spin);

        spin=button(machine.spinLabel(),this::spin,true);
        spin.setId("workshop-spin");
        spin.getStyleClass().add("workshop-spin");
        spin.setMinWidth(316);
        spin.setMaxWidth(316);
        fixedHeight(spin,44);

        turboCapture.setPickOnBounds(true);
        turboCapture.setCursor(Cursor.HAND);
        turboCapture.setVisible(false);
        turboCapture.setOnMousePressed(event->{
            if(event.getButton()==MouseButton.PRIMARY && slotView.isSpinning()) {
                slotView.turbo();
                event.consume();
            }
        });
        var rivets=new HBox(rivet(),gap(),rivet());
        rivets.setPadding(new Insets(0,16,0,16));
        rivets.setAlignment(Pos.CENTER);
        rivets.setMouseTransparent(true);
        var pressPlate=new StackPane(spin,rivets,turboCapture);
        pressPlate.setMaxWidth(316);
        fixedHeight(pressPlate,44);
        var cabinet=new VBox(6,slotView,pressPlate);
        cabinet.setAlignment(Pos.TOP_CENTER);
        fixedWidth(cabinet,388);

        status=label("",13,MUTED);
        status.getStyleClass().add("workshop-pill");
        prizesTab=button("中奖配件",()->selectInventory(false),true);
        inventoryTab=button("我的配件",()->selectInventory(true),false);
        prizesTab.getStyleClass().add("workshop-tab");
        inventoryTab.getStyleClass().add("workshop-tab");
        var tabs=new HBox(8,prizesTab,inventoryTab,gap(),status);
        tabs.setAlignment(Pos.BOTTOM_LEFT);
        fixedHeight(tabs,34);
        tabs.setViewOrder(-1);
        HBox.setMargin(status,new Insets(0,4,5,0));

        slots.setId("workshop-slots");
        HBox.setHgrow(slots,Priority.ALWAYS);
        fixedHeight(slots,38);
        weaponLabel=label("",13,PAPER);
        weaponLabel.setAlignment(Pos.CENTER);
        weaponLabel.getStyleClass().add("workshop-weapon");
        fixedWidth(weaponLabel,86);
        fixedHeight(weaponLabel,38);
        var assembly=new HBox(8,weaponLabel,slots);
        assembly.setId("workshop-loadout");
        assembly.getStyleClass().add("workshop-loadout");
        assembly.setAlignment(Pos.CENTER_LEFT);
        assembly.setPadding(new Insets(6));
        fixedHeight(assembly,54);

        rewardScroll.setId("workshop-list");
        choices.setPadding(new Insets(6));
        choices.setMinWidth(0);
        rewardScroll.setFitToWidth(true);
        rewardScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rewardScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rewardScroll.getStyleClass().add("workshop-scroll");
        fixedHeight(rewardScroll,408);

        var tabbedList=new VBox(-2,tabs,rewardScroll);
        var right=new VBox(18,tabbedList,assembly);
        fixedWidth(right,556);
        var main=new HBox(24,cabinet,right);
        fixedHeight(main,512);

        receipt=label(defaultReceipt(),14,MUTED);
        receipt.setMinWidth(0);
        receipt.setMaxWidth(Double.MAX_VALUE);
        closeButton=button(machine.freeMachine()?"返回房间":"返回工坊",close,false);
        closeButton.getStyleClass().add("workshop-close");
        fixedHeight(closeButton,30);
        var footer=new HBox(12,receipt,gap(),closeButton);
        footer.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(footer,30);

        var body=new VBox(6,header,main,footer);
        body.setPadding(new Insets(42,28,18,28));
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
        stage.setPrefSize(PANEL_WIDTH,PANEL_HEIGHT);
        stage.setMinSize(PANEL_WIDTH,PANEL_HEIGHT);
        stage.setMaxSize(PANEL_WIDTH,PANEL_HEIGHT);
        frameBg.widthProperty().bind(stage.widthProperty());
        frameBg.heightProperty().bind(stage.heightProperty());
        frameBg.widthProperty().addListener((property,oldWidth,width)->drawFrame());
        frameBg.heightProperty().addListener((property,oldHeight,height)->drawFrame());
        slotView.bindOverlay(overlay,rewardScroll,beamOverlay);
        VBox.setVgrow(stage,Priority.ALWAYS);
        root.getChildren().add(stage);

        root.addEventFilter(MouseEvent.MOUSE_PRESSED,event->{
            if(event.getButton()==MouseButton.PRIMARY) {
                slotView.dismissCelebration();
                if(jackpotBadge) {
                    jackpotBadge=false;
                    renderStatus();
                }
            }
        });
        root.addEventFilter(KeyEvent.KEY_PRESSED,e->{
            if(e.getCode()==KeyCode.F9 && Boolean.getBoolean("chambyrinth.demoJackpot")) {
                slotView.previewJackpotForTest(()->{
                    jackpotBadge=true;
                    renderStatus();
                });
                slotView.requestFocus();
                e.consume();
            } else if(e.getCode()==KeyCode.SPACE && slotView.isSpinning()) {
                slotView.turbo();
                e.consume();
            } else if(e.getTarget()==slotView && (e.getCode()==KeyCode.ENTER || e.getCode()==KeyCode.SPACE)) {
                spin.fire();
                e.consume();
            }
        });
        root.sceneProperty().addListener((o,old,next)->{
            if(next==null) {
                slotView.stop();
                settleSpin();
            }
        });
        refresh();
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
        button.setOnAction(e->{GameSound.MENU.play();fn.run();});
        return button;
    }
    private void spin() {
        if(slotView.isSpinning()) {
            slotView.turbo();
            return;
        }
        if(spin.isDisabled()) return;
        int[] before=new int[9];
        for(int i=0;i<before.length;i++) before[i]=machine.cell(i);
        if(!machine.spin(weapons,tickets.getAsInt(),spend)) return;
        pendingSettlement=true;
        jackpotBadge=false;
        refreshBadge();
        inventoryOpen=false;
        rewardScroll.setVvalue(0);
        receipt.setText(defaultReceipt());
        spin.setDisable(true);
        turboCapture.setVisible(true);
        choices.setDisable(true);
        prizesTab.setDisable(true);
        inventoryTab.setDisable(true);
        slots.setDisable(true);
        status.setText("转盘滚动中");
        status.getStyleClass().remove("workshop-jackpot");
        drawFrame();
        refreshWallet();
        slotView.startSpin(before,this::settleSpin);
        slotView.refresh(tickets.getAsInt(),false);
        slotView.requestFocus();
    }

    private void settleSpin() {
        if(!pendingSettlement) return;
        pendingSettlement=false;
        turboCapture.setVisible(false);
        changed.run();
        if(root.getScene()!=null) {
            jackpotBadge=machine.isJackpot();
            refresh();
            rewardScroll.setVvalue(0);
            focusReward();
        }
    }

    private void refresh() {
        refreshWallet();
        spin.setText(machine.spinLabel());
        int stock=remainingStock();
        boolean canSpin=!machine.exhausted() && (machine.freeMachine() || tickets.getAsInt()>0) && stock>0;
        spin.setDisable(!canSpin);
        slotView.setRemainingStock(stock);
        slotView.refresh(tickets.getAsInt(),canSpin);
        choices.setDisable(false);
        prizesTab.setDisable(false);
        inventoryTab.setDisable(false);
        slots.setDisable(false);
        refreshBadge();
        refreshSlots();
        updateTabs();
        renderList();
    }
    private void refreshWallet() {
        if(machine.freeMachine()) {
            ticketCount.setText("免费次数  "+machine.freeSpinsLeft()+" / "+machine.freeSpinLimit());
            spinCount.setVisible(false);
            spinCount.setManaged(false);
        } else {
            ticketCount.setText("改枪券  "+tickets.getAsInt());
            spinCount.setText("已转  "+machine.spins()+" 次");
            spinCount.setVisible(true);
            spinCount.setManaged(true);
        }
    }

    private String defaultReceipt() {
        return machine.freeMachine()?"点击拉杆或踏板摇奖  ·  悬停机顶书本查看奖池":DEFAULT_RECEIPT;
    }

    private int remainingStock() {
        var queued=EnumSet.noneOf(WeaponMod.class);
        for(var prize:machine.prizes()) queued.add(prize.mod());
        int count=0;
        for(var mod:WeaponMod.values()) {
            if(mod.availableInDemo() && (machine.theme==null || machine.theme==mod.theme)
                    && !weapons.owns(mod) && !queued.contains(mod) && weapons.compatibleProfile(mod)!=null) count++;
        }
        return count;
    }

    private void refreshBadge() {
        boolean guaranteed=machine.guaranteed();
        var theme=machine.theme;
        boolean active=guaranteed || theme!=null;
        badge.setVisible(active);
        badge.setManaged(active);
        if(active) {
            String accent=guaranteed?BRASS:theme.color;
            badge.setText(guaranteed?"下一转保底三连":theme.name+"专属");
            badge.setTextFill(Color.web(accent));
            badge.setStyle("-fx-border-color: "+accent+";");
        }
    }

    private void refreshSlots() {
        slots.getChildren().clear();
        for(var slot:WeaponMod.Slot.values()) {
            var mod=weapons.installed(slot);
            String accent=mod==null?"#53645a":mod.theme.color;
            var chip=button("",()->selectInventory(true),false);
            chip.getStyleClass().add("workshop-slot-chip");
            chip.setAccessibleText(slot.name+"槽  "+(mod==null?"空槽":mod.name));
            chip.setStyle("-workshop-slot-accent: "+accent+";");
            var marker=new Region();
            marker.getStyleClass().add("workshop-slot-marker");
            fixedWidth(marker,6);
            fixedHeight(marker,6);
            var title=label(slot.name,13,MUTED);
            title.setMinWidth(Region.USE_PREF_SIZE);
            var part=label(mod==null?"空槽":mod.name,14,mod==null?MUTED:PAPER);
            part.setMinWidth(Region.USE_PREF_SIZE);
            var content=new HBox(5,marker,title,gap(),part);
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
    }

    private void selectInventory(boolean open) {
        inventoryOpen=open;
        updateTabs();
        renderList();
        rewardScroll.setVvalue(0);
    }
    private void updateTabs() {
        GameUi.button(prizesTab,!inventoryOpen);
        GameUi.button(inventoryTab,inventoryOpen);
        fixedHeight(prizesTab,inventoryOpen?31:34);
        fixedHeight(inventoryTab,inventoryOpen?34:31);
        prizesTab.setText("中奖配件  "+machine.prizes().size());
    }
    private void renderList() {
        choices.getChildren().clear();
        renderStatus();
        if(inventoryOpen) {
            for(var slot:WeaponMod.Slot.values()) {
                var mod=weapons.installed(slot);
                if(mod==null) choices.getChildren().add(label(slot.name+"槽  ·  空",14,MUTED));
                else choices.getChildren().add(ownedCard(mod,true));
            }
            var reserve=weapons.reserveMods();
            if(!reserve.isEmpty()) {
                choices.getChildren().add(label("已收纳  ·  "+reserve.size()+" 件",16,BRASS));
                for(var mod:WeaponMod.values()) {
                    if(reserve.contains(mod)) choices.getChildren().add(ownedCard(mod,false));
                }
            }
            return;
        }
        var offers=machine.prizes();
        if(offers.isEmpty()) {
            String next=machine.exhausted()?"本机的免费次数已用完":!machine.hasAvailablePart(weapons)?"奖池配件已领完":
                    !machine.freeMachine() && tickets.getAsInt()<1?"改枪券不足":machine.guaranteed()?"下一转保底三连":
                    machine.spins()==0?"每连成一线，可领取一件对应主题的改件。":"暂无待领取改件";
            choices.getChildren().add(label(next,16,MUTED));
        }
        offers.stream().sorted(Comparator.comparingInt(SlotMachine.Prize::spin).reversed()
                        .thenComparingInt(SlotMachine.Prize::line))
                .forEach(prize->choices.getChildren().add(prizeCard(prize)));
        if(!offers.isEmpty()) choices.getChildren().getFirst().getStyleClass().add("workshop-prize-latest");
    }
    private void renderStatus() {
        boolean jackpot=jackpotBadge || machine.isJackpot();
        String text=jackpot?"★ 九宫全同 · 八线豪礼 ★":inventoryOpen?
                "当前装配  ·  "+profileName(weapons.equipped()):
                machine.spins()==0?"等待摇奖":machine.winningLines().isEmpty()?"本转未形成三连":
                        "本转 "+machine.winningLines().size()+" 条三连";
        if(!jackpot && !inventoryOpen && !machine.prizes().isEmpty())
            text+="  ·  待领取 "+machine.prizes().size();
        status.setText(text);
        status.getStyleClass().remove("workshop-jackpot");
        if(jackpot) status.getStyleClass().add("workshop-jackpot");
        drawFrame();
    }
    private void drawFrame() {
        WorkshopFramePainter.draw(frameBg.getGraphicsContext2D(),frameBg.getWidth(),frameBg.getHeight(),
                machine.title(),font,!pendingSettlement && (jackpotBadge || machine.isJackpot()));
    }
    private VBox prizeCard(SlotMachine.Prize prize) {
        var mod=prize.mod();
        var previous=weapons.installed(mod.slot);
        var required=weapons.compatibleProfile(mod);
        String action=required!=weapons.equipped()?"切枪安装":previous==null?"安装":"替换";
        var pick=button(action,()->{
            if(machine.install(prize,weapons)) installed(mod,previous);
        },true);
        pick.setId("install-"+mod.name());
        pick.getStyleClass().add("workshop-card-action");
        pick.setDisable(required==null || weapons.installed(mod.slot)==mod);
        var skip=button("放弃",()->{
            machine.discard(prize);
            receipt.setText("已放弃  "+mod.name);
            refresh();
            focusReward();
        },false);
        skip.getStyleClass().add("workshop-card-secondary");
        String context=previous==null?"空槽可直接安装":"替换「"+previous.name+"」";
        var position=label(mod.slot.name+"槽 · "+context,13,MUTED);
        if(previous!=null) position.setTooltip(new Tooltip(previous.name+"\n"+previous.description+"\n替换后收入「我的配件」。"));
        position.setWrapText(true);
        var actions=new HBox(8,position,gap(),pick,skip);
        actions.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(actions,30);
        String origin="第 "+prize.spin()+" 转 · "+prize.lineName()+" · "+mod.theme.name;
        var card=partCard(mod,origin);
        card.setId("prize-"+mod.name());
        card.setUserData(prize);
        card.getStyleClass().add("workshop-prize-card");
        card.getChildren().add(actions);
        fixedHeight(card,122);
        return card;
    }
    private VBox ownedCard(WeaponMod mod,boolean installed) {
        var compatible=mod.weaponLabel().isEmpty()?"全武器通用":mod.weaponLabel();
        var card=partCard(mod,mod.slot.name+"槽 · "+compatible);
        card.setId((installed?"equipped-":"reserve-")+mod.name());
        if(installed) {
            card.getChildren().add(label(mod.supports(weapons.equipped())?"当前生效":"当前武器下休眠",14,MUTED));
        } else {
            var restore=button(mod.supports(weapons.equipped())?"重新安装":"切枪安装",()->{
                var previous=weapons.installed(mod.slot);
                if(weapons.installCompatible(mod)) installed(mod,previous);
            },true);
            restore.getStyleClass().add("workshop-card-action");
            var replacement=weapons.installed(mod.slot);
            var row=new HBox(8,label(replacement==null?"空槽":"将收纳  "+replacement.name,13,MUTED),gap(),restore);
            row.setAlignment(Pos.CENTER_LEFT);
            fixedHeight(row,30);
            card.getChildren().add(row);
        }
        fixedHeight(card,122);
        return card;
    }
    private VBox partCard(WeaponMod mod,String meta) {
        var icon=new ImageView(ModArt.icon(mod));
        icon.setFitWidth(32);
        icon.setFitHeight(32);
        icon.setSmooth(false);
        var iconSlot=new StackPane(WorkshopFramePainter.partBadge(Color.web(mod.theme.color)),icon);
        fixedWidth(iconSlot,48);
        fixedHeight(iconSlot,48);

        var name=label(mod.name,18,PAPER);
        var quality=label(mod.quality.label,12,qualityColor(mod.quality));
        quality.getStyleClass().add("workshop-quality");
        quality.setStyle("-fx-text-fill: "+qualityColor(mod.quality)+"; -fx-border-color: "
                +qualityColor(mod.quality)+";");
        var origin=label(meta,12,MUTED);
        origin.setTextAlignment(TextAlignment.RIGHT);
        var title=new HBox(8,name,quality,gap(),origin);
        title.setAlignment(Pos.CENTER_LEFT);
        var effect=label(mod.description,14,PAPER);
        effect.setWrapText(true);
        var details=new VBox(3,title,effect);
        HBox.setHgrow(details,Priority.ALWAYS);
        var head=new HBox(9,iconSlot,details);
        head.setAlignment(Pos.CENTER_LEFT);
        fixedHeight(head,62);

        var separator=new Region();
        separator.setMinHeight(1);
        separator.setMaxHeight(1);
        separator.getStyleClass().add("workshop-card-separator");
        var card=new VBox(4,head,separator);
        GameUi.card(card);
        card.getStyleClass().add("workshop-part-card");
        card.setStyle("-workshop-card-accent: "+mod.theme.color+";");
        return card;
    }
    private void installed(WeaponMod mod,WeaponMod previous) {
        GameSound.MOD_INSTALLED.play();
        receipt.setText("已安装  "+mod.name+(previous==null?"":"    已收纳  "+previous.name));
        changed.run();
        refresh();
        focusReward();
    }
    private static String profileName(WeaponState.Profile profile) {
        return profile.displayName;
    }
    private void focusReward() {
        if(choices.getChildren().stream().anyMatch(child->child instanceof VBox)) GameUi.focusFirst(choices);
        else if(!spin.isDisabled()) spin.requestFocus();
        else closeButton.requestFocus();
    }
}
