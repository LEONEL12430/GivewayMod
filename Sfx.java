package com.giveaway;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * All sound effects. Sounds are looked up by field name at runtime (with fallbacks),
 * so a renamed vanilla sound just goes silent instead of breaking the build.
 */
public final class Sfx {
    private static final Random R = new Random();
    private static final Map<String, SoundEvent> CACHE = new HashMap<>();

    private Sfx() {}

    private static SoundEvent find(String... names) {
        String key = names[0];
        if (CACHE.containsKey(key)) return CACHE.get(key);
        SoundEvent found = null;
        for (String n : names) {
            try {
                Object o = SoundEvents.class.getField(n).get(null);
                if (o instanceof SoundEvent se) { found = se; break; }
                if (o instanceof Holder<?> h && h.value() instanceof SoundEvent se2) { found = se2; break; }
            } catch (ReflectiveOperationException ignored) {}
        }
        CACHE.put(key, found);
        return found;
    }

    private static void play(float pitch, float vol, String... names) {
        SoundEvent s = find(names);
        if (s == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
    }

    public static void click()  { play(1f, 1f, "UI_BUTTON_CLICK"); }
    public static void hover()  { play(1.7f, 0.45f, "NOTE_BLOCK_HAT", "NOTE_BLOCK_HAT_BLOCK"); }
    public static void error()  { play(1f, 1f, "VILLAGER_NO"); }
    public static void chime()  { play(1.3f, 1f, "NOTE_BLOCK_CHIME"); }

    public static void join(int count) {
        play(0.8f + R.nextFloat() * 0.7f, 0.9f, "EXPERIENCE_ORB_PICKUP");
        play(1.0f + R.nextFloat() * 0.8f, 0.8f, "AMETHYST_BLOCK_CHIME");
    }

    public static void start() {
        play(1f, 1f, "FIREWORK_ROCKET_LAUNCH");
        play(1.4f, 0.8f, "BEACON_ACTIVATE");
        play(1.5f, 1f, "NOTE_BLOCK_BELL");
    }

    /** Countdown beep for the last 10 seconds, pitch rises as it gets closer. */
    public static void tick(int secLeft) { play(0.8f + (10 - secLeft) * 0.09f, 1f, "NOTE_BLOCK_PLING"); }

    public static void end() {
        play(1f, 1f, "BELL_BLOCK", "BELL_USE");
        play(1f, 1f, "UI_TOAST_CHALLENGE_COMPLETE");
        play(0.9f, 1f, "FIREWORK_ROCKET_BLAST");
    }

    public static void shuffle(float pitch) { play(pitch, 0.8f, "NOTE_BLOCK_XYLOPHONE"); }
    public static void heartbeat()          { play(1f, 1f, "WARDEN_HEARTBEAT"); }

    public static void doorOpen() {
        play(0.7f, 1f, "WOODEN_DOOR_OPEN");
        play(1.8f, 0.25f, "PORTAL_TRIGGER");
    }

    public static void win() {
        play(1f, 1f, "PLAYER_LEVELUP");
        play(1f, 1f, "UI_TOAST_CHALLENGE_COMPLETE");
        play(1f, 1f, "FIREWORK_ROCKET_LARGE_BLAST");
        play(1.2f, 1f, "NOTE_BLOCK_BELL");
        play(1f, 0.8f, "VILLAGER_CELEBRATE");
    }

    public static void lose() {
        play(0.8f, 1f, "VILLAGER_NO");
        play(0.6f, 1f, "NOTE_BLOCK_BASS");
        play(0.7f, 0.5f, "ANVIL_LAND");
    }

    public static void firework() {
        play(0.8f + R.nextFloat() * 0.5f, 0.8f, "FIREWORK_ROCKET_BLAST");
        play(0.9f + R.nextFloat() * 0.4f, 0.8f, "FIREWORK_ROCKET_TWINKLE");
    }

    public static void coin(float pitch) { play(pitch, 0.8f, "NOTE_BLOCK_CHIME"); }

    // ---- racing ----
    public static void countdown(boolean go) {
        if (go) { play(2.0f, 1f, "NOTE_BLOCK_PLING"); play(1f, 0.8f, "FIREWORK_ROCKET_LAUNCH"); }
        else play(1.0f, 1f, "NOTE_BLOCK_PLING");
    }
    public static void cartRoll()    { play(1.2f + R.nextFloat() * 0.3f, 0.35f, "MINECART_RIDING"); }
    public static void boatPaddle()  { play(0.9f + R.nextFloat() * 0.4f, 0.6f, "BOAT_PADDLE_WATER", "GENERIC_SPLASH"); }
    public static void boost()       { play(1.3f, 0.5f, "FIREWORK_ROCKET_LAUNCH"); }
    public static void oops()        { play(0.7f, 0.6f, "ANVIL_LAND", "VILLAGER_HURT"); }
    public static void finishLine()  { play(1f, 1f, "NOTE_BLOCK_BELL"); play(1.5f, 1f, "NOTE_BLOCK_CHIME"); }
}
