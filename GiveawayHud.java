package com.giveaway;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

/** The live on-screen giveaway panel (top middle). Shown after you start the timer. */
public final class GiveawayHud {
    public static final int W = 158;

    private static final Particles fx = new Particles();
    private static final String[] TIPS = {"Good luck everyone!", "Winner drawn live", "Type !join <ign> to enter"};
    private static final int[] tmp = new int[2];

    private static long lastNs = System.nanoTime();
    private static float time, punch, joinFlash, startFlash, endFlash, shownCount;
    private static String lastJoin = "";

    private GiveawayHud() {}

    private static int panelX() { return (Minecraft.getInstance().getWindow().getGuiScaledWidth() - W) / 2; }

    // ---------- events ----------
    public static void onJoin(String ign) {
        punch = 1f; joinFlash = 1f; lastJoin = ign;
        float x = panelX();
        fx.ring(x + W - 20, 30, 16, 80, 0xD08CFF);
        fx.firework(x + W / 2f, 60, Particles.FUN[(int) (Math.random() * Particles.FUN.length)], 14);
    }

    public static void onStart() {
        startFlash = 1f;
        float x = panelX();
        fx.burst(x + W / 2f, 40, 140);
        fx.ring(x + W / 2f, 40, 44, 150, 0xB026FF);
        fx.ring(x + W / 2f, 40, 30, 90, 0xFF4DDB);
    }

    public static void onEnd() {
        endFlash = 1f;
        float x = panelX();
        fx.ring(x + W / 2f, 40, 44, 160, 0xFFD54A);
        fx.burst(x + W / 2f, 40, 100);
    }

    // ---------- render ----------
    public static void render(Gfx g) {
        Minecraft mc = Minecraft.getInstance();
        Screen open = mc.gui.screen();
        if (open instanceof GiveawayScreen || open instanceof GameBase) return;
        GiveawayState.Phase ph = GiveawayState.phase;
        if (ph == GiveawayState.Phase.IDLE) return;

        long ns = System.nanoTime();
        float dt = Math.min(0.05f, (ns - lastNs) / 1e9f);
        lastNs = ns;
        time += dt;
        punch = Math.max(0, punch - dt * 3f);
        joinFlash = Math.max(0, joinFlash - dt * 0.8f);
        startFlash = Math.max(0, startFlash - dt * 2.5f);
        endFlash = Math.max(0, endFlash - dt * 2f);

        GiveawayState.Entry win = GiveawayState.winner;
        if (win != null && ph == GiveawayState.Phase.ENDED) { renderWinner(g, dt, win); return; }

        List<GiveawayState.Entry> list = GiveawayState.snapshot();
        int n = list.size();
        shownCount += (n - shownCount) * Math.min(1f, dt * 10f);

        boolean running = ph == GiveawayState.Phase.RUNNING;
        long rem = GiveawayState.remainingMs();
        boolean urgent = running && rem <= 10_000;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 4);
        int accent = urgent ? 0xFF3355 : 0xB026FF;
        String prize = GiveawayState.prizeLine();

        int x = panelX(), y = 6;
        int hdr = 14, timerH = 32, prizeH = prize.isEmpty() ? 0 : 13, barH = 10, footH = 14;
        int maxRows = 7, rows = Math.min(maxRows, n);
        int listH = n == 0 ? 16 : rows * 11 + 3 + (n > maxRows ? 10 : 0);
        int H = hdr + timerH + prizeH + barH + listH + footH + 3;

        frame(g, x, y, H, accent, pulse);
        header(g, x, y, "GIVEAWAY", running ? "LIVE" : "CLOSED", running, urgent ? 0xFFC0203A : 0xFF7A22C8, urgent ? 0xFF600F1C : 0xFF3A0A64);

        // timer (pulses each second in the last 10s)
        String ts = running ? GiveawayState.fmt(rem) : "0:00";
        float sc = 2.6f;
        if (urgent) sc += 0.45f * (float) Math.pow((rem % 1000) / 1000f, 5);
        int tcol = urgent ? (pulse > 0.5f ? 0xFFFF5577 : 0xFFFFFFFF) : 0xFFFFFFFF;
        g.push();
        g.translate(x + 8, y + hdr + 7);
        g.scale(sc, sc);
        g.text(ts, 0, 0, tcol);
        g.pop();

        // right side: how to join
        int rxr = x + W - 8;
        String l1 = running ? "Type in chat:" : "Entries closed";
        String l2 = running ? "!join <ign>" : "Press G > Draw";
        g.text(l1, rxr - g.w(l1), y + hdr + 7, Ui.MUTED);
        g.text(l2, rxr - g.w(l2), y + hdr + 18, Ui.lerp(0xD08CFF, 0xFFFFFF, pulse));
        g.fill(rxr - g.w(l2), y + hdr + 28, rxr, y + hdr + 29, Ui.alpha(0xB026FF, (int) (110 + 110 * pulse)));

        // prize
        int yp = y + hdr + timerH;
        if (!prize.isEmpty()) {
            g.fill(x + 8, yp + 1, x + 16, yp + 9, 0xFFFFD54A);
            g.border(x + 8, yp + 1, 8, 8, 0xFFB8860B);
            g.fill(x + 10, yp + 3, x + 12, yp + 6, 0xFFFFF2A8);
            g.text("Prize:", x + 20, yp + 1, Ui.MUTED);
            int pw0 = g.w("Prize: ");
            g.text(g.font.plainSubstrByWidth(prize, W - 26 - pw0), x + 20 + pw0, yp + 1, Ui.GOLD);
        }

        // progress bar
        int yb = yp + prizeH + 2, bx = x + 8, bw = W - 16, bh = 4;
        g.fill(bx, yb, bx + bw, yb + bh, 0xFF1B0A2C);
        float frac = running ? rem / (float) Math.max(1, GiveawayState.totalMs) : 0f;
        int fw = (int) (bw * frac);
        for (int i = 0; i < fw; i += 4) {
            int cw = Math.min(4, fw - i);
            int col = urgent ? Ui.lerp(0xFF3355, 0xFF9944, pulse) : Ui.lerp(0xA020F0, 0xFFB020, i / (float) bw);
            g.fill(bx + i, yb, bx + i + cw, yb + bh, col);
        }
        int sp = (int) ((time * 60) % (bw + 30)) - 15;
        int s0 = Math.max(bx, bx + sp), s1 = Math.min(bx + fw, bx + sp + 8);
        if (s1 > s0) g.fill(s0, yb, s1, yb + bh, 0x66FFFFFF);
        if (fw > 0) g.fill(bx + fw - 1, yb - 1, bx + fw + 1, yb + bh + 1, Ui.alpha(0xFFFFFF, 190));

        // entries
        int ly = yb + bh + 4;
        long nowMs = System.currentTimeMillis();
        if (n == 0) {
            String dots = ".".repeat(1 + (int) (time * 2) % 3);
            g.ctext("Waiting for joins" + dots, x + W / 2f, ly + 3, Ui.MUTED);
        }
        for (int i = 0; i < rows; i++) {
            GiveawayState.Entry e = list.get(n - 1 - i); // newest first
            float age = (nowMs - e.joinedAt) / 1000f;
            int xo = (int) ((1 - Ui.ease(age / 0.4f)) * 50);
            int ry = ly + i * 11;
            if (i % 2 == 0) g.fill(x + 4, ry, x + W - 4, ry + 11, 0x22A020F0);
            if (age < 1.5f) g.fill(x + 4, ry, x + W - 4, ry + 11, Ui.alpha(0xFFD54A, (int) (70 * (1 - age / 1.5f))));
            avatar(g, x + 7 + xo, ry + 1, e.ign);
            g.text(g.font.plainSubstrByWidth(e.ign, W - 62), x + 19 + xo, ry + 2, age < 1.5f ? 0xFFFFFFFF : Ui.TEXT);
            String ago = age < 60 ? ((int) age + "s") : ((int) (age / 60) + "m");
            g.text(ago, x + W - 7 - g.w(ago) + xo, ry + 2, Ui.MUTED);
        }
        if (n > maxRows) g.ctext("+" + (n - maxRows) + " more", x + W / 2f, ly + rows * 11 + 2, Ui.MUTED);

        // footer
        int yf = y + H - footH;
        g.fill(x + 1, yf, x + W - 1, y + H - 1, 0xAA14002A);
        g.text(TIPS[(int) (time / 3) % TIPS.length], x + 6, yf + 3, Ui.MUTED);
        String jt = Math.round(shownCount) + " joins";
        float ps = 1f + 0.4f * punch;
        int wpx = (int) (g.w(jt) * ps);
        g.push();
        g.translate(x + W - 7, yf + 3);
        g.scale(ps, ps);
        g.text(jt, -g.w(jt), 0, 0xFFFFFFFF);
        g.pop();
        g.fill(x + W - 7 - wpx - 7, yf + 4, x + W - 7 - wpx - 3, yf + 8, Ui.alpha(0x6BFF8A, (int) (150 + 100 * pulse)));

        // join toast under the panel
        if (joinFlash > 0.15f) {
            String t = "+ " + lastJoin + " joined!";
            int tw = g.w(t) + 10;
            float slide = Math.min(1f, (1 - joinFlash) * 6f);
            int ty = y + H + 4 - (int) ((1 - slide) * 8);
            int tx = x + (W - tw) / 2;
            g.fill(tx, ty, tx + tw, ty + 13, Ui.alpha(0x2A0A44, (int) (230 * Math.min(1f, joinFlash * 2))));
            g.border(tx, ty, tw, 13, Ui.alpha(0xD08CFF, (int) (255 * Math.min(1f, joinFlash * 2))));
            g.text(t, tx + 5, ty + 3, 0xFFB7FFC8);
        }

        if (startFlash > 0) g.fill(x, y, x + W, y + H, Ui.alpha(0xFFFFFF, (int) (150 * startFlash)));
        if (endFlash > 0) g.fill(x, y, x + W, y + H, Ui.alpha(0xFFD54A, (int) (150 * endFlash)));

        fx.sparkleRect(dt, x, y, W, H, running ? 14 : 8, accent);
        fx.update(dt);
        fx.render(g);
    }

    // ---------- winner card ----------
    private static void renderWinner(Gfx g, float dt, GiveawayState.Entry win) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 4);
        int x = panelX(), y = 6, H = 92;
        frame(g, x, y, H, 0xFFD54A, pulse);
        header(g, x, y, "WINNER", "DRAWN", false, 0xFFC8960C, 0xFF6B4A00);

        float cx = x + W / 2f;
        Ui.fitted(g, win.ign, cx, y + 22, W - 16, 1.9f + 0.1f * pulse, Ui.lerp(0xFFD54A, 0xFFFFFF, pulse * 0.6f));
        long a = GiveawayState.prizeAmount;
        String prize = GiveawayState.prizeLine();
        if (a > 0) Ui.fitted(g, "wins " + GiveawayState.fmtFull(a), cx, y + 42, W - 16, 1.2f, Ui.GOLD);
        else if (!prize.isEmpty()) Ui.fitted(g, "wins " + prize, cx, y + 42, W - 16, 1.2f, Ui.GOLD);
        Ui.fitted(g, "@" + win.twitch, cx, y + 58, W - 16, 1f, Ui.MUTED);
        String pay = "/pay " + win.ign + (a > 0 ? " " + a : "");
        Ui.fitted(g, pay, cx, y + 72, W - 16, 0.9f, 0xFF7DE3FF);

        if (endFlash > 0) g.fill(x, y, x + W, y + H, Ui.alpha(0xFFD54A, (int) (150 * endFlash)));
        fx.rain(dt, x, W, y - 2, 18);
        fx.sparkleRect(dt, x, y, W, H, 40, 0xFFD54A);
        fx.update(dt);
        fx.render(g);
    }

    // ---------- pieces ----------
    private static void frame(Gfx g, int x, int y, int H, int accent, float pulse) {
        for (int k = 5; k >= 1; k--) {
            g.fill(x - k * 2, y - k * 2, x + W + k * 2, y + H + k * 2, Ui.alpha(accent, (int) (6 + 7 * pulse)));
        }
        g.fill(x, y, x + W, y + H, 0xEB0A0014);
        g.grad(x, y, x + W, y + H, 0x3AA020F0, 0x00000000);
        g.border(x, y, W, H, Ui.alpha(accent, 150));
        runner(g, x, y, W, H, time * 110, 0xFFFFFF, 46);
        runner(g, x, y, W, H, time * 110 + (W + H), accent, 46);
    }

    private static void header(Gfx g, int x, int y, String title, String right, boolean live, int colA, int colB) {
        g.grad(x + 1, y + 1, x + W - 1, y + 14, colA, colB);
        g.fill(x + 5, y + 5, x + 12, y + 12, 0xFFFFD54A);   // little gift box icon
        g.fill(x + 8, y + 5, x + 9, y + 12, 0xFFFF4DDB);
        g.fill(x + 5, y + 8, x + 12, y + 9, 0xFFFF4DDB);
        g.text(title, x + 16, y + 4, 0xFFFFFFFF);
        if (live) {
            int a = (int) (130 + 125 * (0.5f + 0.5f * Math.sin(time * 6)));
            g.fill(x + W - 36, y + 5, x + W - 31, y + 10, Ui.alpha(0xFF3355, a));
            g.text(right, x + W - 28, y + 4, 0xFFFFFFFF);
        } else {
            g.text(right, x + W - 6 - g.w(right), y + 4, 0xFFFFFFFF);
        }
    }

    private static void avatar(Gfx g, int ax, int ay, String name) {
        g.fill(ax, ay, ax + 8, ay + 8, Ui.colorOf(name));
        g.fill(ax + 1, ay + 3, ax + 3, ay + 4, 0xFF1A0A2A);
        g.fill(ax + 5, ay + 3, ax + 7, ay + 4, 0xFF1A0A2A);
        g.fill(ax + 2, ay + 6, ax + 6, ay + 7, 0xFF1A0A2A);
        g.border(ax - 1, ay - 1, 10, 10, 0x66000000);
    }

    private static void perim(float pos, int w, int h) {
        float p = 2f * (w + h);
        pos = ((pos % p) + p) % p;
        if (pos < w) { tmp[0] = (int) pos; tmp[1] = 0; }
        else if (pos < w + h) { tmp[0] = w - 2; tmp[1] = (int) (pos - w); }
        else if (pos < 2 * w + h) { tmp[0] = (int) (w - 2 - (pos - w - h)); tmp[1] = h - 2; }
        else { tmp[0] = 0; tmp[1] = (int) (h - 2 - (pos - 2 * w - h)); }
    }

    /** A glowing comet that runs around the panel border. */
    private static void runner(Gfx g, int x, int y, int w, int h, float pos, int rgb, int len) {
        for (int i = 0; i < len; i += 2) {
            perim(pos - i, w, h);
            int a = (int) (230 * (1 - i / (float) len));
            g.fill(x + tmp[0], y + tmp[1], x + tmp[0] + 2, y + tmp[1] + 2, Ui.alpha(rgb, a));
        }
    }
}
