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
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.LiteralText;
import net.minecraft.text.MutableText;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RandomLoot implements ModInitializer {

    public static final Identifier ROLL_PACKET = new Identifier("randomloot", "roll");

    // Tiempo minimo entre premios (40 ticks = 2 segundos).
    private static final int COOLDOWN_TICKS = 40;

    /**
     * Las rarezas. El ultimo numero es la probabilidad en porcentaje de que te toque esa rareza.
     * Si quieres mas o menos basura, o mas epicos, cambia esos numeros.
     * (No hace falta que sumen 100, pero asi es mas facil entenderlo.)
     */
    private enum Tier {
        BASURA("Basura", Formatting.GRAY, 34),
        COMUN("Común", Formatting.WHITE, 30),
        MEDIO("Medio", Formatting.GREEN, 18),
        RARO("Raro", Formatting.AQUA, 10),
        MUY_RARO("Muy raro", Formatting.LIGHT_PURPLE, 5),
        EPICO("Épico", Formatting.GOLD, 2),
        LEGENDARIO("Legendario", Formatting.RED, 0.8),
        MITICO("Mítico", Formatting.DARK_PURPLE, 0.15),
        SECRETO("Secreto", Formatting.YELLOW, 0.05);

        final String label;
        final Formatting color;
        final double weight;

        Tier(String label, Formatting color, double weight) {
            this.label = label;
            this.color = color;
            this.weight = weight;
        }
    }

    private static final Map<Tier, List<Entry>> LOOT = new EnumMap<>(Tier.class);
    private static final Map<UUID, Integer> LAST_ROLL = new HashMap<>();

    private static class Entry {
        final String name;
        final ItemStack[] stacks;

        Entry(String name, ItemStack[] stacks) {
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

    /** Agrega un premio a una rareza. Dentro de una rareza todos tienen la misma probabilidad. */
    private static void add(Tier tier, String name, ItemStack... stacks) {
        LOOT.get(tier).add(new Entry(name, stacks));
    }

    private static void buildLoot() {
        for (Tier tier : Tier.values()) {
            LOOT.put(tier, new ArrayList<>());
        }

        // ---------------- BASURA ----------------
        add(Tier.BASURA, "Botas de cuero... mala suerte", item(Items.LEATHER_BOOTS));
        add(Tier.BASURA, "Gorro de cuero", item(Items.LEATHER_HELMET));
        add(Tier.BASURA, "3 palos", many(Items.STICK, 3));
        add(Tier.BASURA, "Espada de madera", item(Items.WOODEN_SWORD));
        add(Tier.BASURA, "Pico de madera", item(Items.WOODEN_PICKAXE));
        add(Tier.BASURA, "16 de tierra", many(Items.DIRT, 16));
        add(Tier.BASURA, "8 semillas de trigo", many(Items.WHEAT_SEEDS, 8));
        add(Tier.BASURA, "8 carnes podridas", many(Items.ROTTEN_FLESH, 8));
        add(Tier.BASURA, "16 bolas de nieve", many(Items.SNOWBALL, 16));
        add(Tier.BASURA, "Papa venenosa", many(Items.POISONOUS_POTATO, 1));
        add(Tier.BASURA, "4 huevos", many(Items.EGG, 4));
        add(Tier.BASURA, "Ojo de araña", many(Items.SPIDER_EYE, 1));

        // ---------------- COMUN ----------------
        add(Tier.COMUN, "Espada de hierro", item(Items.IRON_SWORD));
        add(Tier.COMUN, "Pico de hierro", item(Items.IRON_PICKAXE));
        add(Tier.COMUN, "Hacha de hierro", item(Items.IRON_AXE));
        add(Tier.COMUN, "Pechera de hierro", item(Items.IRON_CHESTPLATE));
        add(Tier.COMUN, "16 lingotes de hierro", many(Items.IRON_INGOT, 16));
        add(Tier.COMUN, "32 filetes cocidos", many(Items.COOKED_BEEF, 32));
        add(Tier.COMUN, "Arco con 16 flechas", item(Items.BOW), many(Items.ARROW, 16));
        add(Tier.COMUN, "64 antorchas", many(Items.TORCH, 64));
        add(Tier.COMUN, "Escudo", item(Items.SHIELD));
        add(Tier.COMUN, "16 TNT", many(Items.TNT, 16));

        // ---------------- MEDIO ----------------
        add(Tier.MEDIO, "Espada de diamante",
                item(Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 4, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Hacha de diamante",
                item(Items.DIAMOND_AXE, Enchantments.SHARPNESS, 4, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Pico de diamante",
                item(Items.DIAMOND_PICKAXE, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3, Enchantments.FORTUNE, 3));
        add(Tier.MEDIO, "Pala de diamante",
                item(Items.DIAMOND_SHOVEL, Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Casco de diamante",
                item(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Pechera de diamante",
                item(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Pantalones de diamante",
                item(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3));
        add(Tier.MEDIO, "Botas de diamante",
                item(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 3, Enchantments.UNBREAKING, 3, Enchantments.FEATHER_FALLING, 4));
        add(Tier.MEDIO, "16 diamantes", many(Items.DIAMOND, 16));
        add(Tier.MEDIO, "16 manzanas doradas", many(Items.GOLDEN_APPLE, 16));
        add(Tier.MEDIO, "16 perlas de Ender", many(Items.ENDER_PEARL, 16));
        add(Tier.MEDIO, "32 botellas de experiencia", many(Items.EXPERIENCE_BOTTLE, 32));

        // ---------------- RARO ----------------
        add(Tier.RARO, "Arco poderoso",
                item(Items.BOW, Enchantments.POWER, 4, Enchantments.UNBREAKING, 3, Enchantments.INFINITY, 1), many(Items.ARROW, 1));
        add(Tier.RARO, "Escudo reforzado", item(Items.SHIELD, Enchantments.UNBREAKING, 3));
        add(Tier.RARO, "2 tótems de la inmortalidad", many(Items.TOTEM_OF_UNDYING, 2));
        add(Tier.RARO, "4 lingotes de netherita", many(Items.NETHERITE_INGOT, 4));
        add(Tier.RARO, "5 bloques de diamante", many(Items.DIAMOND_BLOCK, 5));
        add(Tier.RARO, "Tridente", item(Items.TRIDENT, Enchantments.LOYALTY, 3, Enchantments.UNBREAKING, 3));

        // ---------------- MUY RARO ----------------
        add(Tier.MUY_RARO, "Espada de netherita",
                item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.UNBREAKING, 3, Enchantments.FIRE_ASPECT, 2));
        add(Tier.MUY_RARO, "Pico de netherita",
                item(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));
        add(Tier.MUY_RARO, "Casco de netherita",
                item(Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3));
        add(Tier.MUY_RARO, "Pechera de netherita",
                item(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3));
        add(Tier.MUY_RARO, "Élitros + 64 cohetes",
                item(Items.ELYTRA, Enchantments.UNBREAKING, 3), many(Items.FIREWORK_ROCKET, 64));

        // ---------------- EPICO ----------------
        add(Tier.EPICO, "5 manzanas doradas encantadas", many(Items.ENCHANTED_GOLDEN_APPLE, 5));
        add(Tier.EPICO, "Faro (beacon)", many(Items.BEACON, 1));
        add(Tier.EPICO, "Armadura completa de netherita",
                item(Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3),
                item(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3),
                item(Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3),
                item(Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.FEATHER_FALLING, 4));
        add(Tier.EPICO, "Espada de netherita épica",
                item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.LOOTING, 3,
                        Enchantments.FIRE_ASPECT, 2, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));

        // ---------------- LEGENDARIO ----------------
        add(Tier.LEGENDARIO, "Tridente supremo",
                item(Items.TRIDENT, Enchantments.LOYALTY, 3, Enchantments.CHANNELING, 1,
                        Enchantments.IMPALING, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));
        add(Tier.LEGENDARIO, "Pico de netherita supremo",
                item(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3,
                        Enchantments.FORTUNE, 3, Enchantments.MENDING, 1));
        add(Tier.LEGENDARIO, "Hacha de netherita suprema",
                item(Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5, Enchantments.EFFICIENCY, 5,
                        Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));
        add(Tier.LEGENDARIO, "Arco legendario",
                item(Items.BOW, Enchantments.POWER, 5, Enchantments.PUNCH, 2, Enchantments.FLAME, 1,
                        Enchantments.INFINITY, 1, Enchantments.UNBREAKING, 3), many(Items.ARROW, 1));
        add(Tier.LEGENDARIO, "2 bloques de netherita", many(Items.NETHERITE_BLOCK, 2));

        // ---------------- MITICO ----------------
        add(Tier.MITICO, "Armadura perfecta de netherita",
                item(Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3,
                        Enchantments.MENDING, 1, Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1),
                item(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3,
                        Enchantments.MENDING, 1),
                item(Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3,
                        Enchantments.MENDING, 1),
                item(Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3,
                        Enchantments.MENDING, 1, Enchantments.FEATHER_FALLING, 4, Enchantments.DEPTH_STRIDER, 3));
        add(Tier.MITICO, "Espada mítica",
                item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.LOOTING, 3,
                        Enchantments.FIRE_ASPECT, 2, Enchantments.KNOCKBACK, 2,
                        Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1));
        add(Tier.MITICO, "Huevo de dragón", many(Items.DRAGON_EGG, 1));
        add(Tier.MITICO, "Élitros perfectos + 128 cohetes",
                item(Items.ELYTRA, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1),
                many(Items.FIREWORK_ROCKET, 128));

        // ---------------- SECRETO ----------------
        add(Tier.SECRETO, "KIT DEL DIOS (netherita al máximo + 32 manzanas encantadas)",
                item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.LOOTING, 3,
                        Enchantments.FIRE_ASPECT, 2, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1),
                item(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3,
                        Enchantments.FORTUNE, 3, Enchantments.MENDING, 1),
                item(Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5, Enchantments.EFFICIENCY, 5,
                        Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1),
                item(Items.NETHERITE_SHOVEL, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3,
                        Enchantments.MENDING, 1),
                many(Items.ENCHANTED_GOLDEN_APPLE, 32), many(Items.TOTEM_OF_UNDYING, 4));
        add(Tier.SECRETO, "TESORO SECRETO (64 bloques de diamante + 16 de netherita)",
                many(Items.DIAMOND_BLOCK, 64), many(Items.NETHERITE_BLOCK, 16));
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

        // 1) Elegir la rareza
        double total = 0;
        for (Tier t : Tier.values()) {
            total += t.weight;
        }
        double pick = player.getRandom().nextDouble() * total;
        Tier tier = Tier.BASURA;
        for (Tier t : Tier.values()) {
            pick -= t.weight;
            if (pick < 0) {
                tier = t;
                break;
            }
        }

        // 2) Elegir un premio de esa rareza
        List<Entry> pool = LOOT.get(tier);
        Entry won = pool.get(player.getRandom().nextInt(pool.size()));

        for (ItemStack stack : won.stacks) {
            ItemStack copy = stack.copy();
            player.inventory.insertStack(copy);
            if (!copy.isEmpty()) {
                player.dropItem(copy, false);
            }
        }

        SoundEvent sound;
        if (tier == Tier.BASURA) {
            sound = SoundEvents.ENTITY_VILLAGER_NO;
        } else if (tier == Tier.SECRETO) {
            sound = SoundEvents.ENTITY_WITHER_SPAWN;
        } else if (tier.ordinal() >= Tier.MUY_RARO.ordinal()) {
            sound = SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
        } else {
            sound = SoundEvents.ENTITY_PLAYER_LEVELUP;
        }
        player.playSound(sound, 1.0F, 1.0F);

        // Legendario, Mitico y Secreto salen en negrita y se anuncian a todos los jugadores.
        boolean fancy = tier.ordinal() >= Tier.LEGENDARIO.ordinal();
        MutableText prize = new LiteralText("[" + tier.label + "] " + won.name).formatted(tier.color);
        if (fancy) {
            prize = prize.formatted(Formatting.BOLD);
        }

        MutableText msg = new LiteralText("¡Te tocó ").formatted(Formatting.WHITE);
        msg.append(prize);
        msg.append(new LiteralText("!").formatted(Formatting.WHITE));
        player.sendMessage(msg, false);

        if (fancy) {
            MutableText announce = new LiteralText("¡" + player.getName().getString() + " sacó ").formatted(Formatting.YELLOW);
            announce.append(prize);
            announce.append(new LiteralText("!").formatted(Formatting.YELLOW));
            for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
                if (other != player) {
                    other.sendMessage(announce, false);
                }
            }
        }
    }
}
