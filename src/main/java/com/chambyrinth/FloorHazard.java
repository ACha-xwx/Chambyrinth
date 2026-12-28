package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;

/** A single telegraphed emitter confined to one legal patch of ground. */
final class FloorHazard {
    static final String POISON_EFFECT = "nature/crate-acid-pool";
    static final double INITIAL_REST = 1.5, REST = 1.8;
    enum Type { SPIKE, FIRE, SPORE }
    final Canvas view=new Canvas(56,56);
    final Point2D at;
    final Type type;
    final double wind, live;
    private final boolean repeating;
    private double elapsed;
    private boolean spent;
    private final MeadowFx growth;
    FloorHazard(Type type,Point2D at) {
        this(type,at,true);
    }
    FloorHazard(Type type,Point2D at,boolean repeating) {
        this.type=type;this.at=at;
        this.repeating=repeating;
        elapsed=repeating?-INITIAL_REST:0;
        wind=switch(type){case SPIKE->.75;case FIRE->.8;case SPORE->.9;};
        live=type==Type.SPORE?1:.6;
        growth=switch(type) {
            case SPIKE -> new MeadowFx("nature/earth-spike",32);
            case SPORE -> new MeadowFx(POISON_EFFECT,32);
            case FIRE -> null;
        };
        draw();
    }
    boolean update(double dt, Point2D player) {
        advance(dt);
        if(!spent && hits(player)) {spent=true;return true;}
        return false;
    }
    boolean advance(double dt) {
        elapsed+=dt;
        if(expired()) return false;
        boolean nextCycle=elapsed>=wind+live;
        if(nextCycle) {elapsed=-REST;spent=false;}
        draw();
        return nextCycle;
    }
    boolean active() { return elapsed>=wind && !expired(); }
    boolean hits(Point2D player) {
        if (!active()) return false;
        double x=Math.abs(player.getX()-at.getX()), y=Math.abs(player.getY()-at.getY());
        return switch(type){case SPIKE->x<12&&y<12;case FIRE->x<24&&y<8;case SPORE->Math.hypot(x,y)<19;};
    }
    void showPhase(double phase) {
        elapsed=phase;
        draw();
    }
    boolean expired() { return !repeating && elapsed>=wind+live; }
    private void draw() {
        var g=view.getGraphicsContext2D();g.clearRect(0,0,56,56);
        if(type!=Type.SPIKE) drawMarker(g);
        if(elapsed<0) return;
        if(growth!=null) {
            // Authoring times of the first eruption. Match the first puff/spike to the live hitbox.
            double release=type==Type.SPORE?.8/3.2:.34/3.4;
            double phase=elapsed<wind?release*elapsed/wind:release+(1-release)*(elapsed-wind)/live;
            growth.sample(Math.clamp(phase,0,.999));
            var frame=growth.view.getViewport();
            g.setImageSmoothing(false);
            var strip=PixelFxLayer.strip(type==Type.SPORE?POISON_EFFECT:"nature/earth-spike");
            double scale=type==Type.SPORE?.28:.22;
            g.drawImage(strip.image(),frame.getMinX(),frame.getMinY(),frame.getWidth(),frame.getHeight(),
                    28-strip.originX()*scale,28-strip.originY()*scale,frame.getWidth()*scale,frame.getHeight()*scale);
        }
    }

    private void drawMarker(javafx.scene.canvas.GraphicsContext g) {
        boolean spore=type==Type.SPORE;
        String accent=spore?"#d3afec":"#ff9056";
        double w=spore?38:46, h=spore?38:14;
        double x=28-w/2,y=28-h/2;
        g.setFill(Color.web("#423b40"));g.fillRect(22,25,12,6);
        if(elapsed<0) return;
        g.setFill(Color.web(accent,elapsed<wind?.22:.62));
        if(spore)g.fillOval(x,y,w,h);else g.fillRect(x,y,w,h);
        g.setStroke(Color.web(accent));g.setLineWidth(2);
        if(spore)g.strokeOval(x,y,w,h);else g.strokeRect(x,y,w,h);
        g.setFill(Color.web(accent));
        for(int i=0;i<5;i++){
            double cx=x+3+i*(w-6)/5, cy=28+(i%2)*3;
            if(elapsed<wind)g.fillRect(cx,cy,2,2);
            else if(spore)g.fillRect(cx,cy-2-(i%3)*3,4,4);
            else g.fillPolygon(new double[]{cx-2,cx+2,cx+3},new double[]{cy+4,cy-6-i%3*2,cy+4},3);
        }
    }
}
