package com.letale.run;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.data.ModData;
import com.letale.data.Vitals;
import com.letale.net.Net;
import com.letale.server.ModRules;
import com.letale.util.Fx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Few hearts: every attempt starts with {@code base_hearts} (4); every {@code levels_per_heart} levels
 * (5) one more, up to {@code level_hearts} (6); and the crafted hearts, one more each, up to
 * {@code crafted_hearts} (4). The hearts won with the levels stay even when the levels are spent.
 */
public final class Hearts {
    private Hearts() {
    }

    private static final Identifier MODIFIER = Letale.id("hearts");

    /** One chest in this many has heart fragments (1 or 2). */
    public static final float CHEST_CHANCE = 0.35F;

    public static void init() {
        // heart fragments in the chests of the structures
        net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY_DROPS.register((table, context, drops) ->
                table.unwrapKey().ifPresent(key -> {
                    if (key.identifier().getPath().startsWith("chests/") && context.getRandom().nextFloat() < CHEST_CHANCE) {
                        drops.add(new net.minecraft.world.item.ItemStack(com.letale.item.ModItems.HEART_FRAGMENT, 1 + context.getRandom().nextInt(2)));
                    }
                }));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 10 != 0) {
                return;
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.isSpectator()) {
                    continue;
                }
                Vitals v = ModData.vitals(p);
                if (p.experienceLevel > v.bestLevel()) {
                    int before = fromLevels(server, v.bestLevel());
                    p.setAttached(ModData.VITALS, new Vitals(v.crafted(), p.experienceLevel, v.attempt()));
                    if (fromLevels(server, p.experienceLevel) > before) {
                        apply(p, true);
                        unlocked(p, false);
                        continue;
                    }
                }
                apply(p, false);
            }
        });
    }

    public static int fromLevels(MinecraftServer server, int level) {
        int every = ModRules.get(server, ModRules.LEVELS_PER_HEART);
        return every <= 0 ? 0 : Math.min(ModRules.get(server, ModRules.LEVEL_HEARTS), level / every);
    }

    public static int total(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Vitals v = ModData.vitals(p);
        return ModRules.get(server, ModRules.BASE_HEARTS) + fromLevels(server, v.bestLevel())
                + Math.min(v.crafted(), ModRules.get(server, ModRules.CRAFTED_HEARTS));
    }

    /** Sets the hearts (max health); {@code grow} = a heart was just added: it comes full. */
    public static void apply(ServerPlayer p, boolean grow) {
        AttributeInstance max = p.getAttribute(Attributes.MAX_HEALTH);
        if (max == null) {
            return;
        }
        double wanted = total(p) * 2.0 - 20.0;
        AttributeModifier old = max.getModifier(MODIFIER);
        if (old == null || old.amount() != wanted) {
            max.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, wanted, AttributeModifier.Operation.ADD_VALUE));
            if (grow) {
                p.heal(2.0F);
            }
        }
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    /** A crafted heart is eaten: true if it counted (not over the maximum). */
    public static boolean eat(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Vitals v = ModData.vitals(p);
        if (v.crafted() >= ModRules.get(server, ModRules.CRAFTED_HEARTS)) {
            p.sendOverlayMessage(Component.translatable("letale.hearts.full").withStyle(ChatFormatting.RED));
            return false;
        }
        p.setAttached(ModData.VITALS, new Vitals(v.crafted() + 1, v.bestLevel(), v.attempt()));
        apply(p, true);
        unlocked(p, true);
        return true;
    }

    private static void unlocked(ServerPlayer p, boolean crafted) {
        int hearts = total(p);
        Net.send(p, new Net.HeartUnlock(hearts, crafted));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.HEART_UNLOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.send(p.level(), Fx.HEART, p, hearts);
        p.sendSystemMessage(Component.translatable(crafted ? "letale.hearts.crafted" : "letale.hearts.level", hearts).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
