package com.tsunami.bunker;

import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import com.tsunami.game.TsunamiData;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * What the rooms of floors 4 and 5 really give, to the whole team and wherever they are:
 * <ul>
 * <li>armoury: +{@link #ARMOURY_DAMAGE} attack (and the weapons of the storm and the gold for sale);</li>
 * <li>gym: +{@link #GYM_HEALTH} health (three hearts) and {@link #GYM_SPEED} more speed;</li>
 * <li>arcane amplifier: the gauntlet's powers hurt {@link #AMP_DAMAGE} times as much and are {@link #AMP_RADIUS} times as wide;</li>
 * <li>essence refinery: every essence counts twice;</li>
 * <li>armour room: +{@link #ARMOUR} armour, +{@link #TOUGHNESS} toughness, {@link #KNOCKBACK} knockback resistance;</li>
 * <li>laser battery: the turrets hurt twice as much, shoot twice as fast and reach {@link #TURRET_RANGE} blocks more;</li>
 * <li>field stabiliser: the dome takes half the pressure and mends {@link #STABILISER_MEND} a second during the flood;</li>
 * <li>regeneration tank: inside the bunker, Regeneration II and food.</li>
 * </ul>
 * The attributes are transient modifiers set again every second (nothing is saved on the players).
 */
public final class Boosts {
    private Boosts() {
    }

    public static final double ARMOURY_DAMAGE = 2.0;
    public static final double GYM_HEALTH = 6.0;
    public static final double GYM_SPEED = 0.1;
    public static final float AMP_DAMAGE = 1.5F;
    public static final float AMP_RADIUS = 1.25F;
    public static final double ARMOUR = 6.0;
    public static final double TOUGHNESS = 4.0;
    public static final double KNOCKBACK = 0.3;
    public static final double TURRET_RANGE = 10.0;
    public static final float STABILISER_MEND = 0.6F;

    private static final Identifier ARMOURY_ID = Tsunami.id("boost.armoury");
    private static final Identifier GYM_HEALTH_ID = Tsunami.id("boost.gym_health");
    private static final Identifier GYM_SPEED_ID = Tsunami.id("boost.gym_speed");
    private static final Identifier ARMOUR_ID = Tsunami.id("boost.armour");
    private static final Identifier TOUGHNESS_ID = Tsunami.id("boost.toughness");
    private static final Identifier KNOCKBACK_ID = Tsunami.id("boost.knockback");

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Boosts::tick);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        TsunamiData d = TsunamiData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean on = d.bunker && !p.isSpectator();
            set(p, Attributes.ATTACK_DAMAGE, ARMOURY_ID, on && d.has(Upgrade.ARMERIA) ? ARMOURY_DAMAGE : 0.0, AttributeModifier.Operation.ADD_VALUE);
            set(p, Attributes.MAX_HEALTH, GYM_HEALTH_ID, on && d.has(Upgrade.PALESTRA) ? GYM_HEALTH : 0.0, AttributeModifier.Operation.ADD_VALUE);
            set(p, Attributes.MOVEMENT_SPEED, GYM_SPEED_ID, on && d.has(Upgrade.PALESTRA) ? GYM_SPEED : 0.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            set(p, Attributes.ARMOR, ARMOUR_ID, on && d.has(Upgrade.CORAZZERIA) ? ARMOUR : 0.0, AttributeModifier.Operation.ADD_VALUE);
            set(p, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, on && d.has(Upgrade.CORAZZERIA) ? TOUGHNESS : 0.0, AttributeModifier.Operation.ADD_VALUE);
            set(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, on && d.has(Upgrade.CORAZZERIA) ? KNOCKBACK : 0.0,
                    AttributeModifier.Operation.ADD_VALUE);
            if (on && d.has(Upgrade.RIGENERATORE) && p.level() == server.overworld() && Bunker.protects(d, p.blockPosition())) {
                // the tank's mist reaches the whole bunker
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, false, true));
                if (p.getFoodData().needsFood() && server.getTickCount() % 80 == 0) {
                    p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 1, 0, true, false, false));
                }
            }
        }
    }

    /** The modifier {@code id} is {@code amount} (0 = none). */
    private static void set(ServerPlayer p, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) {
            return;
        }
        AttributeModifier now = a.getModifier(id);
        if (amount == 0.0) {
            if (now != null) {
                a.removeModifier(id);
                if (attribute == Attributes.MAX_HEALTH && p.getHealth() > p.getMaxHealth()) {
                    p.setHealth(p.getMaxHealth());
                }
            }
            return;
        }
        if (now == null || now.amount() != amount) {
            a.removeModifier(id);
            a.addTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    /** A room of floor 4 or 5 is ready: its machines light up, everybody is told what it gives. */
    public static void built(ServerLevel level, TsunamiData d, Upgrade u) {
        switch (u) {
            case AMPLIFICATORE -> Rooms.light(level, d, u, ModBlocks.AMPLIFIER, true);
            case RAFFINERIA -> Rooms.light(level, d, u, ModBlocks.REFINERY, true);
            case BATTERIA -> Rooms.light(level, d, u, ModBlocks.LASER_BATTERY, true);
            case STABILIZZATORE -> Rooms.light(level, d, u, ModBlocks.FIELD_EMITTER, true);
            default -> {
            }
        }
        if (u.floor >= 4) {
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.translatable("tsunami.boost." + u.id).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    // ------------------------------------------------------------------ what the rest of the mod asks

    /** The gauntlet's powers hurt this many times as much. */
    public static float powerDamage(MinecraftServer server) {
        return TsunamiData.get(server).has(Upgrade.AMPLIFICATORE) ? AMP_DAMAGE : 1.0F;
    }

    /** The gauntlet's areas are this many times as wide. */
    public static float powerRadius(MinecraftServer server) {
        return TsunamiData.get(server).has(Upgrade.AMPLIFICATORE) ? AMP_RADIUS : 1.0F;
    }

    /** Essences picked up: twice with the refinery. */
    public static int essence(TsunamiData d, int n) {
        return d.has(Upgrade.RAFFINERIA) ? n * 2 : n;
    }

    public static boolean battery(MinecraftServer server) {
        return TsunamiData.get(server).has(Upgrade.BATTERIA);
    }
}
