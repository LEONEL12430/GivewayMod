package com.giveaway;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class GiveawayMod implements ClientModInitializer {
    public static final String ID = "giveawaymod";
    public static KeyMapping OPEN;

    @Override
    public void onInitializeClient() {
        GiveawayState.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        InputConstants.Type type;
        try { type = InputConstants.Type.valueOf("KEYBOARD"); }
        catch (IllegalArgumentException e) { type = InputConstants.Type.valueOf("KEYSYM"); }
        OPEN = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.giveawaymod.open", type, GLFW.GLFW_KEY_G, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN.consumeClick()) {
                if (mc.gui.screen() == null) mc.gui.setScreen(new GiveawayScreen());
            }
            GiveawayState.tick(mc);
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "giveaway_hud"),
                (graphics, delta) -> GiveawayHud.render(new Gfx(graphics, Minecraft.getInstance().font)));
    }
}
