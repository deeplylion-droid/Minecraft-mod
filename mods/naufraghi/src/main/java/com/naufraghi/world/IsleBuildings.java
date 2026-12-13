package com.naufraghi.world;

import com.naufraghi.Naufraghi;
import com.naufraghi.world.Islands.Job;
import com.naufraghi.world.Islands.Kind;
import com.naufraghi.wreck.WreckMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * The buildings of the 2.1 islands, put from templates ({@code data/naufraghi/structure/}): the temple at the
 * bottom of the atoll's blue hole, the lighthouse on its rock, the boats of the graveyard, the pirates' hideout
 * behind the jungle's waterfall. Each records where its template went (origin and rotation) in its island's
 * {@link Job#sites}.
 */
final class IsleBuildings {
    private IsleBuildings() {
    }

    /** Slots of {@link Job#sites}: the building of each island; the boats of the graveyard in the order of {@link Isles#FLEET}. */
    static final int TEMPLE = 0, LIGHTHOUSE = 0, HIDEOUT = 0;

    static @Nullable StructureTemplate template(ServerLevel level, String name) {
        StructureTemplate t = level.getStructureTemplateManager().get(Naufraghi.id(name)).orElse(null);
        if (t == null || t.getSize().getX() == 0) {
            Naufraghi.LOGGER.error("The template {} is missing", name);
            return null;
        }
        return t;
    }

    /** The origin that puts the template's cell {@code local} on {@code target} once it is turned by {@code rot}. */
    static BlockPos originFor(BlockPos target, Rotation rot, BlockPos local) {
        return target.subtract(StructureTemplate.transform(local, Mirror.NONE, rot, BlockPos.ZERO));
    }

    /** The rotation that turns the template's north (its -z face) to {@code side}. */
    static Rotation facing(Direction side) {
        return switch (side) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    static BoundingBox put(ServerLevel level, StructureTemplate t, BlockPos origin, Rotation rot, long seed) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE).setRotationPivot(BlockPos.ZERO)
                .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        t.placeInWorld(level, origin, origin, settings, RandomSource.create(seed), Block.UPDATE_CLIENTS);
        return t.getBoundingBox(origin, rot, BlockPos.ZERO, Mirror.NONE);
    }

    static void record(Job j, int slot, BlockPos origin, Rotation rot) {
        j.sites[slot] = origin.asLong();
        j.turns[slot] = rot.ordinal();
    }

    // ---------------------------------------------------------------- the temple

    /** The temple stands on the blue hole's floor, in its middle. */
    static void temple(ServerLevel level, Job j, long s) {
        StructureTemplate t = template(level, "temple");
        if (t == null) {
            return;
        }
        int sea = level.getSeaLevel();
        double[] h = Isles.holeCentre(s);
        BlockPos c = j.centre();
        BlockPos target = new BlockPos(c.getX() + Mth.floor(h[0] + 0.5), sea - Isles.HOLE_FLOOR + 1, c.getZ() + Mth.floor(h[1] + 0.5));
        Rotation rot = Rotation.values()[(int) (Islands.hash01(s, 340, 0) * 4.0)];
        BlockPos origin = originFor(target, rot, new BlockPos(t.getSize().getX() / 2, 0, t.getSize().getZ() / 2));
        BoundingBox box = put(level, t, origin, rot, s);
        record(j, TEMPLE, origin, rot);
        // the hole's kelp and seagrass would hide it from above: open water over the temple, up to the surface
        int cleared = 0;
        for (int x = box.minX() - 3; x <= box.maxX() + 3; x++) {
            for (int z = box.minZ() - 3; z <= box.maxZ() + 3; z++) {
                for (int y = box.maxY() + 1; y < sea; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    net.minecraft.world.level.block.state.BlockState b = level.getBlockState(p);
                    if (b.is(net.minecraft.world.level.block.Blocks.KELP) || b.is(net.minecraft.world.level.block.Blocks.KELP_PLANT)
                            || b.is(net.minecraft.world.level.block.Blocks.SEAGRASS) || b.is(net.minecraft.world.level.block.Blocks.TALL_SEAGRASS)) {
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                        cleared++;
                    }
                }
            }
        }
        // nobody digs into it: the seal opens with the pearls
        com.naufraghi.escape.Vaults.add(level, box);
        // the relic over its altar, and where its guardian will come from
        int[] ped = com.naufraghi.layout.TempleLayout.PEDESTAL[0];
        int[] g = com.naufraghi.layout.TempleLayout.GUARD[0];
        BlockPos pedestal = WreckMask.toWorld(origin, rot, ped[0], ped[1], ped[2]);
        com.naufraghi.entity.Relic relic = new com.naufraghi.entity.Relic(com.naufraghi.entity.ModEntities.RELIC, level);
        relic.snapTo(pedestal.getX() + 0.5, pedestal.getY() + 1.05, pedestal.getZ() + 0.5, 0.0F, 0.0F);
        relic.setGuard(WreckMask.toWorld(origin, rot, g[0], g[1], g[2]));
        level.addFreshEntity(relic);
        Naufraghi.LOGGER.info("The sunken temple stands at {} ({}), the relic over its altar at {}, {} weeds cleared", box, rot,
                pedestal.above().toShortString(), cleared);
    }

    // ---------------------------------------------------------------- the lighthouse

    /** The lighthouse in the middle of the rock's flat top, its platform level with the top. */
    static void lighthouse(ServerLevel level, Job j, long s) {
        StructureTemplate t = template(level, "lighthouse");
        if (t == null) {
            return;
        }
        int sea = level.getSeaLevel();
        BlockPos c = j.centre();
        BlockPos target = new BlockPos(c.getX(), sea + Isles.TOP_H, c.getZ());
        // the door towards where the path comes up
        double a = Isles.landingAngle(s) + Isles.pathTurn(s);
        Rotation rot = facing(Direction.getApproximateNearest(Math.cos(a), 0.0, Math.sin(a)));
        BlockPos origin = originFor(target, rot, new BlockPos(t.getSize().getX() / 2, 0, t.getSize().getZ() / 2));
        BoundingBox box = put(level, t, origin, rot, s);
        record(j, LIGHTHOUSE, origin, rot);
        // the coal shed: what the wreck's boiler needs
        int filled = 0;
        for (int[] b : com.naufraghi.layout.LighthouseLayout.COAL_BARRELS) {
            BlockPos p = WreckMask.toWorld(origin, rot, b[0], b[1], b[2]);
            if (level.getBlockEntity(p) instanceof net.minecraft.world.RandomizableContainer rc) {
                rc.setLootTable(LIGHTHOUSE_COAL, s ^ p.asLong());
                filled++;
            }
        }
        Naufraghi.LOGGER.info("The lighthouse stands at {} ({}), {} barrels of coal in its shed", box, rot, filled);
    }

    // ---------------------------------------------------------------- the boats of the graveyard

    static void boat(ServerLevel level, Job j, long s, int i) {
        Isles.Site site = Isles.sites(s)[i];
        StructureTemplate t = template(level, site.boat().template);
        if (t == null) {
            return;
        }
        int sea = level.getSeaLevel();
        BlockPos c = j.centre();
        BlockPos target = new BlockPos(c.getX() + Mth.floor(site.x() + 0.5), sea - site.boat().depth + 1, c.getZ() + Mth.floor(site.z() + 0.5));
        Rotation rot = Rotation.values()[site.turn()];
        BlockPos origin = originFor(target, rot, new BlockPos(t.getSize().getX() / 2, 0, t.getSize().getZ() / 2));
        BoundingBox box = put(level, t, origin, rot, s + i);
        record(j, i, origin, rot);
        // the steamer's chest in the flooded hold keeps the spare blade of a propeller: the one the wreck lacks
        String blade = "";
        if (site.boat() == Isles.Boat.STEAMER) {
            int[] b = com.naufraghi.layout.GraveyardLayout.STEAMER_BLADE[0];
            BlockPos p = WreckMask.toWorld(origin, rot, b[0], b[1], b[2]);
            if (level.getBlockEntity(p) instanceof net.minecraft.world.RandomizableContainer rc) {
                rc.setLootTable(GRAVEYARD_BLADE, s ^ p.asLong());
                blade = ", the propeller blade in its chest at " + p.toShortString();
            } else {
                Naufraghi.LOGGER.error("The graveyard's steamer has no chest for the propeller blade at {}", p);
            }
        }
        Naufraghi.LOGGER.info("A {} lies in the graveyard at {}{}", site.boat().name().toLowerCase(java.util.Locale.ROOT), box, blade);
    }

    // ---------------------------------------------------------------- the hideout

    /** The hideout cut into the cliff behind the waterfall: its mouth (the template's -z face) in the face, on the cove's level. */
    static void hideout(ServerLevel level, Job j, long s) {
        StructureTemplate t = template(level, "hideout");
        if (t == null) {
            return;
        }
        int sea = level.getSeaLevel();
        Direction side = Isles.fallSide(s);
        Rotation rot = facing(side);
        BlockPos target = Isles.frame(j, s, Isles.face(), 0, sea);
        BlockPos origin = originFor(target, rot, new BlockPos(t.getSize().getX() / 2, 0, 0));
        BoundingBox box = put(level, t, origin, rot, s);
        record(j, HIDEOUT, origin, rot);
        // on its walls: the old portrait of the crew (a young Tobia among them) and the captain's sea chart
        boolean portrait = hang(level, origin, rot, com.naufraghi.layout.HideoutLayout.PORTRAIT_FRAME[0],
                com.naufraghi.quest.Drawings.poster(level, com.naufraghi.quest.Drawings.CREW));
        boolean chart = hang(level, origin, rot, com.naufraghi.layout.HideoutLayout.MAP_FRAME[0], Islands.chart(level));
        Naufraghi.LOGGER.info("The pirates' hideout is at {} ({}, mouth to the {}), portrait {}, chart {}", box, rot, side, portrait, chart);
    }

    static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> GRAVEYARD_BLADE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, Naufraghi.id("chests/graveyard_blade"));
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> LIGHTHOUSE_COAL =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, Naufraghi.id("chests/lighthouse_coal"));

    /** An item frame with {@code stack} at {f = x, y, z, facing} of a template (facing 0 north, 1 south, 2 west, 3 east). */
    static boolean hang(ServerLevel level, BlockPos origin, Rotation rot, int[] f, net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        BlockPos at = WreckMask.toWorld(origin, rot, f[0], f[1], f[2]);
        Direction facing = WreckMask.toWorld(rot, switch (f[3]) {
            case 0 -> Direction.NORTH;
            case 2 -> Direction.WEST;
            case 3 -> Direction.EAST;
            default -> Direction.SOUTH;
        });
        net.minecraft.world.entity.decoration.ItemFrame frame = new net.minecraft.world.entity.decoration.ItemFrame(level, at, facing);
        frame.setItem(stack, false);
        if (!frame.survives()) {
            Naufraghi.LOGGER.error("No wall for the item frame at {} facing {}", at.toShortString(), facing);
            return false;
        }
        level.addFreshEntity(frame);
        return true;
    }

    /** A cell of a building's template, in the world (for the jobs that recorded where it went). */
    static @Nullable BlockPos world(Job j, int slot, int x, int y, int z) {
        if (j.sites[slot] == Islands.NO_POS) {
            return null;
        }
        return WreckMask.toWorld(BlockPos.of(j.sites[slot]), Rotation.values()[Math.floorMod(j.turns[slot], 4)], x, y, z);
    }

    static boolean has(Job j, Kind k) {
        return j.kind == k && j.sites[0] != Islands.NO_POS;
    }
}
