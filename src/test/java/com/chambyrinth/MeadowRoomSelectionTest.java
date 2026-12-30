package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.MapValidator;
import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import javafx.geometry.Point2D;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MeadowRoomSelectionTest {
    @ParameterizedTest
    @ValueSource(ints={1,2,3,4,5})
    void selectingHandcraftedRoomsKeepsTheGeneratedFloorConnected(int floor) {
        var seen = EnumSet.noneOf(MeadowStudyLayout.class);
        var formations = new HashSet<List<?>>();
        boolean sawBoatAndSpikes=false, sawOriginalLargeRoom=false;
        var openingLayouts = new HashSet<String>();
        for (int seed=0; seed<1024; seed++) {
            var original = MeadowStudyLayout.baseMap(seed,floor);
            var selected = MeadowStudyLayout.campaign(seed,floor);
            assertEquals(selected,MeadowStudyLayout.campaign(seed,floor),"same seed must give the same rooms");
            assertEquals(original.adjacency(),selected.adjacency());
            assertEquals(original.entranceId(),selected.entranceId());
            assertEquals(original.exitId(),selected.exitId());
            assertEquals(original.rooms().size(),selected.rooms().size());
            assertTrue(MapValidator.validate(selected).isEmpty(),() -> "seed "+selected.seed()+": "+MapValidator.validate(selected));
            if (floor==3 || floor==4) {
                assertTrue(selected.rooms().stream().filter(selected::mustPass).map(MeadowStudyLayout::forRoom)
                        .anyMatch(layout -> floor==4 ? layout==MeadowStudyLayout.ROTOR_YARD : layout!=null && layout.hasBoat()),
                        "missing featured encounter on a mandatory route for seed "+seed);
            }

            for (var room : selected.rooms()) {
                var before = original.room(room.id());
                assertEquals(before.gridX(),room.gridX());
                assertEquals(before.gridY(),room.gridY());
                assertEquals(before.doors(),room.doors());
                var layout = MeadowStudyLayout.forRoom(room);
                if (layout==null) {
                    assertEquals(before,room);
                    sawOriginalLargeRoom |= MeadowStudyLayout.isLargeGrassland(room);
                    continue;
                }
                assertEquals(RoomKind.COMBAT,room.kind());
                for (int neighbor : room.doors().values())
                    assertNotEquals(layout,MeadowStudyLayout.forRoom(selected.room(neighbor)));
                assertTrue(room.doorSides().contains(room.template().meadow().entry()));
                if (layout.hasBoat()) {
                    assertTrue(floor>=3);
                    assertEquals(room.template().meadow().quarterTurn() ? Set.of(DoorSide.WEST,DoorSide.EAST)
                            : Set.of(DoorSide.NORTH,DoorSide.SOUTH),room.doorSides());
                }
                var placement=room.template().meadow();
                if (formations.add(List.of(layout,room.doorSides(),placement))) verifyFormation(room,layout,floor);
                seen.add(layout);
            }
            var layouts=selected.rooms().stream().map(MeadowStudyLayout::forRoom).filter(java.util.Objects::nonNull).toList();
            sawBoatAndSpikes |= layouts.stream().anyMatch(MeadowStudyLayout::hasBoat)
                    && layouts.stream().anyMatch(layout -> layout.props.stream()
                            .anyMatch(prop -> prop.kind()==MeadowStudyLayout.Kind.SPIKE));
            var first = selected.room(selected.adjacency().get(selected.entranceId()).getFirst());
            var opening = MeadowStudyLayout.forRoom(first);
            openingLayouts.add(opening==null ? "grass" : opening.id);
            var yards = selected.rooms().stream().filter(r -> MeadowStudyLayout.forRoom(r)==MeadowStudyLayout.THRESHING_YARD).toList();
            assertEquals(floor==1 ? 1 : 0,yards.size());
            assertEquals(floor==1 ? 1L : 0L,selected.rooms().stream().flatMap(r -> r.template().interactions().stream())
                    .filter(fixture -> fixture.id().equals("harvest-mark")).count());
            if (floor==1) assertTrue(yards.getFirst().doors().containsValue(selected.exitId()));
        }
        assertTrue(sawOriginalLargeRoom);
        assertEquals(floor>=3,sawBoatAndSpikes);
        assertTrue(openingLayouts.contains("grass") && openingLayouts.size()>=3);
        assertTrue(seen.contains(MeadowStudyLayout.DEPOT));
        assertEquals(floor==1,seen.contains(MeadowStudyLayout.THRESHING_YARD));
        assertEquals(floor>=2,seen.contains(MeadowStudyLayout.RUINS));
        if (floor>=3) assertEquals(EnumSet.complementOf(EnumSet.of(MeadowStudyLayout.THRESHING_YARD)),seen);
    }

    private static void verifyFormation(RoomNode room,MeadowStudyLayout layout,int floor) {
        var center = new Point2D(room.centerX()*16,room.centerY()*16);
        var walls = new ArrayList<SolidBounds>();
        var placement = room.template().meadow();
        for (var obstacle : room.template().obstacles()) {
            var bound = MeadowLayout.collisionBounds(obstacle,16);
            walls.add(new SolidBounds(center.getX()+bound.x(),center.getY()+bound.y(),bound.width(),bound.height()));
        }
        for (var prop : layout.props) {
            switch (prop.kind()) {
                case SPIKE, BLADE, MUSHROOM -> { }
                default -> walls.addAll(MeadowStudyRoom.propFootprint(prop.kind(),
                        center.add(layout.propPosition(placement,prop)),24));
            }
        }
        for (var door : room.doorSides()) {
            int x = room.template().widthTiles()*8*door.dx();
            int y = room.template().heightTiles()*8*door.dy();
            for (int inside=-16; inside<=48; inside+=2) {
                for (int across : List.of(-12,0,12)) {
                    var at = center.add(x-inside*door.dx()+across*door.dy(),y-inside*door.dy()+across*door.dx());
                    var feet = ChambyrinthApp.playerFootprint(at.getX(),at.getY());
                    assertTrue(walls.stream().noneMatch(feet::overlaps),layout.title+" "+placement+" "+door+" "+inside);
                }
            }
        }
        var grid = new ArenaGrid(room,walls);
        var reward = grid.rewardSite(center, center);
        var chest = ArenaGrid.chestFootprint(reward.getX(), reward.getY());
        assertTrue(grid.walkable(reward));
        assertTrue(walls.stream().noneMatch(chest::overlaps), layout.id);
        assertEquals(layout.props.stream().filter(prop -> prop.kind() == MeadowStudyLayout.Kind.SPIKE)
                .map(prop -> center.add(layout.propPosition(placement, prop))).toList(),
                grid.spikeSites.stream().map(ArenaGrid.SpikeSite::at).toList());
        var random = new Random(room.id());
        var sites = grid.spawnPoints(random,null,12);
        assertEquals(12,sites.size());
        assertTrue(sites.stream().allMatch(grid::walkable));
        if (layout.hasBoat()) {
            for (int waves : List.of(2,3)) {
                int count = GrassBattle.STAGES.get(floor-1).plan(waves,random).size(1);
                var kinds = GrassRoster.wave(floor,count,false,random);
                List<Point2D> opening = grid.ferryOpening(random,kinds);
                assertEquals(count,opening.size(),layout.id+" "+placement);
                int entryBank = grid.crosswise ? -placement.entry().dx() : placement.entry().dy();
                for (int i=0;i<opening.size();i++) {
                    assertEquals(kinds.get(i).ranged(), grid.bankPosition(opening.get(i))*entryBank<0);
                }
            }
        }
    }
}
