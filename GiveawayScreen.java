package com.giveaway;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Control menu, docked on the right side of the screen. */
public class GiveawayScreen extends Screen {
    private static final class Btn {
        int x, y, w, h;
        Supplier<String> label;
        BooleanSupplier enabled, selected;
        Runnable action;
    }

    private final List<Btn> buttons = new ArrayList<>();
    private final Particles fx = new Particles();
    private EditBox channelField, prizeField, amountField;
    private int px, py, pw, ph, ox, scroll, hoverIdx = -1;
    private float time, slide, warn;
    private String warnMsg = "";
    private long last = System.nanoTime();

    public GiveawayScreen() {
        super(Component.literal("Giveaway"));
    }

    @Override
    public void onClose() {
        GiveawayState.save();
        super.onClose();
    }

    @Override
    protected void init() {
        buttons.clear();
        pw = Math.min(width - 12, 224);
        ph = height - 12;
        px = width - pw - 6;
        py = 6;
        int rx = px + 10, rw = pw - 20;

        channelField = new EditBox(this.font, rx, py + 50, rw - 62, 16, Component.literal("Channel"));
        channelField.setMaxLength(25);
        channelField.setHint(Component.literal("twitch channel..."));
        channelField.setValue(GiveawayState.channel);
        channelField.setResponder(s -> GiveawayState.channel = s.trim());
        addWidget(channelField);

        prizeField = new EditBox(this.font, rx, py + 82, rw, 16, Component.literal("Prize"));
        prizeField.setMaxLength(40);
        prizeField.setHint(Component.literal("prize name (optional) e.g. dragon head"));
        prizeField.setValue(GiveawayState.prizeName);
        prizeField.setResponder(s -> GiveawayState.prizeName = s.trim());
        addWidget(prizeField);

        amountField = new EditBox(this.font, rx, py + 102, rw, 16, Component.literal("Amount"));
        amountField.setMaxLength(20);
        amountField.setHint(Component.literal("amount to give  e.g. 500k"));
        amountField.setValue(GiveawayState.prizeText);
        amountField.setResponder(s -> {
            GiveawayState.prizeText = s.trim();
            GiveawayState.prizeAmount = GiveawayState.parseAmount(s);
        });
        addWidget(amountField);

        add(rx + rw - 58, py + 50, 58, 16, () -> GiveawayState.twitch.isActive() ? "Reconnect" : "Connect",
                () -> true, () -> false, () -> GiveawayState.twitch.connect(GiveawayState.channel));

        String[] quick = {"100k", "500k", "1m", "5m"};
        int qw = (rw - 9) / 4;
        for (int i = 0; i < quick.length; i++) {
            final String q = quick[i];
            add(rx + i * (qw + 3), py + 122, qw, 14, q::toUpperCase, () -> true,
                    () -> amountField.getValue().trim().equalsIgnoreCase(q), () -> amountField.setValue(q));
        }

        int[] mins = {1, 3, 5, 10};
        int bw = (rw - 9) / 4;
        for (int i = 0; i < mins.length; i++) {
            final long ms = mins[i] * 60_000L;
            add(rx + i * (bw + 3), py + 161, bw, 14, () -> (ms / 60_000) + " min",
                    () -> GiveawayState.phase != GiveawayState.Phase.RUNNING,
                    () -> GiveawayState.durationMs == ms, () -> GiveawayState.durationMs = ms);
        }

        add(rx, py + 178, rw, 20,
                () -> GiveawayState.phase == GiveawayState.Phase.RUNNING ? "End Early" : "Start Giveaway",
                () -> true, () -> false, () -> {
                    if (GiveawayState.phase == GiveawayState.Phase.RUNNING) {
                        GiveawayState.stop();
                    } else if (GiveawayState.channel.isBlank()) {
                        warn = 2f; warnMsg = "Enter your Twitch channel first!";
                        Sfx.error();
                    } else {
                        GiveawayState.start();
                        onClose(); // HUD takes over
                    }
                });

        // draw-winner mini games
        BooleanSupplier canDraw = () -> GiveawayState.phase != GiveawayState.Phase.RUNNING && !GiveawayState.entries.isEmpty();
        int gw = (rw - 6) / 3;
        add(rx, py + 211, gw, 16, () -> "Doors", canDraw, () -> false,
                () -> minecraft.gui.setScreen(new DoorsScreen(this, GiveawayState.snapshot())));
        add(rx + gw + 3, py + 211, gw, 16, () -> "Cart", canDraw, () -> false,
                () -> minecraft.gui.setScreen(new RaceScreen(this, GiveawayState.snapshot(), RaceScreen.Mode.CART)));
        add(rx + 2 * (gw + 3), py + 211, gw, 16, () -> "Boat", canDraw, () -> false,
                () -> minecraft.gui.setScreen(new RaceScreen(this, GiveawayState.snapshot(), RaceScreen.Mode.BOAT)));

        add(rx, py + 231, rw / 2 - 2, 14, () -> "Reset", () -> true, () -> false, () -> { GiveawayState.reset(); scroll = 0; });
        add(rx + rw / 2 + 2, py + 231, rw / 2 - 2, 14, () -> "Close", () -> true, () -> false, this::onClose);
    }

    private void add(int x, int y, int w, int h, Supplier<String> label, BooleanSupplier en, BooleanSupplier sel, Runnable a) {
        Btn b = new Btn();
        b.x = x; b.y = y; b.w = w; b.h = h; b.label = label; b.enabled = en; b.selected = sel; b.action = a;
        buttons.add(b);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ge, int mx, int my, float delta) {
        Gfx g = new Gfx(ge, this.font);
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt;
        warn = Math.max(0, warn - dt);
        slide = Math.min(1f, slide + dt * 3.2f);
        ox = (int) ((1 - Ui.ease(slide)) * (pw + 24));
        int X = px + ox;
        int rx = X + 10, rw = pw - 20;

        g.fill(0, 0, width, height, Ui.alpha(0x000000, (int) (90 * Ui.ease(slide))));
        Ui.panel(g, X, py, pw, ph);
        fx.sparkleRect(dt, X, py, pw, ph, 12, 0xB026FF);
        fx.update(dt);
        fx.render(g);

        // title
        g.push();
        g.translate(rx, py + 8);
        g.scale(1.6f, 1.6f);
        g.text("GIVEAWAY", 0, 0, Ui.lerp(0xD08CFF, 0xFFFFFF, 0.5f + 0.5f * (float) Math.sin(time * 2)));
        g.pop();

        // status line
        boolean conn = GiveawayState.twitch.isConnected();
        g.text(g.font.plainSubstrByWidth(GiveawayState.twitch.status, rw - 70), rx, py + 24, conn ? 0xFF6BFF8A : Ui.MUTED);
        if (GiveawayState.phase == GiveawayState.Phase.RUNNING) {
            String t = GiveawayState.fmt(GiveawayState.remainingMs()) + "  " + GiveawayState.entries.size() + " in";
            g.text(t, rx + rw - g.w(t), py + 24, 0xFFFFFFFF);
        } else if (GiveawayState.phase == GiveawayState.Phase.ENDED) {
            String t = "CLOSED  " + GiveawayState.entries.size() + " in";
            g.text(t, rx + rw - g.w(t), py + 24, Ui.GOLD);
        }
        g.fill(rx, py + 35, rx + rw, py + 36, 0xFF7A22C8);

        label(g, "TWITCH CHANNEL", rx, py + 40);
        label(g, "PRIZE", rx, py + 72);
        label(g, "TIMER", rx, py + 151);
        label(g, "DRAW WINNER", rx, py + 200);

        channelField.setX(rx); prizeField.setX(rx); amountField.setX(rx);
        channelField.extractRenderState(ge, mx, my, delta);
        prizeField.extractRenderState(ge, mx, my, delta);
        amountField.extractRenderState(ge, mx, my, delta);

        long a = GiveawayState.prizeAmount;
        if (warn > 0) {
            int col = ((int) (time * 10) % 2 == 0) ? 0xFFFF5577 : 0xFFFFFFFF;
            g.ctext(warnMsg, X + pw / 2f, py + 139, col);
        } else {
            String pv = a > 0 ? "Winner gets  " + GiveawayState.fmtFull(a) : "Type an amount, e.g. 500k / 1.5m";
            g.ctext(pv, X + pw / 2f, py + 139, a > 0 ? Ui.GOLD : Ui.MUTED);
        }

        int hi = -1;
        for (int i = 0; i < buttons.size(); i++) {
            Btn b = buttons.get(i);
            boolean hov = Ui.in(mx, my, b.x + ox, b.y, b.w, b.h);
            boolean en = b.enabled.getAsBoolean();
            if (hov && en) hi = i;
            Ui.button(g, b.x + ox, b.y, b.w, b.h, b.label.get(), hov, en, b.selected.getAsBoolean());
        }
        if (hi != hoverIdx && hi >= 0) Sfx.hover();
        hoverIdx = hi;

        // spare room? show the entries list
        int listTop = py + 250, listBottom = py + ph - 8;
        if (listBottom - listTop >= 36) renderEntries(g, X, listTop, listBottom);
    }

    private void label(Gfx g, String s, int x, int y) {
        g.fill(x, y + 1, x + 2, y + 8, 0xFFB026FF);
        g.text(s, x + 5, y, Ui.MUTED);
    }

    private void renderEntries(Gfx g, int X, int top, int bottom) {
        int lx = X + 10, lw = pw - 20;
        List<GiveawayState.Entry> list = GiveawayState.snapshot();
        g.text("ENTRIES (" + list.size() + ")", lx, top, Ui.PURPLE_LIGHT);
        int y0 = top + 11;
        g.fill(lx, y0, lx + lw, bottom, 0xAA06000C);
        g.border(lx, y0, lw, bottom - y0, 0xFF4A1678);
        int rowH = 11, vis = bottom - y0 - 4;
        int maxScroll = Math.max(0, list.size() * rowH - vis);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        g.scissor(lx + 1, y0 + 2, lx + lw - 1, bottom - 2);
        for (int i = 0; i < list.size(); i++) {
            int yy = y0 + 2 + i * rowH - scroll;
            if (yy + rowH < y0 || yy > bottom) continue;
            if (i % 2 == 0) g.fill(lx + 1, yy, lx + lw - 1, yy + rowH, 0x2AA020F0);
            g.text(list.get(i).ign, lx + 5, yy + 1, Ui.TEXT);
        }
        g.unscissor();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
        scroll -= (int) (vAmt * 22);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Btn b : buttons) {
                if (b.enabled.getAsBoolean() && Ui.in(event.x(), event.y(), b.x + ox, b.y, b.w, b.h)) {
                    Sfx.click();
                    b.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
