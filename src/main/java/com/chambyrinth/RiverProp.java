package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import java.util.EnumSet;
import java.util.List;
import static com.chambyrinth.MeadowStudyLayout.*;

/** Group cosmetic wall variants by what players can do with them. */
enum RiverProp {
    FLOUR("面粉袋","打破面袋，粉雾能挡住视线 " + MeadowStudyRoom.FLOUR_SECONDS + " 秒。\n敌人没法隔着雾瞄准，近身还是能打你。","flour"),
    CRATE("木箱","打碎木箱开路，有时还能捡到能量。","crate"),
    FIRE("火药桶","等怪物靠近，站远些打爆它。","fire"),
    POISON("毒液桶","打破桶，把怪物引进毒液里。","poison"),
    MUSHROOM("紫菇","等怪物靠近再开枪。\n紫菇会接连喷出毒雾，你也得躲开。","spore-mushroom"),
    BLADE("转轴","开枪启动转轴。刀片扫到谁，\n谁就会受伤，还会被击退。","blade"),
    SPIKE("地刺","把怪物引到地刺上，等刺缩回再走。",null),
    FERRY("渡船","岸边按 E 拉杆叫船。\n上船后，再按 E 出发。","ferry"),
    SHUTTLE("横移船","等船靠岸，直接走上甲板。","shuttle"),
    STONE("石磨","躲到石磨后，避开飞来的种子。","stone"),
    WALL("断墙","借墙挡住飞斧，再绕到另一头还击。","weathered_wall");

    final MillStory.Entry entry;
    final String image;
    RiverProp(String name,String advice,String image) {
        this.entry = new MillStory.Entry(name,advice);
        this.image = image;
    }
    static EnumSet<RiverProp> onFloor(GameMap map) {
        var items = EnumSet.noneOf(RiverProp.class);
        for (var room : map.rooms()) items.addAll(inRoom(forRoom(room)));
        return items;
    }
    static EnumSet<RiverProp> inRoom(MeadowStudyLayout layout) {
        var items = EnumSet.noneOf(RiverProp.class);
        if (layout == null) return items;
        if (layout == CHANNEL_MEADOW) items.add(FERRY);
        if (layout == SHUTTLE_YARD) items.add(SHUTTLE);
        for (var prop : layout.props) items.add(switch (prop.kind()) {
            case FLOUR -> FLOUR;
            case CRATE -> CRATE;
            case FIRE -> FIRE;
            case POISON -> POISON;
            case MUSHROOM -> MUSHROOM;
            case BLADE -> BLADE;
            case SPIKE -> SPIKE;
            case STONE, ICE -> STONE;
            case WALL, TEMPLE_WALL, BLUE_WALL, BLUE_WALL_SIDE, WEATHERED_WALL, WEATHERED_WALL_LONG, WEATHERED_WALL_SIDE -> WALL;
        });
        return items;
    }
    record Guide(List<RiverProp> fresh,List<RiverProp> all) {}
    static Guide guide(GameMap map, EnumSet<RiverProp> previous) {
        var items = onFloor(map);
        var all = List.copyOf(items);
        items.removeAll(previous);
        return new Guide(List.copyOf(items),all);
    }
}
