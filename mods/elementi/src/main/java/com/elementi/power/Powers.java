package com.elementi.power;

import com.elementi.ModDamage;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.data.Gauge;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.element.Power;
import com.elementi.entity.FireballEntity;
import com.elementi.entity.GasCloud;
import com.elementi.entity.WaveEntity;
import com.elementi.game.MatchData;
import com.elementi.game.Member;
import com.elementi.net.Fx;
import com.elementi.rule.Bodies;
import com.elementi.rule.DragonFart;
import com.elementi.rule.Exclusives;
import com.elementi.rule.Rules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The twelve powers. The key arrives here; the server decides everything. */
public final class Powers {
    private Powers() {
    }

    /** Earth's pillars that are still growing. */
    private static final class Pillar {
        ServerLevel level;
        BlockPos base;
        int wide;
        int height;
        int done;
        int ticks;
        long until;
        double floor;
    }

    private static final List<Pillar> PILLARS = new ArrayList<>();
    /** Friends are safe from the fall after they were thrown: how long. */
    private static final int SAFE = 200;
    private static final double GUST_RANGE = 16.0;

    public static void init() {
        TempBlocks.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PILLARS.removeIf(Powers::grow);
        });
    }

    public static void reset() {
        PILLARS.clear();
    }

    /** Both powers ready, at once (thunder struck by lightning). */
    public static void ready(ServerPlayer p) {
        ModData.set(p, new Gauge(0L, 1, 0L, 1, ModData.gauge(p).bar()));
    }

    public static void use(ServerPlayer p, boolean second) {
        Element e = Rules.active(p);
        if (e == null || !p.isAlive() || p.isSpectator() || p.isSleeping()) {
            return;
        }
        Power power = Power.of(e, second);
        int cooldown = Settings.get().cooldown(power);
        if (cooldown < 0) {
            return;
        }
        long now = p.level().getGameTime();
        Gauge g = ModData.gauge(p);
        // a time far in the future comes from another world
        if (now < g.ready(second) && g.ready(second) - now <= g.total(second)) {
            return;
        }
        if (!cast(p, power)) {
            return;
        }
        ModData.set(p, ModData.gauge(p).used(second, now + cooldown, cooldown));
        p.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        MatchData d = MatchData.get(p.level().getServer());
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.powers++;
            d.changed();
        }
    }

    private static boolean cast(ServerPlayer p, Power power) {
        ServerLevel level = p.level();
        return switch (power) {
            case FIREBALL -> fireball(level, p);
            case SMELT -> smelt(level, p);
            case WAVE -> wave(level, p);
            case SPRING -> spring(level, p);
            case WALL -> wall(level, p);
            case PILLAR -> pillar(level, p);
            case GUST -> gust(level, p);
            case BURST -> burst(level, p);
            case BOLT -> bolt(level, p);
            case DASH -> dash(level, p);
            case ROCKET -> rocket(level, p);
            case SILENT -> silent(level, p);
        };
    }

    private static boolean no(ServerPlayer p, int why) {
        Fx.to(p, Fx.NO, why, 0, "");
        return false;
    }

    /** Is he one of the players of the match? The powers do not hurt him, they only make fun of him. */
    private static boolean friend(ServerLevel level, Entity e) {
        return e instanceof ServerPlayer q && MatchData.get(level.getServer()).member(q.getUUID()) != null;
    }

    private static Vec3 chest(Entity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.6, 0.0);
    }

    /** What he is looking at within {@code range}: the first creature near the line of sight (a little wide), before the first block. */
    private static @Nullable LivingEntity aimed(ServerLevel level, ServerPlayer p, double range, double wide) {
        Vec3 from = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        BlockHitResult wall = level.clip(new ClipContext(from, from.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double far = wall.getType() == HitResult.Type.MISS ? range : wall.getLocation().distanceTo(from) + 0.4;
        LivingEntity best = null;
        double bestAt = far;
        AABB sweep = p.getBoundingBox().expandTowards(look.scale(range)).inflate(2.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sweep, x -> x != p && x.isAlive() && !x.isSpectator() && x.isPickable())) {
            Optional<Vec3> at = e.getBoundingBox().inflate(wide).clip(from, from.add(look.scale(far)));
            double d = e.getBoundingBox().inflate(wide).contains(from) ? 0.0 : at.map(v -> v.distanceTo(from)).orElse(Double.MAX_VALUE);
            if (d < bestAt) {
                bestAt = d;
                best = e;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ fire

    private static boolean fireball(ServerLevel level, ServerPlayer p) {
        level.addFreshEntity(new FireballEntity(level, p));
        Bodies.sound(p, ModSounds.FIREBALL, 1.2F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        return true;
    }

    /** Cooks or melts what he has in his hand; with empty hands, what lies on the ground in front of him. */
    private static boolean smelt(ServerLevel level, ServerPlayer p) {
        int most = Math.max(1, (int) Settings.get().n("cuoce_pezzi"));
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = p.getItemInHand(hand);
            ItemStack out = cooked(level, p, stack, most);
            if (out != null) {
                int n = Math.min(most, stack.getCount());
                stack.shrink(n);
                if (stack.isEmpty()) {
                    p.setItemInHand(hand, out);
                } else {
                    p.getInventory().placeItemBackInInventory(out, Prediction.SERVER_ONLY);
                }
                sizzle(level, p, p.position());
                return true;
            }
        }
        Vec3 front = p.position().add(Vec3.directionFromRotation(0.0F, p.getYRot()).scale(1.5));
        boolean any = false;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(front, front).inflate(2.2, 1.6, 2.2), ItemEntity::isAlive)) {
            ItemStack stack = item.getItem();
            ItemStack out = cooked(level, p, stack, most);
            if (out == null) {
                continue;
            }
            int n = Math.min(most, stack.getCount());
            ItemStack rest = stack.copyWithCount(stack.getCount() - n);
            if (rest.isEmpty()) {
                item.setItem(out);
            } else {
                item.setItem(rest);
                level.addFreshEntity(new ItemEntity(level, item.getX(), item.getY() + 0.2, item.getZ(), out));
            }
            sizzle(level, p, item.position());
            any = true;
        }
        return any || no(p, Fx.NOT_COOKABLE);
    }

    private static @Nullable ItemStack cooked(ServerLevel level, ServerPlayer p, ItemStack stack, int most) {
        if (stack.isEmpty()) {
            return null;
        }
        SingleRecipeInput input = new SingleRecipeInput(stack.copyWithCount(1));
        Optional<RecipeHolder<SmeltingRecipe>> recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
        if (recipe.isEmpty()) {
            return null;
        }
        ItemStack one = recipe.get().value().assemble(input);
        if (one.isEmpty()) {
            return null;
        }
        int n = Math.min(most, stack.getCount());
        ItemStack out = one.copyWithCount(Math.min(one.getMaxStackSize(), one.getCount() * n));
        float xp = recipe.get().value().experience() * n;
        int orbs = Mth.floor(xp) + (level.getRandom().nextFloat() < xp - Mth.floor(xp) ? 1 : 0);
        if (orbs > 0) {
            ExperienceOrb.award(level, p.position().add(0, 0.5, 0), orbs);
        }
        return out;
    }

    private static void sizzle(ServerLevel level, ServerPlayer p, Vec3 at) {
        level.playSound(null, at.x, at.y + 0.8, at.z, ModSounds.COOK, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.show(level, Fx.COOKED, p, at, at, 1.0);
    }

    // ------------------------------------------------------------------ water

    private static boolean wave(ServerLevel level, ServerPlayer p) {
        WaveEntity.cast(level, p);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.WAVE, SoundSource.PLAYERS, 1.6F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        return true;
    }

    /** On a friend: he is washed and healed. On a block: a spring. In the Nether, or at nothing: a shower for himself. */
    private static boolean spring(ServerLevel level, ServerPlayer p) {
        LivingEntity who = aimed(level, p, 6.0, 0.4);
        if (who instanceof ServerPlayer q && friend(level, q)) {
            q.clearFire();
            q.heal(6.0F);
            q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1, false, false, true));
            if (ModData.element(q) == Element.FUOCO) {
                Bodies.soak(q, 40);
                Fx.to(q, Fx.FRIEND, Element.ACQUA.ordinal(), 0, p.getGameProfile().name());
            }
            level.sendParticles(ParticleTypes.HEART, q.getX(), q.getY() + 2.0, q.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
            Fx.on(level, Fx.SHOWER, q, 1.0);
            Bodies.sound(q, ModSounds.WATER_HEAL, 1.1F, 1.0F);
            return true;
        }
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(5.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
        boolean lava = hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.LAVA);
        if (lava && Water.quench(level, hit.getBlockPos())) {
            Exclusives.done(p, Exclusive.WATER);
            level.playSound(null, hit.getBlockPos(), ModSounds.STEAM, SoundSource.BLOCKS, 1.0F, 0.9F);
            return true;
        }
        if (hit.getType() != HitResult.Type.BLOCK || level.dimension() == Level.NETHER) {
            Bodies.shower(p);
            p.clearFire();
            Fx.on(level, Fx.SHOWER, p, 1.0);
            Bodies.sound(p, ModSounds.SPRING, 1.0F, 1.0F);
            return true;
        }
        BlockPos at = level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        BlockState there = level.getBlockState(at);
        if (!there.canBeReplaced() || !level.mayInteract(p, at) || there.is(Blocks.WATER) && there.getFluidState().isSource()) {
            return no(p, Fx.NO_ROOM);
        }
        if (!there.isAir() && !there.is(Blocks.WATER)) {
            level.destroyBlock(at, true, p);
        }
        level.setBlock(at, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        level.sendParticles(ParticleTypes.SPLASH, at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, 30, 0.3, 0.2, 0.3, 0.2);
        level.playSound(null, at, ModSounds.SPRING, SoundSource.PLAYERS, 1.0F, 1.0F);
        Exclusives.done(p, Exclusive.WATER);
        return true;
    }

    // ------------------------------------------------------------------ earth

    /** A wall five wide and three high, two blocks and a half ahead, that comes up a row at a time. */
    private static boolean wall(ServerLevel level, ServerPlayer p) {
        Direction ahead = p.getDirection();
        Direction side = ahead.getClockWise();
        long until = level.getGameTime() + Settings.get().ticks("muro_secondi");
        BlockPos middle = p.blockPosition().relative(ahead, 3);
        int placed = 0;
        for (int i = -2; i <= 2; i++) {
            BlockPos column = middle.relative(side, i);
            // the ground of this column, up to two blocks higher or three lower than his feet
            BlockPos foot = null;
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos q = column.above(dy);
                if (TempBlocks.free(level, q) && !TempBlocks.free(level, q.below())) {
                    foot = q;
                    break;
                }
            }
            if (foot == null) {
                continue;
            }
            int high = Math.abs(i) == 2 ? 2 + level.getRandom().nextInt(2) : 3;
            for (int h = 0; h < high; h++) {
                BlockPos q = foot.above(h);
                if (!TempBlocks.free(level, q)) {
                    break;
                }
                // it crumbles from the top, one here and one there
                TempBlocks.raise(level, q, TempBlocks.earth(level), h * 3 + Math.abs(i), until - h * 8L + level.getRandom().nextInt(6));
                placed++;
            }
        }
        if (placed == 0) {
            return no(p, Fx.NO_ROOM);
        }
        level.playSound(null, middle, ModSounds.WALL, SoundSource.PLAYERS, 1.3F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        Fx.show(level, Fx.EARTH, p, Vec3.atBottomCenterOf(middle), Vec3.atBottomCenterOf(middle), 2.5);
        return true;
    }

    /** A pillar under his feet (and under whoever is next to him) that lifts him six blocks. */
    private static boolean pillar(ServerLevel level, ServerPlayer p) {
        if (!p.onGround() && !p.isInWater()) {
            return no(p, Fx.NOWHERE);
        }
        BlockPos feet = p.blockPosition();
        boolean company = !level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(1.2, 0.8, 1.2), q -> q != p && q.isAlive() && !q.isSpectator()).isEmpty();
        int wide = company ? 1 : 0;
        int height = Math.max(1, (int) Settings.get().n("pilastro_altezza"));
        // not against the ceiling
        for (int h = 1; h <= height + 1; h++) {
            for (BlockPos q : BlockPos.betweenClosed(feet.offset(-wide, h, -wide), feet.offset(wide, h, wide))) {
                if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) {
                    height = Math.min(height, h - 2);
                }
            }
        }
        if (height < 1) {
            return no(p, Fx.NO_ROOM);
        }
        double up = 0.0;
        // the push that takes him a little higher than the top of the pillar
        while (rise(up) < height + 0.7) {
            up += 0.02;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(feet).inflate(wide + 0.1, 0.6, wide + 0.1), x -> x.isAlive() && !x.isSpectator())) {
            e.setDeltaMovement(0.0, up, 0.0);
            Bodies.sync(e);
            Bodies.safe(e, SAFE);
        }
        Pillar pillar = new Pillar();
        pillar.level = level;
        pillar.base = feet;
        pillar.wide = wide;
        pillar.height = height;
        pillar.floor = p.getY();
        pillar.until = level.getGameTime() + Settings.get().ticks("pilastro_secondi");
        PILLARS.add(pillar);
        Bodies.sound(p, ModSounds.PILLAR, 1.3F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        Fx.show(level, Fx.EARTH, p, p.position(), p.position(), 1.2 + wide);
        return true;
    }

    /** How high a jump of {@code v} goes. */
    private static double rise(double v) {
        double y = 0.0;
        for (int i = 0; i < 60 && v > 0.0; i++) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    /** The pillar follows who is on it, a row at a time. */
    private static boolean grow(Pillar q) {
        if (++q.ticks > 40 || q.done >= q.height) {
            return true;
        }
        double low = Double.MAX_VALUE;
        AABB column = new AABB(q.base).inflate(q.wide).expandTowards(0, q.height + 3, 0);
        for (LivingEntity e : q.level.getEntitiesOfClass(LivingEntity.class, column.deflate(0.02), LivingEntity::isAlive)) {
            low = Math.min(low, e.getY());
            if (e.isInWater() && e.getY() < q.floor + q.height) {
                // the water would stop him half way: he is pushed all the way up
                e.setDeltaMovement(e.getDeltaMovement().x * 0.5, 0.62, e.getDeltaMovement().z * 0.5);
                Bodies.sync(e);
            }
        }
        if (low == Double.MAX_VALUE) {
            // nobody on it any more: it grows by itself
            low = q.floor + q.ticks * 0.6;
        }
        while (q.done < q.height && q.base.getY() + q.done + 1 <= low + 0.02) {
            for (int dx = -q.wide; dx <= q.wide; dx++) {
                for (int dz = -q.wide; dz <= q.wide; dz++) {
                    BlockPos at = q.base.offset(dx, q.done, dz);
                    if (TempBlocks.free(q.level, at)) {
                        // it goes down a block every five ticks, so whoever is still there comes down with it
                        TempBlocks.raise(q.level, at, TempBlocks.earth(q.level), 0, q.until - q.done * 5L);
                    }
                }
            }
            q.done++;
        }
        return false;
    }

    // ------------------------------------------------------------------ air

    /** Whoever he looks at goes up; if there is nobody, he does. */
    private static boolean gust(ServerLevel level, ServerPlayer p) {
        double push = Settings.get().n("raffica_spinta");
        LivingEntity who = aimed(level, p, GUST_RANGE, 0.5);
        Vec3 flat = Vec3.directionFromRotation(0.0F, p.getYRot());
        if (who == null) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(flat.x * 0.75 + v.x * 0.4, push * 1.1, flat.z * 0.75 + v.z * 0.4);
            Bodies.sync(p);
            Bodies.safe(p, SAFE);
            Fx.show(level, Fx.GUST, p, p.position(), p.position().add(0, 3.0, 0), 1.0);
        } else {
            boolean friend = friend(level, who);
            double resist = 1.0 - Math.min(0.9, who.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
            if (!friend) {
                ModDamage.hurt(level, who, ModDamage.source(level, ModDamage.GUST, p), 2.0F);
            } else {
                Bodies.safe(who, SAFE);
                Fx.to((ServerPlayer) who, Fx.FRIEND, Element.ARIA.ordinal(), 0, p.getGameProfile().name());
            }
            who.setDeltaMovement(flat.x * 0.3 * resist, push * resist, flat.z * 0.3 * resist);
            Bodies.sync(who);
            Fx.show(level, Fx.GUST, p, chest(p), chest(who), 1.0);
        }
        Bodies.sound(p, ModSounds.GUST, 1.2F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        return true;
    }

    /** A ring of wind: monsters, arrows and stinks away from him. */
    private static boolean burst(ServerLevel level, ServerPlayer p) {
        double r = Settings.get().n("scoppio_raggio");
        Vec3 c = chest(p);
        for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(r), x -> x.isAlive() && !x.isSpectator())) {
            Vec3 away = chest(e).subtract(c);
            double far = away.length();
            if (far > r + 0.5) {
                continue;
            }
            Vec3 dir = far < 0.05 ? new Vec3(0, 1, 0) : away.normalize();
            double force = 1.0 - 0.55 * far / r;
            if (e instanceof AreaEffectCloud) {
                e.discard();
            } else if (e instanceof GasCloud gas) {
                gas.setDeltaMovement(dir.x * 0.75, 0.0, dir.z * 0.75);
            } else if (e instanceof FireballEntity ball) {
                ball.setDeltaMovement(p.getLookAngle().scale(FireballEntity.SPEED * 1.2));
                ball.turn(p);
            } else if (e instanceof Projectile shot && !(e instanceof net.minecraft.world.entity.projectile.FishingHook)) {
                if (shot.getOwner() != p) {
                    double speed = Math.max(0.8, shot.getDeltaMovement().length());
                    shot.setDeltaMovement(dir.scale(speed));
                    shot.setOwner(p);
                    Bodies.sync(shot);
                }
            } else if (e instanceof LivingEntity living) {
                boolean friend = friend(level, living);
                double resist = 1.0 - Math.min(0.9, living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                if (!friend) {
                    ModDamage.hurt(level, living, ModDamage.source(level, ModDamage.GUST, p), 2.0F);
                } else {
                    Bodies.safe(living, SAFE);
                }
                double k = (friend ? 0.8 : 1.7) * force * resist;
                living.setDeltaMovement(dir.x * k, 0.35 + 0.35 * force * resist, dir.z * k);
                Bodies.sync(living);
            } else if (e instanceof ItemEntity) {
                e.setDeltaMovement(dir.x * 0.5, 0.3, dir.z * 0.5);
            }
        }
        Fx.on(level, Fx.RING, p, r);
        Bodies.sound(p, ModSounds.BURST, 1.4F, 1.0F);
        return true;
    }

    // ------------------------------------------------------------------ thunder

    /** A bolt where he looks, that jumps on to the next ones; in the water everybody feels it. */
    private static boolean bolt(ServerLevel level, ServerPlayer p) {
        Settings s = Settings.get();
        double range = s.n("saetta_portata");
        LivingEntity first = aimed(level, p, range, 0.45);
        Vec3 eye = p.getEyePosition();
        Vec3 hand = eye.add(Vec3.directionFromRotation(0.0F, p.getYRot() + 90.0F).scale(0.35)).add(0, -0.45, 0).add(p.getLookAngle().scale(0.5));
        BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 end = first != null ? chest(first) : wall.getLocation();
        Fx.show(level, Fx.ARC, p, hand, end, 1.0);
        Bodies.sound(p, ModSounds.BOLT, 1.5F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        for (GasCloud gas : level.getEntitiesOfClass(GasCloud.class, new AABB(eye, end).inflate(4.0))) {
            Vec3 c = gas.centre();
            double t = Math.clamp(c.subtract(eye).dot(end.subtract(eye)) / Math.max(1.0E-3, end.subtract(eye).lengthSqr()), 0.0, 1.0);
            if (gas.inside(eye.add(end.subtract(eye).scale(t)))) {
                gas.explode(p);
            }
        }
        Set<Integer> done = new HashSet<>();
        done.add(p.getId());
        float damage = s.f("saetta_danno");
        boolean wet = first != null ? first.isInWater() : level.getFluidState(wall.getBlockPos()).is(FluidTags.WATER);
        if (first != null) {
            done.add(first.getId());
            zap(level, p, first, damage);
            LivingEntity from = first;
            for (int i = 0; i < (int) s.n("saetta_salti"); i++) {
                Vec3 at = chest(from);
                LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(7.0),
                                x -> x.isAlive() && !x.isSpectator() && !done.contains(x.getId()) && !friend(level, x) && x.isPickable())
                        .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(at))).orElse(null);
                if (next == null) {
                    break;
                }
                done.add(next.getId());
                Fx.show(level, Fx.ARC, null, at, chest(next), 0.6);
                zap(level, p, next, damage * 0.6F);
                from = next;
            }
        }
        if (wet) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(end, end).inflate(8.0), x -> x.isAlive() && !x.isSpectator() && x.isInWater() && !done.contains(x.getId()))) {
                Fx.show(level, Fx.ARC, null, end, chest(e), 0.6);
                zap(level, p, e, damage * 0.6F);
            }
        }
        return true;
    }

    private static void zap(ServerLevel level, ServerPlayer by, LivingEntity e, float damage) {
        boolean friend = friend(level, e);
        ModDamage.hurt(level, e, ModDamage.source(level, ModDamage.BOLT, by), friend ? 1.0F : damage);
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, friend ? 12 : 25, 4, false, false, true));
        Fx.on(level, Fx.SHOCK, e, 1.0);
        if (e instanceof ServerPlayer q) {
            Fx.to(q, Fx.FRIEND, Element.FULMINE.ordinal(), 0, by.getGameProfile().name());
        }
    }

    /** Ten blocks in a flash, through whoever is in the way (not through walls). */
    private static boolean dash(ServerLevel level, ServerPlayer p) {
        double most = Settings.get().n("scatto_blocchi");
        Vec3 look = p.getLookAngle();
        Vec3 dir = new Vec3(look.x, Math.clamp(look.y, -0.6, 0.6), look.z).normalize();
        Vec3 from = p.position();
        AABB box = p.getBoundingBox().deflate(0.02);
        Vec3 to = null;
        double lift = 0.0;
        for (double d = 0.25; d <= most; d += 0.25) {
            Vec3 step = dir.scale(d).add(0, lift, 0);
            if (!level.noCollision(p, box.move(step))) {
                // over a step or a slope, not through a wall
                if (level.noCollision(p, box.move(step.add(0, 0.55, 0)))) {
                    lift += 0.55;
                } else if (level.noCollision(p, box.move(step.add(0, 1.05, 0)))) {
                    lift += 1.05;
                } else {
                    break;
                }
                step = dir.scale(d).add(0, lift, 0);
            }
            to = from.add(step);
        }
        if (to == null || to.distanceTo(from) < 1.0) {
            return no(p, Fx.NO_ROOM);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.2, 2.0, 1.2), x -> x != p && x.isAlive() && !x.isSpectator())) {
            Vec3 a = chest(e);
            Vec3 line = to.subtract(from);
            double t = Math.clamp(a.subtract(from.add(0, 1, 0)).dot(line) / line.lengthSqr(), 0.0, 1.0);
            if (from.add(0, 1, 0).add(line.scale(t)).distanceTo(a) < 1.4) {
                zap(level, p, e, Settings.get().f("saetta_danno") * 0.6F);
            }
        }
        Bodies.sound(p, ModSounds.DASH, 1.2F, 1.0F);
        Fx.show(level, Fx.DASH, p, from.add(0, 0.9, 0), to.add(0, 0.9, 0), 1.0);
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(dir.x * 0.35, Math.max(0.1, dir.y * 0.4), dir.z * 0.35);
        Bodies.sync(p);
        p.resetFallDistance();
        return true;
    }

    // ------------------------------------------------------------------ gas

    /** Off he goes, and the cloud stays there. */
    private static boolean rocket(ServerLevel level, ServerPlayer p) {
        Settings s = Settings.get();
        Vec3 flat = Vec3.directionFromRotation(0.0F, p.getYRot());
        GasCloud.make(level, p, p.position(), s.n("nube_raggio"), s.ticks("nube_secondi"), Vec3.ZERO);
        p.setDeltaMovement(flat.x * 0.45, s.n("razzo_spinta"), flat.z * 0.45);
        Bodies.sync(p);
        Bodies.safe(p, SAFE);
        Bodies.relief(p);
        level.playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), ModSounds.ROCKET, SoundSource.PLAYERS, 2.0F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        Fx.on(level, Fx.FART, p, 1.6);
        DragonFart.smelled(p);
        return true;
    }

    /** Nobody hears it; it crawls away in front of him. */
    private static boolean silent(ServerLevel level, ServerPlayer p) {
        Settings s = Settings.get();
        Vec3 flat = Vec3.directionFromRotation(0.0F, p.getYRot());
        GasCloud.make(level, p, p.position().add(flat.scale(1.2)), s.n("nube_raggio") * 1.35, s.ticks("loffa_secondi"), flat.scale(0.14));
        Bodies.relief(p);
        level.playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), ModSounds.SILENT, SoundSource.PLAYERS, 0.5F, 1.0F);
        DragonFart.smelled(p);
        return true;
    }
}
