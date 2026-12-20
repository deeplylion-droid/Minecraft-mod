package com.letale.illness;

import com.letale.data.ModData;
import com.letale.data.PoxState;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.hazard.Splinters;
import com.letale.leprosy.Leprosy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageDecoratorEvent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;

/**
 * The illnesses of 1.1 together: the events they listen to, the ticks, the chat (blocked nose, no teeth,
 * hiccups), starting again, and what the thermometer reads. Each illness is in its own class.
 */
public final class Illnesses {
    private Illnesses() {
    }

    /** The names for the command, in Italian. */
    public enum Kind {
        COLD("raffreddore"), DIARRHEA("cagarella"), STINK("puzza"), PILES("emorroidi"), CALLUSES("calli"), LICE("pidocchi"),
        POX("varicella"), POX_HIDDEN("varicella_cova"), HICCUPS("singhiozzo"), CRAMP("crampo");

        public final String word;

        Kind(String word) {
            this.word = word;
        }

        public static Kind of(String word) {
            for (Kind k : values()) {
                if (k.word.equals(word.toLowerCase(Locale.ROOT))) {
                    return k;
                }
            }
            return null;
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Illnesses::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Sick.forget(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Sick.clear());
        ServerMessageDecoratorEvent.EVENT.register(ServerMessageDecoratorEvent.CONTENT_PHASE, (sender, message) -> {
            if (sender == null) {
                return message;
            }
            String s = message.getString();
            String out = s;
            if (sender.hasEffect(ModEffects.COLD)) {
                out = Colds.stuffy(out);
            }
            if (Leprosy.toothless(sender)) {
                out = Leprosy.lisp(out);
            }
            if (sender.hasEffect(ModEffects.HICCUPS)) {
                out = Hiccups.hic(out, sender.getRandom());
            }
            return out.equals(s) ? message : Component.literal(out);
        });
        // a real sleep cures the cold; the beds of the villages have lice
        EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer p && Contagion.open(p)) {
                Lice.slept(p, pos);
            }
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer p && p.getSleepTimer() >= 100) {
                Colds.slept(p);
            }
        });
        // bare hands: calluses; with a tool: it can slip out of the calloused hands
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer p) {
                if (Splinters.fist(p.getMainHandItem())) {
                    Calluses.work(p);
                } else {
                    Calluses.tool(p);
                }
            }
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer p && entity instanceof LivingEntity && Splinters.fist(p.getMainHandItem())) {
                Calluses.work(p);
            }
            return InteractionResult.PASS;
        });
        // a scare cures the hiccups
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer p && taken > 0.0F && source.getEntity() != null && source.getEntity() != p) {
                Hiccups.scared(p);
            }
        });
        // the hat of someone with lice; the food dropped by someone with the runs
        ServerEntityEvents.EQUIPMENT_CHANGE.register((entity, slot, previous, current) -> {
            if (slot == EquipmentSlot.HEAD && entity instanceof ServerPlayer p && !current.isEmpty() && !ItemStack.isSameItem(previous, current)) {
                Lice.hatOn(p, current);
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity item) {
                Diarrhea.dropped(item);
            }
        });
        // shears: on a friend (or crouching, on yourself) they cut the lice away
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(Items.SHEARS) || !(entity instanceof Player target) || !ModData.look(target).has(com.letale.data.Look.LICE)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer p && target instanceof ServerPlayer t && Lice.cure(t)) {
                stack.hurtAndBreak(1, p, hand);
                Hazards.relief(t, "letale.lice.cut_by", p.getName());
                Hazards.relief(p, "letale.lice.cut", t.getName());
            }
            return InteractionResult.SUCCESS;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(Items.SHEARS) && player.isShiftKeyDown() && ModData.look(player).has(com.letale.data.Look.LICE)) {
                if (player instanceof ServerPlayer p && Lice.cure(p)) {
                    stack.hurtAndBreak(1, p, hand);
                    Hazards.relief(p, "letale.lice.cut_self");
                }
                return InteractionResult.SUCCESS;
            }
            // nothing goes through a mask: take it off to eat or drink
            if (com.letale.illness.Contagion.masked(player) && eatsOrDrinks(stack)) {
                if (player instanceof ServerPlayer p) {
                    Hazards.warn(p, "letale.mask.eat");
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    private static boolean eatsOrDrinks(ItemStack stack) {
        Consumable c = stack.get(DataComponents.CONSUMABLE);
        return stack.has(DataComponents.FOOD) || (c != null && (c.animation() == ItemUseAnimation.DRINK || c.animation() == ItemUseAnimation.EAT));
    }

    private static void tick(MinecraftServer server) {
        boolean second = server.getTickCount() % 20 == 0;
        boolean five = server.getTickCount() % 100 == 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive() || p.isSpectator()) {
                continue;
            }
            long now = p.level().getGameTime();
            Sick.State st = Sick.of(p);
            if (p.isInWaterOrRain()) {
                st.lastWet = now;
            }
            boolean exposed = Hazards.exposed(p);
            Lice.tick(p, st, now);
            if (!exposed) {
                continue;
            }
            Colds.tick(p, st, now);
            Diarrhea.tick(p, st, now);
            Piles.tick(p, st, now);
            Hiccups.tick(p, st, now);
            if (second) {
                Colds.second(p, st, now, five);
                Diarrhea.second(p, st, now);
                Calluses.second(p, st, now);
                Lice.second(p, st, now);
                Pox.second(p, st, now, five);
                Hiccups.second(p);
                Cramps.second(p, st, now, five);
            }
        }
        if (second) {
            Colds.villagers(server);
        }
    }

    /** Called when {@code p} finishes eating or drinking {@code stack} (before it is used up). */
    public static void eaten(ServerPlayer p, ItemStack stack) {
        Colds.eaten(p, stack);
        Diarrhea.eaten(p, stack);
        if (Contagion.open(p) || p.hasEffect(ModEffects.HICCUPS)) {
            Hiccups.eaten(p, stack);
        }
    }

    /** Starting again: the illnesses of the old world stay there (the effects are taken away by the reset). */
    public static void reset(ServerPlayer p) {
        Sick.reset(p);
        Pox.reset(p);
    }

    /** The command. */
    public static boolean give(ServerPlayer p, Kind kind) {
        return switch (kind) {
            case COLD -> Colds.give(p, null, true);
            case DIARRHEA -> Diarrhea.give(p, true);
            case STINK -> {
                Diarrhea.stink(p, null);
                yield true;
            }
            case PILES -> Piles.give(p, "letale.piles.caught", true);
            case CALLUSES -> Calluses.give(p, true);
            case LICE -> Lice.give(p, null, true);
            case POX -> {
                Pox.expose(p, "", true);
                Pox.rash(p);
                yield true;
            }
            case POX_HIDDEN -> Pox.expose(p, "", true);
            case HICCUPS -> Hiccups.give(p, true);
            case CRAMP -> Cramps.give(p, true);
        };
    }

    /** The command: all the illnesses away (and the immunity to chickenpox). */
    public static void clear(ServerPlayer p) {
        for (var e : ModEffects.illnesses()) {
            p.removeEffect(e);
        }
        Sick.reset(p);
        Pox.forget(p);
    }

    // ------------------------------------------------------------------ the thermometer

    /** What the thermometer reads on {@code p}: the temperature and what is wrong (also what is still hidden). */
    public static Component reading(ServerPlayer p) {
        double t = 36.6 + p.getRandom().nextFloat() * 0.3;
        List<Component> what = new ArrayList<>();
        long now = p.level().getGameTime();
        PoxState pox = ModData.pox(p);
        if (p.hasEffect(ModEffects.POX)) {
            t += 1.8;
            what.add(Component.translatable("effect.letale.pox"));
        } else if (pox.incubating()) {
            t += pox.incubateUntil() - now <= Pox.CONTAGIOUS_BEFORE ? 0.9 : 0.3;
            what.add(Component.translatable("letale.thermometer.brewing"));
        }
        if (p.hasEffect(ModEffects.FEVER)) {
            t += 2.4;
            what.add(Component.translatable("effect.letale.fever"));
        }
        if (p.hasEffect(ModEffects.INFECTION)) {
            t += 2.0;
            what.add(Component.translatable("effect.letale.infection"));
        }
        if (p.hasEffect(ModEffects.RADIATION)) {
            t += 1.2;
            what.add(Component.translatable("effect.letale.radiation"));
        }
        if (p.hasEffect(ModEffects.COLD)) {
            t += 0.7;
            what.add(Component.translatable("effect.letale.cold"));
        }
        if (p.hasEffect(ModEffects.FOOD_POISONING)) {
            t += 0.8;
            what.add(Component.translatable("effect.letale.food_poisoning"));
        }
        if (p.hasEffect(ModEffects.DIARRHEA)) {
            t += 0.5;
            what.add(Component.translatable("effect.letale.diarrhea"));
        }
        for (var e : List.of(ModEffects.PILES, ModEffects.CALLUSES, ModEffects.LICE, ModEffects.HICCUPS, ModEffects.STINK)) {
            if (p.hasEffect(e)) {
                what.add(Component.translatable(e.value().getDescriptionId()));
            }
        }
        if (Leprosy.has(p)) {
            what.add(Component.translatable("letale.thermometer.leprosy"));
        }
        ChatFormatting color = t >= 38.5 ? ChatFormatting.RED : t >= 37.5 ? ChatFormatting.GOLD : ChatFormatting.GREEN;
        MutableComponent line = Component.translatable("letale.thermometer.reading", p.getName(), String.format(Locale.ITALY, "%.1f", t))
                .withStyle(color);
        if (what.isEmpty()) {
            line.append(Component.translatable("letale.thermometer.healthy").withStyle(ChatFormatting.GREEN));
        } else {
            MutableComponent list = Component.empty();
            for (int i = 0; i < what.size(); i++) {
                if (i > 0) {
                    list.append(", ");
                }
                list.append(what.get(i));
            }
            line.append(Component.translatable("letale.thermometer.has", list).withStyle(ChatFormatting.YELLOW));
        }
        return line;
    }
}
