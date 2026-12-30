package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Polyline;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Small pixel accents on the combat clock. Never touch the gameplay random stream. */
final class ModFx {
    static final Color ICE=Color.web("#88dcff"), JADE=Color.web("#72ffcb"), GOLD=Color.web("#ffce57"),
            FIRE=Color.web("#ff763c"), ARC=Color.web("#b897ff"), HIVE=Color.web("#cafa56");
    private final Group bits=new Group();
    private final ShotField field;
    private final ArrayDeque<Shard> shards=new ArrayDeque<>();
    private final List<ImageView> satellites=new ArrayList<>();
    private VisualOptions options;
    private double now;
    private record Shard(Rectangle node,Point2D from,Point2D delta,double start,double life,boolean inward) {}
    ModFx(ShotField field) { this.field=field; }
    void visuals(VisualOptions options) { this.options=options; }
    private double density() { return options==null ? 1 : options.get(VisualOptions.Channel.PARTICLES); }

    static Point2D unit(double angle) { return new Point2D(Math.cos(angle),Math.sin(angle)); }
    void spray(Point2D at,Color color,double radius) { fan(at,color,radius,0,Math.PI*2,false); }
    void fan(Point2D at,Color color,double radius,double angle,double spread,boolean inward) {
        int count=(int)Math.ceil(density()*Math.clamp(radius*.46,4,18));
        for (int i=0;i<count;i++) {
            double a=angle+spread*((i+.5)/count-.5);
            var part=new Rectangle(i%3==0?5:3,2,i%3==0?color.interpolate(Color.WHITE,.7):color);
            var delta=unit(a).multiply(radius*(.65+.35*((i*7)%5)/4));
            part.setRotate(Math.toDegrees(a));
            if (shards.size()>=144) bits.getChildren().remove(shards.removeFirst().node);
            var shard=new Shard(part,at,delta,now,.16+.045*(i%4),inward);
            shards.add(shard);
            if (bits.getParent()==null) field.layer.getChildren().add(bits);
            bits.getChildren().add(part);
            draw(shard,0);
        }
    }
    private void draw(Shard s,double age) {
        double t=s.inward?1-age*age:1-(1-age)*(1-age);
        Point2D p=s.from.add(s.delta.multiply(t));
        s.node.setTranslateX(Math.rint(p.getX()));
        s.node.setTranslateY(Math.rint(p.getY()));
        s.node.setOpacity(Math.min(.95,(1-age)*3));
        s.node.setScaleX(1-age*.65);
    }
    void explosion(Point2D at,double radius,boolean magnet) {
        field.cues.play(magnet?"explosions/implosion":"explosions/plasma-explosion",
                at.getX(),at.getY(),radius*2.35,.32,0,.76);
        if (!magnet) field.bodyCues.anchored("fire/fire-ring",at.add(0,6),radius*2.45,.38,.85);
        fan(at,magnet?GOLD:FIRE,radius,0,Math.PI*2,magnet);
    }
    static void zigzag(Polyline line,Point2D a,Point2D b,double time,double jitter) {
        int n=Math.clamp((int)(a.distance(b)/6),2,40);
        var d=b.subtract(a).normalize();
        var points=line.getPoints();
        int phase=(int)(time*18);
        if (!points.isEmpty() && points.get(0)==a.getX() && points.get(1)==a.getY()
                && points.get(points.size()-2)==b.getX() && points.getLast()==b.getY()
                && java.util.Objects.equals(line.getUserData(),phase)) return;
        line.setUserData(phase);
        var path=new ArrayList<Double>(2*(n+1));
        for (int i=0;i<=n;i++) {
            var p=a.interpolate(b,(double)i/n);
            double offset=i==0 || i==n ? 0 : Math.sin(phase*1.5+i*2.7)*jitter;
            path.add(p.getX()-d.getY()*offset);
            path.add(p.getY()+d.getX()*offset);
        }
        points.setAll(path);
    }
    void lightning(Point2D at) {
        field.bodyCues.anchored("lightning/lightning-strike",at,96,.39,.96);
        field.flashArc(at.add(-5,-68),at,7);
        field.cues.anchored("lightning/thunderclap",at,72,.32,.82);
        spray(at,ARC,23);
    }
    static Point2D prism(Point2D center,int index) {
        return center.add((index-1)*11,-17-Math.abs(index-1)*4);
    }
    static Point2D shield(Point2D center,int index,double time) {
        return center.add(unit(time*3+index*Math.PI).multiply(22));
    }
    void update(double dt,WeaponState weapons,Point2D center) {
        now+=dt;
        shards.removeIf(s -> {
            double age=(now-s.start)/s.life;
            if (age<1) { draw(s,age); return false; }
            bits.getChildren().remove(s.node);
            return true;
        });
        if (shards.isEmpty() && bits.getParent()!=null) field.layer.getChildren().remove(bits);
        int mirrors=weapons==null || center==null ? 0 : weapons.mirrors();
        int count=mirrors+(weapons==null || center==null ? 0 : weapons.prisms());
        while (satellites.size()>count) field.layer.getChildren().remove(satellites.removeLast());
        for (int i=0;i<count;i++) {
            if (i==satellites.size()) {
                var sprite=new ImageView();
                sprite.setSmooth(false);
                satellites.add(sprite);
                field.layer.getChildren().add(sprite);
            }
            var view=satellites.get(i);
            boolean mirror=i<mirrors;
            var at=mirror?shield(center,i,now):prism(center,i).add(0,Math.sin(now*5+i)*2);
            view.setImage(mirror?AttachmentIcons.SHARD:AttachmentIcons.PRISM);
            view.setX(Math.rint(at.getX())-4);
            view.setY(Math.rint(at.getY())-3);
            view.setRotate(mirror?Math.toDegrees(now*3)+90:0);
            view.setScaleX(mirror?1.65:1);
        }
    }
    void clear() {
        for (var s:shards) bits.getChildren().remove(s.node);
        shards.clear();
        field.layer.getChildren().remove(bits);
        field.layer.getChildren().removeAll(satellites);
        satellites.clear();
    }
}
