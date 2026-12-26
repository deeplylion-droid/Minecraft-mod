package com.troll.creature;

import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.data.ModData;
import com.troll.data.Stash;
import com.troll.net.Net;
import com.troll.server.Fx;
import com.troll.server.Kings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Prediction;
import org.jspecify.annotations.Nullable;

/**
 * The evolution role: a player becomes a small animal that grows in stages by eating fish, monsters and whatever
 * his friends drop. The server decides everything here (body, food, growth, breath, death); the powers are in
 * {@link CreaturePowers}, the numbers in the file.
 */
public final class Creatures {
    private Creatures() {
    }

    public static final ResourceKey<DamageType> BITE = ResourceKey.create(Registries.DAMAGE_TYPE, Troll.id("morso"));
    public static final ResourceKey<DamageType> DRY = ResourceKey.create(Registries.DAMAGE_TYPE, Troll.id("senza_acqua"));

    private static final Identifier MODIFIER = Troll.id("creature");
    /** The food level that neither starves nor heals: it heals by eating. */
    private static final int FOOD = 17;

    /** What the server remembers about each creature while it runs. */
    private static final class State {
        int stage = -1;
        CreatureFile file;
        int dryHurt;
        /** The last place with enough water, to come back there after a death. */
        @Nullable Vec3 water;
        @Nullable ResourceKey<Level> waterLevel;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.CreatureCast.TYPE, (payload, context) -> {
            CreaturePower p = CreaturePower.byIndex(payload.power());
            if (p != null) {
                CreaturePowers.cast(context.player(), p, false);
            }
        });
        // a bite: vanilla does the damage (with the stage's attributes), everybody sees the jaws
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer p && CreatureBody.is(p) && !p.isSpectator()) {
                act(p, CreatureAct.BITE);
                snap(p, 1.0F, pitch(p));
            }
            return InteractionResult.PASS;
        });
        // no hands: it does not dig, use, place or open anything
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> CreatureBody.is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> CreatureBody.is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> CreatureBody.is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> CreatureBody.is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer p) || !CreatureBody.is(p)) {
                return true;
            }
            // too big for some holes: it never suffocates in a wall; and its belly does not break falling
            return !source.is(DamageTypes.IN_WALL) && !source.is(DamageTypes.FALL) && !source.is(DamageTypes.CRAMMING)
                    && !(source.is(DamageTypes.DROWN) && CreatureFile.server().water);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getEntity() instanceof ServerPlayer p && p != entity && CreatureBody.is(p)) {
                killed(p, entity);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register(Creatures::respawned);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (CreatureBody.is(handler.player)) {
                STATES.remove(handler.player.getUUID());
                handler.player.setAttached(ModData.CREATURE_READY, zeros());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            CreaturePowers.reset();
        });
    }

    static List<Long> zeros() {
        return new ArrayList<>(Collections.nCopies(CreaturePower.ALL.length, 0L));
    }

    static float pitch(ServerPlayer p) {
        // a cub squeaks, a giant thunders
        return Mth.clamp(1.5F - CreatureBody.stage(p).length() * 0.09F, 0.6F, 1.5F) * (0.94F + p.getRandom().nextFloat() * 0.12F);
    }

    // ------------------------------------------------------------------ role

    public static List<ServerPlayer> all(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (CreatureBody.is(p)) {
                list.add(p);
            }
        }
        return list;
    }

    /** Turns a player into the creature, at the first stage. */
    public static void become(ServerPlayer p) {
        CreatureFile f = CreatureFile.server();
        if (ModData.isKing(p)) {
            Kings.uncrown(p, false);
        }
        p.closeContainer();
        p.stopRiding();
        stash(p);
        p.setAttached(ModData.CREATURE, new Creature(0, 0.0F));
        p.setAttached(ModData.CREATURE_ACT, CreatureAct.IDLE.grown(0, p.level().getGameTime()));
        p.setAttached(ModData.CREATURE_READY, zeros());
        STATES.remove(p.getUUID());
        body(p, true);
        p.setHealth(p.getMaxHealth());
        Fx.sound(p, ModSounds.CREATURE_GROW, 1.4F, 1.2F);
        Fx.all(p.level().getServer(), Net.CREATURE_BORN, p, 0);
        p.sendSystemMessage(Component.translatable("troll.creature.you_are", f.stage(0).name()).withStyle(ChatFormatting.AQUA));
        Troll.LOGGER.info("{} becomes the creature: {}", p.getPlainTextName(), f.stage(0).name());
    }

    public static void resetCooldowns(ServerPlayer p) {
        if (CreatureBody.is(p)) {
            p.setAttached(ModData.CREATURE_READY, zeros());
        }
    }

    /** Back to a normal player, with everything he had. */
    public static void leave(ServerPlayer p) {
        if (!CreatureBody.is(p)) {
            return;
        }
        p.removeAttached(ModData.CREATURE);
        p.removeAttached(ModData.CREATURE_ACT);
        p.removeAttached(ModData.CREATURE_AIR);
        p.removeAttached(ModData.CREATURE_READY);
        STATES.remove(p.getUUID());
        for (Holder<Attribute> a : TOUCHED) {
            AttributeInstance i = p.getAttribute(a);
            if (i != null) {
                i.removeModifier(MODIFIER);
            }
        }
        MobEffectInstance eyes = p.getEffect(MobEffects.NIGHT_VISION);
        if (eyes != null && eyes.isAmbient() && !eyes.isVisible()) {
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
        p.refreshDimensions();
        p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        p.getFoodData().setFoodLevel(20);
        CreaturePowers.forget(p);
        giveBack(p);
        Fx.sound(p, ModSounds.CREATURE_GROW, 1.0F, 1.6F);
        p.sendSystemMessage(Component.translatable("troll.creature.over").withStyle(ChatFormatting.AQUA));
        Troll.LOGGER.info("{} is a player again", p.getPlainTextName());
    }

    private static void stash(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<Stash.Entry> entries = new ArrayList<>(p.getAttachedOrElse(ModData.STASH, Stash.EMPTY).entries());
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) {
                entries.add(new Stash.Entry(i, s.copy()));
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        p.setAttached(ModData.STASH, new Stash(entries));
        p.containerMenu.broadcastChanges();
    }

    private static void giveBack(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (Stash.Entry e : p.getAttachedOrElse(ModData.STASH, Stash.EMPTY).entries()) {
            if (e.slot() < inv.getContainerSize() && inv.getItem(e.slot()).isEmpty()) {
                inv.setItem(e.slot(), e.stack().copy());
            } else if (!inv.add(e.stack().copy())) {
                p.drop(e.stack().copy(), false, Prediction.SERVER_ONLY);
            }
        }
        p.removeAttached(ModData.STASH);
        p.containerMenu.broadcastChanges();
    }

    // ------------------------------------------------------------------ body

    private static final List<Holder<Attribute>> TOUCHED = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED,
            Attributes.ENTITY_INTERACTION_RANGE, Attributes.CAMERA_DISTANCE, Attributes.STEP_HEIGHT, Attributes.KNOCKBACK_RESISTANCE, Attributes.MOVEMENT_SPEED,
            Attributes.JUMP_STRENGTH);

    private static void set(ServerPlayer p, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance i = p.getAttribute(attribute);
        if (i != null) {
            i.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, op));
        }
    }

    /** The attributes and the size of the stage he is in. */
    private static void body(ServerPlayer p, boolean force) {
        CreatureFile f = CreatureFile.server();
        Creature c = p.getAttached(ModData.CREATURE);
        if (c == null) {
            return;
        }
        State st = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (!force && st.stage == c.stage() && st.file == f) {
            return;
        }
        st.stage = c.stage();
        st.file = f;
        CreatureFile.Stage s = f.stage(c.stage());
        double length = s.length();
        AttributeModifier.Operation add = AttributeModifier.Operation.ADD_VALUE;
        AttributeModifier.Operation times = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        set(p, Attributes.MAX_HEALTH, s.health() - p.getAttributeBaseValue(Attributes.MAX_HEALTH), add);
        set(p, Attributes.ATTACK_DAMAGE, s.damage() - p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), add);
        set(p, Attributes.ATTACK_SPEED, -2.2, add);
        set(p, Attributes.ENTITY_INTERACTION_RANGE, length * 0.45, add);
        set(p, Attributes.CAMERA_DISTANCE, Math.max(0.0, length * 1.15 - 2.0), add);
        set(p, Attributes.STEP_HEIGHT, length >= 4.0 ? 0.65 : length >= 1.5 ? 0.4 : 0.0, add);
        set(p, Attributes.KNOCKBACK_RESISTANCE, Math.min(0.9, length / 10.0), add);
        // a fish out of the water crawls; the one that may stay out walks almost like anybody
        set(p, Attributes.MOVEMENT_SPEED, !f.water ? s.speed() - 1.0 : s.dry() == 0 ? -0.1 : -0.55, times);
        set(p, Attributes.JUMP_STRENGTH, length >= 4.0 ? 0.12 : 0.0, add);
        p.refreshDimensions();
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    static void act(ServerPlayer p, int kind) {
        p.setAttached(ModData.CREATURE_ACT, ModData.act(p).with(kind, p.level().getGameTime()));
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(MinecraftServer server) {
        if (CreatureFile.changed()) {
            reload(server, null);
        }
        CreaturePowers.tick(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!CreatureBody.is(p) || !p.isAlive()) {
                continue;
            }
            body(p, false);
            if (p.isSpectator()) {
                continue;
            }
            if (p.getFoodData().getFoodLevel() != FOOD) {
                p.getFoodData().setFoodLevel(FOOD);
            }
            if (!p.isCreative() || !p.getAbilities().flying) {
                breath(p);
            }
            if (p.tickCount % 2 == 0) {
                eatItems(p);
            }
            if (p.tickCount % 40 == 0 && CreatureFile.server().water && p.isInWater()) {
                // its eyes are made for the deep: no particles, no icon
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            }
        }
    }

    /** Reads the file again and tells every client (and whoever runs the server what does not work). */
    public static @Nullable String reload(MinecraftServer server, @Nullable ServerPlayer who) {
        String error = CreatureFile.load();
        com.troll.server.Joining.sendCreatureToAll(server);
        List<String> say = new ArrayList<>(CreatureFile.server().problems);
        if (error != null) {
            say.add(0, error);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == who || server.getPlayerList().isOp(p.nameAndId())) {
                for (String line : say) {
                    p.sendSystemMessage(Component.literal("⚠ Troll: " + line).withStyle(ChatFormatting.GOLD));
                }
            }
        }
        return error;
    }

    private static void breath(ServerPlayer p) {
        CreatureFile f = CreatureFile.server();
        CreatureFile.Stage s = CreatureBody.stage(p);
        State st = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        long now = p.level().getGameTime();
        boolean limited = f.water && s.dry() > 0;
        // rain keeps it wet; the breath only comes back in real water
        boolean wet = p.isInWater();
        boolean dry = !p.isInWaterOrRain();
        if (wet && deep(p)) {
            st.water = p.position();
            st.waterLevel = p.level().dimension();
        }
        CreatureAir air = p.getAttached(ModData.CREATURE_AIR);
        if (!limited) {
            if (air != null) {
                p.removeAttached(ModData.CREATURE_AIR);
            }
            return;
        }
        int left = air == null ? s.dry() : air.at(now, s.dry());
        if (air == null || air.dry() != dry) {
            p.setAttached(ModData.CREATURE_AIR, new CreatureAir(dry, left, now));
        } else if (!wet && !dry) {
            // only rain: it stays as it is
            p.setAttached(ModData.CREATURE_AIR, new CreatureAir(false, air.left(), now));
        }
        if (dry && left <= 0) {
            if (++st.dryHurt >= 20) {
                st.dryHurt = 0;
                p.hurtServer(p.level(), source(p.level(), DRY, null), (float) Math.max(1.0, p.getMaxHealth() * 0.1));
            }
        } else {
            st.dryHurt = 10;
        }
    }

    private static boolean deep(ServerPlayer p) {
        return p.level().getFluidState(BlockPos.containing(p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ())).is(FluidTags.WATER)
                && p.level().getFluidState(p.blockPosition()).is(FluidTags.WATER);
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, @Nullable Entity by) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), by);
    }

    // ------------------------------------------------------------------ eating

    /** Whatever lies near the mouth is swallowed. */
    private static void eatItems(ServerPlayer p) {
        float length = CreatureBody.stage(p).length();
        AABB box = p.getBoundingBox().inflate(0.3 + length * 0.06).minmax(new AABB(CreatureBody.mouth(p), CreatureBody.mouth(p)).inflate(0.4 + length * 0.1));
        for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, box, i -> i.isAlive() && !i.getItem().isEmpty() && i.tickCount > 5)) {
            CreatureFile f = CreatureFile.server();
            ItemStack stack = e.getItem();
            double points = Math.min(f.mouthful, f.itemPoints(stack) * stack.getCount());
            Vec3 at = e.position();
            p.level().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), at.x, at.y + 0.2, at.z, 8, 0.15, 0.15, 0.15, 0.05);
            p.take(e, stack.getCount());
            e.discard();
            ate(p, points, stack.getHoverName(), at);
        }
    }

    /** Somebody died in its jaws. */
    private static void killed(ServerPlayer p, LivingEntity victim) {
        CreatureFile f = CreatureFile.server();
        double points = f.preyPoints(victim);
        Vec3 at = CreatureBody.middle(victim);
        double mine = Math.max(0.05, p.getBbWidth() * p.getBbWidth() * p.getBbHeight());
        double his = victim.getBbWidth() * victim.getBbWidth() * victim.getBbHeight();
        ServerLevel level = p.level();
        level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 16, victim.getBbWidth() * 0.4, victim.getBbHeight() * 0.3, victim.getBbWidth() * 0.4, 0.1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), at.x, at.y, at.z, 14,
                victim.getBbWidth() * 0.3, victim.getBbHeight() * 0.25, victim.getBbWidth() * 0.3, 0.02);
        if (!(victim instanceof Player) && his < mine * 1.6) {
            // small enough: gone in one gulp, no body left
            Kings.later(1, server -> victim.discard());
        }
        ate(p, points, victim.getDisplayName(), at);
    }

    /** Food in the belly: it heals and grows. */
    public static void ate(ServerPlayer p, double points, Component what, Vec3 at) {
        CreatureFile f = CreatureFile.server();
        act(p, CreatureAct.EAT);
        Fx.sound(p, ModSounds.CREATURE_EAT, 0.9F, pitch(p));
        if (points > 0.0 && f.healPerPoint > 0.0) {
            p.heal((float) (points * f.healPerPoint));
        }
        CreatureFx.ate(p, points, what, at);
        grow(p, (float) points);
    }

    /** More growth; enough of it, the next stage (what is left over counts for the one after). */
    public static void grow(ServerPlayer p, float points) {
        CreatureFile f = CreatureFile.server();
        Creature c = p.getAttached(ModData.CREATURE);
        if (c == null || points <= 0.0F) {
            return;
        }
        int stage = Math.min(c.stage(), f.last());
        float growth = c.growth() + points;
        int from = stage;
        while (stage < f.last() && growth >= f.stage(stage).grow()) {
            growth -= f.stage(stage).grow();
            stage++;
        }
        if (stage == f.last()) {
            growth = 0.0F;
        }
        p.setAttached(ModData.CREATURE, new Creature(stage, growth));
        if (stage != from) {
            evolved(p, from, stage);
        }
    }

    /** Straight to a stage (command, tests). */
    public static void setStage(ServerPlayer p, int stage) {
        CreatureFile f = CreatureFile.server();
        Creature c = p.getAttached(ModData.CREATURE);
        if (c == null) {
            return;
        }
        int to = Mth.clamp(stage, 0, f.last());
        p.setAttached(ModData.CREATURE, new Creature(to, 0.0F));
        if (to > c.stage()) {
            evolved(p, c.stage(), to);
        } else {
            body(p, true);
            p.setAttached(ModData.CREATURE_ACT, ModData.act(p).grown(c.stage(), p.level().getGameTime()));
        }
    }

    /** The teeth shut a moment after the bite begins, as in the animation. */
    static void snap(ServerPlayer p, float volume, float pitch) {
        java.util.UUID who = p.getUUID();
        Kings.later(CreatureAct.SNAP, server -> {
            ServerPlayer now = server.getPlayerList().getPlayer(who);
            if (now != null && CreatureBody.is(now)) {
                Fx.sound(now, ModSounds.CREATURE_BITE, volume, pitch);
            }
        });
    }

    private static void evolved(ServerPlayer p, int from, int to) {
        CreatureFile f = CreatureFile.server();
        CreatureFile.Stage s = f.stage(to);
        ServerLevel level = p.level();
        p.setAttached(ModData.CREATURE_ACT, ModData.act(p).grown(from, level.getGameTime()));
        makeRoom(p, s.length());
        body(p, true);
        p.setHealth(p.getMaxHealth());
        p.removeAttached(ModData.CREATURE_AIR);
        Vec3 at = CreatureBody.middle(p);
        double r = s.length() * 0.4;
        level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 60, r, r * 0.6, r, 0.25);
        level.sendParticles(ParticleTypes.GLOW, at.x, at.y, at.z, 40, r, r * 0.6, r, 0.1);
        Fx.sound(p, ModSounds.CREATURE_GROW, 2.0F, 1.0F);
        // its voice when the new body is there (the sound of the growth hits after two seconds)
        java.util.UUID who = p.getUUID();
        Kings.later(CreatureAct.GROW, server -> {
            ServerPlayer now = server.getPlayerList().getPlayer(who);
            if (now != null && now.isAlive() && CreatureBody.is(now)) {
                Fx.sound(now, to >= f.last() ? ModSounds.CREATURE_ROAR : ModSounds.CREATURE_CUB, 2.5F, to >= f.last() ? 0.9F : 1.0F - to * 0.15F);
            }
        });
        Fx.all(level.getServer(), Net.EVOLVED, p, to);
        Component line = Component.translatable("troll.creature.evolved", p.getDisplayName(), s.name()).withStyle(ChatFormatting.AQUA);
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            o.sendSystemMessage(line);
        }
        Troll.LOGGER.info("{} evolved into stage {} ({})", p.getPlainTextName(), to + 1, s.name());
    }

    /** The new body breaks what does not leave it room (never the bedrock and the like). */
    private static void makeRoom(ServerPlayer p, float length) {
        AABB box = CreatureBody.dimensions(CreatureFile.server(), length).makeBoundingBox(p.position()).deflate(0.01);
        ServerLevel level = p.level();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState s = level.getBlockState(pos);
            float hard = s.getDestroySpeed(level, pos);
            if (!s.isAir() && !s.getCollisionShape(level, pos).isEmpty() && hard >= 0.0F && hard < 50.0F) {
                level.destroyBlock(pos.immutable(), true, p);
            }
        }
    }

    // ------------------------------------------------------------------ death

    private static void respawned(ServerPlayer old, ServerPlayer now, boolean alive) {
        if (alive || !CreatureBody.is(now)) {
            return;
        }
        CreatureFile f = CreatureFile.server();
        Creature c = now.getAttached(ModData.CREATURE);
        State before = STATES.remove(now.getUUID());
        if (f.death == CreatureFile.Death.ROLE) {
            leave(now);
            return;
        }
        Creature next = switch (f.death) {
            case GROWTH -> new Creature(c.stage(), 0.0F);
            case STAGE -> new Creature(Math.max(0, c.stage() - 1), 0.0F);
            case ALL -> new Creature(0, 0.0F);
            default -> c;
        };
        now.setAttached(ModData.CREATURE, next);
        now.setAttached(ModData.CREATURE_ACT, CreatureAct.IDLE);
        now.setAttached(ModData.CREATURE_READY, zeros());
        body(now, true);
        now.setHealth(now.getMaxHealth());
        // a fish must not wake up on a bed in a dry house: back where there was water, if it is still there
        if (f.water && f.stage(next.stage()).dry() > 0 && before != null && before.water != null) {
            ServerLevel level = now.level().getServer().getLevel(before.waterLevel);
            if (level != null && (level.getFluidState(BlockPos.containing(before.water).above()).is(FluidTags.WATER)
                    || level.getFluidState(BlockPos.containing(before.water)).is(FluidTags.WATER))) {
                now.teleportTo(level, before.water.x, before.water.y, before.water.z, java.util.Set.of(), now.getYRot(), now.getXRot(), true);
            }
        }
    }
}
