package com.disabilities.server;

import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Status;
import com.disabilities.condition.Symptoms;
import com.disabilities.net.EpisodeKind;
import com.disabilities.net.Net;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The six conditions added in 1.2.0, on the server: glass bones (falls and blows break a limb, the
 * cast stays on for two minutes), diabetes (blood sugar that goes down, sweets and insulin, fainting),
 * claustrophobia (panic in closed spaces), migraine (an aura, then the headache), motion sickness
 * (measured by the player's own client, then vomiting) and sleepwalking (asleep on your feet, walking
 * on your own until somebody wakes you). The state everybody sees is in {@link Symptoms}.
 */
public final class MoreAilments {
    private MoreAilments() {
    }

    // ---------------------------------------------------------------- numbers

    /** Glass bones: a cast stays on this long (2 minutes); a limb broken again keeps it longer, up to the most. */
    public static final int CAST_TICKS = 2400;
    public static final int CAST_MAX = 4800;
    /** Glass bones: a blow (not a fall) of at least this much may break an arm; any fall that hurts breaks a leg. */
    public static final float ARM_BREAK_DAMAGE = 4.0F;

    /** Diabetes, blood sugar in mg/dL: shaking below LOW, bad sight below VERY_LOW, fainting below FAINT. */
    public static final int SUGAR_LOW = 70;
    public static final int SUGAR_VERY_LOW = 55;
    public static final int SUGAR_FAINT = 40;
    /** Fainted: you come round when the sugar is back to this (somebody fed you), or after FAINT_TICKS. */
    public static final int SUGAR_WAKE = 60;
    public static final int SUGAR_HIGH = 200;
    public static final int SUGAR_VERY_HIGH = 260;
    public static final int SUGAR_MIN = 20;
    public static final int SUGAR_MAX = 400;
    /** How much sugar goes away every second: at rest, and while running, swimming or fighting. */
    private static final float SUGAR_REST = 0.25F;
    private static final float SUGAR_BUSY = 0.5F;
    public static final int FAINT_TICKS = 800;
    /** One shot of the insulin pen. */
    public static final int INSULIN = 80;

    /** Claustrophobia: how closed the space must be before the panic grows (0 = open sky, 1 = buried), and how fast. */
    private static final float CLOSED = 0.4F;
    private static final float PANIC_RATE = 8.0F;
    public static final int PANIC_ATTACK_TICKS = 100;
    /** After a panic attack the panic goes back to this, not to zero. */
    private static final float PANIC_AFTER = 70.0F;

    /** Migraine: time between two episodes (in strong light it comes twice as fast), the aura, the headache. */
    private static final int MIGRAINE_MIN = 3600;
    private static final int MIGRAINE_MAX = 7200;
    public static final int AURA_TICKS = 400;
    public static final int HEADACHE_TICKS = 700;
    /** Migraine: this much light at the eyes makes it come sooner; this little light (dark) makes the headache pass faster. */
    public static final int BRIGHT = 13;
    public static final int DARK = 6;

    /** Motion sickness: from this much (0-100, measured by the client) the vanilla nausea starts. */
    public static final int QUEASY_NAUSEA = 70;
    private static final int VOMIT_COOLDOWN = 200;

    /** Sleepwalking: time between two episodes (shorter at night) and how long one lasts. */
    private static final int WALK_MIN = 3600;
    private static final int WALK_MAX = 7200;
    private static final int WALK_SHORTEST = 200;
    private static final int WALK_LONGEST = 320;

    // ---------------------------------------------------------------- bookkeeping

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** Server-only bookkeeping for one player. */
    private static final class State {
        float sugarDrift;
        long lastFight;
        int sugarBand;
        float panic;
        boolean warnedPanic;
        boolean hadAttack;
        int migraineClock;
        int migraineDue;
        long nextWalk;
        long lastVomit;
        long lastFeedHint;
    }

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    public static void forget(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Queasy.TYPE, (payload, context) -> queasy(context.player(), payload.level()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Vomit.TYPE, (payload, context) -> {
            if (ModData.has(context.player(), Condition.MOTION_SICKNESS)) {
                vomit(context.player());
            }
        });
        // diabetes: a spoon of sugar (the item is not food in vanilla)
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(Items.SUGAR) || !ModData.has(player, Condition.DIABETES) || ModData.frozen(player)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer server) {
                if (!server.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                server.level().playSound(null, server.getX(), server.getEyeY(), server.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS,
                        0.8F, 1.3F);
                addSugar(server, sugarFor(new ItemStack(Items.SUGAR)));
            }
            return InteractionResult.SUCCESS;
        });
        // diabetes: a slice of cake counts too (it is eaten from the block, not as an item)
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof ServerPlayer server && ModData.has(server, Condition.DIABETES)) {
                BlockState block = level.getBlockState(hit.getBlockPos());
                if (block.getBlock() instanceof CakeBlock && server.canEat(false)) {
                    addSugar(server, 35);
                }
            }
            return InteractionResult.PASS;
        });
        // diabetes: fighting burns sugar
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer server && ModData.has(server, Condition.DIABETES)) {
                state(server).lastFight = level.getGameTime();
            }
            return InteractionResult.PASS;
        });
    }

    // ---------------------------------------------------------------- every tick

    /** Called by {@link Ailments} every tick for a player with conditions. */
    static void tick(ServerPlayer player, Picks picks, long now, boolean episodes) {
        Symptoms s = ModData.symptoms(player);
        State st = state(player);
        if (now % 20 == 0 && hasCast(s)) {
            tickCasts(player, s, now);
            s = ModData.symptoms(player);
        }
        if (s.brokenLegs(now) > 0 && player.isSprinting()) {
            player.setSprinting(false);
        }
        if (s.brokenArms(now) > 0) {
            tickBrokenArms(player, s, now);
        }
        if (picks.has(Condition.DIABETES)) {
            tickDiabetes(player, st, now);
        } else if (s.fainted(now) || s.faintUntil() != 0) {
            set(player, ModData.symptoms(player).withFaint(0));
        }
        if (picks.has(Condition.CLAUSTROPHOBIA)) {
            if (now % 10 == 0) {
                tickClaustrophobia(player, st, now);
            }
        }
        if (picks.has(Condition.MIGRAINE) && now % 20 == 0) {
            tickMigraine(player, st, now, episodes);
        }
        if (picks.has(Condition.SLEEPWALKING)) {
            tickSleepwalking(player, st, now, episodes);
        }
    }

    /** Bits of the state the body attributes depend on: when they change, {@link Body#refresh} runs again. */
    static int bodyBits(ServerPlayer player, long now) {
        Symptoms s = ModData.symptoms(player);
        int sugar = ModData.has(player, Condition.DIABETES) ? band(s.sugar()) + 2 : 2;
        return (s.broken(Symptoms.ARM_R, now) ? 1 : 0) | (s.broken(Symptoms.ARM_L, now) ? 2 : 0) | (s.broken(Symptoms.LEG_R, now) ? 4 : 0)
                | (s.broken(Symptoms.LEG_L, now) ? 8 : 0) | (s.fainted(now) ? 16 : 0) | (s.sleepwalking(now) ? 32 : 0)
                | (s.headache(now) ? 64 : 0) | (s.panicAttack(now) ? 128 : 0) | sugar << 8;
    }

    /** -2 very low, -1 low, 0 fine, 1 high, 2 very high. */
    public static int band(int sugar) {
        return sugar < SUGAR_VERY_LOW ? -2 : sugar < SUGAR_LOW ? -1 : sugar >= SUGAR_VERY_HIGH ? 2 : sugar >= SUGAR_HIGH ? 1 : 0;
    }

    // ---------------------------------------------------------------- glass bones

    private static boolean hasCast(Symptoms s) {
        return s.armR() != 0 || s.armL() != 0 || s.legR() != 0 || s.legL() != 0;
    }

    /** A blow that can break a bone: anything that hits, explodes, falls on you or that you fly into. */
    private static boolean impact(DamageSource source) {
        return source.getDirectEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALLING_BLOCK)
                || source.is(DamageTypes.FALLING_ANVIL) || source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.STALAGMITE)
                || source.is(DamageTypes.FLY_INTO_WALL);
    }

    static void afterDamage(ServerPlayer player, DamageSource source, float damage) {
        long now = player.level().getGameTime();
        Picks picks = ModData.picks(player);
        State st = state(player);
        st.lastFight = now;
        if (picks.has(Condition.SLEEPWALKING) && ModData.sleepwalking(player)) {
            wakeWalker(player, null);
        }
        if (!picks.has(Condition.FRAGILE_BONES) || !player.isAlive()) {
            return;
        }
        RandomSource random = player.getRandom();
        if (source.is(DamageTypeTags.IS_FALL)) {
            if (damage >= 6.0F) {
                breakBone(player, Symptoms.LEG_R);
                breakBone(player, Symptoms.LEG_L);
            } else if (damage >= 1.0F) {
                breakBone(player, random.nextBoolean() ? Symptoms.LEG_R : Symptoms.LEG_L);
            }
        } else if (damage >= ARM_BREAK_DAMAGE && impact(source) && random.nextFloat() < (damage >= 6.0F ? 0.8F : 0.5F)) {
            breakBone(player, random.nextBoolean() ? Symptoms.ARM_R : Symptoms.ARM_L);
        }
    }

    public static Component limbName(int limb) {
        return Component.translatable("disabilities.limb." + switch (limb) {
            case Symptoms.ARM_R -> "arm_r";
            case Symptoms.ARM_L -> "arm_l";
            case Symptoms.LEG_R -> "leg_r";
            default -> "leg_l";
        });
    }

    /** Crack: the limb goes in plaster (a limb already in plaster keeps it longer). */
    public static void breakBone(ServerPlayer player, int limb) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Symptoms s = ModData.symptoms(player);
        long current = s.cast(limb);
        long until = current > now ? Math.min(now + CAST_MAX, current + CAST_TICKS / 2) : now + CAST_TICKS;
        set(player, s.withCast(limb, until));
        boolean leg = limb == Symptoms.LEG_R || limb == Symptoms.LEG_L;
        double y = player.getY() + player.getBbHeight() * (leg ? 0.25 : 0.62);
        level.playSound(null, player.getX(), y, player.getZ(), ModSounds.BONE_CRACK, SoundSource.PLAYERS, 1.3F,
                0.9F + player.getRandom().nextFloat() * 0.2F);
        level.playSound(null, player.getX(), y, player.getZ(), ModSounds.BONE_GLASS, SoundSource.PLAYERS, 0.8F, 1.0F);
        forOthers(player, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), y, 14, 0.25, 0.15, 0.1);
        forOthers(player, ParticleTypes.CRIT, y, 10, 0.3, 0.2, 0.3);
        Ailments.bubble(player, Component.translatable("disabilities.bubble.crack").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), 35);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.broken", limbName(limb)).withStyle(ChatFormatting.AQUA));
        Ailments.send(player, new Net.Episode(EpisodeKind.CRACK, limb));
        Body.refresh(player);
    }

    private static void tickCasts(ServerPlayer player, Symptoms s, long now) {
        Symptoms next = s;
        for (int limb = 0; limb < 4; limb++) {
            long until = next.cast(limb);
            if (until != 0 && now >= until) {
                next = next.withCast(limb, 0);
                player.level().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), ModSounds.CAST_OFF, SoundSource.PLAYERS, 1.0F, 1.0F);
                player.sendOverlayMessage(Component.translatable("disabilities.msg.healed", limbName(limb)).withStyle(ChatFormatting.GREEN));
            }
        }
        if (next != s) {
            set(player, next);
            Body.refresh(player);
        }
    }

    /** The arm a right-handed player holds things with is the right one. */
    public static int mainArm(Player player) {
        return player.getMainArm() == HumanoidArm.RIGHT ? Symptoms.ARM_R : Symptoms.ARM_L;
    }

    private static void tickBrokenArms(ServerPlayer player, Symptoms s, long now) {
        int main = mainArm(player);
        int off = main == Symptoms.ARM_R ? Symptoms.ARM_L : Symptoms.ARM_R;
        if (s.broken(off, now) && !player.getOffhandItem().isEmpty()) {
            ItemStack stack = player.getOffhandItem().copy();
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            player.sendOverlayMessage(Component.translatable("disabilities.msg.cast_offhand").withStyle(ChatFormatting.AQUA));
        }
        if (player.isUsingItem() && (s.brokenArms(now) == 2 || s.broken(main, now) && Ailments.twoHanded(player.getUseItem()))) {
            player.stopUsingItem();
        }
    }

    /** Both arms in plaster: no hands at all. Glass bones only. */
    public static boolean noHands(Player player) {
        return ModData.symptoms(player).brokenArms(player.level().getGameTime()) == 2;
    }

    // ---------------------------------------------------------------- diabetes

    private static void tickDiabetes(ServerPlayer player, State st, long now) {
        Symptoms s = ModData.symptoms(player);
        ServerLevel level = player.level();
        if (s.faintUntil() != 0 && now >= s.faintUntil()) {
            // nobody came: the body finds a little sugar on its own
            set(player, s.withFaint(0).withSugar(Math.max(s.sugar(), SUGAR_WAKE + 5)));
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 0.9F);
            player.sendOverlayMessage(Component.translatable("disabilities.msg.came_round").withStyle(ChatFormatting.BLUE));
            Body.refresh(player);
            return;
        }
        if (now % 20 != 0) {
            return;
        }
        boolean busy = player.isSprinting() || player.isSwimming() || now - st.lastFight < 100;
        st.sugarDrift -= s.fainted(now) ? 0.0F : busy ? SUGAR_BUSY : SUGAR_REST;
        int sugar = s.sugar();
        while (st.sugarDrift <= -1.0F) {
            sugar--;
            st.sugarDrift += 1.0F;
        }
        sugar = Mth.clamp(sugar, SUGAR_MIN, SUGAR_MAX);
        if (sugar != s.sugar()) {
            s = s.withSugar(sugar);
            set(player, s);
        }
        int band = band(sugar);
        if (band != st.sugarBand) {
            if (band < 0 && band < st.sugarBand) {
                player.sendOverlayMessage(Component.translatable(band == -2 ? "disabilities.msg.sugar_very_low" : "disabilities.msg.sugar_low")
                        .withStyle(ChatFormatting.BLUE));
                if (band == -2) {
                    Ailments.bubble(player, Component.translatable("disabilities.bubble.sugar").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD), 50);
                }
            } else if (band > 0 && band > st.sugarBand) {
                player.sendOverlayMessage(Component.translatable(band == 2 ? "disabilities.msg.sugar_very_high" : "disabilities.msg.sugar_high")
                        .withStyle(ChatFormatting.GOLD));
            }
            st.sugarBand = band;
        }
        if (!s.fainted(now) && sugar < SUGAR_FAINT && player.onGround() && !player.isInWater() && !player.isPassenger()) {
            faint(player);
            return;
        }
        if (sugar >= SUGAR_VERY_HIGH && now % 120 == 0) {
            player.hurtServer(level, level.damageSources().source(ModDamage.HYPERGLYCEMIA), 1.0F);
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, true));
        }
        if (sugar < SUGAR_LOW && now % 40 == 0) {
            // cold sweat: the others see the drops
            forOthers(player, ParticleTypes.FALLING_WATER, player.getY() + player.getBbHeight() * 0.85, 3, 0.25, 0.1, 0.0);
        }
    }

    /** mg/dL a food brings: sweets a lot, the rest from how much it feeds. */
    public static int sugarFor(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.SUGAR) {
            return 45;
        }
        if (item == Items.HONEY_BOTTLE) {
            return 60;
        }
        if (item == Items.COOKIE || item == Items.PUMPKIN_PIE) {
            return 38;
        }
        if (item == Items.CAKE) {
            return 35;
        }
        if (item == Items.APPLE || item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE) {
            return 30;
        }
        if (item == Items.MELON_SLICE || item == Items.GOLDEN_CARROT) {
            return 22;
        }
        if (item == Items.SWEET_BERRIES || item == Items.GLOW_BERRIES || item == Items.CHORUS_FRUIT) {
            return 18;
        }
        if (item == Items.BREAD || item == Items.BAKED_POTATO) {
            return 25;
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        return food == null ? 0 : food.nutrition() * 2;
    }

    /** Something eaten (from the mixin on Consumable): diabetics get the sugar. */
    public static void ate(ServerPlayer player, ItemStack stack) {
        if (ModData.has(player, Condition.DIABETES)) {
            int sugar = sugarFor(stack);
            if (sugar > 0) {
                addSugar(player, sugar);
            }
        }
    }

    public static void addSugar(ServerPlayer player, int amount) {
        Symptoms s = ModData.symptoms(player);
        int sugar = Mth.clamp(s.sugar() + amount, SUGAR_MIN, SUGAR_MAX);
        set(player, s.withSugar(sugar));
        if (s.fainted(player.level().getGameTime()) && sugar >= SUGAR_WAKE) {
            comeRound(player);
        }
    }

    public static void setSugar(ServerPlayer player, int sugar) {
        Symptoms s = ModData.symptoms(player);
        int value = Mth.clamp(sugar, SUGAR_MIN, SUGAR_MAX);
        set(player, s.withSugar(value));
        if (s.fainted(player.level().getGameTime()) && value >= SUGAR_WAKE) {
            // the same as being fed: with the sugar back up a fainted player comes round
            comeRound(player);
        }
    }

    /** The insulin pen: the sugar comes down at once. */
    public static void insulin(ServerPlayer player) {
        Symptoms s = ModData.symptoms(player);
        int sugar = Math.max(SUGAR_MIN + 10, s.sugar() - INSULIN);
        set(player, s.withSugar(sugar));
        player.sendOverlayMessage(Component.translatable(sugar < SUGAR_LOW ? "disabilities.msg.insulin_low" : "disabilities.msg.insulin", sugar)
                .withStyle(sugar < SUGAR_LOW ? ChatFormatting.RED : ChatFormatting.BLUE));
    }

    public static void faint(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        set(player, ModData.symptoms(player).withFaint(now + FAINT_TICKS));
        player.setSprinting(false);
        player.stopUsingItem();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0F, 0.7F);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.fainted").withStyle(ChatFormatting.BLUE));
        Ailments.send(player, new Net.Episode(EpisodeKind.FAINT, 0));
        Body.refresh(player);
    }

    private static void comeRound(ServerPlayer player) {
        set(player, ModData.symptoms(player).withFaint(0));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.came_round_fed").withStyle(ChatFormatting.BLUE));
        Body.refresh(player);
    }

    /**
     * Right click on a fainted diabetic: with something to eat in your hand you feed them (sweets work
     * best); with nothing you are told what to do.
     */
    public static InteractionResult feed(ServerPlayer patient, ServerPlayer feeder, InteractionHand hand) {
        ItemStack stack = feeder.getItemInHand(hand);
        int sugar = sugarFor(stack);
        if (sugar <= 0) {
            long now = feeder.level().getGameTime();
            State st = state(feeder);
            if (now - st.lastFeedHint > 40) {
                st.lastFeedHint = now;
                feeder.sendOverlayMessage(Component.translatable("disabilities.msg.feed_hint", patient.getDisplayName()).withStyle(ChatFormatting.BLUE));
            }
            return InteractionResult.SUCCESS;
        }
        Component what = stack.getHoverName().copy();
        if (!feeder.getAbilities().instabuild) {
            stack.shrink(1);
        }
        patient.level().playSound(null, patient.getX(), patient.getEyeY(), patient.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS,
                1.0F, 1.0F);
        patient.level().sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 0.5, patient.getZ(), 2, 0.3, 0.1, 0.3, 0.0);
        addSugar(patient, sugar);
        feeder.sendOverlayMessage(Component.translatable("disabilities.msg.fed", patient.getDisplayName(), what).withStyle(ChatFormatting.BLUE));
        patient.sendSystemMessage(Component.translatable("disabilities.msg.fed_by", feeder.getDisplayName(), what).withStyle(ChatFormatting.BLUE));
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- claustrophobia

    /** 17 short rays from the eyes: around, a little up, straight up, around the feet. */
    private static final double[][] RAYS = rays();

    private static double[][] rays() {
        java.util.List<double[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            out.add(new double[]{Math.cos(a), 0.0, Math.sin(a), 0.0});
        }
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2.0 + Math.PI / 4.0;
            out.add(new double[]{Math.cos(a) * 0.7071, 0.7071, Math.sin(a) * 0.7071, 0.0});
        }
        out.add(new double[]{0.0, 1.0, 0.0, 0.0});
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2.0;
            out.add(new double[]{Math.cos(a), 0.0, Math.sin(a), -1.3});
        }
        return out.toArray(new double[0][]);
    }

    /** How closed the space around you is: 0 = open, 1 = walls touching you everywhere. Under the open sky a lot less. */
    public static float enclosure(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        double reach = 5.0;
        float sum = 0.0F;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double[] ray : RAYS) {
            double free = reach;
            for (double d = 0.5; d <= reach; d += 0.5) {
                pos.set(Mth.floor(eye.x + ray[0] * d), Mth.floor(eye.y + ray[3] + ray[1] * d), Mth.floor(eye.z + ray[2] * d));
                BlockState state = level.getBlockState(pos);
                if (!state.getCollisionShape(level, pos).isEmpty()) {
                    free = d - 0.5;
                    break;
                }
            }
            sum += (float) (1.0 - free / reach);
        }
        float closed = sum / RAYS.length;
        if (level.canSeeSky(BlockPos.containing(eye))) {
            closed *= 0.25F;
        }
        return closed;
    }

    private static void tickClaustrophobia(ServerPlayer player, State st, long now) {
        Symptoms s = ModData.symptoms(player);
        boolean attack = s.panicAttack(now);
        if (!attack) {
            if (st.hadAttack) {
                st.hadAttack = false;
                st.panic = Math.min(st.panic, PANIC_AFTER);
            }
            float closed = enclosure(player);
            if (player.isUnderWater()) {
                closed = Math.max(closed, 0.55F);
            }
            if (closed > CLOSED) {
                st.panic += (closed - CLOSED) * PANIC_RATE;
            } else {
                st.panic -= (CLOSED - closed) * 10.0F + 1.0F;
            }
            st.panic = Mth.clamp(st.panic, 0.0F, 100.0F);
            if (st.panic >= 50.0F && !st.warnedPanic) {
                st.warnedPanic = true;
                player.sendOverlayMessage(Component.translatable("disabilities.msg.closed_in").withStyle(ChatFormatting.GOLD));
            } else if (st.panic < 20.0F) {
                st.warnedPanic = false;
            }
            if (st.panic >= 100.0F) {
                panicAttack(player);
                st.hadAttack = true;
                return;
            }
        } else {
            st.hadAttack = true;
            if (now % 20 == 0) {
                player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.PANT, SoundSource.PLAYERS, 1.0F,
                        1.2F + player.getRandom().nextFloat() * 0.1F);
            }
        }
        int level = Mth.clamp(Math.round(st.panic / 5.0F) * 5, 0, 100);
        if (level != s.panic()) {
            set(player, s.withPanic(level, s.panicUntil()));
        }
        if (st.panic >= 60.0F && now % 20 == 0) {
            forOthers(player, ParticleTypes.FALLING_WATER, player.getY() + player.getBbHeight() * 0.85, 2, 0.25, 0.1, 0.0);
        }
    }

    public static void panicAttack(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        State st = state(player);
        st.panic = 100.0F;
        set(player, ModData.symptoms(player).withPanic(100, now + PANIC_ATTACK_TICKS));
        player.stopUsingItem();
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.2F, 1.3F);
        Ailments.bubble(player, Component.translatable("disabilities.bubble.panic").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                PANIC_ATTACK_TICKS);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.panic").withStyle(ChatFormatting.GOLD));
        Ailments.send(player, new Net.Episode(EpisodeKind.PANIC, 0));
        Body.refresh(player);
    }

    /** Can't use your hands while the panic attack lasts. */
    public static boolean panicking(Player player) {
        return ModData.symptoms(player).panicAttack(player.level().getGameTime());
    }

    // ---------------------------------------------------------------- migraine

    private static int lightAtEyes(ServerPlayer player) {
        return player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
    }

    private static void tickMigraine(ServerPlayer player, State st, long now, boolean episodes) {
        Symptoms s = ModData.symptoms(player);
        if (s.aura(now)) {
            return;
        }
        if (s.auraUntil() != 0) {
            startHeadache(player);
            return;
        }
        if (s.headache(now)) {
            if (lightAtEyes(player) <= DARK) {
                // in the dark it passes twice as fast
                set(player, s.withHeadache(s.headacheUntil() - 20));
            }
            return;
        }
        if (s.headacheUntil() != 0) {
            set(player, s.withHeadache(0));
            player.sendOverlayMessage(Component.translatable("disabilities.msg.headache_gone").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (!episodes) {
            return;
        }
        if (st.migraineDue == 0) {
            st.migraineDue = between(player.getRandom(), MIGRAINE_MIN, MIGRAINE_MAX) / 20;
        }
        st.migraineClock += lightAtEyes(player) >= BRIGHT ? 2 : 1;
        if (st.migraineClock >= st.migraineDue) {
            st.migraineClock = 0;
            st.migraineDue = 0;
            aura(player);
        }
    }

    public static void aura(ServerPlayer player) {
        long now = player.level().getGameTime();
        set(player, ModData.symptoms(player).withAura(now + AURA_TICKS).withHeadache(0));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.AURA, SoundSource.PLAYERS, 0.6F, 1.0F);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.aura").withStyle(ChatFormatting.YELLOW));
        Ailments.send(player, new Net.Episode(EpisodeKind.AURA, 0));
    }

    public static void startHeadache(ServerPlayer player) {
        long now = player.level().getGameTime();
        set(player, ModData.symptoms(player).withAura(0).withHeadache(now + HEADACHE_TICKS));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.HEARTBEAT, SoundSource.PLAYERS, 0.8F, 0.7F);
        Ailments.bubble(player, Component.translatable("disabilities.bubble.headache").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), 60);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.headache").withStyle(ChatFormatting.YELLOW));
        Body.refresh(player);
    }

    // ---------------------------------------------------------------- motion sickness

    /** The client says how sick the motion makes it (0-100). */
    private static void queasy(ServerPlayer player, int level) {
        if (!ModData.has(player, Condition.MOTION_SICKNESS)) {
            return;
        }
        level = Mth.clamp(level, 0, 100);
        Symptoms s = ModData.symptoms(player);
        if (level != s.queasy()) {
            set(player, s.withQueasy(level));
        }
        if (level >= QUEASY_NAUSEA) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false, true));
        }
    }

    public static void vomit(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        State st = state(player);
        if (now - st.lastVomit < VOMIT_COOLDOWN || !player.isAlive()) {
            return;
        }
        st.lastVomit = now;
        set(player, ModData.symptoms(player).withVomit(now + 40).withQueasy(25));
        RandomSource random = player.getRandom();
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.VOMIT_RETCH, SoundSource.PLAYERS, 1.2F,
                0.9F + random.nextFloat() * 0.15F);
        level.playSound(null, player.getX(), player.getY() + 0.5, player.getZ(), ModSounds.VOMIT_SPLASH, SoundSource.PLAYERS, 1.0F, 1.0F);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4) {
            look = new Vec3(0, 0, 1);
        }
        look = look.normalize();
        Vec3 mouth = player.getEyePosition().add(look.scale(0.35)).add(0, -0.25, 0);
        DustParticleOptions green = new DustParticleOptions(0x8FB43A, 1.4F);
        DustParticleOptions brown = new DustParticleOptions(0x8A6A2A, 1.2F);
        for (ServerPlayer viewer : level.players()) {
            // in front of your own eyes the particles are huge squares: only the others see them
            if (viewer == player || viewer.distanceToSqr(player) > 48 * 48) {
                continue;
            }
            for (int i = 0; i < 18; i++) {
                double k = i / 18.0;
                Vec3 p = mouth.add(look.scale(0.25 + k * 0.9)).add(0, -k * k * 1.1, 0);
                level.sendParticles(viewer, i % 3 == 0 ? brown : green, false, false, p.x, p.y, p.z, 2, 0.06, 0.06, 0.06, 0.0);
            }
            level.sendParticles(viewer, ParticleTypes.ITEM_SLIME, false, false, mouth.x, mouth.y, mouth.z, 10, 0.12, 0.1, 0.12, 0.08);
        }
        player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - 4));
        player.getFoodData().setSaturation(0.0F);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, true));
        Ailments.bubble(player, Component.translatable("disabilities.bubble.vomit").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 40);
        Ailments.send(player, new Net.Episode(EpisodeKind.VOMIT, 0));
    }

    // ---------------------------------------------------------------- sleepwalking

    private static int between(RandomSource random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private static boolean safe(ServerPlayer player) {
        return player.onGround() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying()
                && !player.getAbilities().flying && !player.isOnFire() && !player.isSleeping() && player.isAlive();
    }

    private static void tickSleepwalking(ServerPlayer player, State st, long now, boolean episodes) {
        Symptoms s = ModData.symptoms(player);
        ServerLevel level = player.level();
        if (s.sleepwalking(now)) {
            if (player.isInWater() || player.isInLava() || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) {
                // cold water, a horse, a fall: you wake up with a start
                wakeWalker(player, null);
                return;
            }
            if (now % 50 == 0) {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), now % 100 == 0 ? ModSounds.MUMBLE : ModSounds.SNORE,
                        SoundSource.PLAYERS, 0.9F, 0.9F + player.getRandom().nextFloat() * 0.2F);
            }
            player.setSprinting(false);
            if (player.isUsingItem()) {
                player.stopUsingItem();
            }
            return;
        }
        if (s.walkUntil() != 0) {
            // it ended on its own
            set(player, s.withWalk(0));
            Status status = ModData.status(player);
            Ailments.setStatus(player, status.withConfused(now + 60));
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("disabilities.msg.woke_where").withStyle(ChatFormatting.BLUE));
            Body.refresh(player);
            return;
        }
        if (!episodes || ModData.asleep(player) || s.fainted(now) || now % 20 != 0) {
            return;
        }
        if (st.nextWalk == 0) {
            int wait = between(player.getRandom(), WALK_MIN, WALK_MAX);
            st.nextWalk = now + (level.isDarkOutside() ? wait * 2 / 3 : wait);
        }
        if (now >= st.nextWalk) {
            if (safe(player) && Ailments.mayStart(player, now)) {
                sleepwalk(player, between(player.getRandom(), WALK_SHORTEST, WALK_LONGEST));
                st.nextWalk = 0;
            } else {
                st.nextWalk = now + 60;
            }
        }
    }

    public static void sleepwalk(ServerPlayer player, int ticks) {
        long now = player.level().getGameTime();
        set(player, ModData.symptoms(player).withWalk(now + ticks));
        player.setSprinting(false);
        player.stopUsingItem();
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.YAWN, SoundSource.PLAYERS, 1.0F, 0.9F);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.sleepwalk").withStyle(ChatFormatting.BLUE));
        Body.refresh(player);
    }

    /** A friend's right click, a blow, cold water: the sleepwalker wakes up. */
    public static void wakeWalker(ServerPlayer player, ServerPlayer waker) {
        long now = player.level().getGameTime();
        set(player, ModData.symptoms(player).withWalk(0));
        Ailments.setStatus(player, ModData.status(player).withConfused(now + 50));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.1F);
        if (waker != null) {
            player.sendOverlayMessage(Component.translatable("disabilities.msg.woken_by", waker.getDisplayName()).withStyle(ChatFormatting.BLUE));
            waker.sendOverlayMessage(Component.translatable("disabilities.msg.woke", player.getDisplayName()).withStyle(ChatFormatting.BLUE));
        } else {
            player.sendOverlayMessage(Component.translatable("disabilities.msg.woke_where").withStyle(ChatFormatting.BLUE));
        }
        Body.refresh(player);
    }

    // ---------------------------------------------------------------- every one of them at once (1.3.0)

    /** Conditions that go away while the others stay: their symptoms go with them. */
    static void dropped(ServerPlayer player, long lost, long now) {
        Symptoms s = ModData.symptoms(player);
        if ((lost & Condition.FRAGILE_BONES.bit()) != 0) {
            s = s.withCast(0, 0).withCast(1, 0).withCast(2, 0).withCast(3, 0);
        }
        if ((lost & Condition.DIABETES.bit()) != 0) {
            s = s.withFaint(0).withSugar(Symptoms.NORMAL_SUGAR);
        }
        if ((lost & Condition.SLEEPWALKING.bit()) != 0) {
            s = s.withWalk(0);
        }
        if ((lost & Condition.MIGRAINE.bit()) != 0) {
            s = s.withAura(0).withHeadache(0);
        }
        if ((lost & Condition.CLAUSTROPHOBIA.bit()) != 0) {
            s = s.withPanic(0, 0);
            state(player).panic = 0.0F;
        }
        if ((lost & Condition.MOTION_SICKNESS.bit()) != 0) {
            s = s.withQueasy(0).withVomit(0);
        }
        set(player, s);
    }

    /** Conditions that arrive for their turn: the first episode comes within it. */
    static void gained(ServerPlayer player, long gained, long now, int turn) {
        State st = state(player);
        RandomSource random = player.getRandom();
        if ((gained & Condition.SLEEPWALKING.bit()) != 0) {
            st.nextWalk = now + between(random, turn / 6, turn * 2 / 3);
        }
        if ((gained & Condition.MIGRAINE.bit()) != 0) {
            st.migraineClock = 0;
            st.migraineDue = Math.max(5, between(random, turn / 8, turn / 2) / 20);
        }
    }

    // ---------------------------------------------------------------- helpers

    public static void set(ServerPlayer player, Symptoms symptoms) {
        if (!symptoms.equals(ModData.symptoms(player))) {
            player.setAttached(ModData.SYMPTOMS, symptoms);
        }
    }

    /** Particles around a player that only the others see (in front of your own eyes they turn into huge squares). */
    private static void forOthers(ServerPlayer player, ParticleOptions particle, double y, int count, double spread, double dy, double speed) {
        ServerLevel level = player.level();
        for (ServerPlayer viewer : level.players()) {
            if (viewer != player && viewer.distanceToSqr(player) < 48 * 48) {
                level.sendParticles(viewer, particle, false, false, player.getX(), y, player.getZ(), count, spread, dy, spread, speed);
            }
        }
    }
}
