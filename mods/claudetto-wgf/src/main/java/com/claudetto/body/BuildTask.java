package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Builds a simple shape block by block, placing each one like a player (in reach, against a block next to it):
 * a pillar under himself, a wall, a bridge, a small hut. Uses the blocks he has in his bag.
 */
public final class BuildTask implements Task {
    public enum Shape { PILASTRO, MURO, PONTE, CASETTA, SCALA }

    private static final double REACH = 4.4;

    private final Shape shape;
    private final Predicate<ItemStack> material;
    private final String materialName;
    private final List<BlockPos> plan = new ArrayList<>();
    private int index, placed, waitTicks, onTarget, failedRounds;
    private @Nullable String outcome;
    private boolean checked;

    public BuildTask(Shape shape, ServerPlayer p, int size, Predicate<ItemStack> material, String materialName) {
        this.shape = shape;
        this.material = material;
        this.materialName = materialName;
        Direction f = p.getDirection();
        Direction right = f.getClockWise();
        BlockPos feet = p.blockPosition();
        switch (shape) {
            case PILASTRO -> {
                for (int i = 0; i < Math.max(1, Math.min(size, 20)); i++) plan.add(feet.above(i));
            }
            case MURO -> {
                int len = Math.max(2, Math.min(size, 12));
                BlockPos start = feet.relative(f, 2).relative(right, -len / 2);
                for (int y = 0; y < 3; y++) for (int i = 0; i < len; i++) plan.add(start.relative(right, i).above(y));
            }
            case PONTE -> {
                int len = Math.max(2, Math.min(size, 24));
                for (int i = 1; i <= len; i++) plan.add(feet.relative(f, i).below());
            }
            case SCALA -> {
                int len = Math.max(2, Math.min(size, 16));
                for (int i = 1; i <= len; i++) {
                    BlockPos step = feet.relative(f, i).above(i - 1);
                    for (int y = 0; y < i; y++) plan.add(step.below(y));
                }
                plan.sort((a, b) -> a.getY() != b.getY() ? Integer.compare(a.getY(), b.getY()) : 0);
            }
            case CASETTA -> {
                // 5x5 outside, walls 3 high, a door gap in the middle of the front wall, flat roof
                BlockPos corner = feet.relative(f, 2).relative(right, -2);
                for (int y = 0; y < 3; y++) {
                    for (int a = 0; a < 5; a++) {
                        for (int c = 0; c < 5; c++) {
                            boolean edge = a == 0 || a == 4 || c == 0 || c == 4;
                            boolean door = a == 0 && c == 2 && y < 2;
                            if (edge && !door) plan.add(corner.relative(f, a).relative(right, c).above(y));
                        }
                    }
                }
                // Roof from the edges inwards, so every block has a neighbour to lean on
                for (int ring = 0; ring < 3; ring++) {
                    for (int a = ring; a < 5 - ring; a++) {
                        for (int c = ring; c < 5 - ring; c++) {
                            if (a == ring || a == 4 - ring || c == ring || c == 4 - ring) {
                                plan.add(corner.relative(f, a).relative(right, c).above(3));
                            }
                        }
                    }
                }
            }
        }
    }

    public static @Nullable Shape parse(String s) {
        try {
            return Shape.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (!checked) {
            checked = true;
            int needed = (int) plan.stream().filter(pos -> level.getBlockState(pos).canBeReplaced()).count();
            int have = Body.count(p, s -> s.getItem() instanceof BlockItem && material.test(s));
            if (have < needed) {
                outcome = "Per " + describeShape() + " mi servono " + needed + " blocchi di " + materialName + ", ne ho " + have + ".";
                return Status.FAILED;
            }
        }
        if (waitTicks > 0) {
            waitTicks--;
            return Status.RUNNING;
        }
        while (index < plan.size() && !level.getBlockState(plan.get(index)).canBeReplaced()) {
            index++;
            onTarget = 0;
        }
        if (index >= plan.size()) {
            outcome = "Ho finito " + describeShape() + " (" + placed + " blocchi).";
            return Status.DONE;
        }
        BlockPos pos = plan.get(index);
        if (++onTarget > 20 * 15) {
            // Skip this one for now, try again at the end
            plan.add(plan.remove(index));
            onTarget = 0;
            if (++failedRounds > plan.size() + 5) {
                outcome = "Non riesco a finire " + describeShape() + ": ho messo " + placed + " blocchi.";
                return Status.FAILED;
            }
            return Status.RUNNING;
        }
        BlockHitResult support = support(level, pos);
        if (support == null) {
            plan.add(plan.remove(index));
            if (++failedRounds > plan.size() + 5) {
                outcome = "Alcuni blocchi non hanno niente a cui appoggiarsi: mi fermo (" + placed + " messi).";
                return Status.FAILED;
            }
            return Status.RUNNING;
        }
        boolean insideMe = p.getBoundingBox().intersects(new AABB(pos));
        if (insideMe) {
            if (pos.equals(p.blockPosition()) && shape == Shape.PILASTRO || pos.equals(p.blockPosition()) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                // Pillar: jump and put the block under the feet at the top of the jump
                b.look(p, Vec3.atCenterOf(pos.below()), 60f);
                if (p.onGround()) b.jump = true;
                if (p.getY() < pos.getY() + 1.02) return Status.RUNNING;
            } else {
                // Step out of the way
                BlockPos out = pos.relative(p.getDirection().getOpposite(), 2);
                b.walker.walk(b, p, out, 0);
                return Status.RUNNING;
            }
        } else if (p.getEyePosition().distanceTo(support.getLocation()) > REACH) {
            b.sneak = shape == Shape.PONTE;
            b.walker.walk(b, p, pos, 2);
            return Status.RUNNING;
        }
        b.sneak = shape == Shape.PONTE;
        if (!Body.hold(p, s -> s.getItem() instanceof BlockItem && material.test(s))) {
            outcome = "Ho finito i blocchi di " + materialName + " (" + placed + " messi).";
            return Status.FAILED;
        }
        b.look(p, support.getLocation(), 60f);
        if (!insideMe && Body.angleTo(p, support.getLocation()) > 30) return Status.RUNNING;
        ItemStack stack = p.getMainHandItem();
        InteractionResult result = p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, support);
        if (result.consumesAction() && !level.getBlockState(pos).canBeReplaced()) {
            Body.swing(p);
            placed++;
            index++;
            onTarget = 0;
            waitTicks = 3;
        }
        return Status.RUNNING;
    }

    /** A face of a neighbouring solid block to click on, so the new block appears at {@code pos}. */
    private static @Nullable BlockHitResult support(ServerLevel level, BlockPos pos) {
        for (Direction d : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP}) {
            BlockPos n = pos.relative(d);
            BlockState s = level.getBlockState(n);
            if (s.canBeReplaced() || !s.isFaceSturdy(level, n, d.getOpposite())) continue;
            Vec3 hit = Vec3.atCenterOf(n).add(Vec3.atLowerCornerOf(d.getOpposite().getUnitVec3i()).scale(0.5));
            return new BlockHitResult(hit, d.getOpposite(), n, false);
        }
        return null;
    }

    private String describeShape() {
        return switch (shape) {
            case PILASTRO -> "il pilastro";
            case MURO -> "il muro";
            case PONTE -> "il ponte";
            case SCALA -> "la scala";
            case CASETTA -> "la casetta";
        };
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto costruendo " + describeShape() + " (" + placed + "/" + plan.size() + ")";
    }
}
