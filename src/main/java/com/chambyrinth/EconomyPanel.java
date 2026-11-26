package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import java.util.EnumSet;

/** HUD pop-ups use native-sized icon cells, enlarged by an integer factor. */
final class EconomyPanel {
    private static final String INK="#e8eddf", MUTED="#b7c8bc", GOLD="#f2cc86", MINT="#a8efcf";
    private static final Image STOCK=new Image(EconomyPanel.class.getResource("/art/economy/stock.png").toExternalForm());
    private final String font;
    private final Runnable changed, close;
    private final VBox root=new VBox(13);
    private final RunEconomy run;
    private final Label feedback;
    private EconomyPanel(RunEconomy run,Runnable changed,Runnable close,String font) {
        this.run=run; this.changed=changed; this.close=close; this.font=font;
        root.setPadding(new Insets(22,26,20,26));
        root.setMaxSize(Region.USE_PREF_SIZE,Region.USE_PREF_SIZE);
        root.setStyle("-fx-background-color:#172b2c;-fx-border-color:#101b20,#a89b70;-fx-border-insets:0,3;-fx-border-width:3,1;");
        feedback=text("",15,MINT);
        feedback.setWrapText(true);
    }
    static VBox shop(RunEconomy run,RunEconomy.Shop shop,Runnable changed,Runnable close,String font) {
        var panel=new EconomyPanel(run,changed,close,font);
        panel.shopView(shop,RunEconomy.OfferKind.POTION,-1);
        return panel.root;
    }
    static VBox chest(RunEconomy run,RunEconomy.Chest chest,Runnable changed,Runnable close,String font) {
        var panel=new EconomyPanel(run,changed,close,font);panel.chestView(chest);return panel.root;
    }
    static VBox passives(RunEconomy run,int stage,Runnable changed,Runnable close,String font) {
        var panel=new EconomyPanel(run,changed,close,font);panel.passiveView(stage);return panel.root;
    }
    static ImageView icon(int index,int size) {
        ImageView v=new ImageView(STOCK);
        v.setViewport(new Rectangle2D(index*24,0,24,24));
        v.setFitWidth(size); v.setFitHeight(size); v.setSmooth(false);
        return v;
    }
    private Label text(String value,int size,String color) {
        var l=new Label(value);
        l.setFont(new Font(font,size)); l.setTextFill(Color.web(color));
        return l;
    }
    private Label copy(String value,double width) {
        var l=text(value,15,MUTED); l.setWrapText(true);l.setPrefWidth(width);
        return l;
    }
    private Button action(String title,Runnable fn,boolean primary) {
        Button b=new Button(title);b.setFont(new Font(font,16));b.setCursor(Cursor.HAND);
        b.setTextFill(Color.web(primary?"#193334":INK));
        String base=primary?"#dbc88d":"#334442",hover=primary?"#f3dda0":"#435c53";
        String edge=primary?"#fff1bc":"#74867b";
        String style="-fx-background-radius:0;-fx-border-color:"+edge+";-fx-border-width:1 1 3 1;-fx-padding:6 12;-fx-background-color:";
        b.setStyle(style+base);b.setOnMouseEntered(e->b.setStyle(style+hover));b.setOnMouseExited(e->b.setStyle(style+base));
        b.setOnAction(e->{GameSound.MENU.play();fn.run();});return b;
    }
    private void heading(String title,String summary) {
        var spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);
        var header=new HBox(12,text(title,24,GOLD),spacer,text(summary,15,MUTED));
        header.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().setAll(header);
        var rule=new Region();rule.setMinHeight(2);rule.setStyle("-fx-background-color:#7f825f;");root.getChildren().add(rule);
    }
    private VBox card(double width,Node... contents) {
        var card=new VBox(7,contents);card.setPadding(new Insets(12,14,12,14));
        card.setPrefWidth(width);card.setStyle("-fx-background-color:#243c3b;-fx-border-color:#55675b;-fx-border-width:1;");
        return card;
    }
    private void footer() {
        var spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);
        var row=new HBox(8,feedback,spacer,action("返回",close,false));row.setAlignment(Pos.CENTER_LEFT);root.getChildren().add(row);
    }
    private RunEconomy.OfferKind category(RunEconomy.Shop shelf,int index) {
        return shelf.leftAt(index)!=null ? RunEconomy.OfferKind.POTION : shelf.goods.get(index).kind();
    }
    private void shopView(RunEconomy.Shop shelf,RunEconomy.OfferKind category,int selected) {
        heading("草坪补给铺","金币 "+run.vitals.coins+"   ·   药槽 "+run.slotText());
        root.setMinWidth(660);
        var categories=EnumSet.noneOf(RunEconomy.OfferKind.class);
        for(int i=0;i<shelf.goods.size();i++) categories.add(category(shelf,i));
        var filters=new HBox(8);
        for(var kind:categories) {
            var filter=action(kind.title,()->shopView(shelf,kind,-1),kind==category);
            filter.setAccessibleText(kind.title+(kind==category?"（当前分类）":""));
            filters.getChildren().add(filter);
        }
        root.getChildren().add(filters);

        var grid=new GridPane();grid.setHgap(9);grid.setVgap(8);
        int cell=0;
        for(int i=0;i<shelf.goods.size();i++) {
            if(category(shelf,i)!=category) continue;
            int index=i;
            int column=cell%2,row=cell/2;
            cell++;
            var item=shelf.goods.get(i);
            var left=shelf.leftAt(index);
            if(left!=null) {
                var take=action(run.carried()==null?"取回药水":"交换随身药",()->{
                    if(run.retrieveBottle(shelf,index)) {
                        feedback.setText("已取回 "+left.title);changed.run();shopView(shelf,category,-1);
                    }
                },false);
                grid.add(card(300,text("寄放 · 免费取回",15,MINT),potionRow(left,215),take),column,row);
                continue;
            }
            var top=new HBox(8);
            if(item.potion()!=null) top.getChildren().addAll(bottleIcon(item.potion()),text(item.title(),18,INK));
            else {
                var image=item.mod()==null?icon(16,48):new ImageView(ModArt.icon(item.mod()));
                image.setFitWidth(48);image.setFitHeight(48);image.setSmooth(false);
                top.getChildren().addAll(image,text(item.title(),18,INK));
            }
            top.setAlignment(Pos.CENTER_LEFT);
            String info=item.potion()!=null?item.potion().description():item.ticket()?"用于工坊老虎机":item.mod().slot.name+" · "+item.mod().description;
            var body=copy(info,268);body.setMinHeight(38);
            boolean owned=item.mod()!=null && run.owns(item.mod());
            String label=shelf.sold(i)?"售罄":owned?"已拥有":item.price()+" 金币";
            Button buy=action(label,()->{
                feedback.setText("");
                if(item.mod()!=null || item.potion()!=null && run.carried()!=null) shopView(shelf,category,index);
                else finishPurchase(shelf,index);
            },!shelf.sold(i));
            buy.setDisable(shelf.sold(i) || owned || run.vitals.coins<item.price());
            grid.add(card(300,top,body,buy),column,row);
        }
        root.getChildren().add(grid);
        if(selected>=0) {
            var item=shelf.goods.get(selected);
            String message=item.mod()!=null?modReceipt(item.mod()):"换入 "+item.title()+"，"+run.slotText()+" 留在柜台";
            var confirm=action("支付 "+item.price()+" 金币",()->finishPurchase(shelf,selected),true);
            root.getChildren().add(card(609,copy(message,575),new HBox(8,confirm,action("取消",()->shopView(shelf,category,-1),false))));
        }
        footer();
        GameUi.focusFirst(root);
    }
    private String modReceipt(WeaponMod mod) {
        var old=run.replacedBy(mod);
        return (mod.weaponLabel().isEmpty()?"":mod.weaponLabel()+" · ")+mod.slot.name+"槽    "+(old==null?"空":old.name)+"  →  "+mod.name;
    }
    private void finishPurchase(RunEconomy.Shop shop,int i) {
        var item=shop.goods.get(i);
        boolean bought=run.purchase(shop,i,true);
        feedback.setText(bought?"已购入 "+item.title():"无法购买，请核对金币和现有配装");
        if(bought) {GameSound.PURCHASE.play();changed.run();}
        shopView(shop,category(shop,i),-1);
    }
    private StackPane bottleIcon(RunEconomy.Potion potion) {
        var bottle=icon(potion.icon,potion.rooms>0 || potion.large()?48:24);
        bottle.setAccessibleText(potion.title);
        var cell=new StackPane(bottle);
        cell.setMinSize(48,48);cell.setMaxSize(48,48);
        return cell;
    }
    private HBox potionRow(RunEconomy.Potion potion,double detailWidth) {
        var row=new HBox(8,bottleIcon(potion),new VBox(3,text(potion.title,18,INK),copy(potion.description(),detailWidth)));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
    private void chestView(RunEconomy.Chest chest) {
        heading(switch(chest.kind){case NORMAL->"补给宝箱";case ELITE->"精英宝箱";case BOSS->"草坪首领宝箱";},"随身药槽 · "+run.slotText());
        for(String receipt:chest.receipts) root.getChildren().add(text(receipt,18,MINT));
        if(chest.waiting!=null) {
            var comparison=new HBox(10,card(250,text("箱内药水",15,GOLD),potionRow(chest.waiting,156)));
            if(run.carried()!=null)
                comparison.getChildren().add(card(250,text("随身药槽",15,MUTED),potionRow(run.carried(),156)));
            root.getChildren().addAll(comparison,new HBox(8,
                    action(run.carried()==null?"收入药槽":"换入药槽并留下旧药",()->{
                        if(run.exchangeBottle(chest)) {
                            feedback.setText("已换入 "+chest.lastTaken.title);changed.run();chestView(chest);
                        }
                    },true),action("留在箱内",close,false)));
        } else if(chest.lastTaken!=null) {
            root.getChildren().add(card(460,text("已领取",15,MINT),potionRow(chest.lastTaken,310)));
        }
        if(chest.part!=null) {
            var partIcon=new ImageView(ModArt.icon(chest.part));
            partIcon.setSmooth(false); partIcon.setFitWidth(32); partIcon.setFitHeight(32);
            var partHeader=new HBox(8,partIcon,text(modReceipt(chest.part),16,GOLD));
            partHeader.setAlignment(Pos.CENTER_LEFT);
            root.getChildren().add(card(460,partHeader,copy(chest.part.description,400),new HBox(8,
                    action("确认安装",()->{run.resolvePart(chest,true);changed.run();chestView(chest);},true),
                    action("放弃改件",()->{run.resolvePart(chest,false);changed.run();chestView(chest);},false))));
        }
        if(chest.weapon!=null) {
            root.getChildren().add(card(460,text("获得武器",15,GOLD),
                    text(chest.weapon.displayName,24,INK),
                    copy("返回后按 Q 切换已获得的武器。",400)));
        }
        root.setMinWidth(490); footer();
    }
    private void passiveView(int stage) {
        heading("工坊能力台","草坪 1-"+stage+" 前   ·   任选一项");
        var choices=new HBox(10);
        for(var p:run.passives(stage)) {
            var effect=copy(p.effect,168);effect.setMinHeight(72);
            var choose=action("领取",()->{if(run.choose(stage,p)) {GameSound.ABILITY.play();changed.run();close.run();}},true);
            choices.getChildren().add(card(194,icon(p.icon,72),text(p.title,20,GOLD),effect,choose));
        }
        if(choices.getChildren().isEmpty()) root.getChildren().add(text("本层能力已领取",18,MINT));
        else root.getChildren().add(choices);
        footer();
    }
}
