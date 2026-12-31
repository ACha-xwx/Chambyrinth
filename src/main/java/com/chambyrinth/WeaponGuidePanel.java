package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import java.util.List;
import java.util.Set;

/** Stage codex panel listing unlocked and all demo firearms with crisp pixel sprites and combat stats. */
final class WeaponGuidePanel extends FieldGuidePanel {
    private final WeaponState weapons;
    private final Set<WeaponState.Profile> knownWeapons;

    WeaponGuidePanel(String font, int stage, WeaponState weapons, Runnable journal, Runnable depart) {
        this(font, stage, weapons, (Set<WeaponState.Profile>) null, journal, depart);
    }

    WeaponGuidePanel(String font, int stage, WeaponState weapons, PlayerProfile profile, Runnable journal, Runnable depart) {
        this(font, stage, weapons, profile == null ? null : profile.weapons, journal, depart);
    }

    WeaponGuidePanel(String font, int stage, WeaponState weapons, Set<WeaponState.Profile> knownWeapons, Runnable journal, Runnable depart) {
        super(font, "枪械图鉴   1-" + stage, journal, depart, "已获得枪械", "全部枪械");
        this.weapons = weapons;
        this.knownWeapons = knownWeapons;
        display(0);
    }

    private boolean isKnown(WeaponState.Profile p) {
        return knownWeapons == null || knownWeapons.contains(p) || (weapons != null && weapons.unlocked(p));
    }

    @Override void populate(int tab) {
        List<WeaponState.Profile> list = tab == 0
                ? WeaponState.WEAPONS.stream().filter(this::isKnown).toList()
                : WeaponState.WEAPONS;
        if (list.isEmpty()) list = List.of(WeaponState.Profile.PISTOL);
        for (var gun : list) {
            if (isKnown(gun)) {
                addCard(new MillStory.Entry(gun.displayName, cardAdvice(gun)), Badge.weapon(),
                        (g, x, y, size) -> drawWeapon(g, gun, x, y, size));
            } else {
                addLockedCard("尚未获得，在宝箱或工坊发现后自动解锁。", Badge.locked(),
                        (g, x, y, size) -> drawWeaponSilhouette(g, gun, x, y, size));
            }
        }
    }

    static void drawWeapon(GraphicsContext g, WeaponState.Profile profile, int x, int y, int size) {
        drawFitted(g, PixelArt.weaponSprite(profile), x, y, size, .84);
    }

    static void drawWeaponSilhouette(GraphicsContext g, WeaponState.Profile profile, int x, int y, int size) {
        var img = PixelArt.weaponSprite(profile);
        var sil = darkSilhouette("weapon:" + profile.name(), img, 0, 0,
                (int) Math.round(img.getWidth()), (int) Math.round(img.getHeight()));
        drawFitted(g, sil, x, y, size, .84);
    }

    static String statSummary(WeaponState.Profile profile) {
        String dmg = profile.pellets > 1 ? profile.pellets + "×" + profile.damage : String.valueOf(profile.damage);
        String cost = profile.costQuarters % 4 == 0
                ? String.valueOf(profile.costQuarters / 4)
                : String.format(java.util.Locale.ROOT, "%.1f", profile.costQuarters / 4.0);
        int crit = (int) Math.round(profile.critChance * 100);
        return "伤害 " + dmg + " · 耗能 " + cost + " · 暴击 " + crit + "%";
    }

    static String shortTrait(WeaponState.Profile profile) {
        return switch (profile) {
            case PISTOL -> "中距离稳定点射，能耗低，适合边移动边补刀。";
            case SHOTGUN -> "近身 5 发扇面爆发，贴脸破阵极猛，远距离会衰减。";
            case SMG -> "高速连续倾泻弹雨，压制群怪和追击最顺手。";
            case SNIPER -> "按住右键开镜，点左键射击。射程远，单发威力大，能击穿木盾。";
            case EMERGENCY -> "枪能见底时自动应急发射，不耗能量。";
        };
    }

    private static String cardAdvice(WeaponState.Profile profile) {
        return statSummary(profile) + "\n" + shortTrait(profile);
    }
}
