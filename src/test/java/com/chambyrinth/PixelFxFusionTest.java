package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class PixelFxFusionTest {
    @BeforeAll static void toolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    @Test void originalAndFusionStripsLoadAtNativeDimensions() {
        String[] legacy = {
                "critters/butterfly", "fire/crate-burst", "fire/flame-pillar",
                "ice/frost-nova", "impacts/bullet-impact", "impacts/crit-hit",
                "impacts/hit-spark", "impacts/parry", "impacts/wood-crate-break",
                "lightning/zap-hit", "melee/sword-slash", "nature/acid-splash",
                "nature/crate-acid-pool", "nature/garden-mist", "nature/earth-spike",
                "nature/spore-burst", "nature/vine-whip", "pickups/chest-open",
                "pickups/coin-spin", "pickups/collect-burst", "projectiles/bullet-tracer",
                "projectiles/muzzle-pistol", "projectiles/muzzle-shotgun", "projectiles/muzzle-pistol-residue",
                "projectiles/muzzle-shotgun-residue", "spawn/coin-drop", "spawn/summon-rise",
                "status/poisoned", "status/slowed", "ui/coin-collect",
                "ui/combo-counter", "ui/crit-number", "ui/heart-lost"
        };
        String[] fusion = {
                "impacts/heavy-landing", "water/splash", "water/ripples",
                "arcane/time-stop", "holy/divine-shield", "fire/fire-ring",
                "impacts/blunt-hit", "melee/spin-slash", "melee/heavy-cleave",
                "lightning/lightning-strike", "lightning/thunderclap", "nature/root-snare",
                "explosions/implosion", "explosions/plasma-explosion", "status/stunned",
                "holy/blessing", "ui/confetti"
        };
        var flames = new javafx.scene.image.Image(getClass().getResource(
                "/art/pixelfx/fire/slime-ring-flames.png").toExternalForm());
        assertEquals(240,flames.getWidth());
        assertEquals(104,flames.getHeight());
        for (int y=0; y<104; y+=26) for (int x=0; x<240; x+=20)
            assertTrue(visible(flames,new javafx.geometry.Rectangle2D(x,y,20,26)),"slime flames");
        PixelFxLayer.prewarmAll();
        assertEquals(50, PixelFxLayer.totalStripCount());
        assertEquals(50, PixelFxLayer.cachedStripCount());
        for (var ids : new String[][]{legacy, fusion}) for (String id : ids) {
            var strip = PixelFxLayer.strip(id);
            assertTrue(strip.frames().length > 0, id);
            for (var frame : strip.frames()) {
                assertTrue(frame.getWidth() > 0 && frame.getMaxX() <= strip.image().getWidth(), id);
                assertTrue(frame.getHeight() > 0 && frame.getMaxY() <= strip.image().getHeight(), id);
                assertTrue(visible(strip.image(),frame), () -> id+" blank frame at "+frame);
            }
        }
    }

    private static boolean visible(javafx.scene.image.Image image,javafx.geometry.Rectangle2D frame) {
        var pixels = image.getPixelReader();
        for (int y=(int)frame.getMinY(); y<frame.getMaxY(); y++)
            for (int x=(int)frame.getMinX(); x<frame.getMaxX(); x++)
                if ((pixels.getArgb(x,y) >>> 24) != 0) return true;
        return false;
    }

    @Test void flippedAndNormalPivotsStayFixedAndSlidersApplyLive() throws Exception {
        var prefs = Preferences.userRoot().node("com/chambyrinth/test/"+UUID.randomUUID());
        try {
            var options = new VisualOptions(prefs);
            options.set(VisualOptions.Channel.FLASH,.5);
            options.set(VisualOptions.Channel.PARTICLES,.4);
            var world = new Group();
            var hud = new Pane();
            var layer = new PixelFxLayer(world,hud);
            layer.visuals(options);
            layer.play("water/splash",10,20,110,.55,0,.85);
            layer.playHud("ui/confetti",40,50,220,1.3,.85);
            assertEquals(.425,world.getChildren().getFirst().getOpacity(),1e-8);
            assertEquals(.34,hud.getChildren().getFirst().getOpacity(),1e-8);
            for (boolean flip : new boolean[]{false,true}) {
                layer.playAtOrigin("melee/heavy-cleave",81.5,36,.5,.32,.8,flip);
                var view = (ImageView) world.getChildren().getLast();
                var origin = view.localToParent(68*.5,96*.5);
                assertEquals(81.5,origin.getX(),1e-6);
                assertEquals(36,origin.getY(),1e-6);
                assertEquals(flip ? -1 : 1,view.getScaleX());
                assertEquals(.4,view.getOpacity(),1e-8);
            }
            options.set(VisualOptions.Channel.FLASH,0);
            assertEquals(0,world.getChildren().getLast().getOpacity());
            options.set(VisualOptions.Channel.FLASH,1);
            options.set(VisualOptions.Channel.PARTICLES,0);
            assertEquals(0,hud.getChildren().getFirst().getOpacity());
            assertEquals(.8,world.getChildren().getLast().getOpacity(),1e-8);
            options.set(VisualOptions.Channel.FLASH,0);
            for (String id : new String[]{"status/stunned","nature/root-snare","holy/divine-shield","fire/fire-ring"}) {
                layer.play(id,0,0,48,.4,0);
                assertEquals(.35,world.getChildren().getLast().getOpacity(),1e-8);
            }
            layer.playHud("holy/blessing",0,0,72,1);
            assertEquals(0,hud.getChildren().getLast().getOpacity());
            options.set(VisualOptions.Channel.PARTICLES,1);
            assertEquals(1,hud.getChildren().getLast().getOpacity());
            layer.update(2);
            assertTrue(hud.getChildren().isEmpty() && world.getChildren().isEmpty());
        } finally { prefs.removeNode(); }
    }

    @Test void mixedBurstsRespectSharedLimitAndFollowEndsImmediately() {
        var world = new Group();
        var hud = new Pane();
        var layer = new PixelFxLayer(world,hud);
        for (int i=0;i<60;i++) {
            layer.playAtOrigin("nature/root-snare",10,20,.5,.3,.88,false);
            layer.playHud("pickups/collect-burst",10,20,50,.3,.8);
            layer.playRing(10,20,42,.3);
            assertTrue(world.getChildren().size()+hud.getChildren().size() <= 48);
        }
        layer.update(.4);
        layer.follow("holy/divine-shield",true,20,30,62,.62);
        var shield = world.getChildren().getFirst();
        for (int i=0; i<60; i++) layer.play("water/splash",0,0,50,.3);
        for (double bad : new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY}) {
            layer.follow("status/stunned",true,0,0,bad,.9);
            layer.follow("holy/divine-shield",true,0,0,bad,.62);
        }
        assertEquals(48,world.getChildren().size());
        assertEquals(-11,shield.getTranslateX(),1e-6);
        layer.update(3);
        assertSame(shield,world.getChildren().getFirst());
        layer.follow("holy/divine-shield",true,40,30,62,.62);
        assertEquals(1,world.getChildren().size());
        assertEquals(9,world.getChildren().getFirst().getTranslateX(),1e-6);
        layer.follow("holy/divine-shield",false,40,30,62,.62);
        assertTrue(world.getChildren().isEmpty() && hud.getChildren().isEmpty());
    }

    @Test void slotClockLeavesCombatFrozenAndDashUsesTheDamageRadius() {
        var shots = new ShotField(java.util.List.of());
        shots.fireBurst(new javafx.geometry.Point2D(25,30),48,6,null);
        var ring = (ImageView) shots.cueLayer.getChildren().getFirst();
        var first = ring.getViewport();
        assertSame(PixelFxLayer.strip("fire/fire-ring").image(),ring.getImage());
        assertEquals(48,ring.getFitWidth()*92/224,1e-6);
        var slot = new BattleSlot(new java.util.Random(2));
        shots.useBattleSlot(slot);
        slot.fillForPractice();
        assertTrue(slot.start());
        shots.slotCues.play("arcane/time-stop",25,20,96,.75,0,.75);
        shots.advanceSlot(.8);
        assertEquals(1,shots.cueLayer.getChildren().size());
        assertNotNull(shots.advanceSlot(.2));
        assertTrue(slot.spinning() && slot.showingResult());
        shots.slotCues.play("lightning/thunderclap",25,20,136,.48,0,.8);
        shots.slotCues.playRing(25,20,72,.48);
        var burst = (ImageView) shots.cueLayer.getChildren().get(1);
        var circle = shots.cueLayer.getChildren().getLast();
        shots.advanceSlot(.24);
        assertNotEquals(PixelFxLayer.strip("lightning/thunderclap").frames()[0],burst.getViewport());
        assertEquals(.5,circle.getOpacity(),1e-8);
        shots.advanceSlot(.25);
        assertTrue(slot.spinning());
        assertEquals(1,shots.cueLayer.getChildren().size());
        assertSame(first,ring.getViewport());
        shots.cues.update(.55);
        assertTrue(shots.cueLayer.getChildren().isEmpty());
    }

    private static int prizePixels(WorkshopSlotView view) {
        var canvas = new javafx.scene.canvas.Canvas(WorkshopSlotView.WIDTH,200);
        view.drawPrizeCues(canvas.getGraphicsContext2D());
        var params = new javafx.scene.SnapshotParameters();
        params.setFill(javafx.scene.paint.Color.TRANSPARENT);
        var pixels = canvas.snapshot(params,null).getPixelReader();
        int count = 0;
        for (int y=0; y<200; y++) for (int x=0; x<WorkshopSlotView.WIDTH; x++)
            if ((pixels.getArgb(x,y) >>> 24) != 0) count++;
        return count;
    }

    @Test void workshopCelebrationsUseParticlesAndExpireOrStop() throws Exception {
        var task = new java.util.concurrent.FutureTask<Void>(() -> {
            var prefs = Preferences.userRoot().node("com/chambyrinth/test/"+UUID.randomUUID());
            try {
                var options = new VisualOptions(prefs);
                options.set(VisualOptions.Channel.FLASH,0);
                int[][] boards = {{0,0,0,1,2,3,4,4,4},{0,0,0,1,1,1,2,2,2},new int[9]};
                double[] times = {.32,.42,1.3};
                for (int i=0; i<boards.length; i++) {
                    var view = new WorkshopSlotView(new SlotMachine(null,true,42),options,"System");
                    try {
                        var lines = java.util.stream.IntStream.range(0,new int[]{2,3,8}[i]).boxed().toList();
                        view.startReveal(new int[9],boards[i],lines,()->{});
                        assertEquals(0,prizePixels(view));
                        view.advance(1.2);
                        view.advance(times[i]*.25);
                        options.set(VisualOptions.Channel.PARTICLES,1);
                        assertTrue(prizePixels(view)>0,"board "+i);
                        options.set(VisualOptions.Channel.PARTICLES,0);
                        assertEquals(0,prizePixels(view));
                        options.set(VisualOptions.Channel.PARTICLES,1);
                        view.advance(times[i]*.76);
                        assertEquals(0,prizePixels(view));
                        view.startReveal(new int[9],boards[i],lines,()->{});
                        view.advance(1.2);
                        view.advance(times[i]*.25);
                        assertTrue(prizePixels(view)>0);
                    } finally { view.stop(); }
                    assertEquals(0,prizePixels(view));
                }
            } finally { prefs.removeNode(); }
            return null;
        });
        Platform.runLater(task);
        task.get(15,java.util.concurrent.TimeUnit.SECONDS);
    }

    @Test void allSwitchSkillsHaveCompactPlayableCuesWithPerfectBonus() {
        assertEquals(16,SwitchCombo.Skill.values().length);
        for (var skill : SwitchCombo.Skill.values()) {
            var cue = SwitchComboFx.cue(skill);
            assertTrue(cue.width() >= 44 && cue.width() <= 112);
            assertTrue(cue.seconds() >= .22 && cue.seconds() <= .38);
            var group = new Group();
            var layer = new PixelFxLayer(group);
            for (boolean perfect : new boolean[]{false,true}) {
                SwitchComboFx.play(layer,new SwitchCombo.Move(skill,perfect,null,false),javafx.geometry.Point2D.ZERO,0);
                var view = (ImageView) group.getChildren().getFirst();
                assertSame(PixelFxLayer.strip(cue.id()).image(),view.getImage());
                assertEquals(perfect,view.getOpacity() > cue.opacity());
                assertTrue(view.getOpacity() >= .75 && view.getOpacity() <= .90);
                layer.update(.39);
                assertTrue(group.getChildren().isEmpty());
            }
        }
    }
}
