package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.EnumMap;

/** Hand-drawn 16 px motifs, expanded to the 32 px inventory grid without smoothing. */
final class AttachmentIcons {
    private AttachmentIcons() {}
    private static final EnumMap<WeaponMod,Image> cache = new EnumMap<>(WeaponMod.class);

    static final Image BEE = projectile("#a5fa58",
            "..##..##.", "...**#...", ".ss+s++s.", "s++*s++#s", ".ss+s++s.", "...**#...", "..##..##.");
    static final Image SHARD = projectile("#82d2ff",
            "....*....", "..**+**..", ".*+###**.", "++#####*+", ".*+###**.", "..**+**..", "....*....");
    static final Image PRISM = projectile("#60ffc6",
            "...*+..", "..*#*+.", ".*##*+s", "*##*+ss", ".*##*+s", "..*#*+.", "...*+..");

    private static Image projectile(String hex,String... rows) {
        var image = new WritableImage(rows[0].length(),rows.length);
        Color main = Color.web(hex);
        Color[] colors = {Color.web("#22243b"),main.darker(),main,Color.WHITE};
        for (int y=0;y<rows.length;y++) for (int x=0;x<rows[y].length();x++) {
            int color = "s+*#".indexOf(rows[y].charAt(x));
            if (color>=0) image.getPixelWriter().setColor(x,y,colors[color]);
        }
        return image;
    }

    static Image icon(WeaponMod part) {
        String pattern = switch (part) {
            case RETURN_PRISM -> """
                    .....+++.
                    ...+***+++
                    ..+*.....+s
                    .+*..*....s
                    .+..*#+...s
                    ...*##+s..s
                    .**###++s.s
                    ..s##++s..+
                    ...s++s..*+
                    ....ss..*+
                    .+.....*+.
                    .++***++..
                    .++++.....
                    """;
            case AFTERIMAGE -> """
                    .......***+
                    ...++.*##**+
                    ..+ss.*++**s
                    ..+ss.*#*#*s
                    ...ss..+**s
                    ..ss.****++
                    .ss.+##+s+****
                    .ss.+*++s+ss++
                    ....*##*s
                    ..s.+ss+s
                    .ss.*+..*+
                    ....+s..+s
                    .+++++++++++
                    ..sssssssss
                    """;
            case MIRROR_BULLET -> """
                    ..*.......s+
                    .*#*......s*
                    ..*....++.s*
                    ......*#*+s*
                    ....+*#*+ss*
                    ...+**+s..s*
                    ..+**+....s#
                    .*+s....**s#
                    .ss....*#+s*
                    .......++ss*
                    ......+s..s*
                    ....++....s+
                    ..++......ss
                    """;
            case REVERSAL -> """
                    ....*..***
                    ...**..*#*++.
                    ..***..*#+s++
                    .+#*****+s..+
                    ..+**sss...*+
                    ...++.*...*#+
                    ......#...*#s
                    .**...*...ss
                    .#+.....+*.
                    .*+...+++**.
                    .++..*#####+
                    ..++++ss+*s
                    ...ss...+s
                    """;
            case ION_TRAIL -> """
                    ..........***+
                    .......+.*##*+
                    ......*.*##*+s
                    ..*..*.*##*+s
                    ....*.+**+ss
                    ...*..s++s
                    ..*...**...*
                    .+...**..++
                    ....*#**+.
                    ..+..s**.
                    .+...*+..+
                    ....*+..+
                    ...*...+
                    """;
            case POLARITY -> """
                    ..+++.
                    .+*#*+
                    +**#**+
                    +#####+....*
                    +**#**+...*#*
                    .+*#*s..*..*
                    ..ss...*#
                    ...*..*#***
                    ..*#*...#*
                    ...*...*..+++
                    ......*.+***+
                    .....*.+#####s
                    .......+****+s
                    ........++++s
                    """;
            case GRAVITY_ROUND -> """
                    ..*........*
                    ..**......**
                    ..*#*....*#*
                    ..++++..++++
                    ...ss....ss
                    .ss.******+
                    ...+######*+
                    ***+**+***++s
                    ...s++s+++ss
                    .ss.sssss..
                    ...**....**
                    ..+##+..+##+
                    ..+*......*+
                    ..+........+
                    """;
            case COLLAPSE_CORE -> """
                    .....+**+.
                    ...**....*+
                    ..*...++..*+.
                    .*..++..+..ss
                    .*.++..*+....
                    ...*..*#*..++
                    ++.*.*##+..*+
                    +*...s++s.*#.
                    .#+...ss..*+
                    .+*+....++.*.
                    ..+***++..*.
                    ....ss...*.
                    .....+++.
                    """;
            case DELAYED_IGNITION -> """
                    .........*..+
                    .......*.*.*
                    ........*#*
                    ......++.*..*
                    ....+*+s..*
                    ...+***+s
                    ..*##****+
                    .*#**++***+
                    .*#*+.#.**+
                    .***+.#..*s
                    .+**+.###*s
                    ..++*+..+s
                    ...s+++ss
                    """;
            case LAST_CHAMBER -> """
                    .....*....
                    ....**..+
                    ...*#*..*+
                    ..*##*+.*+
                    ..*##****+.
                    .+**#*##**s
                    .+*#*###*+s
                    ..++*##*+s
                    .*########*.
                    .+s+****+ss
                    .**+*##*+**
                    .+s+****+ss
                    .*########*
                    ..ssssssss
                    """;
            case PARASITE -> """
                    .......*+
                    ......*#*+
                    .....*##**+
                    .....*#***+
                    ..*..+**++s
                    .*#*..+ss..*.
                    *##*+.....*#*
                    *#**+..+.*##*+
                    *#**+.**.*#**+
                    +**+s*##*+**+s
                    .++s.*#**s++s
                    .....+**+s
                    ......++s
                    """;
            case SWARM_CHARGE -> """
                    .....**+
                    ...+*##*..*+
                    ...+***+.*#*
                    ....++s.***+
                    .+...s..+s.
                    ...**.+.+**+
                    +.+#*.+.*##*+
                    ..+**.+.**+#+s
                    .+.++.+.++*+s
                    ....ss..sss
                    ...+**+..*+
                    ..+*#*+..*#*
                    ...++s....++
                    """;
            default -> null;
        };
        return pattern == null ? null : cache.computeIfAbsent(part,key -> draw(key,pattern));
    }

    private static Image draw(WeaponMod part,String pattern) {
        var image = new WritableImage(32,32);
        var pen = image.getPixelWriter();
        Color main = Color.web(part.theme.color);
        Color[] palette = {main.interpolate(Color.web("#22243b"),.68),main.deriveColor(0,1.6,.82,1),
                main,main.interpolate(Color.WHITE,.84)};
        String[] lines = pattern.strip().split("\\R");
        int offset = (16-lines.length)/2;
        for (int pass=0;pass<2;pass++) for (int row=0;row<lines.length;row++) {
            for (int col=0;col<lines[row].length();col++) {
                int color = "s+*#".indexOf(lines[row].charAt(col));
                if (color<0) continue;
                int x=(col+1)*2, y=(row+offset)*2;
                int edge = pass==0 ? 2 : 0;
                for (int i=-edge;i<2+edge;i++) for (int j=-edge;j<2+edge;j++) {
                    if ((i<0 || i>1) && (j<0 || j>1)) continue;
                    pen.setColor(x+i,y+j,pass==0 ? Color.rgb(20,23,41) : palette[color]);
                }
            }
        }
        return image;
    }
}
