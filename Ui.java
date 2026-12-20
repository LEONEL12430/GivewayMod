package com.giveaway;

public final class Ui {
    public static final int PANEL = 0xEB0A0014;
    public static final int PURPLE = 0xFFA020F0;
    public static final int PURPLE_LIGHT = 0xFFD08CFF;
    public static final int TEXT = 0xFFEADCFF;
    public static final int MUTED = 0xFF9A7ABF;
    public static final int GOLD = 0xFFFFD54A;

    private Ui() {}

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static int alpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    public static float ease(float x) {
        x = Math.max(0, Math.min(1, x));
        float k = 1 - x;
        return 1 - k * k * k;
    }

    /** Blend two RGB colors, returns opaque ARGB. */
    public static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Hue 0..1 -> opaque ARGB. */
    public static int hsb(float h, float s, float v) {
        h = (h - (float) Math.floor(h)) * 6f;
        int i = (int) h;
        float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    public static int colorOf(String name) {
        return hsb(((name.hashCode() & 0x7FFFFFFF) % 360) / 360f, 0.55f, 0.95f);
    }

    public static void panel(Gfx g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.grad(x, y, x + w, y + h, 0x40A020F0, 0x00000000);
        g.border(x, y, w, h, 0xFF6A22A8);
        g.border(x + 2, y + 2, w - 4, h - 4, 0x553A0A64);
    }

    public static void button(Gfx g, int x, int y, int w, int h, String label, boolean hover, boolean enabled, boolean selected) {
        int top, bot;
        if (!enabled) { top = 0xFF2A1636; bot = 0xFF1A0C24; }
        else if (selected) { top = 0xFFC040FF; bot = 0xFF6A14B0; }
        else if (hover) { top = 0xFFA030E8; bot = 0xFF5A12A0; }
        else { top = 0xFF6A1FB0; bot = 0xFF35085E; }
        g.grad(x, y, x + w, y + h, top, bot);
        g.border(x, y, w, h, enabled ? (hover || selected ? 0xFFE0B0FF : 0xFF8A3AD0) : 0xFF3A2650);
        g.ctext(label, x + w / 2f, y + (h - 8) / 2, enabled ? 0xFFFFFFFF : 0xFF7A6A88);
    }

    /** Centered text, scaled down automatically to fit maxW. */
    public static void fitted(Gfx g, String s, float cx, float y, float maxW, float scale, int color) {
        int tw = g.w(s);
        float sc = Math.min(scale, maxW / Math.max(1, tw));
        g.push();
        g.translate(cx, y);
        g.scale(sc, sc);
        g.text(s, -tw / 2, 0, color);
        g.pop();
    }
}
