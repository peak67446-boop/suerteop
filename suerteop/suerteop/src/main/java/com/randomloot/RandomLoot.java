package com.randomloot;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RandomLoot implements ModInitializer {

    public static final Identifier ROLL_PACKET = new Identifier("randomloot", "roll");

    // Tiempo minimo entre premios (40 ticks = 2 segundos).
    private static final int COOLDOWN_TICKS = 40;

    private static final List<Entry> LOOT = new ArrayList<>();
    private static final Map<UUID, Integer> LAST_ROLL = new HashMap<>();
    private static int totalWeight = 0;

    private static class Entry {
        final int weight;
        final String name;
        final ItemStack[] stacks;

        Entry(int weight, String name, ItemStack[] stacks) {
            this.weight = weight;
            this.name = name;
            this.stacks = stacks;
        }
    }

    /** Crea un item con encantamientos: item(Items.X, Enchantments.A, 3, Enchantments.B, 1) */
    private static ItemStack item(Item item, Object... enchants) {
        ItemStack stack = new ItemStack(item);
        for (int i = 0; i + 1 < enchants.length; i += 2) {
            stack.addEnchantment((Enchantment) enchants[i], (Integer) enchants[i + 1]);
        }
        return stack;
    }

    private static ItemStack many(Item item, int count) {
        return new ItemStack(item, count);
    }

    /** Agrega un premio. "weight" es la probabilidad: mas alto = sale mas seguido. */
    private static void add(int weight, String name, ItemStack... stacks) {
        LOOT.add(new Entry(weight, name, stacks));
        totalWeight += weight;
    }

    private static void buildLoot() {
        // ---- Comunes (diamante) ----
        add(10, "Espada de diamante",
                item(Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 4, Enchantments.UNBREAKING, 3));
        add(10, "Hacha de diamante",
                item(Items.DIAMOND_AXE, Enchantments.SHARPNESS, 4, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3));
        add(10, "Pico de diamante",
                item(Items.DIAMOND_PICKAXE, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3, Enchantments.FORTUNE, 3));
        add(8, "Pala de diamante",
                item(Items.DIAMOND_SHOVEL, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3));
        add(6, "Casco de diamante", item(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(6, "Pechera de diamante", item(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(6, "Pantalones de diamante", item(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(6, "Botas de diamante", item(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3, Enchantments.FEATHER_FALLING, 4));

        // ---- Recursos y comida ----
        add(10, "16 diamantes", many(Items.DIAMOND, 16));
        add(8, "16 manzanas doradas", many(Items.GOLDEN_APPLE, 16));
        add(6, "16 perlas de Ender", many(Items.ENDER_PEARL, 16));
        add(6, "32 botellas de experiencia", many(Items.EXPERIENCE_BOTTLE, 32));
        add(4, "64 filetes cocidos", many(Items.COOKED_BEEF, 64));
        add(4, "Escudo reforzado", item(Items.SHIELD, Enchantments.UNBREAKING, 3));
        add(3, "16 TNT", many(Items.TNT, 16));

        // ---- Raros ----
        add(5, "Arco poderoso", item(Items.BOW, Enchantments.POWER, 4, Enchantments.UNBREAKING, 3, Enchantments.INFINITY, 1), many(Items.ARROW, 1));
        add(4, "Totem de la inmortalidad (x2)", many(Items.TOTEM_OF_UNDYING, 2));
        add(3, "4 lingotes de netherita", many(Items.NETHERITE_INGOT, 4));
        add(3, "Espada de netherita",
                item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.UNBREAKING, 3, Enchantments.FIRE_ASPECT, 2));
        add(3, "Pico de netherita",
                item(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));
        add(2, "Pechera de netherita", item(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3));
        add(2, "Tridente", item(Items.TRIDENT, Enchantments.LOYALTY, 3, Enchantments.UNBREAKING, 3));
        add(2, "Elytra + 64 cohetes", item(Items.ELYTRA, Enchantments.UNBREAKING, 3), many(Items.FIREWORK_ROCKET, 64));

        // ---- Muy raros ----
        add(1, "5 manzanas doradas encantadas", many(Items.ENCHANTED_GOLDEN_APPLE, 5));
        add(1, "Faro (beacon)", many(Items.BEACON, 1));
    }

    @Override
    public void onInitialize() {
        buildLoot();

        // Paquete que manda el cliente cuando presionas la tecla.
        ServerPlayNetworking.registerGlobalReceiver(ROLL_PACKET,
                (server, player, handler, buf, responseSender) -> server.execute(() -> roll(player)));

        // Tambien funciona con el comando /suerte
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) ->
                dispatcher.register(CommandManager.literal("suerte")
                        .requires(src -> !src.getMinecraftServer().isDedicated() || src.hasPermissionLevel(2))
                        .executes(ctx -> {
                            roll(ctx.getSource().getPlayer());
                            return 1;
                        })));
    }

    private static void roll(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        // En un servidor publico solo los operadores pueden usarlo.
        if (server.isDedicated() && !player.hasPermissionLevel(2)) {
            player.sendMessage(new LiteralText("No tienes permiso para usar esto").formatted(Formatting.RED), false);
            return;
        }

        int now = server.getTicks();
        Integer last = LAST_ROLL.get(player.getUuid());
        if (last != null && now - last < COOLDOWN_TICKS) {
            player.sendMessage(new LiteralText("Espera un poquito...").formatted(Formatting.GRAY), true);
            return;
        }
        LAST_ROLL.put(player.getUuid(), now);

        int pick = player.getRandom().nextInt(totalWeight);
        Entry won = LOOT.get(0);
        for (Entry entry : LOOT) {
            pick -= entry.weight;
            if (pick < 0) {
                won = entry;
                break;
            }
        }

        for (ItemStack stack : won.stacks) {
            ItemStack copy = stack.copy();
            player.inventory.insertStack(copy);
            if (!copy.isEmpty()) {
                player.dropItem(copy, false);
            }
        }

        player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
        player.sendMessage(new LiteralText("¡Te tocó: " + won.name + "!").formatted(Formatting.GOLD), false);
    }
}
