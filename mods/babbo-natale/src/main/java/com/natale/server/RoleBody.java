package com.natale.server;

import com.natale.Natale;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The bodies of the roles: Santa is big (x1.1), sturdy (15 hearts, hard to push); the elves are small
 * (x0.8), quick on their feet and fast workers.
 */
public final class RoleBody {
    private RoleBody() {
    }

    private static final Identifier ID = Natale.id("role");

    public static void init() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> refresh(player));
    }

    public static void refresh(ServerPlayer player) {
        Role role = ModData.role(player);
        boolean santa = role != null && role.isSanta();
        boolean elf = role != null && role.isElf();
        set(player, Attributes.SCALE, santa ? 0.1 : elf ? -0.2 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MAX_HEALTH, santa ? 10.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, santa ? 0.3 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, elf ? 0.08 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.BLOCK_BREAK_SPEED, elf ? 0.35 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.SAFE_FALL_DISTANCE, elf ? 1.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) {
            return;
        }
        inst.removeModifier(ID);
        if (amount != 0.0) {
            inst.addTransientModifier(new AttributeModifier(ID, amount, op));
        }
    }
}
