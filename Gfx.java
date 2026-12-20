package com.giveaway;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Thin wrapper over Minecraft's GUI drawing class, so the whole mod only touches
 * the (frequently renamed) rendering API in this one file.
 */
public final class Gfx {
    public final GuiGraphicsExtractor g;
    public final Font font;

    public Gfx(GuiGraphicsExtractor g, Font font) { this.g = g; this.font = font; }

    public void fill(int x1, int y1, int x2, int y2, int color) { g.fill(x1, y1, x2, y2, color); }
    public void grad(int x1, int y1, int x2, int y2, int c1, int c2) { g.fillGradient(x1, y1, x2, y2, c1, c2); }
    public void text(String s, int x, int y, int color) { g.text(font, s, x, y, color, true); }
    public int w(String s) { return font.width(s); }
    public void ctext(String s, float cx, int y, int color) { text(s, (int) (cx - font.width(s) / 2f), y, color); }

    public void push() { g.pose().pushMatrix(); }
    public void pop() { g.pose().popMatrix(); }
    public void translate(float x, float y) { g.pose().translate(x, y); }
    public void scale(float x, float y) { g.pose().scale(x, y); }
    public void rotate(float radians) { g.pose().rotate(radians); }

    public void scissor(int x1, int y1, int x2, int y2) { g.enableScissor(x1, y1, x2, y2); }
    public void unscissor() { g.disableScissor(); }

    public void border(int x, int y, int w, int h, int col) {
        fill(x, y, x + w, y + 1, col);
        fill(x, y + h - 1, x + w, y + h, col);
        fill(x, y, x + 1, y + h, col);
        fill(x + w - 1, y, x + w, y + h, col);
    }
}
