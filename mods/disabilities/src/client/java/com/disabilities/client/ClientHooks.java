package com.disabilities.client;

import com.disabilities.client.render.PaleSkins;
import com.disabilities.client.render.Visuals;
import com.disabilities.condition.Condition;
import com.disabilities.condition.HandAction;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Status;
import com.disabilities.server.Ailments;
import com.disabilities.server.Chooser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Glue called from the client mixins. */
public final class ClientHooks {
    private ClientHooks() {
    }

    /** Everyone's conditions, from the server (players far away have no entity to read them from). */
    private static Map<UUID, Long> roster = new HashMap<>();
    private static long lastHint;

    public static void setRoster(Map<UUID, Long> masks) {
        roster = new HashMap<>(masks);
    }

    public static long rosterMask(UUID id) {
        return roster.getOrDefault(id, 0L);
    }

    /** Fills the visuals of a player about to be drawn. */
    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player player)) {
            state.setData(Visuals.KEY, null);
            return;
        }
        Picks picks = ModData.picks(player);
        Status status = ModData.status(player);
        long now = player.level().getGameTime();
        Visuals v = new Visuals();
        v.mask = picks.mask();
        v.asleep = status.asleep(now);
        v.frozen = status.frozen(now);
        v.winded = status.winded(now);
        v.bleeding = status.bleeding(now);
        v.confused = status.confused(now);
        v.breathless = picks.has(Condition.ASTHMA) && !player.isUnderWater() && player.getAirSupply() < player.getMaxAirSupply() * 0.2F;
        v.passenger = player.isPassenger();
        v.time = state.ageInTicks;
        v.seed = player.getUUID().getMostSignificantBits();
        v.missingLeftArm = player.getMainArm() == HumanoidArm.RIGHT;
        v.pain = status.inPain(now);
        v.spasm = status.spasm(now);
        v.bonked = status.bonked(now);
        int hand = status.hand(now);
        HandAction action = HandAction.byOrdinal(hand);
        if (action != null) {
            v.handAction = hand;
            v.handTime = Math.max(0.0F, action.duration - (status.handUntil() - now) + partial);
        }
        v.health = player.getMaxHealth() > 0.0F ? Mth.clamp(player.getHealth() / player.getMaxHealth(), 0.0F, 1.0F) : 1.0F;
        com.disabilities.condition.Symptoms sy = ModData.symptoms(player);
        v.castArmR = sy.broken(com.disabilities.condition.Symptoms.ARM_R, now);
        v.castArmL = sy.broken(com.disabilities.condition.Symptoms.ARM_L, now);
        v.castLegR = sy.broken(com.disabilities.condition.Symptoms.LEG_R, now);
        v.castLegL = sy.broken(com.disabilities.condition.Symptoms.LEG_L, now);
        v.fainted = sy.fainted(now);
        v.sugarBand = picks.has(Condition.DIABETES) ? com.disabilities.server.MoreAilments.band(sy.sugar()) : 0;
        v.sleepwalking = sy.sleepwalking(now);
        v.panicAttack = sy.panicAttack(now);
        v.aura = sy.aura(now);
        v.headache = sy.headache(now);
        v.queasy = picks.has(Condition.MOTION_SICKNESS) ? Mth.clamp(sy.queasy() / 100.0F, 0.0F, 1.0F) : 0.0F;
        v.vomiting = sy.vomiting(now);
        Bubbles.Gesturing gesturing = Bubbles.gesturing(player.getId());
        if (gesturing != null) {
            v.gesture = gesturing.gesture();
            v.gestureTime = now - gesturing.start() + partial;
        }
        Component bubble = Bubbles.bubble(player.getId());
        if (bubble == null && v.asleep) {
            bubble = Component.literal("Zzz").withStyle(ChatFormatting.AQUA);
        }
        if (bubble == null && v.fainted) {
            bubble = Component.literal("x_x").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
        }
        if (bubble == null && v.sleepwalking) {
            bubble = Component.literal("Zzz...").withStyle(ChatFormatting.BLUE);
        }
        if (bubble == null && v.confused) {
            bubble = Component.literal("?").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        }
        v.bubble = bubble;
        v.rows = iconRows(player, picks.mask());
        state.setData(Visuals.KEY, v);
        if (v.asleep || v.fainted) {
            // lying on the ground: what is in the hands would stick straight up out of the body
            state.rightHandItemState.clear();
            state.rightHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
            state.leftHandItemState.clear();
            state.leftHandItemStack = net.minecraft.world.item.ItemStack.EMPTY;
        }

        if (v.has(Condition.WHEELCHAIR)) {
            state.isCrouching = false;
        }
        // kyphosis: always bent over, as low as a crouch (the hitbox is too); vomiting bends you over too
        if ((v.has(Condition.KYPHOSIS) || v.vomiting) && state.pose == net.minecraft.world.entity.Pose.STANDING && !state.isPassenger
                && !state.isFallFlying && state.swimAmount <= 0.0F) {
            state.isCrouching = true;
        }
        if (v.has(Condition.ALBINISM)) {
            state.skin = PaleSkins.pale(state.skin);
        }
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && player != me) {
            if (Me.has(Condition.BLIND) && Math.sqrt(state.distanceToCameraSq) > Fx.blindRadius(partial) + 1.0) {
                state.nameTag = null;
                state.scoreText = null;
                v.bubble = null;
            } else if (Me.has(Condition.AMNESIA) && state.nameTag != null) {
                state.nameTag = forgotten(com.disabilities.condition.ModData.hand(player).in() ? com.disabilities.condition.ModData.hand(player).pool()
                        : picks.mask());
            }
        }
    }

    /** Every disability at once (1.3.0): so many icons to a row, over the name. */
    private static final int ICONS_PER_ROW = 9;

    private static java.util.List<Component> iconRows(Player player, long active) {
        if (active == 0L || !com.disabilities.condition.ModData.hand(player).in()) {
            return null;
        }
        java.util.List<Condition> list = Picks.list(active);
        java.util.List<Component> rows = new java.util.ArrayList<>();
        for (int from = 0; from < list.size(); from += ICONS_PER_ROW) {
            StringBuilder glyphs = new StringBuilder();
            for (Condition c : list.subList(from, Math.min(list.size(), from + ICONS_PER_ROW))) {
                glyphs.append(c.glyph());
            }
            rows.add(Chooser.badge(glyphs.toString()));
        }
        return rows;
    }

    /** What an amnesic player sees instead of a name. */
    public static Component forgotten(long mask) {
        if (AllClient.on()) {
            return Component.empty().append(Component.literal("???")).append(Component.literal(" \u00d7" + Long.bitCount(mask)).withStyle(ChatFormatting.GOLD));
        }
        StringBuilder glyphs = new StringBuilder();
        for (Condition c : Picks.list(mask)) {
            glyphs.append(c.glyph());
        }
        Component name = Component.literal("???");
        return glyphs.isEmpty() ? name : Component.empty().append(name).append(Component.literal(" ")).append(Chooser.badge(glyphs.toString()));
    }

    /** Tab list: badges after the names, "???" for an amnesic player. */
    public static Component tabName(Component name, UUID id) {
        long mask = rosterMask(id);
        LocalPlayer me = Me.player();
        if (me != null && !me.getUUID().equals(id) && Me.has(Condition.AMNESIA)) {
            return forgotten(mask);
        }
        if (mask == 0) {
            return name;
        }
        if (AllClient.on()) {
            // in the challenge the server sends everything the player still has: how many is enough here
            return Component.empty().append(name).append(Component.literal(" \u00d7" + Long.bitCount(mask)).withStyle(ChatFormatting.GOLD));
        }
        StringBuilder glyphs = new StringBuilder();
        for (Condition c : Picks.list(mask)) {
            glyphs.append(c.glyph());
        }
        return Component.empty().append(name).append(Component.literal(" ")).append(Chooser.badge(glyphs.toString()));
    }

    /** Can the local player use their hands right now? Shows why not. */
    public static boolean handsBlocked(boolean use) {
        LocalPlayer player = Me.player();
        if (player == null) {
            return false;
        }
        if (Me.asleep()) {
            return true;
        }
        long now = player.level().getGameTime();
        com.disabilities.condition.Symptoms s = com.disabilities.condition.ModData.symptoms(player);
        if (s.fainted(now) || s.sleepwalking(now)) {
            return true;
        }
        if (s.panicAttack(now)) {
            hint("disabilities.msg.panic_hands");
            return true;
        }
        int arms = s.brokenArms(now);
        if (arms == 2) {
            hint("disabilities.msg.casts");
            return true;
        }
        if (use && arms == 1 && (Ailments.twoHanded(player.getMainHandItem()) || Ailments.twoHanded(player.getOffhandItem()))) {
            hint("disabilities.msg.two_hands");
            return true;
        }
        if (s.brokenLegs(now) > 0 && moving(player) && !Me.has(Condition.WHEELCHAIR)) {
            // on crutches: stop to use your hands
            hint("disabilities.msg.crutches");
            return true;
        }
        if (Me.has(Condition.ONE_LEG) && moving(player)) {
            hint("disabilities.msg.crutches");
            return true;
        }
        if (use && Me.has(Condition.ONE_ARM) && (Ailments.twoHanded(player.getMainHandItem()) || Ailments.twoHanded(player.getOffhandItem()))) {
            hint("disabilities.msg.two_hands");
            return true;
        }
        return false;
    }

    private static boolean moving(LocalPlayer player) {
        return player.input.getMoveVector().lengthSquared() > 0.01F || player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
    }

    private static void hint(String key) {
        long now = System.currentTimeMillis();
        if (now - lastHint > 1500) {
            lastHint = now;
            Minecraft.getInstance().gui.hud.setOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), false);
        }
    }

    /** Can the local player sprint? */
    public static boolean canSprint(LocalPlayer player) {
        if (Me.frozen() || Me.has(Condition.ONE_LEG)) {
            return false;
        }
        long now = player.level().getGameTime();
        com.disabilities.condition.Symptoms s = com.disabilities.condition.ModData.symptoms(player);
        if (s.brokenLegs(now) > 0 || s.sleepwalking(now) || s.headache(now)) {
            return false;
        }
        if (Me.status().winded(Me.now())) {
            return false;
        }
        return !Me.has(Condition.ASTHMA) || player.getAirSupply() >= player.getMaxAirSupply() * 0.25F;
    }
}
