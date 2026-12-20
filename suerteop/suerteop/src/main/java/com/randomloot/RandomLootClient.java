package com.randomloot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class RandomLootClient implements ClientModInitializer {

    private static boolean wasDown = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean down = client.player != null
                    && client.currentScreen == null
                    && InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_O);

            if (down && !wasDown) {
                ClientPlayNetworking.send(RandomLoot.ROLL_PACKET, PacketByteBufs.create());
            }
            wasDown = down;
        });
    }
}
