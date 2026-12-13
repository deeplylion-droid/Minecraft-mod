package com.poliziotti.server;

import com.poliziotti.ModSounds;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.Crook;
import com.poliziotti.entity.ModEntities;
import com.poliziotti.entity.PoliceChicken;
import com.poliziotti.entity.PoliceDog;
import com.poliziotti.role.Tier;
import com.poliziotti.util.Fx;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Each cop has one pet: the 1 € cop a police chicken, the 1,000,000 € cop a K9. The pet item calls it (the
 * first time it is born next to you), makes it stay or follow, and sends it after a crook. The whistle calls it too.
 */
public final class Pets {
    private Pets() {
    }

    /** Closer than this the pet is already "here": no teleport. */
    private static final double HERE = 12.0;

    /** The pet of a cop, wherever it is loaded (null: none, gone, or the wrong kind for the cop he is now). */
    public static @Nullable Mob find(ServerPlayer cop) {
        UUID id = ModData.pet(cop).orElse(null);
        if (id == null) {
            return null;
        }
        for (ServerLevel level : cop.level().getServer().getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e instanceof Mob m && m.isAlive()) {
                return m;
            }
        }
        return null;
    }

    private static boolean fits(Mob pet, @Nullable Tier tier) {
        return tier == Tier.RICH ? pet instanceof PoliceDog : pet instanceof PoliceChicken;
    }

    /**
     * Calls the pet to the cop. With {@code spawn} a cop with no pet (or the wrong one, after changing cop) gets
     * a new one. Returns the pet near the cop, or null.
     */
    public static @Nullable Mob call(ServerLevel level, ServerPlayer cop, boolean spawn) {
        Tier tier = ModData.tier(cop);
        if (tier == null) {
            return null;
        }
        Mob pet = find(cop);
        if (pet != null && !fits(pet, tier)) {
            poof(pet);
            pet.discard();
            pet = null;
        }
        if (pet == null) {
            if (!spawn) {
                return null;
            }
            pet = born(level, cop, tier);
            if (pet == null) {
                return null;
            }
            cop.sendOverlayMessage(Component.translatable(tier.rich() ? "poliziotti.msg.pet_born_dog" : "poliziotti.msg.pet_born_chicken"));
            return pet;
        }
        follow(pet);
        if (pet.level() != level || pet.distanceToSqr(cop) > HERE * HERE) {
            Vec3 at = beside(cop);
            poof(pet);
            if (pet.level() != level) {
                pet.teleport(new net.minecraft.world.level.portal.TeleportTransition(level, at, Vec3.ZERO, cop.getYRot(), 0,
                        net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
                pet = find(cop);
                if (pet == null) {
                    return null;
                }
            } else {
                pet.teleportTo(at.x, at.y, at.z);
            }
            poof(pet);
        }
        level.playSound(null, pet.getX(), pet.getY(), pet.getZ(), tier.rich() ? ModSounds.DOG_BARK : chicken(),
                SoundSource.NEUTRAL, 1.2F, 1.0F);
        Fx.say(pet, tier.rich() ? "poliziotti.say.woof" : "poliziotti.say.cluck", 3, 40, Fx.STYLE_SAY);
        return pet;
    }

    private static @Nullable Mob born(ServerLevel level, ServerPlayer cop, Tier tier) {
        Vec3 at = beside(cop);
        Mob pet;
        if (tier.rich()) {
            PoliceDog dog = ModEntities.POLICE_DOG.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (dog == null) {
                return null;
            }
            dog.snapTo(at.x, at.y, at.z, cop.getYRot(), 0);
            dog.setUp(level, cop);
            pet = dog;
        } else {
            PoliceChicken chicken = ModEntities.POLICE_CHICKEN.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (chicken == null) {
                return null;
            }
            chicken.snapTo(at.x, at.y, at.z, cop.getYRot(), 0);
            chicken.setUp(cop);
            pet = chicken;
        }
        level.addFreshEntity(pet);
        cop.setAttached(ModData.PET, pet.getUUID());
        poof(pet);
        level.playSound(null, at.x, at.y, at.z, tier.rich() ? ModSounds.DOG_BARK : chicken(), SoundSource.NEUTRAL, 1.3F, 1.0F);
        return pet;
    }

    private static net.minecraft.sounds.SoundEvent chicken() {
        return SoundEvents.CHICKEN_SOUNDS.get(net.minecraft.world.entity.animal.chicken.ChickenSoundVariants.SoundSet.CLASSIC)
                .adultSounds().ambientSound().value();
    }

    /** A spot a little in front of the cop, on his side. */
    private static Vec3 beside(ServerPlayer cop) {
        Vec3 look = Vec3.directionFromRotation(0, cop.getYRot());
        Vec3 right = new Vec3(-look.z, 0, look.x);
        return cop.position().add(look.scale(1.4)).add(right.scale(0.9));
    }

    private static void follow(Mob pet) {
        if (pet instanceof PoliceDog dog) {
            dog.setOrderedToSit(false);
            dog.setInSittingPose(false);
        } else if (pet instanceof PoliceChicken chicken && chicken.isStaying()) {
            chicken.toggleStay();
        }
    }

    private static void poof(Mob pet) {
        if (pet.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, pet.getX(), pet.getY() + pet.getBbHeight() * 0.5, pet.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        }
    }

    /** Stay here / follow me again. */
    public static void toggleStay(ServerLevel level, ServerPlayer cop) {
        Mob pet = find(cop);
        if (pet == null) {
            call(level, cop, true);
            return;
        }
        boolean staying;
        if (pet instanceof PoliceDog dog) {
            staying = !dog.isOrderedToSit();
            dog.setOrderedToSit(staying);
            dog.setInSittingPose(staying);
            dog.getNavigation().stop();
            dog.setTarget(null);
        } else if (pet instanceof PoliceChicken chicken) {
            staying = chicken.toggleStay();
            chicken.getNavigation().stop();
        } else {
            return;
        }
        cop.sendOverlayMessage(Component.translatable(staying ? "poliziotti.msg.pet_stay" : "poliziotti.msg.pet_follow", pet.getDisplayName()));
        Fx.say(pet, staying ? "poliziotti.say.pet_stay" : "poliziotti.say.pet_follow", 1, 30, Fx.STYLE_SAY);
    }

    /** Go get him! */
    public static void sic(ServerLevel level, ServerPlayer cop, Crook crook) {
        Mob pet = find(cop);
        if (pet == null || pet.level() != level || pet.distanceToSqr(cop) > 40 * 40) {
            pet = call(level, cop, true);
        }
        if (pet == null) {
            return;
        }
        if (crook.isCaught()) {
            cop.sendOverlayMessage(Component.translatable("poliziotti.msg.pet_caught"));
            return;
        }
        follow(pet);
        if (pet instanceof PoliceDog dog) {
            dog.setTarget(crook);
            level.playSound(null, dog.getX(), dog.getY(), dog.getZ(), ModSounds.DOG_BARK, SoundSource.NEUTRAL, 1.6F, 0.9F);
        } else if (pet instanceof PoliceChicken chicken) {
            chicken.sic(crook);
            level.playSound(null, chicken.getX(), chicken.getY(), chicken.getZ(), ModSounds.CHICKEN_ATTACK, SoundSource.NEUTRAL, 1.2F, 1.0F);
        }
        Fx.say(cop, "poliziotti.say.sic", 3, 40, Fx.STYLE_SHOUT, pet.getDisplayName().getString());
        crook.startle(level);
    }
}
