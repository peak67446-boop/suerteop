package com.randomloot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class RandomLootClient implements ClientModInitializer {

    private static KeyBinding rollKey;

    @Override
    public void onInitializeClient() {
        rollKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.randomloot.roll",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.randomloot"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (rollKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    ClientPlayNetworking.send(RandomLoot.ROLL_PACKET, PacketByteBufs.create());
                }
            }
        });
    }
}
