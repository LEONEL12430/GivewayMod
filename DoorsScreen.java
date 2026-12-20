package com.giveaway;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Doors 50/50: two random finalists are hidden behind two doors.
 * Click a door -> it opens. One hides the winner, the other is eliminated.
 */
public class DoorsScreen extends GameBase {
    private enum Stage { SHUFFLE, CHOOSE, OPENING, REVEALED }

    private final GiveawayState.Entry[] door = new GiveawayState.Entry[2];
    private final float[] open = new float[2];

    private int winnerDoor, pickedDoor = -1, hoverDoor = -1;
    private Stage stage = Stage.SHUFFLE;
    private float shuffleTick, heartTick;
    private boolean single, pendingBurst, otherStarted, otherDone;

    public DoorsScreen(net.minecraft.client.gui.screens.Screen parent, List<GiveawayState.Entry> pool) {
        super(parent, pool, "Giveaway Doors");
        List<GiveawayState.Entry> p = new ArrayList<>(pool);
        Collections.shuffle(p, rng);
        if (p.size() == 1) {
            single = true;
            door[0] = p.get(0);
            winnerDoor = 0;
            pickedDoor = 0;
            open[0] = 1f;
            stage = Stage.REVEALED;
            otherDone = true;
            pendingBurst = true;
        } else {
            door[0] = p.get(0);
            door[1] = p.get(1);
            winnerDoor = rng.nextInt(2); // the real 50/50
        }
    }

    @Override protected GameBase again(List<GiveawayState.Entry> rest) { return new DoorsScreen(parent, rest); }

    // ---------- layout ----------
    private int dh() { return (int) Math.min(120, height * 0.38f); }
    private int dw() { return (int) (dh() * 0.65f); }
    private float cx(int i) {
        if (single) return width / 2f;
        return width / 2f + (i == 0 ? -1 : 1) * Math.max(60, Math.min(110, width / 5f));
    }
    private float cy() { return height / 2f + 8; }

    private boolean inDoor(int i, double mx, double my) {
        if (door[i] == null) return false;
        return Ui.in(mx, my, (int) (cx(i) - dw() / 2f), (int) (cy() - dh() / 2f), dw(), dh());
    }

    private String name(int i) { return door[i] == null ? "-" : door[i].ign; }

    // ---------- logic ----------
    private void pick(int i) {
        pickedDoor = i;
        stage = Stage.OPENING;
        t = 0;
        heartTick = 0;
        Sfx.doorOpen();
    }

    @Override
    protected void update(float dt) {
        if (pendingBurst) { celebrate(cx(0), cy(), door[0]); pendingBurst = false; }

        switch (stage) {
            case SHUFFLE -> {
                shuffleTick += dt;
                if (shuffleTick >= 0.1f) { shuffleTick = 0; Sfx.shuffle(0.6f + t * 0.55f); }
                if (t >= 2.2f) {
                    stage = Stage.CHOOSE; t = 0;
                    flash = 0.6f; flashRgb = 0xB026FF;
                    fx.ring(width / 2f, 50, 40, 160, 0xD08CFF);
                    Sfx.chime();
                }
            }
            case CHOOSE -> {}
            case OPENING -> {
                open[pickedDoor] = Ui.ease(t / 1.6f);
                heartTick -= dt;
                if (heartTick <= 0) { heartTick = 0.55f; Sfx.heartbeat(); }
                if (t >= 1.6f) {
                    open[pickedDoor] = 1f;
                    stage = Stage.REVEALED;
                    t = 0;
                    if (pickedDoor == winnerDoor) {
                        celebrate(cx(pickedDoor), cy(), door[winnerDoor]);
                    } else {
                        fx.sad(cx(pickedDoor), cy(), 100);
                        flash = 0.7f; flashRgb = 0xC0305A;
                        shake = 0.3f;
                        Sfx.lose();
                    }
                }
            }
            case REVEALED -> {
                int o = 1 - pickedDoor;
                if (!single && door[o] != null) {
                    if (!otherStarted && t >= 1.2f) { otherStarted = true; Sfx.doorOpen(); }
                    open[o] = Ui.ease((t - 1.2f) / 1.3f);
                    if (!otherDone && t >= 2.5f) {
                        otherDone = true;
                        open[o] = 1f;
                        if (pickedDoor != winnerDoor) celebrate(cx(o), cy(), door[winnerDoor]);
                    }
                }
            }
        }
    }

    @Override
    protected boolean click(double mx, double my) {
        if (stage == Stage.CHOOSE) {
            for (int i = 0; i < 2; i++) if (inDoor(i, mx, my)) { pick(i); return true; }
        }
        return false;
    }

    // ---------- render ----------
    @Override
    protected void draw(Gfx g, int mx, int my) {
        g.grad(0, 0, width, height, 0xFF14002A, 0xFF030008);

        int hv = -1;
        if (stage == Stage.CHOOSE) for (int i = 0; i < 2; i++) if (inDoor(i, mx, my)) hv = i;
        if (hv != hoverDoor && hv >= 0) Sfx.hover();
        hoverDoor = hv;

        if (stage == Stage.OPENING) rays(g, cx(pickedDoor), cy(), 0.7f * Ui.ease(t / 1.6f), 0xD08CFF);
        if (revealed && winner != null) rays(g, cx(winnerDoor), cy(), Math.min(1f, celeb * 1.5f), 0xFFD54A);

        fx.render(g);

        int floorY = (int) (cy() + dh() / 2f) + 4;
        g.fill(0, floorY, width, floorY + 1, 0x66B026FF);
        g.grad(0, floorY + 1, width, floorY + 14, 0x33B026FF, 0x00000000);

        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3);
        Ui.fitted(g, single ? "WINNER!" : "DOOR DRAW", width / 2f, 8, width - 20, 2f, Ui.lerp(0xB026FF, 0xFFFFFF, 0.3f + 0.4f * pulse));
        String prize = GiveawayState.prizeLine();
        if (!prize.isEmpty()) Ui.fitted(g, "PRIZE: " + prize, width / 2f, 28, width - 20, 1f, Ui.GOLD);

        switch (stage) {
            case SHUFFLE -> {
                Ui.fitted(g, "Drawing two finalists...", width / 2f, 41, width - 20, 1f, Ui.MUTED);
                String flick = pool.get((int) (time * 18) % pool.size()).ign;
                Ui.fitted(g, flick, width / 2f, 53, width - 20, 1.3f, Ui.GOLD);
            }
            case CHOOSE -> {
                Ui.fitted(g, name(0) + "   VS   " + name(1), width / 2f, 41, width - 20, 1.2f, Ui.GOLD);
                Ui.fitted(g, "Pick a door - one hides the winner!", width / 2f, 54, width - 20, 1f, Ui.lerp(0x9A7ABF, 0xFFFFFF, pulse));
            }
            case OPENING -> Ui.fitted(g, "Opening door " + (pickedDoor + 1) + "...", width / 2f, 45, width - 20, 1.2f, Ui.TEXT);
            case REVEALED -> {
                if (!single) Ui.fitted(g, name(0) + "   VS   " + name(1), width / 2f, 45, width - 20, 1.1f, Ui.MUTED);
            }
        }

        for (int i = 0; i < 2; i++) {
            if (door[i] == null) continue;
            float jx = 0, jy = 0;
            if (stage == Stage.OPENING && i == pickedDoor) {
                float k = 2.5f * Math.min(1f, t / 1.2f);
                jx = (rng.nextFloat() - 0.5f) * k;
                jy = (rng.nextFloat() - 0.5f) * k;
            }
            if (hoverDoor == i) jy -= 3;
            g.push();
            g.translate(jx, jy);
            drawDoor(g, i, hoverDoor == i);
            g.pop();
        }

        if (showBanner()) {
            drawBanner(g, cy() + dh() / 2f + 12);
            drawButtons(g, mx, my);
        }
    }

    private void drawDoor(Gfx g, int i, boolean hover) {
        int w = dw(), h = dh();
        int x = (int) (cx(i) - w / 2f), y = (int) (cy() - h / 2f);
        float o = open[i];
        boolean isWin = i == winnerDoor;
        int glowRgb = o > 0.05f ? (isWin ? 0xFFD54A : 0xC0305A) : 0xB026FF;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3 + i * 1.7f);
        float gl = stage == Stage.CHOOSE ? (hover ? 1f : 0.55f + 0.35f * pulse) : (o > 0.05f ? 1f : 0.3f);

        for (int k = 7; k >= 1; k--) {
            g.fill(x - k * 3, y - k * 3, x + w + k * 3, y + h + k * 3, Ui.alpha(glowRgb, (int) (gl * 13)));
        }

        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xFF2A0745);
        g.border(x - 4, y - 4, w + 8, h + 8, hover ? 0xFFE0B0FF : 0xFF8A3AD0);

        g.fill(x, y, x + w, y + h, 0xFF05000A);
        if (o > 0f) g.grad(x, y, x + w, y + h, Ui.alpha(glowRgb, (int) (170 * o)), 0xFF05000A);

        if (o > 0.35f) {
            GiveawayState.Entry who = door[i];
            Ui.fitted(g, who.ign, cx(i), y + h / 2f - 14, w - 8, 1.1f, 0xFFFFFFFF);
            Ui.fitted(g, isWin ? "WINNER" : "ELIMINATED", cx(i), y + h / 2f + 2, w - 8, 0.9f, isWin ? Ui.GOLD : 0xFFFF6680);
            Ui.fitted(g, "@" + who.twitch, cx(i), y + h / 2f + 16, w - 8, 0.7f, Ui.MUTED);
        }

        int leaf = (int) (w * (1 - o));
        if (leaf > 0) {
            g.grad(x, y, x + leaf, y + h, 0xFF8A1FD6, 0xFF3C0A64);
            if (leaf > 20) {
                g.border(x + 5, y + 6, leaf - 10, h / 2 - 9, 0x66D08CFF);
                g.border(x + 5, y + h / 2 + 3, leaf - 10, h / 2 - 9, 0x66D08CFF);
            }
            g.fill(x + leaf - 3, y, x + leaf, y + h, 0xFF1A0530);
            if (leaf > 14) g.fill(x + leaf - 11, y + h / 2 - 2, x + leaf - 6, y + h / 2 + 3, 0xFFFFD54A);
            if (leaf > 30) {
                g.push();
                g.translate(x + leaf / 2f, y + h / 2f - 12);
                g.scale(3f, 3f);
                g.ctext(String.valueOf(i + 1), 0, 0, 0xFFE9C8FF);
                g.pop();
            }
        }
    }
}
