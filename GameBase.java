package com.giveaway;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Shared stuff for all winner minigames: effects, celebration, winner banner + buttons. */
public abstract class GameBase extends Screen {
    protected final Screen parent;
    protected final List<GiveawayState.Entry> pool;
    protected final Random rng = new Random();
    protected final Particles fx = new Particles();

    protected float t, time, shake, flash, celeb, countT, fwTick, copied;
    protected int flashRgb = 0xFFFFFF;
    protected boolean revealed, announced;
    protected GiveawayState.Entry winner;
    private long last = System.nanoTime();

    protected GameBase(Screen parent, List<GiveawayState.Entry> pool, String title) {
        super(Component.literal(title));
        this.parent = parent;
        this.pool = new ArrayList<>(pool);
    }

    protected abstract void update(float dt);
    protected abstract void draw(Gfx g, int mx, int my);
    protected abstract GameBase again(List<GiveawayState.Entry> rest);
    protected boolean click(double mx, double my) { return false; }

    protected boolean showBanner() { return revealed && celeb > 0.5f; }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    // ---------- celebration ----------
    protected void celebrate(float x, float y, GiveawayState.Entry w) {
        winner = w;
        fx.burst(x, y, 280);
        fx.ring(x, y, 50, 220, 0xFFD54A);
        fx.ring(x, y, 36, 130, 0xFF4DDB);
        flash = 1f; flashRgb = 0xFFE27A;
        shake = 0.7f;
        revealed = true;
        celeb = 0;
        Sfx.win();
    }

    private void celebrationTick(float dt) {
        if (copied > 0) copied -= dt;
        if (revealed) {
            celeb += dt;
            fx.rain(dt, 0, width, -4, 55);
            fwTick -= dt;
            if (fwTick <= 0 && celeb < 9f) {
                fwTick = 0.35f + rng.nextFloat() * 0.45f;
                float fxX = width * (0.12f + rng.nextFloat() * 0.76f);
                float fxY = height * (0.12f + rng.nextFloat() * 0.38f);
                fx.firework(fxX, fxY, Particles.FUN[rng.nextInt(Particles.FUN.length)], 38);
                Sfx.firework();
            }
        }
        if (showBanner() && winner != null) {
            if (!announced) {
                announced = true;
                GiveawayState.winner = winner;
                if (minecraft.player != null) {
                    long a = GiveawayState.prizeAmount;
                    minecraft.player.sendSystemMessage(Component.literal("[Giveaway] WINNER: " + winner.ign
                            + " (twitch: " + winner.twitch + ")" + (a > 0 ? "  -> /pay " + winner.ign + " " + a : "")));
                }
            }
            float before = countT;
            countT += dt;
            if (countT < 1.6f && (int) (countT / 0.07f) != (int) (before / 0.07f)) Sfx.coin(0.7f + countT * 0.8f);
        }
    }

    // ---------- shared drawing ----------
    protected void rays(Gfx g, float cx, float cy, float intensity, int rgb) {
        for (int k = 0; k < 14; k++) {
            g.push();
            g.translate(cx, cy);
            g.rotate((float) Math.toRadians(time * 14 + k * (360f / 14)));
            int th = 2 + (k % 2);
            for (int s = 0; s < 8; s++) {
                int a = (int) (intensity * 34 * (1 - s / 8f));
                g.fill(s * 28, -th, (s + 1) * 28, th, Ui.alpha(rgb, a));
            }
            g.pop();
        }
    }

    protected void drawBanner(Gfx g, float y) {
        if (winner == null) return;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3);
        Ui.fitted(g, "WINNER: " + winner.ign, width / 2f, y, width - 20, 1.6f + 0.1f * pulse, Ui.lerp(0xFFD54A, 0xFFFFFF, pulse * 0.5f));
        long a = GiveawayState.prizeAmount;
        if (a > 0) {
            long shown = (long) (a * Ui.ease(countT / 1.6f));
            Ui.fitted(g, "wins " + GiveawayState.fmtFull(shown), width / 2f, y + 17, width - 20, 1.2f, Ui.GOLD);
        } else if (!GiveawayState.prizeLine().isEmpty()) {
            Ui.fitted(g, "wins " + GiveawayState.prizeLine(), width / 2f, y + 17, width - 20, 1.2f, Ui.GOLD);
        }
    }

    protected int btnW() { return 92; }
    protected int btnX(int i) { return width / 2 - (3 * btnW() + 12) / 2 + i * (btnW() + 6); }
    protected int btnY() { return height - 24; }
    protected boolean canAgain() { return pool.size() > 1; }

    protected void drawButtons(Gfx g, int mx, int my) {
        String[] labels = {"Back", "Draw Again", copied > 0 ? "Copied!" : "Copy /pay"};
        for (int i = 0; i < 3; i++) {
            boolean en = i != 1 || canAgain();
            Ui.button(g, btnX(i), btnY(), btnW(), 18, labels[i], Ui.in(mx, my, btnX(i), btnY(), btnW(), 18), en, i == 2 && copied > 0);
        }
    }

    private boolean winnerClick(double mx, double my) {
        if (Ui.in(mx, my, btnX(0), btnY(), btnW(), 18)) { Sfx.click(); onClose(); return true; }
        if (canAgain() && Ui.in(mx, my, btnX(1), btnY(), btnW(), 18)) {
            Sfx.click();
            final String key = winner.twitch;
            List<GiveawayState.Entry> rest = new ArrayList<>(pool);
            rest.removeIf(e -> e.twitch.equals(key));
            GiveawayState.winner = null;
            minecraft.gui.setScreen(again(rest));
            return true;
        }
        if (Ui.in(mx, my, btnX(2), btnY(), btnW(), 18)) {
            Sfx.click();
            long a = GiveawayState.prizeAmount;
            String cmd = "/pay " + winner.ign + (a > 0 ? " " + a : "");
            GLFW.glfwSetClipboardString(GLFW.glfwGetCurrentContext(), cmd);
            copied = 2f;
            return true;
        }
        return false;
    }

    // ---------- Screen plumbing ----------
    @Override
    public void extractRenderState(GuiGraphicsExtractor ge, int mx, int my, float delta) {
        Gfx g = new Gfx(ge, this.font);
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt;
        t += dt;
        update(dt);
        celebrationTick(dt);
        fx.ambient(dt, width, height);
        fx.update(dt);

        float sx = 0, sy = 0;
        if (shake > 0) {
            shake = Math.max(0, shake - dt);
            float k = shake * 14;
            sx = (rng.nextFloat() - 0.5f) * k;
            sy = (rng.nextFloat() - 0.5f) * k;
        }
        g.push();
        g.translate(sx, sy);
        draw(g, mx, my);
        g.pop();

        if (flash > 0) {
            g.fill(0, 0, width, height, Ui.alpha(flashRgb, (int) (130 * flash)));
            flash = Math.max(0, flash - dt * 2.2f);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (click(event.x(), event.y())) return true;
            if (showBanner() && winner != null && winnerClick(event.x(), event.y())) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
