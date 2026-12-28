package com.chambyrinth;

import com.almasb.fxgl.dsl.FXGL;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MapValidator;

final class MeadowRoomPlaythrough extends GrassPlaythrough {
    static void verify() throws Exception {
        app = FXGL.getAppCast();
        button("开始游戏");
        verifyLayout();

        RotorYardPlaythrough.verifyImpacts();
        RotorYardPlaythrough.verify();
        ThreshingYardPlaythrough.verify();
        if (Boolean.getBoolean("play.millHazards")) return;

        ChannelMeadowPlaythrough.verify();
        CompactRoomPlaythrough.verify();
        CharcoalYardPlaythrough.verify();
        MushroomGardenPlaythrough.verify();
        SpikeGatePlaythrough.verify();
        TrapRoomPlaythrough.verify();
        ShapedRoomPlaythrough.verify();
    }

    private static void verifyLayout() throws Exception {
        var map = (GameMap)field(app,"gameMap");
        var errors = MapValidator.validateRoomStudy(map);
        check(errors.isEmpty(),"room study map layout: "+errors);
        var entry = map.room(map.entranceId());
        var yard = map.room(MeadowStudyLayout.THRESHING_YARD.roomId);
        check(entry.doors().get(DoorSide.WEST)==yard.id(), "the entrance leads directly to the threshing yard");
        check(yard.doors().get(DoorSide.WEST)==MeadowStudyLayout.DEPOT.roomId, "the yard's west door leads to the depot");
        check(yard.doors().get(DoorSide.SOUTH)==MeadowStudyLayout.CHANNEL_MEADOW.roomId, "the yard's south door leads to the ferry");
        check(map.rooms().stream().noneMatch(room -> room.template().id().equals("meadow-blade-court")),
                "the retired room is absent from the playable map");
    }
}
