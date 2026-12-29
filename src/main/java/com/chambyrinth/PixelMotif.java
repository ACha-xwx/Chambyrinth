package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelWriter;
import javafx.scene.paint.Color;

/** Seven-pixel silhouettes shared by the world, the HUD and the tracer atlas. */
enum PixelMotif {
    CRYSTAL(0b0001000,0b1001001,0b0111110,0b0001000,0b0111110,0b1001001,0b0001000),
    SPORES (0b0011100,0b0010100,0b0011100,0b0000000,0b1110111,0b1010101,0b1110111),
    STAR   (0b0001000,0b0001000,0b0011100,0b1111111,0b0011100,0b0001000,0b0001000),
    PRISM  (0b0001000,0b0010100,0b0010100,0b0100010,0b0100010,0b1000001,0b1111111),
    MIRROR (0b0001000,0b0010100,0b0100010,0b1001001,0b0100010,0b0010100,0b0001000),
    ARC    (0b0000110,0b0001100,0b0011000,0b0111110,0b0001100,0b0011000,0b0110000),
    MAGNET (0b1100011,0b1100011,0b0100010,0b1100011,0b1100011,0b0110110,0b0011100),
    FIRE   (0b0001000,0b0011100,0b0010100,0b0110110,0b1100011,0b1001001,0b0001000),
    HIVE   (0b0111110,0b0100010,0b1000001,0b1000001,0b1000001,0b0100010,0b0111110);

    private final int[] rows;
    PixelMotif(int... rows) { this.rows = rows; }

    void draw(GraphicsContext g,double cx,double cy,int size,Color color) {
        int left = (int)Math.round(cx-size/2.0), top = (int)Math.round(cy-size/2.0);
        g.setFill(color);
        for (int y=0;y<7;y++) for (int x=0;x<7;x++) {
            if ((rows[y] & (64>>x)) == 0) continue;
            int x0 = (x*size+3)/7, y0 = (y*size+3)/7;
            g.fillRect(left+x0,top+y0,((x+1)*size+3)/7-x0,((y+1)*size+3)/7-y0);
        }
    }

    // Two source pixels per cell survive the projectile sprite's half-scale rendering.
    void bake(PixelWriter writer,int cx,int cy) {
        for (int y=0;y<14;y++) for (int x=0;x<14;x++) {
            if ((rows[y/2] & (64>>(x/2))) != 0) writer.setArgb(cx-7+x,cy-7+y,0xfffff7d4);
            else if ((rows[y/2] & (0b11100000>>(x/2))) != 0) writer.setArgb(cx-7+x,cy-7+y,0xe0091424);
        }
    }
}
