package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Small floor-local ambience drawn from vector shapes and advanced by the gameplay clock. */
final class MeadowAtmosphere {
    enum ParticleKind { DANDELION_SEED, LEAF, EMBER, SPORE }

    private static final class Particle {
        double x,y,age,phase,size,speedX,speedY;
        final ParticleKind kind;
        final int color;
        Particle(ParticleKind kind,int color,double x,double y,double age,double phase,double size,
                 double speedX,double speedY) {
            this.kind=kind;this.color=color;this.x=x;this.y=y;this.age=age;this.phase=phase;
            this.size=size;this.speedX=speedX;this.speedY=speedY;
        }
    }

    final Canvas view;
    private final MeadowLighting lighting;
    private final int stage;
    private final Random random;
    private final List<Particle> particles=new ArrayList<>();
    private static final int PADDING = 48;
    private double elapsed,refresh;

    MeadowAtmosphere(MeadowLighting lighting,int stage,long seed,VisualOptions visuals) {
        if(stage<1 || stage>5) throw new IllegalArgumentException("stage must be between 1 and 5");
        this.lighting=lighting;this.stage=stage;random=new Random(seed^0x4d4541444f574658L);
        view=new Canvas(1,1);
        view.setTranslateX(lighting.left());
        view.setTranslateY(lighting.top());
        view.setMouseTransparent(true);
        view.opacityProperty().bind(visuals.particlesProperty());
        int count=switch(stage) { case 1 -> 30; case 4 -> 26; case 5 -> 34; default -> 0; };
        for(int i=0;i<count;i++) particles.add(newParticle());
        if (!particles.isEmpty()) {
            position(defaultLeft(), defaultTop(), Math.min(1440, lighting.worldWidth()), Math.min(900, lighting.worldHeight()));
            render();
        }
    }

    private double defaultLeft() { return lighting.left() + Math.max(0, (lighting.worldWidth() - 1440) / 2); }
    private double defaultTop() { return lighting.top() + Math.max(0, (lighting.worldHeight() - 900) / 2); }

    List<ParticleKind> particleKinds() { return particles.stream().map(particle->particle.kind).distinct().toList(); }
    int particleCount() { return particles.size(); }

    void update(double dt) {
        update(dt, defaultLeft(), defaultTop(), defaultLeft() + 1440, defaultTop() + 900, 0);
    }

    void update(double dt, double minX, double minY, double maxX, double maxY) {
        update(dt, minX, minY, maxX, maxY, PADDING);
    }

    private void update(double step, double minX, double minY, double maxX, double maxY, int pad) {
        if (particles.isEmpty() || !Double.isFinite(step) || step <= 0
                || !MeadowLighting.validViewport(minX, minY, maxX, maxY)) return;
        elapsed+=step;refresh+=step;
        for(Particle particle:particles) {
            particle.age+=step;
            particle.x+=particle.speedX*step+Math.sin(elapsed*.8+particle.phase)*step*3;
            particle.y+=particle.speedY*step;
            if(particle.age>particleLife(particle.kind)
                    || !lighting.covers(lighting.left()+particle.x,lighting.top()+particle.y))
                reset(particle);
        }
        double left = lighting.left(), top = lighting.top();
        double right = left + lighting.worldWidth(), bottom = top + lighting.worldHeight();
        boolean exposed = Math.max(minX, left) < view.getTranslateX()
                || Math.max(minY, top) < view.getTranslateY()
                || Math.min(maxX, right) > view.getTranslateX() + view.getWidth()
                || Math.min(maxY, bottom) > view.getTranslateY() + view.getHeight();
        if (refresh < .08 && !exposed) return;
        refresh %= .08;
        // Keep a stable allocation when the viewport crosses a floor edge.
        double width = Math.min(lighting.worldWidth(), Math.ceil(maxX - minX) + 2 * pad);
        double height = Math.min(lighting.worldHeight(), Math.ceil(maxY - minY) + 2 * pad);
        position(minX - pad, minY - pad, width, height);
        render();
    }

    private void position(double x, double y, double width, double height) {
        if (width > view.getWidth() || width < view.getWidth() - 32) view.setWidth(width);
        if (height > view.getHeight() || height < view.getHeight() - 32) view.setHeight(height);
        double left = lighting.left(), top = lighting.top();
        view.setTranslateX(Math.clamp(Math.floor(x), left, left + lighting.worldWidth() - view.getWidth()));
        view.setTranslateY(Math.clamp(Math.floor(y), top, top + lighting.worldHeight() - view.getHeight()));
    }

    private Particle newParticle() {
        ParticleKind kind=kindForIndex(particles.size());
        int color=switch(kind) {
            case DANDELION_SEED -> new int[]{0xfff5d0,0xf3e8c0,0xdde8d1}[random.nextInt(3)];
            case LEAF -> new int[]{0xc85f35,0xe38b3d,0xa94836}[random.nextInt(3)];
            case EMBER -> new int[]{0xffc268,0xf47b48,0xffe39a}[random.nextInt(3)];
            case SPORE -> new int[]{0x8cf4e2,0xa5ddff,0xbce9a0}[random.nextInt(3)];
        };
        double[] point=randomFloorPoint();
        double size=switch(kind) {
            case DANDELION_SEED -> 3+random.nextDouble()*2;
            case LEAF -> 5+random.nextDouble()*4;
            case EMBER -> 2+random.nextDouble()*2;
            case SPORE -> 3+random.nextDouble()*3;
        };
        double sx=switch(kind) {
            case DANDELION_SEED -> 5+random.nextDouble()*9;
            case LEAF -> -7+random.nextDouble()*14;
            case EMBER -> -3+random.nextDouble()*6;
            case SPORE -> -4+random.nextDouble()*8;
        };
        double sy=switch(kind) {
            case DANDELION_SEED -> -8-random.nextDouble()*12;
            case LEAF -> 5+random.nextDouble()*12;
            case EMBER -> -9-random.nextDouble()*12;
            case SPORE -> -3-random.nextDouble()*7;
        };
        return new Particle(kind,color,point[0],point[1],random.nextDouble()*particleLife(kind),
                random.nextDouble(Math.PI*2),size,sx,sy);
    }

    private ParticleKind kindForIndex(int index) {
        return switch(stage) {
            case 1 -> ParticleKind.DANDELION_SEED;
            case 4 -> index%4==0?ParticleKind.EMBER:ParticleKind.LEAF;
            case 5 -> ParticleKind.SPORE;
            default -> throw new IllegalStateException("This floor has no ambient particles");
        };
    }

    private double[] randomFloorPoint() {
        for(int attempt=0;attempt<2000;attempt++) {
            double x=random.nextDouble(lighting.worldWidth()),y=random.nextDouble(lighting.worldHeight());
            if(lighting.covers(lighting.left()+x,lighting.top()+y)) return new double[]{x,y};
        }
        return new double[]{lighting.worldWidth()*.5,lighting.worldHeight()*.5};
    }

    private void reset(Particle particle) {
        double[] point=randomFloorPoint();
        particle.x=point[0];particle.y=point[1];particle.age=0;
        particle.phase=random.nextDouble(Math.PI*2);
    }

    private static double particleLife(ParticleKind kind) {
        return switch(kind) {
            case DANDELION_SEED -> 10;
            case LEAF -> 8;
            case EMBER -> 5;
            case SPORE -> 12;
        };
    }

    private void render() {
        GraphicsContext graphics=view.getGraphicsContext2D();
        graphics.clearRect(0,0,view.getWidth(),view.getHeight());
        for(Particle particle:particles) {
            double x = lighting.left() + particle.x - view.getTranslateX();
            double y = lighting.top() + particle.y - view.getTranslateY();
            if (x < -16 || y < -16 || x > view.getWidth() + 16 || y > view.getHeight() + 16) continue;
            double wobble=Math.sin(elapsed*.9+particle.phase);
            double opacity=.36+.30*(.5+.5*Math.sin(elapsed*1.3+particle.phase));
            int rgb=particle.color;
            graphics.save();
            graphics.setGlobalAlpha(opacity);
            switch(particle.kind) {
                case DANDELION_SEED -> drawDandelionSeed(graphics,x+wobble*3,y,particle.size,rgb);
                case LEAF -> drawLeaf(graphics,x,y,particle.size,rgb,particle.phase+elapsed*.7);
                case EMBER -> drawEmber(graphics,x,y,particle.size,rgb);
                case SPORE -> drawSpore(graphics,x,y,particle.size,rgb,wobble);
            }
            graphics.restore();
        }
    }

    private static void drawDandelionSeed(GraphicsContext g,double x,double y,double size,int rgb) {
        Color color=Color.rgb((rgb>>16)&255,(rgb>>8)&255,rgb&255);
        g.setFill(color);
        for(int i=0;i<5;i++) {
            double angle=Math.PI*2*i/5;
            g.fillOval(x+Math.cos(angle)*size*.55,y+Math.sin(angle)*size*.55,1.5,1.5);
        }
        g.setStroke(Color.color(1,.94,.78,.6));
        g.setLineWidth(.8);
        g.strokeLine(x,y+size*.55,x+1,y+size*1.5);
    }

    private static void drawLeaf(GraphicsContext g,double x,double y,double size,int rgb,double rotate) {
        g.translate(x,y);g.rotate(Math.toDegrees(rotate));
        g.setFill(Color.rgb((rgb>>16)&255,(rgb>>8)&255,rgb&255,.84));
        g.fillPolygon(new double[]{-size,0,size,0},new double[]{0,-size*.42,0,size*.42},4);
        g.setStroke(Color.color(1,.82,.55,.65));g.setLineWidth(.8);
        g.strokeLine(-size*.68,0,size*.68,0);
    }

    private static void drawEmber(GraphicsContext g,double x,double y,double size,int rgb) {
        Color color=Color.rgb((rgb>>16)&255,(rgb>>8)&255,rgb&255);
        g.setFill(new RadialGradient(0,0,.5,.5,.5,true,CycleMethod.NO_CYCLE,
                new Stop(0,color.deriveColor(0,1,1,.95)),new Stop(1,Color.TRANSPARENT)));
        g.fillOval(x-size*1.8,y-size*1.8,size*3.6,size*3.6);
        g.setFill(color);g.fillOval(x-size*.35,y-size*.35,size*.7,size*.7);
    }

    private static void drawSpore(GraphicsContext g,double x,double y,double size,int rgb,double wobble) {
        Color color=Color.rgb((rgb>>16)&255,(rgb>>8)&255,rgb&255);
        g.setFill(new RadialGradient(0,0,.5,.5,.5,true,CycleMethod.NO_CYCLE,
                new Stop(0,color.deriveColor(0,1,1,.84)),new Stop(.38,color.deriveColor(0,1,1,.24)),
                new Stop(1,Color.TRANSPARENT)));
        g.fillOval(x-size*2.2,y-size*2.2,size*4.4,size*4.4);
        g.setFill(color.deriveColor(0,1,1,.9));
        double core=size*(.45+.12*wobble);
        g.fillOval(x-core,y-core,core*2,core*2);
    }
}
