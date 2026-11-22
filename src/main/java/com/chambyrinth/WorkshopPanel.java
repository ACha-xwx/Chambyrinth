package com.chambyrinth;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.util.Duration;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.function.IntSupplier;
import static com.almasb.fxgl.dsl.FXGL.play;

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
    private final Label status,capacity,loadout,previewName,damage,receipt;
    private final Button spin,closeButton;
    private Timeline reveal;
    private int page;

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
        var right=new VBox(8,status,choices);
        right.setMinWidth(0);
        HBox.setHgrow(right,Priority.ALWAYS);
        var main=new HBox(24,cabinet,right);
        var bench=new VBox(4,previewName,loadout,damage);
        var shotRow=new HBox(16,preview,bench);shotRow.setAlignment(Pos.CENTER_LEFT);
        receipt=label("",14,PAPER);
        closeButton=button(machine.freeMachine()?"返回房间":"返回工坊",this.close,false);
        var footer=new HBox(12,receipt,gap(),closeButton);footer.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().addAll(head,main,shotRow,footer);
        GameUi.navigation(root);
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
        play("workshop-feed.wav");receipt.setText("");
        changed.run();spin.setDisable(true);choices.setDisable(true);status.setText("转盘滚动中");capacity.setText(wallet());
        int[] tick={0};
        reveal=new Timeline(new KeyFrame(Duration.millis(52),event->{
            tick[0]++;
            draw(tick[0]/2,tick[0]);
            if(tick[0]%6==0) play("reel-latch.wav");
        }));
        reveal.setCycleCount(19);reveal.setOnFinished(e->{page=0;refresh();focusReward();});reveal.play();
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
        var offers=machine.prizes();
        String text=machine.spins()==0?"等待摇奖":machine.winningLines().isEmpty()?"本转未形成三连":
                "本转 "+machine.winningLines().size()+" 条三连";
        status.setText(text+(offers.isEmpty()?"":"    待领取 "+offers.size()+" 件"));choices.getChildren().clear();
        if(offers.isEmpty()) {
            String next=machine.exhausted()?"本机的免费次数已用完":!machine.hasAvailablePart(weapons)?"奖池配件已领完":
                    !machine.freeMachine() && tickets.getAsInt()<1?"改枪券不足":machine.guaranteed()?"下一转保底三连":
                    machine.spins()==0?"每连成一线，可领取一件对应主题的改件。":"暂无待领取改件";
            choices.getChildren().add(label(next,16,MUTED));
            return;
        }
        var byPart=new LinkedHashMap<WeaponMod,List<SlotMachine.Prize>>();
        for(var prize:offers) byPart.computeIfAbsent(prize.mod(), ignored -> new ArrayList<>()).add(prize);
        var cards=List.copyOf(byPart.values());
        int pages=(cards.size()+2)/3;
        page=Math.min(page,pages-1);
        for(var claims:cards.subList(page*3,Math.min(cards.size(),page*3+3))) {
            var prize=claims.getFirst();
            var mod=prize.mod();
            var previous=weapons.installed(mod.slot);
            WeaponState.Profile required=weapons.compatibleProfile(mod);
            boolean compatible=required==weapons.equipped();
            String install=previous==mod?"已装备":!compatible?"切枪安装":
                    previous==null?"安装":"替换";
            var pick=button(install,()->{
                if(machine.install(prize,weapons)) {play("mod-installed.wav");receipt.setText("已安装  "+mod.name);changed.run();refresh();focusReward();}
            },false);
            pick.setId("install-"+mod.name());
            pick.setMinWidth(88);
            pick.setDisable(previous==mod);
            var skip=button("放弃",()->{machine.discard(prize);receipt.setText("已放弃  "+mod.name);refresh();focusReward();},false);
            var source=label("第 "+prize.spin()+" 转  ·  "+prize.lineName()+"  ·  "+mod.theme.name+"  ·  "+mod.quality.label,14,MUTED);
            source.setTextFill(Color.web(qualityColor(mod.quality)));
            source.setWrapText(true);source.setMaxWidth(Double.MAX_VALUE);
            var quantity=claims.size()>1 ? "  ×"+claims.size() : "";
            var name=label(mod.name+quantity,18,PAPER);
            name.setWrapText(true);name.setMinWidth(100);name.setMaxWidth(Double.MAX_VALUE);
            var icon=new ImageView(ModArt.icon(mod));icon.setFitWidth(32);icon.setFitHeight(32);icon.setSmooth(false);
            var row=new HBox(8,icon,name,gap(),source);row.setAlignment(Pos.CENTER_LEFT);
            var body=label(mod.description,16,PAPER);body.setWrapText(true);body.setMaxWidth(Double.MAX_VALUE);
            var position=label(profileName(required)+" · "+mod.slot.name+"槽    "+(previous==null?"空槽":"当前 "+previous.name),14,MUTED);
            position.setWrapText(true);
            var actions=new HBox(8,position,gap(),pick,skip);actions.setAlignment(Pos.CENTER_LEFT);
            var card=new VBox(4,row,body,actions);card.setPadding(new Insets(8,12,8,12));
            card.setId("prize-"+mod.name());
            GameUi.card(card);
            choices.getChildren().add(card);
        }
        if(pages>1) choices.getChildren().add(button("奖励翻页   "+(page+1)+" / "+pages,()->{page=(page+1)%pages;refresh();focusReward();},false));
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
