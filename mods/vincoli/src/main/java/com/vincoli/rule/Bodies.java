package com.vincoli.rule;

import com.vincoli.ModSounds;
import com.vincoli.Vincoli;
import com.vincoli.config.Settings;
import com.vincoli.data.ModData;
import com.vincoli.net.Fx;
import com.vincoli.vincolo.Vincolo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The constraints that are in the body and not in the hands: size, legs, clothes. Everything is worked out again at every tick. */
public final class Bodies {
    private Bodies() {
    }

    private static final EquipmentSlot[] CLOTHES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Growing or shrinking takes about half a second. */
    private static final float GROW = 0.12F;

    private static final class State {
        /** How big he is now (1 = normal), and how big he should be as of the last look around. */
        float size = 1.0F;
        float want = 1.0F;
        long toldAt = -10000L;
        Vec3 last;
        double steps;
        int slime;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                // too big for a place he was taken to: he shrinks, he does not choke
                !(source.is(DamageTypes.IN_WALL) && entity instanceof ServerPlayer p && Rules.has(p, Vincolo.GIGANTE)));
    }

    public static void reset() {
        STATES.clear();
    }

    public static void forget(ServerPlayer p) {
        STATES.remove(p.getUUID());
    }

    public static void tick(MinecraftServer server) {
        Settings s = Settings.get();
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            int mask = Rules.mask(p);
            State st = STATES.computeIfAbsent(p.getUUID(), id -> new State());
            size(p, st, mask, s);
            boolean snail = Vincolo.LUMACA.in(mask);
            boolean tiny = Vincolo.MINUSCOLO.in(mask);
            boolean giant = Vincolo.GIGANTE.in(mask) && st.size > 1.3F;
            modifier(p, Attributes.JUMP_STRENGTH, "cemento", Vincolo.NIENTE_SALTO.in(mask) ? -1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(p, Attributes.MOVEMENT_SPEED, "lumaca", snail ? s.n("lumaca_velocita") - 1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(p, Attributes.MOVEMENT_SPEED, "minuscolo", tiny ? -0.15 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(p, Attributes.ATTACK_DAMAGE, "minuscolo", tiny ? s.n("minuscolo_danno") - 1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(p, Attributes.STEP_HEIGHT, "gigante", giant ? 0.65 : 0.0, AttributeModifier.Operation.ADD_VALUE);
            modifier(p, Attributes.BLOCK_INTERACTION_RANGE, "gigante", giant ? 3.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
            modifier(p, Attributes.ENTITY_INTERACTION_RANGE, "gigante", giant ? 3.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
            modifier(p, Attributes.SAFE_FALL_DISTANCE, "gigante", giant ? 3.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
            if (Vincolo.IN_MUTANDE.in(mask) && p.isAlive()) {
                undress(p);
            }
            if (snail && p.isSprinting()) {
                p.setSprinting(false);
            }
            steps(p, st, mask, giant);
        }
    }

    private static void modifier(ServerPlayer p, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) {
            return;
        }
        var id = Vincoli.id(name);
        AttributeModifier now = a.getModifier(id);
        if (Math.abs(amount) < 1.0E-6) {
            if (now != null) {
                a.removeModifier(id);
            }
        } else if (now == null || now.amount() != amount) {
            a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    // ------------------------------------------------------------------ size

    private static void size(ServerPlayer p, State st, int mask, Settings s) {
        float full = Vincolo.GIGANTE.in(mask) ? s.f("gigante_misura") : Vincolo.MINUSCOLO.in(mask) ? s.f("minuscolo_misura") : 1.0F;
        if (full <= 1.0F || !p.isAlive()) {
            // smaller, or back to normal (from tiny he may have crept into a hole: he waits until he is out of it)
            st.want = full >= 1.0F && st.size < 1.0F && !fits(p, 1.0F) ? st.size : full;
        } else if (p.tickCount % 5 == 0) {
            boolean big = st.size > 1.05F;
            boolean room = fits(p, big ? st.size : full);
            if (!room && (big || st.want > 1.0F)) {
                st.want = 1.0F;
                tooBig(p, st);
            } else if (room && !big) {
                st.want = full;
            } else if (!room) {
                tooBig(p, st);
            } else if (st.want != 1.0F) {
                st.want = full;
            }
        }
        if (st.size != st.want) {
            // out of a wall at once, otherwise little by little
            st.size = st.want < st.size && st.size > 1.0F && !fits(p, st.size) ? st.want : st.size + Mth.clamp(st.want - st.size, -GROW, GROW);
        }
        modifier(p, Attributes.SCALE, "misura", st.size - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static boolean fits(ServerPlayer p, float size) {
        double w = 0.3 * size - 0.02;
        return p.isPassenger() || p.level().noBlockCollision(p, new AABB(p.getX() - w, p.getY() + 0.02, p.getZ() - w, p.getX() + w, p.getY() + 1.8 * size - 0.02, p.getZ() + w));
    }

    private static void tooBig(ServerPlayer p, State st) {
        long now = p.level().getGameTime();
        if (now - st.toldAt > 300 || now < st.toldAt) {
            st.toldAt = now;
            Fx.to(p, Fx.NO_ROOM, 0, 0, "");
        }
    }

    // ------------------------------------------------------------------ clothes

    private static void undress(ServerPlayer p) {
        int n = 0;
        for (EquipmentSlot slot : CLOTHES) {
            ItemStack worn = p.getItemBySlot(slot);
            if (!worn.isEmpty()) {
                p.setItemSlot(slot, ItemStack.EMPTY);
                p.getInventory().placeItemBackInInventory(worn, Prediction.SERVER_ONLY);
                n++;
            }
        }
        if (n > 0) {
            sound(p, ModSounds.UNDIES, 1.0F, 1.0F);
            Fx.to(p, Fx.UNDRESSED, n, 0, "");
        }
    }

    // ------------------------------------------------------------------ steps

    private static void steps(ServerPlayer p, State st, int mask, boolean giant) {
        Vec3 here = p.position();
        double walked = st.last == null ? 0.0 : here.subtract(st.last).horizontalDistance();
        st.last = here;
        if (walked > 3.0 || !p.onGround() || p.isPassenger() || p.isInWater()) {
            return;
        }
        if (Vincolo.LUMACA.in(mask) && walked > 0.02 && ++st.slime >= 14) {
            st.slime = 0;
            sound(p, ModSounds.SNAIL, 0.55F, 0.9F + p.getRandom().nextFloat() * 0.2F);
        }
        boolean concrete = Vincolo.NIENTE_SALTO.in(mask);
        if (!giant && !concrete) {
            return;
        }
        st.steps += walked;
        if (st.steps < (giant ? 2.8 : 1.5)) {
            return;
        }
        st.steps = 0.0;
        sound(p, ModSounds.CONCRETE, giant ? 1.1F : 0.6F, giant ? 0.75F : 1.0F);
        BlockState under = p.level().getBlockState(p.getOnPos());
        if (!under.isAir()) {
            double wide = giant ? 0.7 : 0.25;
            p.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), p.getX(), p.getY() + 0.05, p.getZ(), giant ? 26 : 6, wide, 0.05, wide, 0.1);
        }
    }

    public static void sound(ServerPlayer at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + 0.9, at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** How big he is now (for the tests and the ropes). */
    public static float size(ServerPlayer p) {
        State st = STATES.get(p.getUUID());
        return st == null ? 1.0F : st.size;
    }

    /** He is what {@code mask} says from now on: the first sounds. */
    public static void become(ServerPlayer p, int mask) {
        int before = ModData.mask(p);
        if (before == mask) {
            return;
        }
        ModData.setMask(p, mask);
        int fresh = mask & ~before;
        if (Vincolo.CONTROLLI_INVERTITI.in(fresh)) {
            sound(p, ModSounds.INVERTED, 0.8F, 1.0F);
        }
        if ((fresh & (Vincolo.MANI_LEGATE.bit() | Vincolo.LEGATI.bit())) != 0) {
            sound(p, ModSounds.ROPE, 0.9F, 1.0F);
        }
        if (Vincolo.NIENTE_SALTO.in(fresh)) {
            sound(p, ModSounds.CONCRETE, 0.9F, 0.85F);
        }
    }
}
