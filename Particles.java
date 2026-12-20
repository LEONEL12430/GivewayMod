package com.giveaway;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public final class Particles {
    private static final class P { float x, y, vx, vy, life, max, size, g, drag; int rgb; boolean star; }

    public static final int[] FUN = {0xB026FF, 0xD08CFF, 0xFF4DDB, 0xFFD54A, 0xFFFFFF, 0x7A5CFF, 0x4DE8FF};
    private static final int[] SAD = {0x553366, 0x773355, 0x3A2A4A};
    private static final int CAP = 3000;

    private final List<P> list = new ArrayList<>();
    private final Random r = new Random();

    public void emit(float x, float y, float vx, float vy, float life, float size, float g, float drag, int rgb, boolean star) {
        if (list.size() >= CAP) return;
        P p = new P();
        p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.life = life; p.max = life;
        p.size = size; p.g = g; p.drag = drag; p.rgb = rgb; p.star = star;
        list.add(p);
    }

    /** Confetti explosion. */
    public void burst(float x, float y, int n) {
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            float s = 60 + r.nextFloat() * 280;
            emit(x, y, (float) Math.cos(a) * s, (float) Math.sin(a) * s - 140,
                    1.2f + r.nextFloat() * 1.3f, 2 + r.nextFloat() * 3, 420, 0, FUN[r.nextInt(FUN.length)], false);
        }
    }

    /** Firework with sparkly star particles. */
    public void firework(float x, float y, int rgb, int n) {
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            float s = 40 + r.nextFloat() * 170;
            int col = r.nextInt(4) == 0 ? 0xFFFFFF : rgb;
            emit(x, y, (float) Math.cos(a) * s, (float) Math.sin(a) * s,
                    0.9f + r.nextFloat() * 0.9f, 1 + r.nextFloat() * 2, 110, 1.8f, col, true);
        }
    }

    /** Expanding shockwave ring. */
    public void ring(float x, float y, int n, float speed, int rgb) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            emit(x, y, (float) Math.cos(a) * speed, (float) Math.sin(a) * speed, 0.8f, 2, 0, 1.6f, rgb, false);
        }
    }

    public void sad(float x, float y, int n) {
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            float s = 20 + r.nextFloat() * 90;
            emit(x, y, (float) Math.cos(a) * s, (float) Math.sin(a) * s - 30,
                    1.0f + r.nextFloat(), 2 + r.nextFloat() * 2, 220, 0, SAD[r.nextInt(SAD.length)], false);
        }
    }

    /** Slow floating dust over the whole screen. */
    public void ambient(float dt, int w, int h) {
        if (r.nextFloat() < dt * 18) {
            emit(r.nextFloat() * w, h + 4, (r.nextFloat() - 0.5f) * 10, -(20 + r.nextFloat() * 40),
                    4 + r.nextFloat() * 3, 1 + r.nextFloat() * 2, 0, 0, r.nextBoolean() ? 0xB026FF : 0xD08CFF, false);
        }
    }

    /** Glitter inside a rectangle. rate = particles/sec. */
    public void sparkleRect(float dt, int x, int y, int w, int h, float rate, int rgb) {
        float n = dt * rate;
        while (n > 0) {
            if (r.nextFloat() < n) {
                emit(x + r.nextFloat() * w, y + r.nextFloat() * h, (r.nextFloat() - 0.5f) * 6, -(4 + r.nextFloat() * 12),
                        0.8f + r.nextFloat(), 1 + r.nextFloat() * 1.5f, 0, 0, r.nextInt(3) == 0 ? 0xFFFFFF : rgb, r.nextInt(3) == 0);
            }
            n -= 1;
        }
    }

    /** Confetti falling from y across [x, x+w]. */
    public void rain(float dt, float x, float w, float y, float rate) {
        float n = dt * rate;
        while (n > 0) {
            if (r.nextFloat() < n) {
                emit(x + r.nextFloat() * w, y, (r.nextFloat() - 0.5f) * 40, 40 + r.nextFloat() * 80,
                        3f, 2 + r.nextFloat() * 2, 30, 0, FUN[r.nextInt(FUN.length)], false);
            }
            n -= 1;
        }
    }

    public void update(float dt) {
        Iterator<P> it = list.iterator();
        while (it.hasNext()) {
            P p = it.next();
            p.vy += p.g * dt;
            float k = Math.max(0f, 1f - p.drag * dt);
            p.vx *= k; p.vy *= k;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.life -= dt;
            if (p.life <= 0) it.remove();
        }
    }

    public void render(Gfx g) {
        for (P p : list) {
            float f = Math.min(1f, p.life / p.max * 2f);
            int a = (int) (230 * f);
            int s = Math.max(1, Math.round(p.size));
            int x = Math.round(p.x), y = Math.round(p.y);
            if (p.star) {
                int col = (a << 24) | p.rgb;
                g.fill(x - s, y, x + s + 1, y + 1, col);
                g.fill(x, y - s, x + 1, y + s + 1, col);
                g.fill(x, y, x + 1, y + 1, (a << 24) | 0xFFFFFF);
            } else {
                g.fill(x, y, x + s, y + s, (a << 24) | p.rgb);
            }
        }
    }
}
