package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class ModArt {
    private static final Map<Integer,Image> ICONS=new HashMap<>();
    private static final Map<WeaponMod.Theme,Integer> THEME_ICONS=Map.of(
            WeaponMod.Theme.PRISM,64,
            WeaponMod.Theme.MIRROR,9,
            WeaponMod.Theme.ARC,8,
            WeaponMod.Theme.MAGNET,61,
            WeaponMod.Theme.FIRE,6,
            WeaponMod.Theme.HIVE,23);
    private static final Map<WeaponMod.Theme,List<Integer>> THEME_SYMBOLS=Map.of(
            WeaponMod.Theme.PRISM,List.of(64,17,28,5),
            WeaponMod.Theme.MIRROR,List.of(9,4,55,52),
            WeaponMod.Theme.ARC,List.of(8,103,105,12),
            WeaponMod.Theme.MAGNET,List.of(61,83,62,64),
            WeaponMod.Theme.FIRE,List.of(6,13,14,15),
            WeaponMod.Theme.HIVE,List.of(23,22,74,81));

    private ModArt() {}

    static PixelMotif motif(WeaponMod.Theme theme) {
        return switch (theme) {
            case PRISM -> PixelMotif.PRISM;
            case MIRROR -> PixelMotif.MIRROR;
            case ARC -> PixelMotif.ARC;
            case MAGNET -> PixelMotif.MAGNET;
            case FIRE -> PixelMotif.FIRE;
            case HIVE -> PixelMotif.HIVE;
        };
    }

    static void drawThemeMotif(GraphicsContext g,WeaponMod.Theme theme,double cx,double cy,int size,Color color) {
        motif(theme).draw(g,cx,cy,size,color);
    }

    static Image icon(WeaponMod mod) {
        Image custom = AttachmentIcons.icon(mod);
        return custom != null ? custom : load(mod.ordinal()+1);
    }

    static Image themeIcon(WeaponMod.Theme theme) {
        return load(THEME_ICONS.get(theme));
    }

    static Image themeSymbolIcon(WeaponMod.Theme theme,int symbol) {
        return load(THEME_SYMBOLS.get(theme).get(Math.floorMod(symbol,THEME_SYMBOLS.get(theme).size())));
    }

    private static Image load(int id) {
        return ICONS.computeIfAbsent(id,key->{
            URL url=ModArt.class.getResource("/art/mod-icons/Icon"+key+"_1.png");
            return new Image(Objects.requireNonNull(url,"Missing mod icon "+key).toExternalForm(),false);
        });
    }
}
