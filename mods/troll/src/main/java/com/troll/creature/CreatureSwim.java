package com.troll.creature;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How a creature player moves, on his own client (as for every player: the server follows). In the water it swims
 * freely where it looks, without sinking; it can leap out of it; on land it crawls in small hops.
 */
public final class CreatureSwim {
    private CreatureSwim() {
    }

    /** Blocks per tick per tick, for a speed of 1: with the drag it makes the speed of a player sprinting under water. */
    private static final double PUSH = 0.0456;
    private static final double DRAG = 0.86;
    private static final double SPRINT = 1.35;

    /** Moves the creature instead of vanilla. False = vanilla does it (land animals, flying in creative, riding). */
    public static boolean travel(Player p, Vec3 input, boolean up) {
        if (p.isPassenger() || p.getAbilities().flying || p.isSpectator() || !CreatureFile.of(p.level()).water) {
            return false;
        }
        CreatureFile.Stage s = CreatureBody.stage(p);
        Vec3 v = p.getDeltaMovement();
        if (p.isInWater()) {
            Vec3 look = p.getLookAngle();
            Vec3 right = Vec3.directionFromRotation(0.0F, p.getYRot() - 90.0F);
            Vec3 want = look.scale(input.z).add(right.scale(input.x));
            if (up) {
                want = want.add(0.0, 1.0, 0.0);
            }
            if (p.isShiftKeyDown()) {
                want = want.add(0.0, -1.0, 0.0);
            }
            double most = want.length();
            if (most > 1.0) {
                want = want.scale(1.0 / most);
            }
            v = v.add(want.scale(PUSH * s.speed() * (p.isSprinting() ? SPRINT : 1.0)));
            // half out of the water: its weight pulls it back in, unless it is leaping
            double sunk = sunk(p);
            if (sunk < 0.7) {
                v = v.add(0.0, -0.06 * (0.7 - sunk) / 0.7, 0.0);
            }
            p.setDeltaMovement(v);
            p.move(MoverType.SELF, v);
            v = p.getDeltaMovement();
            if (p.horizontalCollision && input.z > 0.0 && p.isFree(v.x, 0.6, v.z)) {
                // a step under water does not stop it
                v = new Vec3(v.x, Math.max(v.y, 0.18), v.z);
            }
            p.setDeltaMovement(v.scale(DRAG));
        } else if (p.onGround()) {
            double crawl = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            Vec3 want = Vec3.directionFromRotation(0.0F, p.getYRot()).scale(input.z).add(Vec3.directionFromRotation(0.0F, p.getYRot() - 90.0F).scale(input.x));
            if (want.lengthSqr() > 1.0) {
                want = want.normalize();
            }
            boolean moving = want.lengthSqr() > 0.01;
            boolean big = s.length() >= 4.0F;
            // the small ones flop, the big ones slide on their belly
            double hop = big ? 0.0 : 0.26;
            Vec3 step = want.scale(crawl * (big ? 2.1 : 2.6));
            v = new Vec3(Mth.lerp(0.5, v.x, step.x), v.y, Mth.lerp(0.5, v.z, step.z));
            if (up) {
                v = new Vec3(v.x * 1.4, big ? 0.52 : 0.42, v.z * 1.4);
            } else if (moving && hop > 0.0 && p.tickCount % 9 == 0) {
                v = new Vec3(v.x * 1.5, hop, v.z * 1.5);
            } else {
                v = new Vec3(v.x, -0.08, v.z);
            }
            p.setDeltaMovement(v);
            p.move(MoverType.SELF, v);
        } else {
            // in the air: it keeps the speed it leapt out with
            Vec3 want = Vec3.directionFromRotation(0.0F, p.getYRot()).scale(input.z * 0.02).add(Vec3.directionFromRotation(0.0F, p.getYRot() - 90.0F).scale(input.x * 0.02));
            v = v.add(want);
            p.setDeltaMovement(v);
            p.move(MoverType.SELF, v);
            v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 0.97, (v.y - 0.07) * 0.98, v.z * 0.97);
        }
        return true;
    }

    /** How much of its height is under water (0-1). */
    private static double sunk(Player p) {
        double h = p.getBbHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int wet = 0;
        for (int i = 0; i < 5; i++) {
            double y = p.getY() + h * (i + 0.5) / 5.0;
            at.set(Mth.floor(p.getX()), Mth.floor(y), Mth.floor(p.getZ()));
            var f = p.level().getFluidState(at);
            if (f.is(FluidTags.WATER) && at.getY() + f.getHeight(p.level(), at) > y) {
                wet++;
            }
        }
        return wet / 5.0;
    }
}
