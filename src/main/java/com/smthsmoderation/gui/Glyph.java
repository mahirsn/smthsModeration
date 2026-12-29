package com.smthsmoderation.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Original pixel masks in GUI units. No dependency on the active font pack. */
enum Glyph {
    SHIELD(16,124,455,257,273,146,130,68,56),
    LOG(254,130,186,130,186,130,186,130,254),
    LEVELS(0,1,1,9,9,73,73,329,329),
    RING(124,146,257,273,313,273,257,146,124),
    WARN(16,40,68,146,146,273,257,273,511),
    MUTE(16,48,113,498,500,498,113,48,16),
    BAN(124,130,261,265,273,289,321,130,124),
    CHAT(0,511,257,381,257,511,64,128,0),
    PLUS(0,16,16,16,254,16,16,16,0),
    GRID(495,297,297,495,0,495,297,297,495),
    CLOSE(0x101,0x082,0x044,0x028,0x010,0x028,0x044,0x082,0x101),
    BACK(0x010,0x020,0x040,0x080,0x1ff,0x080,0x040,0x020,0x010),
    SETTINGS(0x010,0x0d6,0x07c,0x044,0x1c7,0x044,0x07c,0x0d6,0x010),
    SEARCH(0x078,0x084,0x102,0x102,0x102,0x084,0x07c,0x002,0x001),
    UP(0,0,0x010,0x038,0x06c,0x0c6,0x183,0,0),
    DOWN(0,0,0x183,0x0c6,0x06c,0x038,0x010,0,0),
    EYE(0,0x07c,0x082,0x139,0x139,0x139,0x082,0x07c,0),
    HIDDEN(0,0,0x101,0x082,0x07c,0x0aa,0x010,0,0),
    CHECK(0,0,0x001,0x002,0x104,0x088,0x050,0x020,0),
    CLOCK(0x07c,0x082,0x111,0x111,0x11d,0x101,0x101,0x082,0x07c);

    private final int[] rows;
    Glyph(int... rows) { this.rows=rows; }

    void draw(GuiGraphicsExtractor g,int x,int y,int color) {
        for (int row=0;row<rows.length;row++) {
            for(int col=0;col<9;col++) {
                if((rows[row] & (256 >> col))!=0)
                    g.fill(x+col,y+row,x+col+1,y+row+1,color);
            }
        }
    }
}
