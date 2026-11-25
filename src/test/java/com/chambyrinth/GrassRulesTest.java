package com.chambyrinth;

import com.chambyrinth.map.*;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GrassRulesTest {
    @Test void millstoneClearsDiagonalFeetAndStopsDirectApproaches() {
        var stone = MeadowStudyRoom.propFootprint(MeadowStudyLayout.Kind.STONE, Point2D.ZERO, 42);
        assertTrue(stone.stream().noneMatch(ChambyrinthApp.playerFootprint(-23,-12)::overlaps));
        assertTrue(stone.stream().noneMatch(ChambyrinthApp.playerFootprint(23,-12)::overlaps));
        assertTrue(stone.stream().noneMatch(ChambyrinthApp.playerFootprint(23,15)::overlaps));
        assertTrue(stone.stream().anyMatch(ChambyrinthApp.playerFootprint(-23,3)::overlaps));
        assertTrue(stone.stream().anyMatch(ChambyrinthApp.playerFootprint(0,19)::overlaps));
        assertTrue(stone.stream().anyMatch(ChambyrinthApp.playerFootprint(0,-11)::overlaps));
    }

    @Test void axeSpinLoopsAtNativeScaleAroundOnePivot() {
        var sprite=new ThrownAxeSprite();
        var image=sprite.getImage();
        assertEquals(320,image.getWidth());
        assertEquals(20,image.getHeight());
        for(int frame=0;frame<16;frame++) {
            assertEquals(frame*20,sprite.getViewport().getMinX());
            assertEquals(0,sprite.getBoundsInLocal().getCenterX());
            assertEquals(0,sprite.getBoundsInLocal().getCenterY());
            assertEquals(20,sprite.getBoundsInLocal().getWidth());
            boolean gold=false, body=false;
            for(int x=frame*20;x<(frame+1)*20;x++) for(int y=0;y<20;y++) {
                int argb=image.getPixelReader().getArgb(x,y);
                gold|=argb==0xffffdf85;
                body|=argb==0xff4a3f2c;
            }
            assertTrue(gold && body);
            sprite.advance(.5/16);
        }
        assertEquals(0,sprite.getViewport().getMinX());
    }

    @Test void shieldAbsorbsOverflowAndRegeneratesOnlyAfterDelay() {
        var player=new PlayerVitals();
        assertTrue(player.hit(4)); assertEquals(2,player.shield); assertEquals(6,player.health);
        assertFalse(player.hit(2));
        player.update(.51,false); player.hit(3); assertEquals(5,player.health); assertEquals(0,player.shield);
        player.update(5.99,false); assertEquals(0,player.shield);
        player.update(.01,false); assertEquals(1,player.shield);
        player.update(10,false); assertEquals(6,player.shield);
    }
    @Test void eachEnemyAndEliteHasSpecifiedHealthAndDamage() {
        for (var k:EnemyKind.values()) {
            assertEquals(3,k.hp(false)/WeaponState.Profile.PISTOL.damage);
            assertEquals(2*k.hp(false),k.hp(true)); assertEquals(2*k.damage(false),k.damage(true));
        }
        assertEquals(2,GrassBattle.coins(false,.05)); assertEquals(4,GrassBattle.energy(.4999));
        assertEquals(2,GrassBattle.coins(true,.99)); assertEquals(0,GrassBattle.energy(.50));
    }
    @Test void poisonTrapDealsOneDamageEachSecondForThreeSeconds() {
        var player=new PlayerVitals();
        assertTrue(player.applyPoison());
        player.update(1,false);
        assertEquals(5,player.shield);
        assertEquals(2,player.poison,1e-9);
        player.update(1,false);
        assertEquals(4,player.shield);
        assertEquals(1,player.poison,1e-9);
        player.update(1,false);
        assertEquals(3,player.shield);
        assertEquals(-1,player.poison);
    }
    @Test void poisonDoesNotStackOrExtendWhenTheTrapIsTouchedAgain() {
        var player=new PlayerVitals();
        assertTrue(player.applyPoison());
        player.update(.5,false);
        assertFalse(player.applyPoison());
        assertEquals(2.5,player.poison,1e-9);
        player.update(.5,false);
        assertEquals(5,player.shield);
    }
    @Test void poisonSettlesAllDueTicksAcrossDifferentFrameLengths() {
        for (int frames : List.of(1, 60, 180)) {
            var player=new PlayerVitals();
            player.shield=1;
            player.applyPoison();
            for(int i=0;i<frames;i++) player.update(3.0/frames,false);
            assertEquals(0,player.shield);
            assertEquals(4,player.health);
            assertTrue(player.applyPoison());
        }
    }
    @Test void clearingPoisonCancelsATickDeferredByARecentHit() {
        var player=new PlayerVitals();
        player.applyPoison();
        player.update(.9,false);
        assertTrue(player.hit(1));
        player.update(.2,false);
        assertEquals(5,player.shield);
        player.clearPoison();
        player.update(3,false);
        assertEquals(5,player.shield);
    }
    @Test void onlyTheVioletBudLeavesAPoisonTrap() {
        assertTrue(EnemyKind.VIOLET_BUD.leavesPoisonTrap());
        assertFalse(EnemyKind.RED_BUD.leavesPoisonTrap());
        assertFalse(EnemyKind.BLUE_BUD.leavesPoisonTrap());
        for(var kind:List.of(EnemyKind.SCOUT,EnemyKind.AXEMAN,EnemyKind.GUARD))
            assertFalse(kind.leavesPoisonTrap());
    }
    @Test void movingRechargesAtHalfRateAndStoppingKeepsPartialProgress() {
        var player = new PlayerVitals();
        player.hit(6);
        player.update(6.99, true);
        assertEquals(0, player.shield);
        player.update(.01, true);
        assertEquals(1, player.shield);
        player.update(1, true);
        player.update(.5, false);
        assertEquals(2, player.shield);
        player.update(.9, false);
        player.hit(1);
        player.update(5.9, false);
        assertEquals(1, player.shield);
        player.update(.1, false);
        assertEquals(2, player.shield);
    }
    @Test void liveStageWeightsMatchTheTableAndFourWaveCap() {
        int[][] weights = {{80,18,2},{65,30,5},{45,45,10},{30,50,20},{20,50,30}};
        for (int stage=0; stage<weights.length; stage++) {
            var tuning = GrassBattle.STAGES.get(stage);
            int[] counts = new int[3];
            for (int i=0; i<tuning.rollBound(true); i++) counts[tuning.waves(i)-2]++;
            assertArrayEquals(weights[stage], counts);
            assertEquals(weights[stage][0] + weights[stage][1], tuning.rollBound(false));
            for (int i=0; i<tuning.rollBound(false); i++) assertTrue(tuning.waves(i)<=3);
        }
    }
    @Test void seededWavesFitAllTemplatesWithTwelveSpacedReachableSites() {
        for(int seed=0;seed<50;seed++) for(var room:new MapGenerator().generate(seed).rooms()) {
            if(room.kind()!=RoomKind.COMBAT && room.kind()!=RoomKind.ELITE) continue;
            List<SolidBounds> walls=room.template().obstacles().stream().map(o->new SolidBounds(
                    (room.centerX()+o.x())*16,(room.centerY()+o.y())*16,o.width()*16,o.height()*16)).toList();
            var grid=new ArenaGrid(room,walls);
            Point2D player=new Point2D(room.centerX()*16,room.centerY()*16);
            var sites=grid.spawnPoints(new Random(seed),player,12);
            assertEquals(sites,grid.spawnPoints(new Random(seed),player,12));
            for(int i=0;i<sites.size();i++) {
                assertTrue(grid.walkable(sites.get(i)));
                assertTrue(sites.get(i).distance(player)>=48);
                for(int j=0;j<i;j++) assertTrue(sites.get(i).distance(sites.get(j))>=32);
            }
        }
    }
    @Test void rewardOnPlayerRelocatesClearOfPlayerAndScenery() {
        for(int seed=0;seed<30;seed++) for(var room:new MapGenerator().generate(seed).rooms()) {
            var walls=room.template().obstacles().stream().map(o->new SolidBounds(
                    (room.centerX()+o.x())*16,(room.centerY()+o.y())*16,o.width()*16,o.height()*16)).toList();
            var arena=new ArenaGrid(room,walls);
            for(int cell=0;cell<arena.cells.size();cell+=37) {
                Point2D player=arena.point(arena.cells.get(cell));
                Point2D drop=arena.rewardSite(player,player);
                var chest=ArenaGrid.chestFootprint(drop.getX(),drop.getY());
                assertFalse(chest.overlaps(new SolidBounds(player.getX()-12,player.getY()-12,24,24)));
                assertTrue(walls.stream().noneMatch(chest::overlaps));
                assertTrue(arena.walkable(drop));
            }
        }
    }
    @Test void eachWaveDrawsFreshPositionsOnTheSameFloorAndReplaysFromItsSeed() {
        for (RoomShape shape : RoomShape.values()) {
            var doors = new EnumMap<DoorSide,Integer>(DoorSide.class);
            for (var side : DoorSide.values()) doors.put(side, 1);
            var template = new RoomTemplate("arena", shape, 24, shape==RoomShape.CIRCLE ? 24 : 18,
                    List.of(), new RoomTemplate.Point(0,0), List.of());
            var room = new RoomNode(0, RoomKind.COMBAT, 0, 0, template, doors);
            var grid = new ArenaGrid(room, List.of(new SolidBounds(-80,-64,32,32)));
            Point2D player = new Point2D(8,24), trap = new Point2D(56,-8);
            Set<Set<Point2D>> layouts = new HashSet<>();
            for (long seed : new long[]{654184, 21, 34}) {
                var random = new Random(seed);
                var replay = new Random(seed);
                for (int wave=1; wave<=4; wave++) {
                    var sites = grid.spawnPoints(random,player,12,trap);
                    assertEquals(sites,grid.spawnPoints(replay,player,12,trap));
                    assertTrue(layouts.add(Set.copyOf(sites)), "Different coordinates expected");
                    for (var p : sites) {
                        assertTrue(p.distance(trap)>=32 && p.distance(player)>=48);
                        assertFalse(Math.abs(p.getX())<=32 && Math.abs(p.getY())>=grid.height*8-48);
                        assertFalse(Math.abs(p.getY())<=32 && Math.abs(p.getX())>=grid.width*8-48);
                    }
                }
            }
        }
    }
    @Test void spawnCandidatesCoverAllRoomQuadrants() {
        for (RoomShape shape : RoomShape.values()) {
            var template = new RoomTemplate("arena",shape,32,shape==RoomShape.CIRCLE?32:24,
                    List.of(),new RoomTemplate.Point(0,0),List.of());
            var room = new RoomNode(0,RoomKind.COMBAT,0,0,template,new EnumMap<>(DoorSide.class));
            var grid = new ArenaGrid(room,List.of(new SolidBounds(-40,-24,24,24)));
            int[] quadrants = new int[4];
            for(int seed=0;seed<80;seed++) for(Point2D p:grid.spawnPoints(new Random(seed),null,10)) {
                int quadrant=(p.getX()<0?1:0)+(p.getY()<0?2:0);
                quadrants[quadrant]++;
            }
            for(int count:quadrants) assertTrue(count>80,"spawn choices should cover the whole room");
        }
    }
    @Test void enemyMovesDiagonallyAndPlantShotsTrackForExactlyTwoSeconds() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        var mob=new GrassEnemy(EnemyKind.SCOUT,false,new Point2D(-96,-48));
        mob.wake(new Point2D(96,48),0);
        mob.update(.2,grid,new Point2D(96,48),Point2D.ZERO,List.of());
        assertTrue(Math.abs(mob.feet.getX()+96)>1 && Math.abs(mob.feet.getY()+48)>1,
                "open-floor pursuit should use diagonal movement");
        for(var kind:List.of(EnemyKind.RED_BUD,EnemyKind.BLUE_BUD,EnemyKind.VIOLET_BUD))
            assertTrue(kind.volley()>=2 && kind.volley()<=4);
        var seed=new SeedBolt(Point2D.ZERO,new Point2D(1,0),Math.PI,1);
        seed.step(2,new Point2D(0,100),true);
        double fixedAngle=seed.angle;
        assertEquals(0,seed.homing,1e-8);
        seed.step(.2,new Point2D(0,-100),true);
        assertEquals(fixedAngle,seed.angle,1e-8);
    }
    @Test void chasingBehindCoverFollowsRememberedEntranceAndSeedsHaveLimitedTurn() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("test",RoomShape.RECTANGLE,32,24,
                List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of(new SolidBounds(-8,-48,16,96)));
        var player=new Point2D(64,8); var mob=new GrassEnemy(EnemyKind.SCOUT,false,new Point2D(-64,8));
        assertFalse(grid.sight(mob.feet,player)); mob.wake(player,0);
        boolean struck=false;
        for(int tick=0;tick<900;tick++) {
            if(mob.update(1./60,grid,player,Point2D.ZERO,List.of()) && mob.meleeConnects(grid,player)) struck=true;
            assertTrue(grid.walkable(mob.feet));
        }
        assertTrue(struck,"orc should walk around cover and strike, ended at "+mob.feet+" action="+mob.action);
        var bolt=new SeedBolt(Point2D.ZERO,new Point2D(1,0),Math.PI/2,1);
        Point2D delta=bolt.step(.1,new Point2D(0,100),true);
        assertEquals(38,delta.magnitude(),1e-8); assertEquals(Math.PI/20,bolt.angle,1e-8);
        bolt.step(.1,new Point2D(0,-100),false); assertEquals(Math.PI/20,bolt.angle,1e-8);
    }

    @Test void allMeleeClassesReachAndStrikeRepeatedlyAfterSpottingAPlayer() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var arena=new ArenaGrid(room,List.of());
        for(var kind:List.of(EnemyKind.SCOUT,EnemyKind.GUARD)) {
            var mob=new GrassEnemy(kind,false,new Point2D(-135,0));
            mob.wake(Point2D.ZERO,.12);
            int first=0, strikes=0;
            for(int tick=1;tick<=180;tick++) {
                if(mob.update(1./60,arena,Point2D.ZERO,Point2D.ZERO,List.of()) && mob.meleeConnects(arena,Point2D.ZERO)) {
                    if(strikes++==0) first=tick;
                }
            }
            assertTrue(first>0 && first<=86,kind+" first hit frame "+first);
            assertTrue(strikes>=3,kind+" actual strikes "+strikes);
        }
    }

    @Test void guardRollsOncePerAttackAndChecksEachSwingAtItsOriginalRange() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        var guard=new GrassEnemy(EnemyKind.GUARD,false,Point2D.ZERO,new Random(43));
        var expectedRolls=new Random(43);
        var target=new Point2D(37,0);
        guard.wake(target,0);
        boolean sawSingle=false, sawDouble=false;
        for (int attack=0;attack<100;attack++) {
            boolean doubleSlash=expectedRolls.nextBoolean();
            guard.update(guard.cooldown+.001,grid,target,Point2D.ZERO,List.of());
            assertEquals(GrassEnemy.Action.WINDUP,guard.action);
            assertFalse(guard.update(.24,grid,target,Point2D.ZERO,List.of()));
            assertTrue(guard.update(.011,grid,target,Point2D.ZERO,List.of()));
            assertTrue(guard.meleeConnects(grid,target));
            if (doubleSlash) {
                sawDouble=true;
                assertEquals(GrassEnemy.Action.BETWEEN_SLASHES,guard.action);
                var outside=new Point2D(43,0);
                assertFalse(guard.update(.17,grid,outside,Point2D.ZERO,List.of()));
                assertTrue(guard.update(.011,grid,outside,Point2D.ZERO,List.of()));
                assertFalse(guard.meleeConnects(grid,outside));
                assertTrue(guard.meleeConnects(grid,new Point2D(42,0)));
            } else {
                sawSingle=true;
            }
            assertEquals(GrassEnemy.Action.RECOVER,guard.action);
            assertEquals(.44,guard.cooldown);
            assertFalse(guard.update(.18,grid,target,Point2D.ZERO,List.of()));
        }
        assertTrue(sawSingle && sawDouble);
    }

    @Test void plantsUseTrackingShotsAtRangeAndMeleeAtOrcRange() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        for(var kind:List.of(EnemyKind.RED_BUD,EnemyKind.BLUE_BUD,EnemyKind.VIOLET_BUD)) {
            var ranged=new GrassEnemy(kind,false,Point2D.ZERO);
            ranged.wake(new Point2D(100,0),0);
            boolean shot=false;
            for(int tick=0;tick<180 && !shot;tick++) shot=ranged.update(1./60,grid,new Point2D(100,0),Point2D.ZERO,List.of());
            assertTrue(shot,kind+" should fire at a distant player");
            assertTrue(ranged.rangedAttack());

            var close=new GrassEnemy(kind,false,Point2D.ZERO);
            close.wake(new Point2D(45,0),0);
            boolean strike=false;
            for(int tick=0;tick<180 && !strike;tick++) strike=close.update(1./60,grid,new Point2D(45,0),Point2D.ZERO,List.of());
            assertTrue(strike,kind+" should strike a nearby player");
            assertFalse(close.rangedAttack());
            assertTrue(close.meleeConnects(grid,new Point2D(45,0)));
        }
    }

    @Test void axemanKeepsItsMeleeAndThrowsARedBudRangeAxeOutsideMelee() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        assertEquals(EnemyKind.RED_BUD.attackRange(),EnemyKind.AXEMAN.attackRange());
        assertEquals(EnemyKind.RED_BUD.damage(false),EnemyKind.AXEMAN.damage(false));
        assertEquals(EnemyKind.RED_BUD.damage(true),EnemyKind.AXEMAN.damage(true));

        var distant=new GrassEnemy(EnemyKind.AXEMAN,false,Point2D.ZERO);
        Point2D far=new Point2D(100,0);
        distant.wake(far,0);
        for(int tick=0;tick<60 && distant.action!=GrassEnemy.Action.WINDUP;tick++)
            distant.update(1./60,grid,far,Point2D.ZERO,List.of());
        assertEquals(GrassEnemy.Action.WINDUP,distant.action);
        assertTrue(distant.rangedAttack());
        assertEquals(.55,EnemyKind.AXEMAN.attackWindup(true),1e-9);
        for(int tick=0;tick<32;tick++) assertFalse(distant.update(1./60,grid,far,Point2D.ZERO,List.of()));
        assertTrue(distant.update(1./60,grid,far,Point2D.ZERO,List.of()));

        var close=new GrassEnemy(EnemyKind.AXEMAN,false,Point2D.ZERO);
        Point2D near=new Point2D(45,0);
        close.wake(near,0);
        for(int tick=0;tick<30 && close.action!=GrassEnemy.Action.WINDUP;tick++)
            close.update(1./60,grid,near,Point2D.ZERO,List.of());
        assertEquals(GrassEnemy.Action.WINDUP,close.action);
        assertFalse(close.rangedAttack());
        assertTrue(close.meleeConnects(grid,near));
        assertEquals(EnemyKind.AXEMAN.windup,EnemyKind.AXEMAN.attackWindup(false),1e-9);
    }

    @Test void thrownAxeFliesToItsRangeThenReturnsToItsOwner() {
        var axe=new AxeFlight(Point2D.ZERO,new Point2D(1,0),EnemyKind.RED_BUD.reach,1);
        assertEquals(76,axe.step(.2,Point2D.ZERO).getX(),1e-9);
        assertFalse(axe.returning);
        assertEquals(82,axe.step(.3,Point2D.ZERO).getX(),1e-9);
        assertTrue(axe.returning);
        axe.position=new Point2D(158,0);
        var returned=axe.step(.2,Point2D.ZERO);
        assertEquals(-76,returned.getX(),1e-9);
        axe.position=Point2D.ZERO;
        assertTrue(axe.caughtBy(Point2D.ZERO));
        assertEquals(EnemyKind.RED_BUD.damage(false),axe.damage);
    }

    @Test void eachPlantMeleeDealsDamageAfterItsSpecifiedWindup() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        for(var kind:List.of(EnemyKind.RED_BUD,EnemyKind.BLUE_BUD,EnemyKind.VIOLET_BUD)) {
            var plant=new GrassEnemy(kind,false,Point2D.ZERO,new Random(284_465));
            Point2D close=new Point2D(45,0);
            plant.wake(close,0);
            for(int tick=0;tick<120 && plant.action!=GrassEnemy.Action.WINDUP;tick++)
                plant.update(1./60,grid,close,Point2D.ZERO,List.of());
            assertEquals(GrassEnemy.Action.WINDUP,plant.action);
            assertFalse(plant.rangedAttack());
            assertEquals(0,plant.time,1e-9);
            double windup=kind.attackWindup(plant.rangedAttack());
            assertEquals(kind==EnemyKind.RED_BUD?.35:.30,windup,1e-9);

            boolean struck=false;
            int frames=(int)Math.round(windup*60);
            for(int tick=0;tick<frames-1;tick++) struck|=plant.update(1./60,grid,close,Point2D.ZERO,List.of());
            assertFalse(struck,kind+" must finish the full melee windup");
            assertTrue(plant.update(1./60,grid,close,Point2D.ZERO,List.of()),kind+" should strike at the specified windup");
        }
    }

    @Test void plantRangedWindupConvertsToMeleeIfPlayerClosesBeforeRelease() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        var plant=new GrassEnemy(EnemyKind.RED_BUD,false,Point2D.ZERO);
        Point2D distant=new Point2D(100,0);
        plant.wake(distant,0);
        boolean beganWindup=false;
        for(int tick=0;tick<180 && !beganWindup;tick++) {
            plant.update(1./60,grid,distant,Point2D.ZERO,List.of());
            beganWindup=plant.action==GrassEnemy.Action.WINDUP;
        }
        assertTrue(beganWindup);
        assertTrue(plant.rangedAttack());

        for(int tick=0;tick<18;tick++) plant.update(1./60,grid,distant,Point2D.ZERO,List.of());
        assertTrue(plant.time>=.29);
        Point2D close=new Point2D(45,0);
        boolean struck=plant.update(1./60,grid,close,Point2D.ZERO,List.of());
        assertFalse(struck);
        assertFalse(plant.rangedAttack());
        assertEquals(0,plant.time,1e-9,"closing into melee restarts the windup");

        for(int tick=0;tick<20;tick++) struck|=plant.update(1./60,grid,close,Point2D.ZERO,List.of());
        assertFalse(struck);
        struck=plant.update(1./60,grid,close,Point2D.ZERO,List.of());
        assertTrue(struck);
        assertTrue(plant.meleeConnects(grid,close));
    }

    @Test void plantMeleeUsesTheSameReachAndFacingRuleAsTheLongestOrcMelee() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        var plant=new GrassEnemy(EnemyKind.RED_BUD,false,Point2D.ZERO);
        var axeman=new GrassEnemy(EnemyKind.AXEMAN,false,Point2D.ZERO);
        plant.facing=axeman.facing=new Point2D(1,0);
        assertEquals(axeman.meleeConnects(grid,new Point2D(45,0)),plant.meleeConnects(grid,new Point2D(45,0)));
        assertEquals(axeman.meleeConnects(grid,new Point2D(46,0)),plant.meleeConnects(grid,new Point2D(46,0)));
        assertEquals(axeman.meleeConnects(grid,new Point2D(46.1,0)),plant.meleeConnects(grid,new Point2D(46.1,0)));
        assertEquals(axeman.meleeConnects(grid,new Point2D(20,30)),plant.meleeConnects(grid,new Point2D(20,30)));
    }
    @Test void enemiesAvoidEachOtherAndCanStrikeAnOverlappingPlayer() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of());
        var first=new GrassEnemy(EnemyKind.SCOUT,false,Point2D.ZERO);
        var second=new GrassEnemy(EnemyKind.SCOUT,true,new Point2D(0,80));
        assertTrue(first.meleeConnects(grid,first.feet));
        SolidBounds occupied=second.collisionbox();
        first.wake(new Point2D(0,100),0);
        for(int i=0;i<90;i++) first.update(1./60,grid,new Point2D(0,100),Point2D.ZERO,List.of(occupied));
        assertFalse(first.collisionbox().overlaps(second.collisionbox()),
                "enemy pathing must not move through another enemy");
    }

    @Test void developerDamageOptionsRemainIndependentAndCanBeDisabled() {
        var options=new DeveloperOptions();
        var player=new PlayerVitals();
        options.infiniteHealth=true;
        options.applyDamage(player,3);
        assertEquals(6,player.health);
        assertEquals(3,player.shield);
        player.update(.51,false);
        options.infiniteHealth=false;
        options.applyDamage(player,3);
        assertEquals(6,player.health);
        assertEquals(0,player.shield);
        player.update(.51,false);
        options.applyDamage(player,3);
        assertEquals(3,player.health);
        options.ignoreDamage=true;
        options.applyDamage(player,2);
        assertEquals(3,player.health);
        options.infiniteEnergy=true;
        assertTrue(options.infiniteEnergy);
        options.oneHitKill=true;
        assertTrue(options.oneHitKill);
    }
}
