package com.letale.leprosy;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.data.Leper;
import com.letale.data.ModData;
import com.letale.entity.LeperPiece;
import com.letale.entity.ModEntities;
import com.letale.hazard.Hazards;
import com.letale.illness.Sick;
import com.letale.run.Runs;
import com.letale.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Leprosy, for one player on purpose (given with the leper's bell, or with the command): not contagious.
 * Now and then a piece falls off with a "pop" and bounces away (the ears, the nose, the teeth, the
 * fingers, an eye, an arm, a leg), each with its little nuisance; anybody can pick it up and throw it
 * at the others, and the leper can put it back on (crouch and use it, or a friend uses it on him, or
 * it is thrown at him): it falls off again after a while. The bell on his belt rings when he walks,
 * the villagers run away. At every new attempt he is whole again, and the pieces start falling again.
 */
public final class Leprosy {
    private Leprosy() {
    }

    /** The first piece after this long; then one every {@link #GAP_MIN}-{@link #GAP_MAX}; a piece put back falls again sooner. */
    public static final int FIRST = 2400;
    public static final int GAP_MIN = 3600;
    public static final int GAP_MAX = 6000;
    public static final int REFALL_MIN = 1200;
    public static final int REFALL_MAX = 2400;
    /** Without the fingers, what you hold slips away every this many ticks. */
    public static final int SLIP_MIN = 400;
    public static final int SLIP_MAX = 900;
    /** The bell rings every this many blocks walked (not while sneaking). */
    public static final double BELL_STEP = 1.4;
    /** The villagers within this many blocks run away. */
    public static final double VILLAGERS_FLEE = 10.0;
    /** Without a leg: slower (and no running); without the fingers: slower at digging. */
    public static final double LEG_SPEED = -0.35;
    public static final double FINGERS_DIG = -0.2;
    private static final Identifier LEG_ID = Letale.id("leper_leg");
    private static final Identifier FINGERS_ID = Letale.id("leper_fingers");

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Leprosy::tick);
        // the villagers do not trade with a leper
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (entity instanceof AbstractVillager v && has(player)) {
                if (player instanceof ServerPlayer p) {
                    v.playSound(SoundEvents.VILLAGER_NO, 1.0F, 1.0F);
                    Hazards.warn(p, "letale.leper.no_trade");
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    public static boolean has(Entity e) {
        return e.getAttached(ModData.LEPER) != null;
    }

    public static boolean missing(Entity e, LeperPart part) {
        Leper l = ModData.leper(e);
        return l != null && l.lost(part.bit());
    }

    public static boolean toothless(Entity e) {
        return missing(e, LeperPart.TEETH);
    }

    /** Without the teeth the s and the z whistle out as f. */
    public static String lisp(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(switch (c) {
                case 's', 'z' -> 'f';
                case 'S', 'Z' -> 'F';
                default -> c;
            });
        }
        return b.toString();
    }

    /** Leprosy to {@code p} ({@code by}: who gave it). False if he has it already. */
    public static boolean give(ServerPlayer p, @Nullable Player by) {
        if (has(p)) {
            return false;
        }
        long now = p.level().getGameTime();
        p.setAttached(ModData.LEPER, new Leper(0, now + FIRST, now));
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), ModSounds.LEPER_BELL, SoundSource.PLAYERS, 1.0F, 0.8F);
        Hazards.warn(p, "letale.leper.got");
        Component all = by != null && by != p
                ? Component.translatable("letale.leper.given_all", by.getName(), p.getName())
                : Component.translatable("letale.leper.got_all", p.getName());
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            o.sendSystemMessage(all.copy().withStyle(ChatFormatting.DARK_GREEN));
        }
        Letale.LOG.info("{} has leprosy now", p.getName().getString());
        return true;
    }

    public static void cure(ServerPlayer p) {
        p.removeAttached(ModData.LEPER);
        modifiers(p, 0);
    }

    /** Starting again: whole again, and the pieces start falling again. */
    public static void regrow(ServerPlayer p) {
        Leper l = ModData.leper(p);
        if (l != null) {
            p.setAttached(ModData.LEPER, new Leper(0, p.level().getGameTime() + FIRST, l.since()));
            modifiers(p, 0);
        }
    }

    /** The first piece still on, in the order they fall (null: none left). */
    public static @Nullable LeperPart nextOn(Leper l) {
        for (LeperPart part : LeperPart.values()) {
            if (!l.lost(part.bit())) {
                return part;
            }
        }
        return null;
    }

    /** The next piece falls now (the command). */
    public static boolean fallNow(ServerPlayer p) {
        Leper l = ModData.leper(p);
        LeperPart part = l == null ? null : nextOn(l);
        if (part == null) {
            return false;
        }
        fall(p, l, part);
        return true;
    }

    private static void fall(ServerPlayer p, Leper l, LeperPart part) {
        ServerLevel level = p.level();
        long now = level.getGameTime();
        p.setAttached(ModData.LEPER, l.withLost(l.lost() | part.bit(), now + Mth.nextInt(p.getRandom(), GAP_MIN, GAP_MAX)));
        Vec3 at = where(p, part);
        Vec3 out = Vec3.directionFromRotation(0.0F, p.getYHeadRot()).scale(0.12)
                .add((level.getRandom().nextDouble() - 0.5) * 0.12, 0.22 + level.getRandom().nextDouble() * 0.1, (level.getRandom().nextDouble() - 0.5) * 0.12);
        LeperPiece piece = new LeperPiece(ModEntities.LEPER_PIECE, level);
        piece.setup(part, p, at, out, null);
        level.addFreshEntity(piece);
        level.playSound(null, at.x, at.y, at.z, ModSounds.PIECE_POP, SoundSource.PLAYERS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.3F);
        Fx.send(level, Fx.PIECE_POP, p, null, at, Vec3.ZERO, part.ordinal(), 64.0);
        Fx.to(p, Fx.SHAKE, 0.35F);
        Hazards.warn(p, "letale.leper.fell", Component.translatable(part.key()));
        Component all = Component.translatable("letale.leper.fell_all", p.getName(), Component.translatable(part.key()));
        for (ServerPlayer o : level.players()) {
            if (o != p) {
                o.sendSystemMessage(all.copy().withStyle(ChatFormatting.DARK_GREEN));
            }
        }
        if (part == LeperPart.FINGERS && !p.getMainHandItem().isEmpty()) {
            p.drop(true);
        }
        if (part == LeperPart.ARM) {
            dropOffhand(p);
        }
        modifiers(p, l.lost() | part.bit());
    }

    /** Puts {@code part} back on {@code p} ({@code by}: a friend, or null if he did it himself). */
    public static boolean reattach(ServerPlayer p, LeperPart part, @Nullable ServerPlayer by) {
        Leper l = ModData.leper(p);
        if (l == null || !l.lost(part.bit())) {
            return false;
        }
        long now = p.level().getGameTime();
        long refall = now + Mth.nextInt(p.getRandom(), REFALL_MIN, REFALL_MAX);
        int lost = l.lost() & ~part.bit();
        p.setAttached(ModData.LEPER, l.withLost(lost, Math.min(l.next(), refall)));
        modifiers(p, lost);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.REATTACH, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (by == null) {
            Hazards.relief(p, "letale.leper.back", Component.translatable(part.key()));
        } else {
            Hazards.relief(p, "letale.leper.back_by", by.getName(), Component.translatable(part.key()));
            Hazards.relief(by, "letale.leper.put_back", p.getName(), Component.translatable(part.key()));
        }
        return true;
    }

    /** Where a piece is on the body, in the world. */
    public static Vec3 where(Player p, LeperPart part) {
        Vec3 f = Vec3.directionFromRotation(0.0F, p.getYHeadRot());
        Vec3 r = new Vec3(-f.z, 0.0, f.x);
        Vec3 eyes = p.getEyePosition();
        Vec3 feet = p.position();
        return switch (part) {
            case EAR_L -> eyes.add(r.scale(-0.3));
            case EAR_R -> eyes.add(r.scale(0.3));
            case NOSE -> eyes.add(f.scale(0.32)).add(0, -0.08, 0);
            case EYE -> eyes.add(f.scale(0.3)).add(r.scale(-0.1));
            case TEETH -> eyes.add(f.scale(0.3)).add(0, -0.2, 0);
            case FINGERS -> feet.add(0, 0.7, 0).add(r.scale(0.36)).add(f.scale(0.1));
            case ARM -> feet.add(0, 1.2, 0).add(r.scale(-0.37));
            case LEG -> feet.add(0, 0.45, 0).add(r.scale(-0.12));
        };
    }

    private static void dropOffhand(ServerPlayer p) {
        ItemStack off = p.getOffhandItem();
        if (!off.isEmpty()) {
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.drop(off, true, net.minecraft.util.Prediction.SERVER_ONLY);
            Hazards.warn(p, "letale.leper.no_arm");
        }
    }

    /** The modifiers of the pieces that are missing (a leg, the fingers). */
    private static void modifiers(ServerPlayer p, int lost) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance dig = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed != null) {
            speed.removeModifier(LEG_ID);
            if ((lost & LeperPart.LEG.bit()) != 0) {
                speed.addTransientModifier(new AttributeModifier(LEG_ID, LEG_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (dig != null) {
            dig.removeModifier(FINGERS_ID);
            if ((lost & LeperPart.FINGERS.bit()) != 0) {
                dig.addTransientModifier(new AttributeModifier(FINGERS_ID, FINGERS_DIG, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static void tick(MinecraftServer server) {
        boolean second = server.getTickCount() % 20 == 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Leper l = ModData.leper(p);
            if (l == null || !p.isAlive() || p.isSpectator()) {
                continue;
            }
            ServerLevel level = p.level();
            long now = level.getGameTime();
            Sick.State st = Sick.of(p);
            // the bell on the belt (the way from the last tick: a teleport does not count)
            double step = Math.sqrt(Mth.square(p.getX() - st.lastX) + Mth.square(p.getZ() - st.lastZ));
            st.lastX = p.getX();
            st.lastZ = p.getZ();
            if (p.onGround() && !p.isShiftKeyDown() && !p.isPassenger() && step < 2.0) {
                st.walked += step;
                if (st.walked >= BELL_STEP) {
                    st.walked = 0.0;
                    level.playSound(null, p.getX(), p.getY() + 0.9, p.getZ(), ModSounds.LEPER_BELL, SoundSource.PLAYERS, 0.45F,
                            0.95F + level.getRandom().nextFloat() * 0.15F);
                    if (com.letale.Letale.DEBUG) {
                        com.letale.Letale.LOG.info("[leper] the bell rings for {}", p.getGameProfile().name());
                    }
                }
            }
            if (!second) {
                continue;
            }
            if (Runs.safe(p) || p.isCreative()) {
                continue;
            }
            if (now >= l.next()) {
                LeperPart part = nextOn(l);
                if (part != null) {
                    fall(p, l, part);
                    l = ModData.leper(p);
                } else {
                    p.setAttached(ModData.LEPER, l.withLost(l.lost(), now + GAP_MIN));
                }
            }
            if (l == null) {
                continue;
            }
            if (l.lost(LeperPart.FINGERS.bit())) {
                if (st.nextSlip == 0L) {
                    st.nextSlip = now + Mth.nextInt(p.getRandom(), SLIP_MIN, SLIP_MAX);
                } else if (now >= st.nextSlip) {
                    st.nextSlip = now + Mth.nextInt(p.getRandom(), SLIP_MIN, SLIP_MAX);
                    if (!p.getMainHandItem().isEmpty()) {
                        p.drop(true);
                        Hazards.warn(p, "letale.leper.slip");
                    }
                }
            }
            if (l.lost(LeperPart.ARM.bit())) {
                dropOffhand(p);
            }
            if (l.lost(LeperPart.LEG.bit()) && p.isSprinting()) {
                p.setSprinting(false);
            }
            modifiersIfMissing(p, l.lost());
            // the villagers run away from him
            for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(p.blockPosition()).inflate(VILLAGERS_FLEE), Entity::isAlive)) {
                Vec3 away = v.position().subtract(p.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                Vec3 to = v.position().add(away.scale(8.0));
                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 0.75F, 1));
            }
        }
    }

    /** After a restart the transient modifiers are gone: put them back. */
    private static void modifiersIfMissing(ServerPlayer p, int lost) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean leg = (lost & LeperPart.LEG.bit()) != 0;
        if (speed != null && leg != speed.hasModifier(LEG_ID)) {
            modifiers(p, lost);
        }
    }

    /** All the pieces lying around go (starting again). */
    public static void clearPieces(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            List<LeperPiece> pieces = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof LeperPiece piece) {
                    pieces.add(piece);
                }
            }
            pieces.forEach(Entity::discard);
        }
    }
}
