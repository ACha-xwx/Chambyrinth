package cn.zheguang.demo;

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
    private static final String INK="#162829", BRASS="#edce83", PAPER="#e9ebd7", MUTED="#aab9a6";
    private static final int CELL=60;
    private final SlotMachine machine;
    private final WeaponState weapons;
    private final IntSupplier tickets;
    private final Runnable spend,changed,close;
    private final String font;
    private final VBox root=new VBox(13);
    private final Canvas reels=new Canvas(3*CELL+8,3*CELL+8);
    private final WorkshopPreview preview=new WorkshopPreview();
    private final VBox choices=new VBox(8);
    private final Label status,capacity,loadout;
    private final Button spin;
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
        root.setPadding(new Insets(22,26,20,26));
        root.setMaxSize(900,Region.USE_PREF_SIZE);root.setPrefWidth(900);
        root.setStyle("-fx-background-color: #172626; -fx-border-color: #a28755, #46564a; -fx-border-insets: 0,4; -fx-border-width: 3,1;");
        var title=label(machine.title(),28,BRASS);
        capacity=label("",15,PAPER);
        var head=new HBox(16,title,gap(),capacity);head.setAlignment(Pos.CENTER_LEFT);
        var line=new Region();line.setPrefHeight(2);line.setStyle("-fx-background-color: #6d7252;");
        spin=button(machine.spinLabel(),this::spin,true);
        var rem=label("奖池  "+machine.pool(),14,MUTED);
        var previewName=label((weapons.equipped()==WeaponState.Profile.SHOTGUN?"霰弹枪":"手枪")+" · 试射预览",13,MUTED);
        var cabinet=new VBox(8,reels,rem,spin,previewName,preview);cabinet.setAlignment(Pos.TOP_CENTER);
        status=label("",16,BRASS);
        loadout=label("",14,PAPER);
        var titleLoad=label("随身配装",16,"#8bceb9");
        var right=new VBox(10,titleLoad,loadout,status,choices);
        HBox.setHgrow(right,Priority.ALWAYS);
        var main=new HBox(24,cabinet,right);
        var closeButton=button("返回工坊",()->this.close.run(),false);
        var footer=new HBox(closeButton);footer.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(head,line,main,footer);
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
        var button=new Button(title);button.setFont(Font.font(font,16));button.setFocusTraversable(false);
        button.setStyle("-fx-background-radius: 0; -fx-background-color: "+(primary?BRASS:"#30423c")+"; -fx-text-fill: "
                +(primary?INK:PAPER)+"; -fx-border-color: "+(primary?"#947748":"#607266")+"; -fx-padding: 5 12;");
        button.setOnAction(e->{GameSound.MENU.play();fn.run();});return button;
    }
    private void spin() {
        if(!machine.spin(weapons,tickets.getAsInt(),spend)) return;
        play("workshop-feed.wav");
        changed.run();spin.setDisable(true);choices.setDisable(true);status.setText("转盘滚动中");capacity.setText(wallet());
        int[] tick={0};
        reveal=new Timeline(new KeyFrame(Duration.millis(52),event->{
            tick[0]++;
            draw(tick[0]/2,tick[0]);
            if(tick[0]%6==0) play("reel-latch.wav");
        }));
        reveal.setCycleCount(19);reveal.setOnFinished(e->{page=0;refresh();});reveal.play();
    }
    private String wallet() {
        return machine.freeMachine()?"宝箱免费次数  "+machine.spins()+" / "+machine.freeSpinLimit():
                "改枪券  "+tickets.getAsInt()+"      已转  "+machine.spins()+" 次";
    }
    private void refresh() {
        preview.equip(weapons);
        draw(9,0);capacity.setText(wallet());
        spin.setText(machine.spinLabel());
        loadout.setText(weapons.loadoutText().replace("  ·  ","\n")); loadout.setLineSpacing(3);
        spin.setDisable(machine.exhausted() || !machine.freeMachine() && tickets.getAsInt()<1
                || !machine.hasAvailablePart(weapons));choices.setDisable(false);
        var offers=machine.prizes();
        String text=machine.spins()==0?"每条三连可获得一件改件":machine.guaranteed()?"下一转保底三连":
                machine.winningLines().isEmpty()?"本转未形成三连":"本转 "+machine.winningLines().size()+" 条三连";
        status.setText(text+"    待领取 "+offers.size());choices.getChildren().clear();
        if(offers.isEmpty()) return;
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
                if(machine.install(prize,weapons)) {play("mod-installed.wav");changed.run();refresh();}
            },false);
            pick.setMinWidth(116);
            pick.setDisable(previous==mod);
            var skip=button("放弃",()->{machine.discard(prize);refresh();},false);
            skip.setMinWidth(78);
            var source=label("第 "+prize.spin()+" 转  ·  "+prize.lineName()+"  ·  "+mod.theme.name+"  ·  "+mod.quality.label
                    +(mod.weaponLabel().isEmpty()?"":"  ·  "+mod.weaponLabel()),12,MUTED);
            source.setTextFill(Color.web(qualityColor(mod.quality)));
            source.setWrapText(true);source.setMaxWidth(Double.MAX_VALUE);
            var quantity=claims.size()>1 ? "  ×"+claims.size() : "";
            var name=label(mod.slot.name+"  "+mod.name+quantity,16,mod.theme.color);
            name.setWrapText(true);name.setMinWidth(100);name.setMaxWidth(Double.MAX_VALUE);
            var icon=new ImageView(ModArt.icon(mod));icon.setFitWidth(48);icon.setFitHeight(48);icon.setSmooth(false);
            var row=new HBox(8,icon,name);row.setAlignment(Pos.CENTER_LEFT);HBox.setHgrow(name,Priority.ALWAYS);
            var body=label(mod.description,13,PAPER);body.setWrapText(true);body.setMaxWidth(395);
            var actions=new HBox(8,pick,skip);actions.setAlignment(Pos.CENTER_RIGHT);
            var card=new VBox(4,source,row,body,actions);card.setPadding(new Insets(6,9,7,9));
            if(previous!=null && previous!=mod) card.getChildren().add(label("将替换  "+previous.name,12,MUTED));
            card.setStyle("-fx-background-color: #263b36; -fx-border-color: "+mod.theme.color+"; -fx-border-width: 0 0 0 3;");
            choices.getChildren().add(card);
        }
        if(pages>1) choices.getChildren().add(button("奖励翻页   "+(page+1)+" / "+pages,()->{page=(page+1)%pages;refresh();},false));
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
