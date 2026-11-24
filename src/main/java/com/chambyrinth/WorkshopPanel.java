package com.chambyrinth;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.util.Duration;
import java.util.List;
import java.util.function.IntSupplier;

/** A physical machine keeps its result; this view only animates the reveal. */
final class WorkshopPanel {
    private static final String BRASS="#edce83", PAPER="#eef0de", MUTED="#b7c8bc";
    private static final int CELL=60;
    private final SlotMachine machine;
    private final WeaponState weapons;
    private final IntSupplier tickets;
    private final Runnable spend,changed,close;
    private final String font;
    private final VBox root=new VBox(16);
    private final Canvas reels=new Canvas(3*CELL+8,3*CELL+8);
    private final WorkshopPreview preview;
    private final VBox choices=new VBox(8);
    private final ScrollPane rewardScroll=new ScrollPane(choices);
    private final Button prizesTab, inventoryTab;
    private boolean inventoryOpen;
    private final Label status,capacity,loadout,previewName,damage,receipt;
    private final Button spin,closeButton;
    private Timeline reveal;

    static VBox create(SlotMachine machine,WeaponState weapons,IntSupplier tickets,Runnable spendTicket,
                       Runnable onChanged,Runnable close,String fontFamily) {
        return new WorkshopPanel(machine,weapons,tickets,spendTicket,onChanged,close,fontFamily).root;
    }
    private WorkshopPanel(SlotMachine machine,WeaponState weapons,IntSupplier tickets,Runnable spend,Runnable changed,
                          Runnable close,String font) {
        this.machine=machine;this.weapons=weapons;this.tickets=tickets;this.spend=spend;this.changed=changed;
        this.close=close;this.font=font;
        root.setId("workshop-panel");
        GameUi.panel(root);
        root.setPadding(new Insets(24));
        root.setMaxSize(924,Region.USE_PREF_SIZE);root.setPrefWidth(924);
        var title=label(machine.title(),28,PAPER);
        capacity=label("",16,MUTED);
        var head=new HBox(16,title,gap(),capacity);head.setAlignment(Pos.CENTER_LEFT);
        spin=button(machine.spinLabel(),this::spin,true);
        spin.setId("workshop-spin");
        spin.setMaxWidth(Double.MAX_VALUE);
        var rem=label("奖池  "+machine.pool(),14,MUTED);
        rem.setWrapText(true);rem.setMaxWidth(reels.getWidth());
        previewName=label("",16,PAPER);
        damage=label("",14,BRASS);
        preview=new WorkshopPreview(value->damage.setText("本轮命中伤害  "+DamageNumbers.format(value)));
        var cabinet=new VBox(12,reels,spin,rem);cabinet.setAlignment(Pos.TOP_LEFT);
        status=label("",20,BRASS);
        loadout=label("",14,MUTED);loadout.setWrapText(true);
        prizesTab=button("中奖配件",()->selectInventory(false),true);
        inventoryTab=button("我的配件",()->selectInventory(true),false);
        var tabs=new HBox(8,prizesTab,inventoryTab);
        rewardScroll.setId("workshop-list");
        choices.setMinWidth(0);
        rewardScroll.setFitToWidth(true);
        rewardScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rewardScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rewardScroll.setPrefViewportHeight(300);
        rewardScroll.setMinViewportHeight(180);
        rewardScroll.setStyle("-fx-background: #172626; -fx-background-color: transparent; -fx-border-color: #45594e;");
        var right=new VBox(8,tabs,status,rewardScroll);
        right.setMinWidth(0);
        HBox.setHgrow(right,Priority.ALWAYS);
        var main=new HBox(24,cabinet,right);
        var bench=new VBox(4,previewName,loadout,damage);
        var shotRow=new HBox(16,preview,bench);shotRow.setAlignment(Pos.CENTER_LEFT);
        receipt=label("",14,PAPER);
        closeButton=button(machine.freeMachine()?"返回房间":"返回工坊",this.close,false);
        var footer=new HBox(12,receipt,gap(),closeButton);footer.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().addAll(head,main,shotRow,footer);

        root.sceneProperty().addListener((o,old,next)->{ if(next==null && reveal!=null) reveal.stop(); });
        refresh();
    }
    private static Region gap() {var r=new Region();HBox.setHgrow(r,Priority.ALWAYS);return r;}
    /** The brass reader and three contacts sit on the forward face of the source furnace. */
    static void circuit(javafx.scene.Group fixture,double width,double height,WeaponState weapons) {
        var face=(Canvas)fixture.getChildren().stream().filter(n->"workshop-contacts".equals(n.getId()))
                .findFirst().orElse(null);
        if(face==null) {
            face=new Canvas(21,8);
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
        Label l=new Label(value);l.setFont(Font.font(font,size));l.setTextFill(Color.web(color));return l;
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
        var button=new Button(title);button.setFont(Font.font(font,16));
        GameUi.button(button,primary);
        button.setOnAction(e->{GameSound.MENU.play();fn.run();});return button;
    }
    private void spin() {
        if(!machine.spin(weapons,tickets.getAsInt(),spend)) return;
        inventoryOpen=false; updateTabs(); rewardScroll.setVvalue(0);
        inventoryTab.setDisable(true);
        GameSound.WORKSHOP_FEED.play();receipt.setText("");
        changed.run();spin.setDisable(true);choices.setDisable(true);status.setText("转盘滚动中");capacity.setText(wallet());
        int[] tick={0};
        reveal=new Timeline(new KeyFrame(Duration.millis(52),event->{
            tick[0]++;
            draw(tick[0]/2,tick[0]);
            if(tick[0]%6==0) GameSound.REEL_LATCH.play();
        }));
        reveal.setCycleCount(19);reveal.setOnFinished(e->{refresh();focusReward();});reveal.play();
    }
    private String wallet() {
        return machine.freeMachine()?"免费次数  剩余 "+machine.freeSpinsLeft()+" / "+machine.freeSpinLimit():
                "改枪券  "+tickets.getAsInt()+"      已转  "+machine.spins()+" 次";
    }
    private void refresh() {
        updatePreview();
        draw(9,0);capacity.setText(wallet());
        spin.setText(machine.spinLabel());
        loadout.setText(weapons.loadoutText());
        spin.setDisable(machine.exhausted() || !machine.freeMachine() && tickets.getAsInt()<1
                || !machine.hasAvailablePart(weapons));choices.setDisable(false);
        inventoryTab.setDisable(false);
        updateTabs();
        renderList();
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
        prizesTab.setText("中奖配件  "+machine.prizes().size());
    }
    private void renderList() {
        choices.getChildren().clear();
        if(inventoryOpen) {
            status.setText("当前装配  ·  "+profileName(weapons.equipped()));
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
        String text=machine.spins()==0?"等待摇奖":machine.winningLines().isEmpty()?"本转未形成三连":
                "本转 "+machine.winningLines().size()+" 条三连";
        status.setText(text+(offers.isEmpty()?"":"    待领取 "+offers.size()+" 件"));
        if(offers.isEmpty()) {
            String next=machine.exhausted()?"本机的免费次数已用完":!machine.hasAvailablePart(weapons)?"奖池配件已领完":
                    !machine.freeMachine() && tickets.getAsInt()<1?"改枪券不足":machine.guaranteed()?"下一转保底三连":
                    machine.spins()==0?"每连成一线，可领取一件对应主题的改件。":"暂无待领取改件";
            choices.getChildren().add(label(next,16,MUTED));
        }
        for(var prize:offers) choices.getChildren().add(prizeCard(prize));
    }
    private VBox prizeCard(SlotMachine.Prize prize) {
        var mod=prize.mod();
        var previous=weapons.installed(mod.slot);
        var required=weapons.compatibleProfile(mod);
        String action=required!=weapons.equipped()?"切枪安装":previous==null?"安装":"替换";
        var pick=button(action,()->{
            if(machine.install(prize,weapons)) installed(mod,previous);
        },false);
        pick.setId("install-"+mod.name());
        pick.setDisable(weapons.installed(mod.slot)==mod);
        var skip=button("放弃",()->{
            machine.discard(prize);
            receipt.setText("已放弃  "+mod.name);
            refresh();focusReward();
        },false);
        var position=label(profileName(required)+" · "+mod.slot.name+"槽  ·  "+(previous==null?"空槽":"当前 "+previous.name),14,MUTED);
        if(previous!=null) position.setTooltip(new Tooltip(previous.name+"\n"+previous.description+"\n替换后收入「我的配件」。"));
        position.setWrapText(true);
        var actions=new HBox(8,position,gap(),pick,skip);
        actions.setAlignment(Pos.CENTER_LEFT);
        String origin="第 "+prize.spin()+" 转 · "+prize.lineName()+" · "+mod.theme.name+" · "+mod.quality.label;
        var card=partCard(mod,origin);
        card.setId("prize-"+mod.name());
        card.getChildren().add(actions);
        return card;
    }
    private VBox ownedCard(WeaponMod mod,boolean installed) {
        var compatible=mod.weaponLabel().isEmpty()?"两枪通用":mod.weaponLabel();
        var card=partCard(mod,mod.slot.name+"槽 · "+mod.quality.label+" · "+compatible);
        card.setId((installed?"equipped-":"reserve-")+mod.name());
        if(installed) {
            card.getChildren().add(label(mod.supports(weapons.equipped())?"当前生效":"当前武器下休眠",14,MUTED));
        } else {
            var restore=button(mod.supports(weapons.equipped())?"重新安装":"切枪安装",()->{
                var previous=weapons.installed(mod.slot);
                if(weapons.installCompatible(mod)) installed(mod,previous);
            },false);
            var replacement=weapons.installed(mod.slot);
            var row=new HBox(8,label(replacement==null?"空槽":"将收纳  "+replacement.name,14,MUTED),gap(),restore);
            row.setAlignment(Pos.CENTER_LEFT);
            card.getChildren().add(row);
        }
        return card;
    }
    private VBox partCard(WeaponMod mod,String meta) {
        var icon=new ImageView(ModArt.icon(mod));icon.setFitWidth(32);icon.setFitHeight(32);icon.setSmooth(false);
        var info=label(meta,14,qualityColor(mod.quality));
        info.setWrapText(true);
        var head=new HBox(8,icon,label(mod.name,18,PAPER),gap(),info);
        head.setAlignment(Pos.CENTER_LEFT);
        var effect=label(mod.description,16,PAPER);effect.setWrapText(true);
        var card=new VBox(4,head,effect);
        card.setPadding(new Insets(8,12,8,12));
        GameUi.card(card);
        return card;
    }
    private void installed(WeaponMod mod,WeaponMod previous) {
        GameSound.MOD_INSTALLED.play();
        receipt.setText("已安装  "+mod.name+(previous==null?"":"    已收纳  "+previous.name));
        changed.run();refresh();focusReward();
    }
    private static String profileName(WeaponState.Profile profile) {
        return profile==WeaponState.Profile.SHOTGUN?"霰弹枪":"手枪";
    }
    private void updatePreview() {
        preview.equip(weapons);
        previewName.setText(profileName(weapons.equipped())+"  ·  试射");
        damage.setText("本轮命中伤害  —");
    }
    private void focusReward() {
        if(choices.getChildren().stream().anyMatch(child->child instanceof VBox)) GameUi.focusFirst(choices);
        else if(!spin.isDisabled()) spin.requestFocus();
        else closeButton.requestFocus();
    }
    private void draw(int settled,int tick) {
        var g=reels.getGraphicsContext2D();g.setImageSmoothing(false);
        g.setFill(Color.web("#776144"));g.fillRect(0,0,reels.getWidth(),reels.getHeight());
        List<Integer> lines=machine.winningLines();
        for(int i=0;i<9;i++) {
            int x=4+i%3*CELL, y=4+i/3*CELL;
            boolean lit=false;
            if(settled>=9) for(int line:lines) for(int index:SlotMachine.LINES[line]) if(index==i) lit=true;
            g.setFill(Color.web(lit?BRASS:"#2c3b35"));g.fillRect(x,y,CELL-2,CELL-2);
            g.setFill(Color.web(lit?"#38463c":"#192b2b"));g.fillRect(x+2,y+2,CELL-6,CELL-6);
            int symbol=i<settled?machine.cell(i):(i+3*tick)%6;
            if(symbol<0) {
                g.setFill(Color.web("#718270"));g.fillRect(x+24,y+28,10,2);
            } else {
                WeaponMod.Theme theme=machine.symbolTheme(symbol);
                var icon=machine.theme==null?ModArt.themeIcon(theme):ModArt.themeSymbolIcon(theme,symbol);
                g.drawImage(icon,x+17,y+17,32,32);
            }
        }
        if(settled>=9) for(int line:lines) {
            int[] cells=SlotMachine.LINES[line];int head=cells[0],tail=cells[2];
            g.setStroke(Color.web("#ffe5a6",.78));g.setLineWidth(2);
            g.strokeLine(4+(head%3+.5)*CELL,4+(head/3+.5)*CELL,4+(tail%3+.5)*CELL,4+(tail/3+.5)*CELL);
        }
    }
}
