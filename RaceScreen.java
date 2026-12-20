package com.giveaway;

import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 2D side-view race. CART = minecarts on rails (cave), BOAT = boats on water (sunny lake).
 * Up to 8 random entrants race; first across the line wins. Turbo boosts, oops slowdowns,
 * rubber-banding and lead changes keep it close and dramatic.
 */
public class RaceScreen extends GameBase {
    public enum Mode { CART, BOAT }

    private enum Stage { READY, COUNTDOWN, RACING }

    private static final class Racer {
        GiveawayState.Entry e;
        int lane, place, color;
        float pos, target = 1f, retarget, boost, stumble, finishT = -1, puff;
    }

    private static final class Pop {
        Racer r; String s; int col; float age;
    }

    private static final float L = 1000f;      // track length (world units)
    private static final float S = 3.2f;       // pixels per unit
    private static final float START_X = 70f;

    private final Mode mode;
    private final boolean cart;
    private final List<Racer> racers = new ArrayList<>();
    private final List<Pop> pops = new ArrayList<>();
    private final int entrants;

    private Stage stage = Stage.READY;
    private float raceT, cdT, camX, camVel, sinceWin, soundT;
    private int finished, lastCd = -1;
    private Racer leader, winRacer;
    private boolean frozen, startHover;

    public RaceScreen(Screen parent, List<GiveawayState.Entry> pool, Mode mode) {
        super(parent, pool, mode == Mode.CART ? "Cart Race" : "Boat Race");
        this.mode = mode;
        this.cart = mode == Mode.CART;
        this.entrants = pool.size();
        List<GiveawayState.Entry> p = new ArrayList<>(pool);
        Collections.shuffle(p, rng);
        int n = Math.min(8, p.size());
        for (int i = 0; i < n; i++) {
            Racer r = new Racer();
            r.e = p.get(i);
            r.lane = i;
            r.color = Ui.colorOf(r.e.ign);
            racers.add(r);
        }
    }

    @Override protected GameBase again(List<GiveawayState.Entry> rest) { return new RaceScreen(parent, rest, mode); }

    // ---------- layout ----------
    private int laneTop() { return 56; }
    private int laneAreaH() { return height - laneTop() - 34; }
    private int laneH() { return Math.max(14, Math.min(34, laneAreaH() / racers.size())); }
    private int laneY(int i) { return laneTop() + (laneAreaH() - racers.size() * laneH()) / 2 + i * laneH(); }
    private float groundY(int i) { return laneY(i) + laneH() - (cart ? 3 : 4); }
    private float screenX(Racer r) { return START_X + r.pos * S - camX; }
    private float spriteScale() { return Math.min(1.25f, (laneH() - 3) / 28f); }

    private int startBtnX() { return width / 2 - 60; }
    private int startBtnY() { return height - 26; }

    // ---------- logic ----------
    @Override
    protected boolean click(double mx, double my) {
        if (stage == Stage.READY && Ui.in(mx, my, startBtnX(), startBtnY(), 120, 20)) {
            Sfx.click();
            stage = Stage.COUNTDOWN;
            cdT = 0;
            return true;
        }
        return false;
    }

    private void pop(Racer r, String s, int col) {
        Pop p = new Pop();
        p.r = r; p.s = s; p.col = col;
        pops.add(p);
    }

    private void step(Racer r, float dt, float lead) {
        r.retarget -= dt;
        if (r.retarget <= 0) {
            r.retarget = 0.5f + rng.nextFloat() * 0.9f;
            r.target = 0.88f + rng.nextFloat() * 0.26f;
        }
        if (r.finishT < 0 && r.boost <= 0 && r.stumble <= 0) {
            float x = rng.nextFloat();
            if (x < dt * 0.20f) { r.boost = 0.9f; pop(r, "TURBO!", 0xFF6BFF8A); Sfx.boost(); }
            else if (x < dt * 0.32f) { r.stumble = 0.7f; pop(r, "OOPS!", 0xFFFF5577); Sfx.oops(); }
        }
        r.boost = Math.max(0, r.boost - dt);
        r.stumble = Math.max(0, r.stumble - dt);

        float mul = r.target * (r.boost > 0 ? 1.65f : 1f) * (r.stumble > 0 ? 0.42f : 1f);
        float rubber = 1f + (lead - r.pos) / L * 0.35f;
        float v = (cart ? 68f : 62f) * mul * rubber;
        if (r.finishT >= 0) v *= Math.max(0.05f, 1f - (r.pos - L) / 110f);
        r.pos = Math.min(L + 110f, r.pos + v * dt);
    }

    @Override
    protected void update(float dt) {
        float camBefore = camX;

        if (stage == Stage.COUNTDOWN) {
            cdT += dt;
            int cdi = (int) cdT;
            if (cdi != lastCd && cdT < 3f) { lastCd = cdi; Sfx.countdown(false); }
            if (cdT >= 3f) {
                stage = Stage.RACING;
                raceT = 0;
                Sfx.countdown(true);
                fx.ring(width / 2f, height / 2f, 40, 200, 0x6BFF8A);
                flash = 0.5f; flashRgb = 0x6BFF8A;
            }
        }

        if (stage == Stage.RACING && !frozen) {
            raceT += dt;
            float lead = 0;
            for (Racer r : racers) lead = Math.max(lead, r.pos);
            for (Racer r : racers) step(r, dt, lead);

            for (Racer r : racers) {
                if (r.finishT < 0 && r.pos >= L) {
                    r.finishT = raceT;
                    r.place = ++finished;
                    if (r.place == 1) {
                        winRacer = r;
                        Sfx.finishLine();
                        celebrate(screenX(r), groundY(r.lane) - 10, r.e);
                    }
                }
            }
            if (winRacer != null) {
                sinceWin += dt;
                if (sinceWin >= 3.2f || finished >= racers.size()) frozen = true;
            }

            // lead change callout
            Racer nl = null;
            for (Racer r : racers) if (nl == null || r.pos > nl.pos) nl = r;
            if (nl != leader) {
                if (leader != null && raceT > 1.5f && winRacer == null) { pop(nl, "LEAD!", 0xFFFFD54A); Sfx.chime(); }
                leader = nl;
            }

            // ambient race sounds
            soundT += dt;
            float period = cart ? 0.9f : 0.5f;
            if (soundT >= period && winRacer == null) {
                soundT = 0;
                if (cart) Sfx.cartRoll(); else Sfx.boatPaddle();
            }
        }

        // camera follows the leader
        float lead = 0;
        for (Racer r : racers) lead = Math.max(lead, r.pos);
        float target = stage == Stage.RACING ? lead * S - width * 0.55f : 0f;
        float max = Math.max(0f, L * S + START_X + 150 - width);
        target = Math.max(0f, Math.min(max, target));
        camX += (target - camX) * Math.min(1f, dt * 5f);
        camVel = dt > 0 ? (camX - camBefore) / dt : 0;

        // trail particles
        if (stage == Stage.RACING && !frozen) {
            for (Racer r : racers) {
                r.puff += dt;
                while (r.puff >= 0.05f) {
                    r.puff -= 0.05f;
                    float x = screenX(r) - 4, y = groundY(r.lane) - 2;
                    if (cart) {
                        fx.emit(x, y - rng.nextFloat() * 3, -30 - camVel - rng.nextFloat() * 20, -10 - rng.nextFloat() * 25,
                                0.5f, 2 + rng.nextFloat() * 2, 0, 1.5f, 0x8A8A96, false);
                        if (r.boost > 0) fx.emit(x, y, -60 - camVel - rng.nextFloat() * 40, -20 + rng.nextFloat() * 40,
                                0.4f, 2, 0, 1f, 0xFFA030, true);
                    } else {
                        fx.emit(x, y, -40 - camVel - rng.nextFloat() * 30, -15 - rng.nextFloat() * 30,
                                0.5f, 2 + rng.nextFloat() * 2, 120, 1f, rng.nextBoolean() ? 0xFFFFFF : 0x9ED8FF, false);
                    }
                }
            }
        }

        pops.removeIf(p -> (p.age += dt) > 1.1f);
    }

    private List<Racer> ranking() {
        List<Racer> l = new ArrayList<>(racers);
        l.sort((a, b) -> {
            if (a.place > 0 && b.place > 0) return a.place - b.place;
            if (a.place > 0) return -1;
            if (b.place > 0) return 1;
            return Float.compare(b.pos, a.pos);
        });
        return l;
    }

    @Override protected boolean showBanner() { return revealed && celeb > 2.2f; }

    // ---------- render ----------
    @Override
    protected void draw(Gfx g, int mx, int my) {
        drawBackground(g);
        drawLanes(g);
        drawLines(g);

        // sprites
        for (Racer r : racers) drawRacer(g, r, r == leader && stage == Stage.RACING && winRacer == null);

        // pops
        for (Pop p : pops) {
            float x = screenX(p.r) + 14 * spriteScale();
            float y = groundY(p.r.lane) - 40 * spriteScale() - p.age * 14;
            Ui.fitted(g, p.s, x, y, 80, 0.9f, p.col);
        }

        fx.render(g);
        drawHeader(g);
        drawProgress(g);

        if (stage == Stage.READY) {
            startHover = Ui.in(mx, my, startBtnX(), startBtnY(), 120, 20);
            Ui.button(g, startBtnX(), startBtnY(), 120, 20, "START RACE", startHover, true, false);
        }

        if (stage == Stage.COUNTDOWN) {
            int s = 3 - (int) cdT;
            float frac = cdT - (int) cdT;
            float sc = 3f + 4f * (1 - frac) * (1 - frac);
            int col = s == 3 ? 0xFFFF5577 : s == 2 ? 0xFFFFA030 : 0xFFFFE27A;
            g.push();
            g.translate(width / 2f, height / 2f - 20);
            g.scale(sc, sc);
            g.ctext(String.valueOf(s), 0, -4, col);
            g.pop();
        }
        if (stage == Stage.RACING && raceT < 0.8f) {
            g.push();
            g.translate(width / 2f, height / 2f - 20);
            g.scale(6f, 6f);
            g.ctext("GO!", 0, -4, 0xFF6BFF8A);
            g.pop();
        }

        if (showBanner()) drawResults(g, mx, my);
    }

    private void drawBackground(Gfx g) {
        if (cart) {
            g.grad(0, 0, width, height, 0xFF0E0A1A, 0xFF1A1228);
            // hanging crystals / stalactites, parallax
            for (int i = 0; i < 30; i++) {
                float wx = (i * 131 + 40) % 1200;
                float x = ((wx - camX * 0.35f) % 1200 + 1200) % 1200 - 100;
                if (x < -20 || x > width + 20) continue;
                int h = 8 + (i * 37) % 22;
                boolean crystal = i % 3 == 0;
                int col = crystal ? Ui.alpha(0xB026FF, 200) : 0xFF2A2036;
                g.fill((int) x, 0, (int) x + 5, h, col);
                g.fill((int) x + 1, h, (int) x + 4, h + 4, col);
                if (crystal) {
                    float fl = 0.6f + 0.4f * (float) Math.sin(time * 3 + i);
                    g.fill((int) x - 3, 0, (int) x + 8, h + 6, Ui.alpha(0xB026FF, (int) (28 * fl)));
                }
            }
            // torches along the cave wall
            for (int i = 0; i < 12; i++) {
                float x = ((i * 190 + 60 - camX * 0.6f) % 2280 + 2280) % 2280 - 120;
                if (x < -10 || x > width + 10) continue;
                float fl = 0.7f + 0.3f * (float) Math.sin(time * 9 + i * 2);
                g.fill((int) x - 6, 30, (int) x + 8, 44, Ui.alpha(0xFF9A2E, (int) (30 * fl)));
                g.fill((int) x, 34, (int) x + 2, 44, 0xFF5A3A22);
                g.fill((int) x - 1, 30, (int) x + 3, 35, Ui.alpha(0xFFB040, (int) (230 * fl)));
            }
        } else {
            g.grad(0, 0, width, height, 0xFF2A6FB5, 0xFF8FD0F0);
            int sx = (int) (width * 0.82f);
            for (int k = 4; k >= 1; k--) g.fill(sx - k * 6, 14 - k * 6, sx + 14 + k * 6, 28 + k * 6, Ui.alpha(0xFFF2A8, 24));
            g.fill(sx, 14, sx + 14, 28, 0xFFFFF2A8);
            for (int i = 0; i < 9; i++) {
                float x = ((i * 170 + 30 - camX * 0.25f) % 1530 + 1530) % 1530 - 120;
                if (x < -80 || x > width + 20) continue;
                int y = 8 + (i * 23) % 36;
                g.fill((int) x, y, (int) x + 46, y + 9, 0xAAFFFFFF);
                g.fill((int) x + 8, y - 5, (int) x + 34, y + 2, 0xAAFFFFFF);
            }
        }
    }

    private void drawLanes(Gfx g) {
        for (int i = 0; i < racers.size(); i++) {
            int y0 = laneY(i), h = laneH();
            if (cart) {
                g.fill(0, y0, width, y0 + h, (i % 2 == 0) ? 0xFF1D1626 : 0xFF241C30);
                int gy = y0 + h - 3;
                g.fill(0, gy - 1, width, gy, 0xFFA8A8B4);
                g.fill(0, gy + 1, width, gy + 2, 0xFF6C6C78);
                int start = -(int) (camX % 16);
                for (int x = start; x < width; x += 16) g.fill(x, gy - 2, x + 3, gy + 3, 0xFF5A3A22);
            } else {
                g.grad(0, y0, width, y0 + h, 0xFF1B6FB8, 0xFF124C88);
                for (int x = 0; x < width; x += 12) {
                    float wv = (float) Math.sin((x + camX) * 0.09 + time * 3 + i) * 1.5f;
                    g.fill(x, (int) (y0 + h - 5 + wv), x + 5, (int) (y0 + h - 4 + wv), 0x66FFFFFF);
                }
            }
            g.fill(0, y0, width, y0 + 1, 0x33000000);
        }
    }

    private void drawLines(Gfx g) {
        int top = laneY(0), bottom = laneY(racers.size() - 1) + laneH();
        // start line
        int sx = (int) (START_X - camX);
        if (sx > -4 && sx < width) {
            g.fill(sx, top, sx + 2, bottom, 0xCCFFFFFF);
            g.text("START", sx - 12, top - 11, Ui.MUTED);
        }
        // finish line (checkered)
        int fxp = (int) (START_X + L * S - camX);
        if (fxp > -20 && fxp < width + 10) {
            for (int y = top; y < bottom; y += 4)
                for (int c = 0; c < 2; c++)
                    g.fill(fxp + c * 4, y, fxp + c * 4 + 4, Math.min(bottom, y + 4), ((y - top) / 4 + c) % 2 == 0 ? 0xFFFFFFFF : 0xFF101010);
            g.fill(fxp - 1, top - 14, fxp + 1, top, 0xFFCCCCCC);
            g.fill(fxp + 1, top - 14, fxp + 18, top - 7, ((int) (time * 4) % 2 == 0) ? 0xFFFFD54A : 0xFFFFFFFF);
            g.text("FINISH", fxp - 12, top - 24, Ui.GOLD);
        }
    }

    private void drawRacer(Gfx g, Racer r, boolean isLeader) {
        float sc = spriteScale();
        float sx = screenX(r);
        float gy = groundY(r.lane);
        boolean moving = stage == Stage.RACING && !frozen && r.pos < L + 100;
        float bob = moving ? (float) Math.sin(time * (cart ? 22 : 5) + r.lane * 1.3) * (cart ? 0.7f : 1.6f) : 0f;

        // speed streaks when boosting
        if (r.boost > 0) {
            for (int i = 0; i < 4; i++) {
                int len = 14 + i * 9;
                g.fill((int) (sx - len - 4), (int) (gy - 6 * sc - i * 4 * sc), (int) (sx - 4), (int) (gy - 6 * sc - i * 4 * sc) + 1, 0x88FFFFFF);
            }
        }

        g.push();
        g.translate(sx, gy + bob);
        g.scale(sc, sc);
        if (r.stumble > 0) g.rotate(-0.22f);

        int dark = Ui.lerp(r.color, 0xFF000000, 0.45f);
        if (cart) {
            if (r.boost > 0) {
                int fl = (int) (time * 30) % 2;
                g.fill(-12 - fl * 3, -10, -1, -6, 0xFFFF8A1E);
                g.fill(-8 - fl * 2, -9, -1, -7, 0xFFFFE27A);
            }
            g.fill(-1, -15, 29, -13, 0xFFB8B8C4);
            g.fill(0, -13, 28, -5, 0xFF7A7A86);
            g.fill(2, -12, 26, -6, 0xFF4A4A56);
            g.fill(5, -9, 7, -7, 0xFF9A9AA6);
            g.fill(21, -9, 23, -7, 0xFF9A9AA6);
            g.fill(4, -5, 11, 0, 0xFF1E1E22);
            g.fill(17, -5, 24, 0, 0xFF1E1E22);
            g.fill(6, -3, 9, -1, 0xFF8A8A92);
            g.fill(19, -3, 22, -1, 0xFF8A8A92);
            g.fill(9, -24, 19, -14, r.color);
            g.fill(9, -24, 19, -22, dark);
            g.fill(11, -20, 13, -18, 0xFF1A0A2A);
            g.fill(15, -20, 17, -18, 0xFF1A0A2A);
        } else {
            g.fill(0, -8, 32, -5, 0xFF9A6630);
            g.fill(3, -5, 29, -2, 0xFF7A4C20);
            g.fill(7, -2, 25, 0, 0xFF55341A);
            g.fill(32, -9, 35, -6, 0xFF9A6630);
            g.fill(-1, -10, 33, -8, 0xFFC08440);
            g.fill(2, -8, 30, -7, 0xFF3A2410);
            g.fill(12, -14, 20, -8, dark);
            g.fill(11, -24, 21, -14, r.color);
            g.fill(11, -24, 21, -22, dark);
            g.fill(13, -20, 15, -18, 0xFF1A0A2A);
            g.fill(17, -20, 19, -18, 0xFF1A0A2A);
            g.push();
            g.translate(24, -8);
            g.rotate(moving ? (float) Math.sin(time * 9 + r.lane) * 0.7f : 0.3f);
            g.fill(-1, 0, 1, 12, 0xFFC9A064);
            g.fill(-2, 10, 2, 14, 0xFFD8B070);
            g.pop();
            if (r.boost > 0) g.fill(-10, -3, -1, 0, 0xCCFFFFFF);
        }
        g.pop();

        // name tag (+ crown for the leader)
        float tagX = sx + 14 * sc, tagY = gy - 30 * sc - 8;
        g.push();
        g.translate(tagX, tagY);
        g.scale(0.7f, 0.7f);
        int tw = g.w(r.e.ign);
        g.fill(-tw / 2 - 2, -1, tw / 2 + 2, 9, 0xAA000000);
        g.text(r.e.ign, -tw / 2, 0, r.place == 1 ? Ui.GOLD : 0xFFFFFFFF);
        g.pop();
        if (isLeader || r.place == 1) {
            int cxp = (int) tagX, cyp = (int) tagY - 4;
            g.fill(cxp - 4, cyp, cxp + 5, cyp + 3, 0xFFFFD54A);
            g.fill(cxp - 4, cyp - 3, cxp - 2, cyp, 0xFFFFD54A);
            g.fill(cxp - 1, cyp - 4, cxp + 1, cyp, 0xFFFFD54A);
            g.fill(cxp + 3, cyp - 3, cxp + 5, cyp, 0xFFFFD54A);
        }
    }

    private void drawHeader(Gfx g) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3);
        Ui.fitted(g, cart ? "CART RACE" : "BOAT RACE", width / 2f, 6, width - 20, 2f, Ui.lerp(0xB026FF, 0xFFFFFF, 0.3f + 0.4f * pulse));
        String prize = GiveawayState.prizeLine();
        String sub = prize.isEmpty() ? "" : "PRIZE: " + prize;
        if (entrants > racers.size()) sub += (sub.isEmpty() ? "" : "   |   ") + racers.size() + " racers drawn from " + entrants;
        if (stage == Stage.READY && sub.isEmpty()) sub = "First across the line wins!";
        if (!sub.isEmpty()) Ui.fitted(g, sub, width / 2f, 26, width - 20, 1f, Ui.GOLD);
    }

    private void drawProgress(Gfx g) {
        int x0 = 40, x1 = width - 40, y = 40;
        g.fill(x0, y, x1, y + 6, 0xFF1B0A2C);
        g.border(x0 - 1, y - 1, x1 - x0 + 2, 8, 0xFF4A1678);
        for (Racer r : racers) {
            float f = Math.min(1f, r.pos / L);
            int x = (int) (x0 + (x1 - x0) * f);
            g.fill(x - 2, y - 2, x + 3, y + 8, 0xFF000000);
            g.fill(x - 1, y - 1, x + 2, y + 7, r.color);
        }
        g.fill(x1, y - 3, x1 + 2, y + 9, 0xFFFFFFFF);
    }

    private void drawResults(Gfx g, int mx, int my) {
        g.fill(0, 0, width, height, 0x99000000);
        int pw = Math.min(width - 30, 300), ph = 92;
        int px = (width - pw) / 2, py = Math.max(50, (height - ph) / 2 - 12);
        Ui.panel(g, px, py, pw, ph);
        drawBannerAt(g, py + 8);

        List<Racer> rank = ranking();
        int[] medal = {0xFFFFD54A, 0xFFC8C8D0, 0xFFCD7F32};
        String[] ord = {"1st", "2nd", "3rd"};
        for (int i = 0; i < Math.min(3, rank.size()); i++) {
            int yy = py + 48 + i * 13;
            g.fill(px + 16, yy, px + 24, yy + 9, medal[i]);
            g.text(ord[i], px + 28, yy + 1, medal[i]);
            g.text(g.font.plainSubstrByWidth(rank.get(i).e.ign, pw - 90), px + 54, yy + 1, i == 0 ? 0xFFFFFFFF : Ui.TEXT);
        }
        drawButtons(g, mx, my);
    }

    /** Banner centered in the results panel (same look as the doors banner). */
    private void drawBannerAt(Gfx g, float y) { drawBanner(g, y); }
}
