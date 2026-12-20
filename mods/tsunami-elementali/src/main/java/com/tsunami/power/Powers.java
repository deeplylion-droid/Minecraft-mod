package com.tsunami.power;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.data.ModData;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import com.tsunami.game.Game;
import com.tsunami.game.TsunamiData;
import com.tsunami.net.Net;
import com.tsunami.util.Fx;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The gauntlet: the power chosen on the wheel (key B) goes off with the right click, where the player
 * looks. No cooldown since 1.1: only the few ticks of the cast, so holding the right button keeps casting.
 */
public final class Powers {
    private Powers() {
    }

    /** The powers reach so far. */
    public static final double REACH = 32.0;
    /** The void step goes this far. */
    public static final double STEP_LENGTH = 20.0;
    /** The Midas cone: so long, so wide (half angle in degrees); who is in it is a golden statue for {@link #MIDAS_STATUE} ticks. */
    public static final double MIDAS_LENGTH = 15.0;
    public static final double MIDAS_ANGLE = 35.0;
    public static final int MIDAS_STATUE = 100;

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.ChoosePower.TYPE, (payload, ctx) -> ctx.server().execute(() -> {
            Power p = Power.byIndex(payload.power());
            ServerPlayer player = ctx.player();
            if (p == null) {
                return;
            }
            TsunamiData d = TsunamiData.get(ctx.server());
            if ((d.powers & p.bit()) == 0) {
                player.sendOverlayMessage(Component.translatable("tsunami.power.locked", p.title()).withStyle(ChatFormatting.RED));
                return;
            }
            player.setAttached(ModData.POWER, p.ordinal());
            player.sendOverlayMessage(Component.translatable("tsunami.power.chosen", p.title()));
        }));
    }

    public static Power chosen(ServerPlayer player, TsunamiData d) {
        Integer i = player.getAttached(ModData.POWER);
        Power p = i == null ? null : Power.byIndex(i);
        if (p != null && (d.powers & p.bit()) != 0) {
            return p;
        }
        // the first unlocked one
        for (Power q : Power.ALL) {
            if ((d.powers & q.bit()) != 0) {
                return q;
            }
        }
        return null;
    }

    /** Right click with the gauntlet. */
    public static boolean cast(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        TsunamiData d = TsunamiData.get(level.getServer());
        Power p = chosen(player, d);
        if (p == null) {
            player.sendOverlayMessage(Component.translatable("tsunami.power.none").withStyle(ChatFormatting.RED));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.POWER_FAIL, SoundSource.PLAYERS, 0.8F, 1.0F);
            return false;
        }
        long now = level.getGameTime();
        Long ready = player.getAttached(ModData.COOLDOWN);
        if (ready != null && now < ready) {
            // still casting the last one (a few ticks): holding the button casts again as soon as it can
            return false;
        }
        player.setAttached(ModData.COOLDOWN, now + p.cooldown);
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 aim = aimPoint(level, player);
        switch (p) {
            case GETTO -> {
                // a torrent: six fat bolts of water
                for (int i = 0; i < 6; i++) {
                    Vec3 spread = look.add((player.getRandom().nextDouble() - 0.5) * 0.14, (player.getRandom().nextDouble() - 0.5) * 0.1,
                            (player.getRandom().nextDouble() - 0.5) * 0.14);
                    ElementBolt.shoot(level, player, Element.ACQUA, ElementBolt.BOLT, eyes.add(look.scale(0.8)).add(0, -0.2, 0),
                            eyes.add(spread.scale(24.0)), 1.4F + i * 0.06F, 4.0F, 0.7F).splash(1.4F).life(32).stream();
                }
                sound(level, player, ModSounds.POWER_WATER);
            }
            case LANCE -> {
                // three lines of ice spikes in a fan
                Vec3 flat = new Vec3(look.x, 0.0, look.z).normalize();
                for (int line = -1; line <= 1; line++) {
                    Vec3 dir = flat.yRot(line * 0.42F);
                    for (int i = 1; i <= 10; i++) {
                        Vec3 at = player.position().add(dir.scale(1.2 + i * 1.5));
                        Zones.add(Zones.Kind.SPIKES, level, player, Element.ACQUA, ground(level, at), 2.2F, i * 2, 24, 12.0F);
                    }
                }
            }
            case BOMBA -> {
                ElementBolt.shoot(level, player, Element.LAVA, ElementBolt.METEOR, eyes.add(look.scale(0.8)), aim, 1.2F, 16.0F, 1.2F).splash(7.5F).life(120);
                sound(level, player, ModSounds.POWER_FIRE);
            }
            case VULCANO -> {
                Zones.add(Zones.Kind.ERUPTION, level, player, Element.LAVA, player.position(), 8.0F, 0, 80, 6.0F);
                // and lava bombs all round
                for (int i = 0; i < 5; i++) {
                    double a = player.getRandom().nextDouble() * Math.PI * 2.0;
                    double r = 4.0 + player.getRandom().nextDouble() * 7.0;
                    Vec3 to = ground(level, player.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r));
                    ElementBolt.shoot(level, player, Element.LAVA, ElementBolt.METEOR, player.position().add(0.0, 2.0, 0.0), to, 0.55F, 10.0F, 0.8F)
                            .splash(4.0F).life(120);
                }
            }
            case NUBE -> {
                Zones.add(Zones.Kind.CLOUD, level, player, Element.ACIDO, ground(level, aim), 7.0F, 0, 160, 5.0F);
                sound(level, player, ModSounds.POWER_CLOUD);
            }
            case SPUTO -> {
                Vec3 side = new Vec3(-look.z, 0.0, look.x).normalize();
                for (int i = -2; i <= 2; i++) {
                    ElementBolt.shoot(level, player, Element.ACIDO, ElementBolt.GLOB, eyes.add(look.scale(0.8)), aim.add(side.scale(i * 2.4)), 1.05F, 9.0F, 0.7F)
                            .splash(3.0F);
                }
                sound(level, player, ModSounds.POWER_ACID);
            }
            case RADICI -> Zones.add(Zones.Kind.ROOTS, level, player, Element.NATURA, ground(level, aim), 6.0F, 6, 100, 14.0F);
            case ALBERO -> Zones.add(Zones.Kind.TREE, level, player, Element.NATURA, ground(level, aim), 6.0F, 4, 40, 18.0F);
            case BUCONERO -> Zones.add(Zones.Kind.BLACK_HOLE, level, player, Element.VUOTO, aim, 11.0F, 0, 100, 6.0F);
            case PASSO -> step(level, player);
            case FULMINI -> {
                // the wrath of the sky: a big bolt where you aim, a ring of six round it, and an arc that jumps on
                Vec3 at = ground(level, aim);
                Zones.add(Zones.Kind.STRIKE, level, player, Element.TEMPESTA, at, 3.5F, 6, 1, 20.0F);
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI * 2.0 * i / 6.0 + player.getRandom().nextDouble() * 0.4;
                    Vec3 q = ground(level, at.add(Math.cos(a) * 6.0, 0.0, Math.sin(a) * 6.0));
                    Zones.add(Zones.Kind.STRIKE, level, player, Element.TEMPESTA, q, 2.5F, 10 + i * 2, 1, 10.0F);
                }
                LivingEntity first = nearestTarget(level, player, at, 8.0F);
                if (first != null) {
                    Storm.chain(level, player, true, eyes.add(look.scale(0.8)), first, 4, 9.0F, 8.0F);
                }
                sound(level, player, ModSounds.POWER_LIGHTNING);
            }
            case VERME -> {
                Zones.add(Zones.Kind.WORM, level, player, Element.SABBIA, ground(level, aim), 4.0F, 10, 60, 30.0F);
                sound(level, player, ModSounds.POWER_WORM);
            }
            case MIDA -> midas(level, player);
            case CANCELLA -> {
                Zones.add(Zones.Kind.DELETE, level, player, Element.GLITCH, ground(level, aim), 3.5F, 30, 1, 60.0F);
                sound(level, player, ModSounds.GLITCH);
            }
        }
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return true;
    }

    /** The point the player aims at: the creature or block under the crosshair, or the end of the reach. */
    static Vec3 aimPoint(ServerLevel level, ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(player.getLookAngle().scale(REACH));
        BlockHitResult block = level.clip(new ClipContext(eyes, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(level, player, eyes, stop, new AABB(eyes, stop).inflate(1.0),
                e -> e instanceof LivingEntity l && l.isAlive() && e != player, 0.0F);
        if (ent != null) {
            return ent.getEntity().position();
        }
        return stop;
    }

    static Vec3 ground(ServerLevel level, Vec3 p) {
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(p.x),
                net.minecraft.util.Mth.floor(p.z));
        return new Vec3(p.x, Math.abs(y - p.y) < 5 ? y : p.y, p.z);
    }

    /** The void step: a dash of up to 12 blocks, through the creatures in the way (they are hurt). */
    private static void step(ServerLevel level, ServerPlayer player) {
        Vec3 from = player.position();
        Vec3 look = player.getLookAngle();
        // on the ground a glance a little down must not dash into the ground (it stopped after a few blocks)
        double down = player.onGround() ? 0.0 : -0.2;
        Vec3 dir = new Vec3(look.x, Math.max(down, Math.min(0.35, look.y)), look.z).normalize();
        Vec3 to = from.add(dir.scale(STEP_LENGTH));
        BlockHitResult hit = level.clip(new ClipContext(from.add(0, 0.6, 0), to.add(0, 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) {
            to = hit.getLocation().subtract(dir.scale(0.8)).subtract(0, 0.6, 0);
        }
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.2))) {
            if (l != player && ElementBolt.canHurt(player, l, true, false)) {
                float k = 1.0F;
                Element e = com.tsunami.entity.Elemental.of(l);
                if (e != null) {
                    k = e.hitBy(Element.VUOTO);
                }
                if (l.hurtServer(level, level.damageSources().source(ModDamage.POWER, player), 16.0F * k * com.tsunami.bunker.Boosts.powerDamage(level.getServer()))) {
                    l.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                }
            }
        }
        Fx.show(level, Fx.STEP, player, Element.VUOTO, from.x, from.y + 1.0, from.z, to.x, to.y + 1.0, to.z, 1.0F);
        player.teleportTo(to.x, to.y, to.z);
        // and where it lands, a burst of void
        Zones.add(Zones.Kind.QUAKE, level, player, Element.VUOTO, to, 4.0F, 0, 1, 10.0F);
        player.fallDistance = 0.0F;
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false, false));
        sound(level, player, ModSounds.POWER_STEP);
    }

    /** The creature nearest to a point that the player's powers may hurt. */
    private static LivingEntity nearestTarget(ServerLevel level, ServerPlayer player, Vec3 at, float range) {
        LivingEntity best = null;
        double bestD = range * range;
        for (LivingEntity l : Storm.targets(level, at, range, player, true)) {
            double d = l.distanceToSqr(at);
            if (d < bestD) {
                bestD = d;
                best = l;
            }
        }
        return best;
    }

    /** The Midas touch: a cone of golden light; who is in it (and in sight) is hurt and becomes a golden statue that shatters. */
    private static void midas(ServerLevel level, ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double cos = Math.cos(Math.toRadians(MIDAS_ANGLE));
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(MIDAS_LENGTH + 2.0))) {
            if (!ElementBolt.canHurt(player, l, true, false) || !l.isAlive()) {
                continue;
            }
            Vec3 to = l.position().add(0.0, l.getBbHeight() * 0.5, 0.0).subtract(eyes);
            double d = to.length();
            if (d > MIDAS_LENGTH + l.getBbWidth() * 0.5 || d < 0.1 || to.normalize().dot(look) < cos || !player.hasLineOfSight(l)) {
                continue;
            }
            Zones.damage(level, player, true, Element.ORO, l, 12.0F);
            Gild.statue(level, l, player, MIDAS_STATUE, 20.0F);
        }
        Vec3 end = eyes.add(look.scale(MIDAS_LENGTH));
        Fx.show(level, Fx.MIDAS, player, Element.ORO, eyes.x, eyes.y - 0.2, eyes.z, end.x, end.y, end.z, (float) MIDAS_ANGLE);
        sound(level, player, ModSounds.POWER_MIDAS);
    }

    private static void sound(ServerLevel level, ServerPlayer player, net.minecraft.sounds.SoundEvent s) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), s, SoundSource.PLAYERS, 1.2F, 0.9F + player.getRandom().nextFloat() * 0.2F);
    }

    /** Unlocks a power for the team (the workshop). */
    public static boolean unlock(ServerPlayer player, Power p) {
        ServerLevel level = (ServerLevel) player.level();
        TsunamiData d = TsunamiData.get(level.getServer());
        if ((d.powers & p.bit()) != 0) {
            player.sendOverlayMessage(Component.translatable("tsunami.power.already", p.title()).withStyle(ChatFormatting.YELLOW));
            return false;
        }
        int[] cost = new int[Element.values().length];
        cost[p.element.ordinal()] = p.cost;
        if (!d.canPay(cost)) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.poor", p.element.amount(p.cost)).withStyle(ChatFormatting.RED));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.KEYPAD_ERROR, SoundSource.PLAYERS, 0.8F, 1.0F);
            return false;
        }
        d.pay(cost);
        d.powers |= p.bit();
        d.changed();
        player.setAttached(ModData.POWER, p.ordinal());
        Game.syncTeam(level.getServer());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BUY, SoundSource.PLAYERS, 1.0F, 1.0F);
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            o.sendSystemMessage(Component.translatable("tsunami.power.unlocked", player.getDisplayName(), p.title()).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    /** Who stands in a box (used by the client too). */
    static boolean isTarget(Entity e) {
        return e instanceof LivingEntity;
    }
}
