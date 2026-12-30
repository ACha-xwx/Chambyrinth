package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class EnemyArt {
    private final Map<String,Image> sheets=new HashMap<>();
    private final Map<Image,Image> gilded=new HashMap<>();
    private final Map<Image,Image> hats=new HashMap<>();
    private final Map<Image,Image> flowers=new HashMap<>();
    private final Map<Image,Image> halfFlowerCrowns=new HashMap<>();
    private final Map<Image,Image> vortexCrowns=new HashMap<>();
    private final Map<ImageView,javafx.scene.effect.ColorAdjust> hitFlashes=new java.util.IdentityHashMap<>();
    private Image supportMarker;
    private Image cannonGlint;
    private Image cannonOrbSheet;
    private Image vortexOverlay;
    private Image thrownBombSheet;

    private Image loadSheet(String path) {
        var resource=getClass().getResource(path);
        if(resource==null)
            throw new IllegalStateException("Missing enemy animation resource: "+path);
        return new Image(resource.toExternalForm());
    }

    ImageView createSprite(GrassEnemy mob) {
        // Plant4, Plant5 and Plant7 fill about 60 rows, matching Orc5's 38 rows at 1.5x.
        boolean plantElite = mob.vineElite || mob.supportElite || mob.vortexElite;
        double scale = plantElite ? (38 * 1.5 / 60)
                : mob.isScavenger() ? mob.scavengerScale()
                : (mob.elite ? 1.5 : 1);
        int feetRow = plantElite ? 62 : mob.isScavenger() ? 41 : 44;
        var view = new ImageView();
        view.setSmooth(false);
        view.setFitWidth(64 * scale);
        view.setFitHeight(64 * scale);
        view.setX(-32 * scale);
        view.setY(-feetRow * scale);
        draw(view, mob);
        return view;
    }

    static Canvas affixBadge(GrassEnemy.Affix affix, double markerTop) {
        Canvas badge = new Canvas(34, 15);
        badge.relocate(-17, Math.min(-102, Math.floor(markerTop) - 17));
        badge.setMouseTransparent(true);
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        StoryArt.box(g, affix.color, 2, 0, 30, 15);
        StoryArt.box(g, affix.color, 0, 2, 34, 11);
        StoryArt.box(g, "#101C2C", 2, 1, 30, 13);
        g.setFill(Color.web(affix.color));
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 11));
        g.fillText(affix.title, 17, 11);
        return badge;
    }

    static Canvas mirrorRing() {
        Canvas ring = new Canvas(68, 80);
        ring.relocate(-34, -76);
        ring.setMouseTransparent(true);
        var g = ring.getGraphicsContext2D();
        for (int y=0; y<80; y+=2) {
            int inset = Math.max(0, Math.abs(y-39)-20) * 3 / 2;
            StoryArt.box(g, "#73E5FF28", inset, y, 68-2*inset, 2);
            for (int x : new int[]{inset, 64-inset})
                StoryArt.box(g, y % 12 < 4 ? "#FFFFFF" : "#7AEEFF", x, y, 4, 2);
        }
        return ring;
    }

    ImageView createSupportMarker(GrassEnemy mob,ImageView sprite) {
        if(supportMarker==null) {
            String path="/art/enemies/Plant5/Overlay/plant5_buff_marker.png";
            supportMarker=loadSheet(path);
        }
        var view=new ImageView(supportMarker);
        view.setSmooth(false);
        view.setFitWidth(30);
        view.setFitHeight(7.5);
        view.setX(-15);
        double scale=sprite.getFitHeight()/64;
        double sourceTop=mob.supportElite || mob.vineElite || mob.vortexElite || mob.kind.ranged() ? 1 : 5;
        view.setY(sprite.getY()+sourceTop*scale-view.getFitHeight()-4);
        view.setVisible(false);
        return view;
    }

    ImageView createCannonGlint() {
        if (cannonGlint == null) cannonGlint = loadSheet("/art/enemies/Plant6/Overlay/plant6_glint.png");
        var view = new ImageView(cannonGlint);
        view.setSmooth(false);
        view.setFitWidth(24);
        view.setFitHeight(24);
        view.setX(-12);
        view.setY(-12);
        view.setMouseTransparent(true);
        view.setVisible(false);
        return view;
    }

    ImageView createBoarChargeLine() {
        var view=new ImageView(loadSheet("/art/enemies/Orc6/Overlay/orc6_charge_line.png"));
        view.setSmooth(false);
        view.setFitWidth(260);
        view.setFitHeight(8);
        view.setX(0);
        view.setY(-4);
        view.setVisible(false);
        return view;
    }

    ImageView createCannonOrbSprite(CannonOrb.Stage stage) {
        if (cannonOrbSheet == null) cannonOrbSheet = loadSheet("/art/enemies/Plant6/Overlay/plant6_orb_sheet.png");
        var view = new ImageView(cannonOrbSheet);
        view.setSmooth(false);
        view.setFitWidth(22);
        view.setFitHeight(22);
        view.setX(-11);
        view.setY(-11);
        view.setMouseTransparent(true);
        setCannonOrbStage(view, stage);
        return view;
    }

    void setCannonOrbStage(ImageView view, CannonOrb.Stage stage) {
        view.setViewport(new Rectangle2D(22 * stage.ordinal(), 0, 22, 22));
    }

    Image vortexOverlaySheet() {
        if(vortexOverlay==null) {
            vortexOverlay=loadSheet("/art/enemies/Plant7/Overlay/plant7_vortex_overlay.png");
        }
        return vortexOverlay;
    }

    ImageView createThrownBombSprite() {
        if (thrownBombSheet == null) thrownBombSheet = loadSheet("/art/enemies/Orc8/thrown_bomb.png");
        var view = new ImageView(thrownBombSheet);
        view.setSmooth(false);
        view.setFitWidth(18);
        view.setFitHeight(18);
        view.setX(-9);
        view.setY(-9);
        view.setMouseTransparent(true);
        setThrownBombFrame(view, 0);
        return view;
    }

    void setThrownBombFrame(ImageView view, int frame) {
        int col = Math.floorMod(frame, 4);
        view.setViewport(new Rectangle2D(16 * col, 0, 16, 16));
    }

    void draw(ImageView view, GrassEnemy mob) {
        if (mob.isThornCannon()) {
            drawThornCannon(view, mob);
            return;
        }
        if (mob.isScavenger()) {
            drawScavenger(view, mob);
            return;
        }
        if (mob.isBoar()) {
            drawBoar(view,mob);
            return;
        }
        if (mob.isShieldOrc()) {
            drawShieldOrc(view,mob);
            return;
        }
        if (mob.isMoleGoblin()) {
            drawMole(view, mob);
            return;
        }
        if (mob.vineElite) {
            drawVine(view,mob);
            return;
        }
        if (mob.supportElite) {
            drawSupport(view,mob);
            return;
        }
        if (mob.vortexElite) {
            drawVortex(view,mob);
            return;
        }
        if (mob.thunderElite) {
            drawThunder(view,mob);
            return;
        }
        if (mob.twinElite) {
            drawTwin(view,mob);
            return;
        }
        if (mob.bombElite) {
            drawBombOrc(view,mob);
            return;
        }
        if (mob.elite) {
            drawElite(view,mob);
            return;
        }
        view.setRotate(0);
        String action;
        int column;
        switch (mob.action) {
            case WALK -> { action="Walk"; column=(int)(mob.time*11)%6; }
            case WINDUP -> {
                action="Attack";
                int strike=mob.rangedAttack()?4:3;
                column=Math.min(strike-1,(int)(mob.time/mob.attackWindup(mob.rangedAttack())*strike));
            }
            case BETWEEN_SLASHES -> {
                action="Attack";
                // Follow through on the first cut, then raise the blade for the second.
                int beat=Math.min(3,(int)(4*mob.time/GrassEnemy.DOUBLE_SLASH_GAP));
                column=switch (beat) { case 0 -> 3; case 1 -> 4; case 2 -> 1; default -> 2; };
            }
            case RECOVER -> {
                action="Attack";
                int strike=mob.rangedAttack()?4:3, last=mob.rangedAttack()?6:7;
                double recovery=mob.rangedAttack()?.28:.13;
                column=Math.min(last,strike+(int)(mob.time/recovery*(last-strike+1)));
            }
            default -> { action="Idle"; column=(int)(mob.time*5)%4; }
        }
        frame(view,mob,action,column);
    }

    private void drawThornCannon(ImageView view, GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        switch (mob.action) {
            case WALK -> { action = "walk"; column = (int)(mob.time * 10) % 6; }
            case WINDUP -> {
                action = "attack";
                if (mob.rangedAttack()) {
                    double glintAt = mob.attackWindup(true) - GrassEnemy.CANNON_GLINT_LEAD;
                    column = mob.time + 1e-9 >= glintAt ? 3 : Math.min(2, (int)(mob.time / glintAt * 3));
                } else {
                    column = Math.min(2, (int)(mob.time / mob.attackWindup(false) * 3));
                }
            }
            case RECOVER -> {
                action = "attack";
                double recovery = mob.rangedAttack() ? .32 : .13;
                column = Math.min(7, 4 + (int)(mob.time / recovery * 4));
            }
            case RETURN -> {
                action = "return";
                if (mob.time < CannonOrb.RETURN_HOLD_SECONDS) {
                    column = Math.min(1, (int)(mob.time / CannonOrb.RETURN_HOLD_SECONDS * 2));
                } else {
                    double follow = Math.max(.01, GrassEnemy.CANNON_RETURN_DURATION - CannonOrb.RETURN_HOLD_SECONDS);
                    column = Math.min(5, 2 + (int)((mob.time - CannonOrb.RETURN_HOLD_SECONDS) / follow * 4));
                }
            }
            default -> { action = "idle"; column = (int)(mob.time * 5) % 4; }
        }
        Image sheet = sheets.computeIfAbsent("/art/enemies/Plant6/With_shadow/plant6_" + action + "_with_shadow.png",
                this::loadSheet);
        view.setImage(sheet);
        column = Math.min(column, (int)sheet.getWidth() / 64 - 1);
        view.setViewport(new Rectangle2D(64 * column, 64 * mob.row(), 64, 64));
    }

    private void drawScavenger(ImageView view, GrassEnemy mob) {
        view.setRotate(0);
        double scale = mob.scavengerScale();
        view.setFitWidth(64 * scale);
        view.setFitHeight(64 * scale);
        view.setX(-32 * scale);
        view.setY(-41 * scale);

        boolean stuffed = mob.isScavengerStuffed();
        String suffix = stuffed ? "_stuffed" : "";
        String action;
        int column;
        if (mob.action == GrassEnemy.Action.BURROW) {
            action = "burrow" + suffix;
            double p = mob.scavengerBurrowProgress();
            // Shake frantically with dirt telegraph for the first 70%, then plunge underground.
            if (p < .70) column = ((int) (mob.time * 14)) % 4;
            else column = Math.min(7, 4 + (int) ((p - .70) / .30 * 4));
        } else if (mob.action == GrassEnemy.Action.EAT) {
            action = "eat";
            column = Math.min(7, (int) (mob.time / GrassEnemy.SCAVENGER_EAT_SECONDS * 8));
        } else if (mob.isScavengerHurtAnim()) {
            action = "hurt";
            column = Math.min(4, (int) (mob.scavengerHurtProgress() * 5));
        } else if (mob.action == GrassEnemy.Action.RUN) {
            action = "run" + suffix;
            column = (int) (mob.time * 14) % 8;
        } else if (mob.action == GrassEnemy.Action.WALK) {
            action = "walk" + suffix;
            column = (int) (mob.time * 11) % 8;
        } else {
            action = "idle" + suffix;
            column = (int) (mob.time * 8) % 6;
        }
        String path = "/art/enemies/Slime4/With_shadow/slime4_" + action + "_with_shadow.png";
        Image sheet = sheets.computeIfAbsent(path, this::loadSheet);
        view.setImage(sheet);
        column = Math.min(column, (int) sheet.getWidth() / 64 - 1);
        view.setViewport(new Rectangle2D(64 * column, 64 * mob.row(), 64, 64));
    }

    private void drawBoar(ImageView view, GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int frames;
        switch (mob.action) {
            case WALK -> { action="walk"; frames=6; }
            case WINDUP, CHARGE -> { action="charge"; frames=8; }
            case STUN -> { action="stun"; frames=8; }
            case RECOVER -> { action="hurt"; frames=6; }
            default -> { action="idle"; frames=4; }
        }
        Image sheet=sheets.computeIfAbsent("/art/enemies/Orc6/With_shadow/orc6_"+action+"_with_shadow.png",
                this::loadSheet);
        int column;
        if (mob.action==GrassEnemy.Action.WINDUP)
            column=Math.min(2,(int)(mob.time/GrassEnemy.BOAR_WINDUP*3));
        else if (mob.action==GrassEnemy.Action.CHARGE)
            column=3+((int)(mob.time*16)%5);
        else if (mob.action==GrassEnemy.Action.STUN)
            column=mob.time<.14 ? 0 : 1+((int)((mob.time-.14)*10)%7);
        else if (mob.action==GrassEnemy.Action.RECOVER)
            column=Math.min(frames-1,(int)(mob.time/.08));
        else if (mob.action==GrassEnemy.Action.WALK)
            column=(int)(mob.time*11)%frames;
        else column=(int)(mob.time*5)%frames;
        view.setImage(sheet);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void drawShieldOrc(ImageView view, GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        if (mob.action == GrassEnemy.Action.SHIELD_BREAK) {
            action = "shield_break";
            column = Math.min(5, (int)(mob.time / GrassEnemy.SHIELD_BREAK_SECONDS * 6));
        } else if (mob.shieldIntact()) {
            switch (mob.action) {
                case BLOCK -> {
                    action = "block";
                    column = Math.min(3, (int)(mob.time / GrassEnemy.SHIELD_BLOCK_SECONDS * 4));
                }
                case WALK -> {
                    if (mob.isHurtAnimating()) {
                        action = "hurt";
                        column = Math.min(3, (int)(mob.hurtProgress() * 4));
                    } else {
                        action = "walk";
                        column = (int)(mob.time * 8) % 6;
                    }
                }
                default -> {
                    if (mob.isHurtAnimating()) {
                        action = "hurt";
                        column = Math.min(3, (int)(mob.hurtProgress() * 4));
                    } else {
                        action = "idle";
                        column = (int)(mob.time * 5) % 4;
                    }
                }
            }
        } else {
            // Unshielded club form matches Orc1 (SCOUT) timing & 8-frame club swing cadence!
            switch (mob.action) {
                case WINDUP -> {
                    action = "club_attack";
                    column = Math.min(2, (int)(mob.time / mob.attackWindup(false) * 3));
                }
                case RECOVER -> {
                    action = "club_attack";
                    column = Math.min(7, 3 + (int)(mob.time / .13 * 5));
                }
                case WALK -> {
                    if (mob.isHurtAnimating()) {
                        action = "club_hurt";
                        column = Math.min(3, (int)(mob.hurtProgress() * 4));
                    } else {
                        action = "club_walk";
                        column = (int)(mob.time * 11) % 6;
                    }
                }
                default -> {
                    if (mob.isHurtAnimating()) {
                        action = "club_hurt";
                        column = Math.min(3, (int)(mob.hurtProgress() * 4));
                    } else {
                        action = "club_idle";
                        column = (int)(mob.time * 5) % 4;
                    }
                }
            }
        }
        Image sheet = sheets.computeIfAbsent("/art/enemies/Orc7/With_shadow/orc7_" + action + "_with_shadow.png",
                this::loadSheet);
        column = Math.clamp(column, 0, (int)sheet.getWidth() / 64 - 1);
        view.setImage(sheet);
        view.setViewport(new Rectangle2D(64 * column, 64 * mob.row(), 64, 64));
    }

    private void drawMole(ImageView view, GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        switch (mob.action) {
            case MOLE_DIVE -> {
                action = "dive";
                column = Math.min(3, (int) (mob.time / GrassEnemy.MOLE_DIVE_SECONDS * 4));
            }
            case MOLE_TUNNEL -> {
                action = "tunnel";
                column = (int) (mob.time * 12) % 4;
            }
            case MOLE_WARN -> {
                action = "warn";
                column = Math.min(3, (int) (mob.time / GrassEnemy.MOLE_WARN_SECONDS * 4));
            }
            case MOLE_POP -> {
                action = "pop";
                column = Math.min(5, (int) (mob.time / GrassEnemy.MOLE_POP_SECONDS * 6));
            }
            case WALK -> {
                action = "walk";
                column = (int) (mob.time * 10) % 6;
            }
            case WINDUP -> {
                action = "attack";
                column = Math.min(3, (int) (mob.time / mob.attackWindup(false) * 4));
            }
            case RECOVER -> {
                action = "attack";
                column = Math.min(7, 4 + (int) (mob.time / .16 * 4));
            }
            default -> {
                action = "idle";
                column = (int) (mob.time * 5) % 4;
            }
        }
        String path = "/art/enemies/Mole1/With_shadow/mole1_" + action + "_with_shadow.png";
        Image sheet = sheets.computeIfAbsent(path, this::loadSheet);
        view.setImage(sheet);
        column = Math.min(column, (int) sheet.getWidth() / 64 - 1);
        view.setViewport(new Rectangle2D(64 * column, 64 * mob.row(), 64, 64));
    }
    void hitFlash(ImageView view,double strength) {
        double amount=Math.clamp(strength,0,1);
        var flash=hitFlashes.computeIfAbsent(view,key->new javafx.scene.effect.ColorAdjust());
        flash.setSaturation(-amount);
        flash.setBrightness(amount);
        view.setEffect(flash);
    }
    void clearHitFlash(ImageView view) {
        var flash=hitFlashes.remove(view);
        if (view.getEffect()==flash) view.setEffect(null);
    }
    boolean death(ImageView view,GrassEnemy mob,double age) {
        if (mob.isThornCannon() || mob.isScavenger() || mob.isBoar() || mob.isShieldOrc() || mob.isMoleGoblin()) {
            String path = mob.isThornCannon()
                    ? "/art/enemies/Plant6/With_shadow/plant6_death_with_shadow.png"
                    : mob.isScavenger()
                    ? "/art/enemies/Slime4/With_shadow/slime4_death_with_shadow.png"
                    : mob.isMoleGoblin()
                    ? "/art/enemies/Mole1/With_shadow/mole1_death_with_shadow.png"
                    : mob.isBoar() ? "/art/enemies/Orc6/With_shadow/orc6_death_with_shadow.png"
                    : "/art/enemies/Orc7/With_shadow/orc7_" + (mob.shieldIntact() ? "death" : "club_death") + "_with_shadow.png";
            Image sheet = sheets.computeIfAbsent(path, this::loadSheet);
            view.setImage(sheet);
            view.setRotate(0);
            int last = (int) sheet.getWidth() / 64 - 1;
            int col = Math.min(last, (int) (age * 14));
            view.setViewport(new Rectangle2D(64 * col, 64 * mob.row(), 64, 64));
            if ((int) (age * 14) < last) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if(mob.vineElite) {
            double progress=Math.clamp(age/.58,0,1);
            buriedVineFrame(view,mob,progress);
            if(progress<1) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if(mob.supportElite) {
            double progress=Math.clamp(age/.58,0,1);
            buriedSupportFrame(view,mob,progress);
            if(progress<1) return false;
            view.setEffect(SUPPORT_CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if(mob.vortexElite) {
            double progress=Math.clamp(age/.58,0,1);
            buriedVortexFrame(view,mob,progress);
            if(progress<1) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if (mob.thunderElite) {
            double progress=Math.clamp(age/.5,0,1);
            buriedThunderFrame(view,mob,progress);
            if(progress<1) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if (mob.twinElite || mob.bombElite) {
            if (mob.twinElite) twinFrame(view,mob,"death",(int)(age*14));
            else bombOrcFrame(view,mob,"death",(int)(age*14));
            if ((int)(age*14)<7) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        if (mob.elite) {
            frame(view,mob,"Death",(int)(age*14));
            if ((int)(age*14)<7) return false;
            view.setEffect(CORPSE_TINT);
            view.setOpacity(.78);
            view.setCache(true);
            return true;
        }
        frame(view,mob,"Death",(int)(age*14));
        if ((int)(age*14)<(int)view.getImage().getWidth()/64-1) return false;
        // Tint only after the last source frame has landed; this sprite remains on the ground.
        view.setEffect(CORPSE_TINT);
        view.setOpacity(.78);
        view.setCache(true);
        return true;
    }
    private void drawElite(ImageView view,GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        switch (mob.action) {
            case WALK -> { action="Walk"; column=(int)(mob.time*11)%6; }
            case WINDUP -> {
                action="Attack";
                column=Math.min(3,(int)(mob.time/mob.attackWindup(mob.rangedAttack())*4));
            }
            case BETWEEN_SLASHES -> {
                action="Attack";
                column=switch (Math.min(3,(int)(4*mob.time/GrassEnemy.DOUBLE_SLASH_GAP))) {
                    case 0 -> 3; case 1 -> 4; case 2 -> 1; default -> 2;
                };
            }
            case RECOVER -> {
                action="Attack";
                double recovery=mob.rangedAttack()?.28:.13;
                column=Math.min(7,4+(int)(mob.time/recovery*4));
            }
            default -> { action="Idle"; column=(int)(mob.time*5)%4; }
        }
        frame(view,mob,action,column);
    }
    private void drawThunder(ImageView view,GrassEnemy mob) {
        String action;
        int column;
        switch (mob.action) {
            case WALK -> { action="walk"; column=(int)(mob.time*8)%6; }
            case WINDUP -> {
                action="cast_ring";
                column=Math.min(7,(int)(mob.time/mob.attackWindup(mob.rangedAttack())*8));
            }
            case RECOVER -> { action="attack"; column=4+(int)(mob.time/.32*4); }
            default -> { action="idle"; column=(int)(mob.time*5)%4; }
        }
        thunderFrame(view,mob,action,column);
    }
    private void drawTwin(ImageView view,GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        switch (mob.action) {
            case DOWNED -> { action="downed"; column=(int)(mob.time*7)%4; }
            case REVIVE -> {
                action="revive";
                column=Math.min(5,(int)(mob.time/GrassEnemy.TWIN_REVIVE_ANIM_SECONDS*6));
            }
            case WALK -> { action="walk"; column=(int)(mob.time*11)%6; }
            case WINDUP -> {
                action="attack";
                column=Math.min(3,(int)(mob.time/mob.attackWindup(mob.rangedAttack())*4));
            }
            case RECOVER -> {
                action="attack";
                double recovery=mob.rangedAttack()?.28:GrassEnemy.TWIN_RECOVERY;
                column=Math.min(7,4+(int)(mob.time/recovery*4));
            }
            default -> { action="idle"; column=(int)(mob.time*5)%4; }
        }
        twinFrame(view,mob,action,column);
    }
    private void twinFrame(ImageView view,GrassEnemy mob,String action,int column) {
        String stem=mob.isTwinAzure()?"twin1b":"twin1a";
        String path="/art/enemies/Twin1/With_shadow/"+stem+"_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)sheet.getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void drawBombOrc(ImageView view,GrassEnemy mob) {
        view.setRotate(0);
        String action;
        int column;
        if (mob.isFuseLit()) {
            action = "fuse_run";
            double fps = 13 + 9 * mob.fuseProgress();
            column = (int)(mob.time * fps) % 8;
        } else {
            switch (mob.action) {
                case WALK -> { action="walk"; column=(int)(mob.time*10)%6; }
                case WINDUP -> {
                    action="throw";
                    column=Math.min(2,(int)(mob.time/mob.attackWindup(true)*3));
                }
                case RECOVER -> {
                    action="throw";
                    column=Math.min(7,3+(int)(mob.time/GrassEnemy.BOMB_ORC_RECOVERY*5));
                }
                default -> { action="idle"; column=(int)(mob.time*5)%4; }
            }
        }
        bombOrcFrame(view,mob,action,column);
    }
    private void drawVine(ImageView view,GrassEnemy mob) {
        String action;
        int column;
        switch(mob.action) {
            case WALK -> {action="walk";column=(int)(mob.time*11)%6;}
            case WINDUP -> {
                action=mob.rangedAttack()?"attack":"bind";
                column=Math.min(7,(int)(mob.time/mob.attackWindup(mob.rangedAttack())*8));
            }
            case RECOVER -> {
                action=mob.rangedAttack()?"attack":"bind";
                column=Math.min(7,4+(int)(mob.time/GrassEnemy.CASTER_RECOVERY*4));
            }
            default -> {action="idle";column=(int)(mob.time*5)%4;}
        }
        vineFrame(view,mob,action,column);
    }
    private void drawSupport(ImageView view,GrassEnemy mob) {
        String action;
        int column;
        if(mob.isSupportingAllies()) {
            action="buff";
            column=(int)(mob.time*12)%8;
        } else if(mob.action==GrassEnemy.Action.WALK) {
            action="walk";
            column=(int)(mob.time*11)%6;
        } else {
            action="idle";
            column=(int)(mob.time*5)%4;
        }
        frameSupport(view,mob,action,column);
    }
    private void drawVortex(ImageView view,GrassEnemy mob) {
        String action;
        int column;
        switch(mob.action) {
            case WALK -> { action="walk"; column=(int)(mob.time*11)%6; }
            case WINDUP -> {
                action="cast";
                column=Math.min(4,(int)(mob.time/mob.attackWindup(true)*5));
            }
            case RECOVER -> {
                action="cast";
                column=Math.min(7,4+(int)(mob.time/GrassEnemy.CASTER_RECOVERY*4));
            }
            default -> { action="idle"; column=(int)(mob.time*5)%4; }
        }
        frameVortex(view,mob,action,column);
    }
    private static final javafx.scene.effect.ColorAdjust CORPSE_TINT =
            new javafx.scene.effect.ColorAdjust(0,-1,-.13,-.08);
    private static final javafx.scene.effect.ColorAdjust SUPPORT_CORPSE_TINT =
            new javafx.scene.effect.ColorAdjust(0,-1,-.34,-.08);

    private void frame(ImageView view,GrassEnemy mob,String action,int column) {
        String stem=mob.elite?"orc4":mob.kind.sheet;
        // The Orc sheets use lower-case action names.  Plant sheets use a
        // capitalized action name for regular ranged enemies, so keep the
        // naming rule explicit instead of relying on the platform's path
        // case-sensitivity.  The packaged game loads resources from a JAR,
        // where the old elite names (orc4_Walk, orc4_Attack, ...) do not
        // resolve even though a Windows classes directory may hide the bug.
        String actionFile = mob.elite || !mob.kind.ranged()
                ? action.toLowerCase(java.util.Locale.ROOT)
                : action;
        String file=stem+"_"+actionFile+"_with_shadow.png";
        String folder=mob.elite?"Orc4":mob.kind.ranged()?stem:"Orc"+stem.charAt(3);
        String path="/art/enemies/"+folder+"/With_shadow/"+file;
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(mob.elite ? gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline) : sheet);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void thunderFrame(ImageView view,GrassEnemy mob,String action,int column) {
        String path="/art/enemies/Orc5/With_shadow/orc5_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void bombOrcFrame(ImageView view,GrassEnemy mob,String action,int column) {
        String path="/art/enemies/Orc8/With_shadow/orc8_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void buriedThunderFrame(ImageView view,GrassEnemy mob,double progress) {
        String path="/art/enemies/Orc5/With_shadow/orc5_idle_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        double visibleHeight=64-40*progress;
        if(progress>=1) view.setImage(hats.computeIfAbsent(sheet,EnemyArt::magicHatOnly));
        else view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        double scale=view.getFitWidth()/64;
        view.setViewport(new Rectangle2D(0,64*mob.row(),64,progress>=1?24:visibleHeight));
        view.setFitWidth(64*scale);
        view.setFitHeight(visibleHeight*scale);
        view.setX(-32*scale);
        view.setY(-44*scale);
        view.setTranslateY(30*progress);
        view.setRotate(0);
    }

    private void vineFrame(ImageView view,GrassEnemy mob,String action,int column) {
        String path="/art/enemies/Plant4/With_shadow/plant4_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void frameSupport(ImageView view,GrassEnemy mob,String action,int column) {
        String path="/art/enemies/Plant5/With_shadow/plant5_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void frameVortex(ImageView view,GrassEnemy mob,String action,int column) {
        String path="/art/enemies/Plant7/With_shadow/plant7_"+action+"_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        view.setImage(gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setRotate(0);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    private void buriedVortexFrame(ImageView view,GrassEnemy mob,double progress) {
        String path="/art/enemies/Plant7/With_shadow/plant7_idle_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        int row=mob.row();
        int crownHeight=new int[]{28,25,28,28}[row];
        double visibleHeight=62-(62-crownHeight)*progress;
        view.setImage(progress>=1
                ? vortexCrowns.computeIfAbsent(sheet,EnemyArt::vortexCrownOnly)
                : gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setViewport(new Rectangle2D(0,64*row,64,visibleHeight));
        double scale=view.getFitWidth()/64;
        view.setFitWidth(64*scale);
        view.setFitHeight(visibleHeight*scale);
        view.setX(-32*scale);
        view.setY(-visibleHeight*scale);
        view.setRotate(0);
    }

    private static Image vortexCrownOnly(Image sheet) {
        var result=new WritableImage(64,(int)sheet.getHeight());
        var source=sheet.getPixelReader();
        var output=result.getPixelWriter();
        int[] heights={28,25,28,28};
        for(int row=0;row<4;row++) {
            for(int y=0;y<heights[row];y++) {
                for(int x=0;x<64;x++) {
                    int argb=source.getArgb(x,64*row+y);
                    int red=(argb>>>16)&255, green=(argb>>>8)&255, blue=argb&255;
                    boolean foliage=green>red*1.04 && green>blue*1.05;
                    if((argb>>>24)>=192 && !foliage) output.setArgb(x,64*row+y,argb);
                }
            }
        }
        return eliteOutline(result);
    }

    private void buriedSupportFrame(ImageView view,GrassEnemy mob,double progress) {
        String path="/art/enemies/Plant5/With_shadow/plant5_idle_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        int row=mob.row();
        int exposedHeight=14;
        double visibleHeight=62-(62-exposedHeight)*progress;
        view.setImage(progress>=1
                ? halfFlowerCrowns.computeIfAbsent(sheet,EnemyArt::halfFlowerCrownOnly)
                : gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setViewport(new Rectangle2D(0,64*row,64,visibleHeight));
        double scale=view.getFitWidth()/64;
        view.setFitWidth(64*scale);
        view.setFitHeight(visibleHeight*scale);
        view.setX(-32*scale);
        view.setY(-visibleHeight*scale);
        view.setRotate(0);
    }

    private static Image halfFlowerCrownOnly(Image sheet) {
        var result=new WritableImage((int)sheet.getWidth(),(int)sheet.getHeight());
        var source=sheet.getPixelReader();
        var output=result.getPixelWriter();
        for(int row=0;row<4;row++) {
            for(int y=0;y<14;y++) {
                for(int x=0;x<64;x++) {
                    int argb=source.getArgb(x,64*row+y);
                    int red=(argb>>>16)&255, green=(argb>>>8)&255, blue=argb&255;
                    boolean foliage=green>red*1.04 && green>blue*1.05;
                    if((argb>>>24)>=192 && !foliage) output.setArgb(x,64*row+y,argb);
                }
            }
        }
        return eliteOutline(result);
    }

    private void buriedVineFrame(ImageView view,GrassEnemy mob,double progress) {
        String path="/art/enemies/Plant4/With_shadow/plant4_idle_with_shadow.png";
        Image sheet=sheets.computeIfAbsent(path,this::loadSheet);
        int row=mob.row();
        int flowerHeight=new int[]{27,24,27,26}[row];
        double visibleHeight=64-(64-flowerHeight)*progress;
        view.setImage(progress>=1
                ? flowers.computeIfAbsent(sheet,EnemyArt::flowerHeadsOnly)
                : gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline));
        view.setViewport(new Rectangle2D(0,64*row,64,visibleHeight));
        double scale=view.getFitWidth()/64;
        view.setFitWidth(64*scale);
        view.setFitHeight(visibleHeight*scale);
        view.setX(-32*scale);
        view.setY((-62+64-visibleHeight)*scale);
        view.setRotate(0);
    }

    private static Image flowerHeadsOnly(Image sheet) {
        var petals=new WritableImage(64,(int)sheet.getHeight());
        var source=sheet.getPixelReader();
        var output=petals.getPixelWriter();
        int[] flowerHeights={27,24,27,26};
        for(int row=0;row<4;row++) {
            boolean[] eligible=new boolean[64*flowerHeights[row]];
            boolean[] visited=new boolean[eligible.length];
            for(int y=0;y<flowerHeights[row];y++) for(int x=0;x<64;x++) {
                int argb=source.getArgb(x,64*row+y);
                int red=(argb>>>16)&255, green=(argb>>>8)&255, blue=argb&255;
                eligible[y*64+x]=(argb>>>24)>=192 && !(green>red*1.04 && green>blue*1.05);
            }
            int[] largest=new int[eligible.length];
            int largestSize=0;
            var pending=new ArrayDeque<Integer>();
            for(int index=0;index<eligible.length;index++) {
                if(!eligible[index] || visited[index]) continue;
                int[] component=new int[eligible.length];
                int size=0;
                visited[index]=true;
                pending.add(index);
                while(!pending.isEmpty()) {
                    int current=pending.removeFirst();
                    component[size++]=current;
                    int x=current%64, y=current/64;
                    for(int dy=-1;dy<=1;dy++) for(int dx=-1;dx<=1;dx++) {
                        int nextX=x+dx, nextY=y+dy;
                        if(nextX<0 || nextX>=64 || nextY<0 || nextY>=flowerHeights[row]) continue;
                        int next=nextY*64+nextX;
                        if(eligible[next] && !visited[next]) {
                            visited[next]=true;
                            pending.addLast(next);
                        }
                    }
                }
                if(size>largestSize) {
                    largestSize=size;
                    largest=Arrays.copyOf(component,size);
                }
            }
            for(int i=0;i<largestSize;i++) {
                int index=largest[i];
                int argb=source.getArgb(index%64,64*row+index/64);
                output.setArgb(index%64,64*row+index/64,argb);
            }
        }
        return eliteOutline(petals);
    }

    private static Image magicHatOnly(Image sheet) {
        int width=(int)sheet.getWidth(), height=(int)sheet.getHeight();
        var source=sheet.getPixelReader();
        var hat=new WritableImage(source,width,height);
        var pixels=hat.getPixelWriter();
        for(int y=0;y<height;y++) for(int x=0;x<width;x++) {
            int argb=source.getArgb(x,y);
            int red=(argb>>>16)&255, green=(argb>>>8)&255, blue=argb&255;
            if(y%64>=24 || (argb>>>24)==0 || blue<=red || blue<=green)
                pixels.setArgb(x,y,0);
        }
        return eliteOutline(hat);
    }

    /** Outline opaque body pixels only. Translucent ground shadows keep their source colors. */
    private static Image eliteOutline(Image sheet) {
        int w=(int)sheet.getWidth(), h=(int)sheet.getHeight();
        var pixels=sheet.getPixelReader();
        var result=new WritableImage(pixels,w,h);
        var out=result.getPixelWriter();
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            if((pixels.getArgb(x,y)>>>24)>=192) continue;
            boolean upper = (y%64!=63 && (pixels.getArgb(x,y+1)>>>24)>=192)
                    || (x%64!=63 && (pixels.getArgb(x+1,y)>>>24)>=192);
            boolean lower = (y%64!=0 && (pixels.getArgb(x,y-1)>>>24)>=192)
                    || (x%64!=0 && (pixels.getArgb(x-1,y)>>>24)>=192);
            if(upper || lower) out.setArgb(x,y,upper ? 0xffffdf85 : 0xffb67841);
        }
        return result;
    }
}
