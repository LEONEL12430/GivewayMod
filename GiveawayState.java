package com.giveaway;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class GiveawayState {
    public enum Phase { IDLE, RUNNING, ENDED }

    public static final class Entry {
        public final String twitch;
        public volatile String ign;
        public final long joinedAt;
        Entry(String twitch, String ign, long joinedAt) { this.twitch = twitch; this.ign = ign; this.joinedAt = joinedAt; }
    }

    public static volatile Phase phase = Phase.IDLE;
    public static final Map<String, Entry> entries = Collections.synchronizedMap(new LinkedHashMap<>());
    public static volatile long endTime, totalMs;
    public static volatile long durationMs = 5 * 60 * 1000L;
    public static String channel = "";
    public static String prizeName = "";
    public static String prizeText = "";
    public static volatile long prizeAmount;
    public static volatile Entry winner;
    public static final TwitchChat twitch = new TwitchChat();

    private static int lastTickSec = -1;

    private GiveawayState() {}

    // ---------- giveaway flow ----------
    public static boolean addEntry(String twitchUser, String ign) {
        if (phase != Phase.RUNNING) return false;
        String key = twitchUser.toLowerCase(Locale.ROOT);
        Entry ex = entries.get(key);
        if (ex != null) { ex.ign = ign; return true; } // re-join just updates the ign
        entries.put(key, new Entry(twitchUser, ign, System.currentTimeMillis()));
        Minecraft.getInstance().execute(() -> {
            Sfx.join(entries.size());
            GiveawayHud.onJoin(ign);
        });
        return true;
    }

    public static long remainingMs() {
        if (phase != Phase.RUNNING) return 0;
        return Math.max(0, endTime - System.currentTimeMillis());
    }

    public static void start() {
        entries.clear();
        winner = null;
        totalMs = durationMs;
        endTime = System.currentTimeMillis() + durationMs;
        phase = Phase.RUNNING;
        lastTickSec = -1;
        if (!twitch.isActive() && !channel.isBlank()) twitch.connect(channel);
        save();
        Sfx.start();
        GiveawayHud.onStart();
    }

    public static void stop() {
        if (phase != Phase.RUNNING) return;
        phase = Phase.ENDED;
        Sfx.end();
        GiveawayHud.onEnd();
    }

    public static void reset() {
        entries.clear();
        winner = null;
        phase = Phase.IDLE;
    }

    public static List<Entry> snapshot() {
        synchronized (entries) { return new ArrayList<>(entries.values()); }
    }

    public static void tick(Minecraft mc) {
        if (phase != Phase.RUNNING) return;
        long rem = remainingMs();
        if (rem == 0) {
            stop();
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("[Giveaway] Entries closed! " + entries.size() + " entered. Press G to draw."));
            }
            return;
        }
        int sec = (int) ((rem + 999) / 1000);
        if (sec != lastTickSec) {
            lastTickSec = sec;
            if (sec <= 10) Sfx.tick(sec);
            else if (sec == 30 || sec == 60) Sfx.chime();
        }
    }

    // ---------- formatting / parsing ----------
    public static String fmt(long ms) {
        long s = (ms + 999) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /** "500k" "1.5m" "2b" "250000" -> number. 0 if invalid. */
    public static long parseAmount(String s) {
        if (s == null) return 0;
        s = s.trim().toLowerCase(Locale.ROOT).replace("$", "").replace(",", "").replace("_", "");
        if (s.isEmpty()) return 0;
        double mul = 1;
        char last = s.charAt(s.length() - 1);
        if (last == 'k') { mul = 1e3; s = s.substring(0, s.length() - 1); }
        else if (last == 'm') { mul = 1e6; s = s.substring(0, s.length() - 1); }
        else if (last == 'b') { mul = 1e9; s = s.substring(0, s.length() - 1); }
        try {
            double v = Double.parseDouble(s.trim()) * mul;
            if (v < 0 || v > 1e15) return 0;
            return Math.round(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String trimNum(double d) {
        String s = String.format(Locale.ROOT, "%.2f", d);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    /** $459K style */
    public static String fmtAmount(long v) {
        if (v >= 1_000_000_000L) return "$" + trimNum(v / 1e9) + "B";
        if (v >= 1_000_000L) return "$" + trimNum(v / 1e6) + "M";
        if (v >= 1_000L) return "$" + trimNum(v / 1e3) + "K";
        return "$" + v;
    }

    /** $500,000 style */
    public static String fmtFull(long v) { return "$" + String.format(Locale.ROOT, "%,d", v); }

    public static String prizeLine() {
        String n = prizeName == null ? "" : prizeName.trim();
        long a = prizeAmount;
        if (!n.isEmpty() && a > 0) return n + " - " + fmtAmount(a);
        if (a > 0) return fmtAmount(a);
        return n;
    }

    // ---------- tiny config file ----------
    private static Path cfg() { return FabricLoader.getInstance().getConfigDir().resolve("giveawaymod.properties"); }

    public static void load() {
        try {
            Path p = cfg();
            if (!Files.exists(p)) return;
            Properties pr = new Properties();
            try (InputStream in = Files.newInputStream(p)) { pr.load(in); }
            channel = pr.getProperty("channel", "");
            prizeName = pr.getProperty("prizeName", "");
            prizeText = pr.getProperty("prizeAmount", "");
            prizeAmount = parseAmount(prizeText);
            durationMs = Long.parseLong(pr.getProperty("duration", "300000"));
        } catch (Exception ignored) {}
    }

    public static void save() {
        try {
            Properties pr = new Properties();
            pr.setProperty("channel", channel);
            pr.setProperty("prizeName", prizeName);
            pr.setProperty("prizeAmount", prizeText);
            pr.setProperty("duration", String.valueOf(durationMs));
            try (OutputStream out = Files.newOutputStream(cfg())) { pr.store(out, "Giveaway Mod"); }
        } catch (Exception ignored) {}
    }
}
