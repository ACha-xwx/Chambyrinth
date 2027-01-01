package com.chambyrinth;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import java.util.EnumMap;
import java.util.prefs.Preferences;
import java.util.function.BiPredicate;

final class VisualOptions {
    enum Channel {
        SHAKE("屏震强度","fx-shake",.45),
        FLASH("闪光强度","fx-flash",.75),
        PARTICLES("装饰粒子","fx-particles",.65),
        LIGHT("环境光影","fx-light",.75),
        DEPTH_OF_FIELD("景深虚化","fx-depth-of-field",.58);
        final String label,key;
        final double initial;
        Channel(String label,String key,double initial) { this.label=label; this.key=key; this.initial=initial; }
    }
    private final EnumMap<Channel,DoubleProperty> channels=new EnumMap<>(Channel.class);
    VisualOptions(Preferences prefs) {
        for (var channel:Channel.values()) {
            double saved=prefs.getDouble(channel.key,channel.initial);
            var value=new SimpleDoubleProperty(Double.isFinite(saved)?Math.clamp(saved,0,1):channel.initial);
            value.addListener((o,a,b)->prefs.putDouble(channel.key,b.doubleValue()));
            channels.put(channel,value);
        }
    }
    DoubleProperty flashProperty() { return channels.get(Channel.FLASH); }
    DoubleProperty lightProperty() { return channels.get(Channel.LIGHT); }
    DoubleProperty particlesProperty() { return channels.get(Channel.PARTICLES); }
    DoubleProperty getProperty(Channel channel) { return channels.get(channel); }
    double get(Channel channel) { return channels.get(channel).get(); }
    void set(Channel channel,double value) {
        channels.get(channel).set(Double.isFinite(value)?Math.clamp(value,0,1):channel.initial);
    }

    /** Shade only occupied tiles, so circular edges and recessed indoor walls keep their silhouette. */
    Group litFloor(Canvas floor,boolean interior,BiPredicate<Integer,Integer> containsTile) {
        double w=floor.getWidth(),h=floor.getHeight();
        Canvas tint=new Canvas(w,h);
        var brush=tint.getGraphicsContext2D();
        brush.setFill(new LinearGradient(0,0,w,h,false,CycleMethod.NO_CYCLE,
                new Stop(0,Color.web(interior?"#ffbd71":"#ffdc91",interior?.20:.15)),
                new Stop(.48,Color.TRANSPARENT), new Stop(1,Color.web("#334354",.18))));
        for(int y=0;y<h;y+=16) for(int x=0;x<w;x+=16)
            if(containsTile.test(x+8,y+8)) brush.fillRect(x,y,16,16);
        tint.opacityProperty().bind(lightProperty());
        tint.setMouseTransparent(true);
        return new Group(floor,tint);
    }

    static Canvas glow(double width,double height,Color color,double strength) {
        Canvas glow=new Canvas(width,height);
        var g=glow.getGraphicsContext2D();
        g.setFill(new RadialGradient(0,0,.5,.5,.5,true,CycleMethod.NO_CYCLE,
                new Stop(0,color.deriveColor(0,1,1,strength)),
                new Stop(.45,color.deriveColor(0,1,1,strength*.4)),new Stop(1,Color.TRANSPARENT)));
        g.fillOval(0,0,width,height);
        glow.setMouseTransparent(true);
        return glow;
    }

    /** One pre-rendered pool of light behind the fixture, with no per-tick blur of sprites. */
    void lightFixture(Group fixture,String id,double width,double height) {
        lightFixture(fixture,id,width,height,null);
    }

    void lightFixture(Group fixture,String id,double width,double height,Color accent) {
        boolean forge=id.equals("改枪老虎机") || id.equals("主题机");
        boolean altar=id.equals("event-altar");
        boolean eventForge=id.equals("event-forge");
        boolean trial=id.equals("event-trial");
        boolean portal=id.equals("传送门") || id.equals("homeExit") || id.equals("workshopExit");
        boolean chest=id.equals("宝箱") || id.equals("首领宝箱") || id.equals("拟态箱");
        if(!forge && !altar && !trial && !eventForge && !portal && !chest) return;
        Color color=id.equals("主题机") && accent!=null ? accent
                : altar ? Color.web("#f49c4e")
                : trial ? Color.web("#ffb842")
                : eventForge ? Color.web("#ff8c38")
                : forge ? Color.web("#ffad4e") : portal ? Color.web("#86efdf") : Color.web("#ffd78a");
        Canvas glow=glow(chest?64:altar?148:trial?148:eventForge?146:140,chest?36:altar?80:trial?80:eventForge?78:96,color,chest?.30:altar?.44:trial?.50:eventForge?.46:.52);
        glow.setId("fixture-light");
        glow.setTranslateX((width-glow.getWidth())/2);
        glow.setTranslateY(height-glow.getHeight()*.60);
        glow.setViewOrder(1);
        glow.opacityProperty().bind(channels.get(Channel.LIGHT));
        fixture.getChildren().add(glow);
    }
}
