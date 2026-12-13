package com.naufraghi.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.naufraghi.Naufraghi;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.Predicate;

/** /naufraghi: commands for tests and videos. */
public final class NaufraghiCommand {
    private NaufraghiCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        Predicate<CommandSourceStack> op = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("naufraghi").requires(op);
        QuestCommands.add(root);
        com.naufraghi.escape.EscapeCommands.add(root);
        dispatcher.register(root
                .then(Commands.literal("spiaggia").executes(c -> beach(c.getSource())))
                .then(Commands.literal("palma").executes(c -> palm(c.getSource())))
                .then(Commands.literal("anaconda").executes(c -> anaconda(c.getSource(), false))
                        .then(Commands.literal("foto").executes(c -> anaconda(c.getSource(), true)))
                        .then(Commands.literal("inghiotti").then(Commands.argument("chi", net.minecraft.commands.arguments.EntityArgument.entity())
                                .executes(c -> {
                                    net.minecraft.world.entity.Entity e = net.minecraft.commands.arguments.EntityArgument.getEntity(c, "chi");
                                    if (!(e instanceof net.minecraft.world.entity.LivingEntity victim)) {
                                        return 0;
                                    }
                                    ServerLevel level = c.getSource().getLevel();
                                    com.naufraghi.entity.Anaconda a = null;
                                    for (com.naufraghi.entity.Anaconda x : com.naufraghi.entity.Anaconda.SERVER) {
                                        if (x.level() == level && x.isAlive() && x.distanceToSqr(victim) < 48 * 48 && x.getPassengers().isEmpty()) {
                                            a = x;
                                        }
                                    }
                                    if (a == null) {
                                        a = com.naufraghi.raft.AnacondaSpawner.spawn(level, victim.position().add(1.5, 0, 0), 90.0F);
                                    }
                                    if (a != null) {
                                        a.forceGrab(level, victim);
                                    }
                                    return 1;
                                }))))
                .then(Commands.literal("scottatura").then(Commands.argument("chi", net.minecraft.commands.arguments.EntityArgument.players())
                        .then(Commands.argument("calore", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100)).executes(c -> {
                            int heat = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "calore");
                            int n = 0;
                            for (net.minecraft.server.level.ServerPlayer p : net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "chi")) {
                                com.naufraghi.survival.SunburnLogic.setHeat(p, heat);
                                n++;
                            }
                            return n;
                        }))))
                .then(Commands.literal("scimmia").executes(c -> monkey(c.getSource(), false))
                        .then(Commands.literal("amica").executes(c -> monkey(c.getSource(), true)))
                        .then(Commands.literal("regalo").executes(c -> {
                            // the tame monkeys around bring a present at once
                            int n = 0;
                            for (com.naufraghi.entity.Monkey m : c.getSource().getLevel().getEntitiesOfClass(com.naufraghi.entity.Monkey.class,
                                    net.minecraft.world.phys.AABB.ofSize(c.getSource().getPosition(), 64, 64, 64))) {
                                if (m.isTame()) {
                                    m.giftSoon();
                                    n++;
                                }
                            }
                            int k = n;
                            c.getSource().sendSuccess(() -> Component.literal("Scimmie con un regalo: " + k), false);
                            return n;
                        })))
                .then(Commands.literal("gabbiano").executes(c -> {
                    // the seagulls around are ready to steal at once
                    int n = 0;
                    for (com.naufraghi.entity.Seagull g : c.getSource().getLevel().getEntitiesOfClass(com.naufraghi.entity.Seagull.class,
                            net.minecraft.world.phys.AABB.ofSize(c.getSource().getPosition(), 96, 96, 96))) {
                        g.provoke();
                        n++;
                    }
                    int k = n;
                    c.getSource().sendSuccess(() -> Component.literal("Gabbiani pronti a rubare: " + k), false);
                    return n;
                }))
                .then(Commands.literal("squalo").executes(c -> shark(c.getSource()))
                        .then(Commands.literal("foto").executes(c -> {
                            // a still shark (no AI) 7 blocks in front, mouth open: for pictures
                            net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                            net.minecraft.world.phys.Vec3 look = p.getViewVector(1.0F);
                            net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
                            net.minecraft.world.phys.Vec3 at = p.position().add(flat.scale(7.0));
                            float yaw = (float) Math.toDegrees(Math.atan2(-flat.z, -flat.x)) - 90.0F;
                            var s = com.naufraghi.raft.SharkSpawner.spawn(c.getSource().getLevel(),
                                    new net.minecraft.world.phys.Vec3(at.x, c.getSource().getLevel().getSeaLevel() - 1.6, at.z), yaw + 90.0F);
                            if (s != null) {
                                s.setNoAi(true);
                                s.setPersistenceRequired();
                                s.pose(com.naufraghi.entity.Shark.RAFT);
                            }
                            return 1;
                        }))
                        .then(Commands.literal("zattera").executes(c -> {
                            int n = 0;
                            for (com.naufraghi.entity.Shark s : com.naufraghi.entity.Shark.near(c.getSource().getLevel(), c.getSource().getPosition(), 128.0)) {
                                s.provokeRaft();
                                n++;
                            }
                            int k = n;
                            c.getSource().sendSuccess(() -> Component.literal("Squali verso la zattera: " + k), false);
                            return n;
                        })))
                .then(Commands.literal("zattera")
                        .executes(c -> raft(c.getSource(), 2))
                        .then(Commands.argument("lato", IntegerArgumentType.integer(1, 7))
                                .executes(c -> raft(c.getSource(), IntegerArgumentType.getInteger(c, "lato")))))
                .then(Commands.literal("mappa")
                        .then(Commands.argument("raggio", IntegerArgumentType.integer(64, 8192))
                                .then(Commands.argument("passo", IntegerArgumentType.integer(1, 64))
                                        .executes(c -> map(c.getSource(), IntegerArgumentType.getInteger(c, "raggio"),
                                                IntegerArgumentType.getInteger(c, "passo")))))));
    }

    /**
     * A top-down picture of the land and the biomes around the player, straight from the noise (no chunks are generated):
     * naufraghi_mappa.png in the server folder. Used to tune the island generator.
     */
    private static int map(CommandSourceStack source, int radius, int step) {
        ServerLevel level = source.getLevel();
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        BiomeResolver biomes = gen.getBiomeSource().createCachingResolver(rs);
        BlockPos c = BlockPos.containing(source.getPosition());
        int n = radius * 2 / step;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        int land = 0;
        int maxH = 0;
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = c.getX() - radius + i * step;
                int z = c.getZ() - radius + j * step;
                int h = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, rs);
                maxH = Math.max(maxH, h);
                int rgb;
                if (h < 63) {
                    float d = Math.min(1.0F, (63 - h) / 40.0F);
                    rgb = rgb(0.15F - 0.1F * d, 0.55F - 0.35F * d, 0.75F - 0.3F * d);
                } else {
                    land++;
                    Holder<Biome> b = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(h), QuartPos.fromBlock(z));
                    String id = b.unwrapKey().map(k -> k.identifier().toString()).orElse("");
                    counts.merge(id, 1, Integer::sum);
                    float k = Math.min(1.0F, (h - 63) / 40.0F);
                    if (id.contains("isola")) {
                        rgb = rgb(0.93F - 0.3F * k, 0.86F - 0.3F * k, 0.6F - 0.3F * k);
                    } else if (id.contains("stony")) {
                        rgb = rgb(0.55F, 0.55F, 0.55F);
                    } else if (id.contains("jungle") || id.contains("palmeto")) {
                        rgb = rgb(0.2F, 0.6F - 0.3F * k, 0.15F);
                    } else {
                        rgb = rgb(0.9F, 0.2F, 0.9F);
                    }
                }
                if ((x & 255) == 0 || (z & 255) == 0) {
                    rgb = (rgb >> 1) & 0x7F7F7F;
                }
                img.setRGB(i, j, rgb);
            }
        }
        // the player in red
        for (int d = -2; d <= 2; d++) {
            set(img, n / 2 + d, n / 2, 0xFF0000);
            set(img, n / 2, n / 2 + d, 0xFF0000);
        }
        try {
            File out = new File("naufraghi_mappa.png");
            ImageIO.write(img, "png", out);
            int pct = land * 100 / (n * n);
            int top = maxH;
            source.sendSuccess(() -> Component.literal("Mappa: " + out.getAbsolutePath() + " (terra " + pct + "%, max " + top + ") " + counts), false);
        } catch (Exception e) {
            Naufraghi.LOGGER.error("map", e);
        }
        return 1;
    }

    /** Takes the player to the nearest sandy shore, looking at the sea. */
    private static int beach(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        BlockPos c = p.blockPosition();
        int sea = level.getSeaLevel();
        for (int r = 0; r < 96; r += 2) {
            for (int i = -r; i <= r; i += 2) {
                for (int[] d : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                    int x = c.getX() + d[0];
                    int z = c.getZ() + d[1];
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y < sea || y > sea + 2 || !level.getBlockState(new BlockPos(x, y - 1, z)).is(net.minecraft.tags.BlockTags.SAND)) {
                        continue;
                    }
                    // an open beach: no cliffs or trees right around
                    boolean open = true;
                    for (int ox = -3; ox <= 3 && open; ox++) {
                        for (int oz = -3; oz <= 3; oz++) {
                            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + ox, z + oz) > sea + 3) {
                                open = false;
                                break;
                            }
                        }
                    }
                    if (!open) {
                        continue;
                    }
                    for (int[] w : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        BlockPos water = new BlockPos(x + w[0] * 3, sea - 1, z + w[1] * 3);
                        if (level.getFluidState(water).is(net.minecraft.tags.FluidTags.WATER)
                                && level.getFluidState(water.offset(w[0] * 3, 0, w[1] * 3)).is(net.minecraft.tags.FluidTags.WATER)) {
                            float yaw = (float) Math.toDegrees(Math.atan2(-w[0], w[1]));
                            p.teleportTo(level, x + 0.5, y, z + 0.5, java.util.Set.of(), yaw, 20.0F, true);
                            source.sendSuccess(() -> Component.literal("Spiaggia: " + x + " " + y + " " + z), false);
                            return 1;
                        }
                    }
                }
            }
        }
        source.sendFailure(Component.literal("Nessuna spiaggia vicina"));
        return 0;
    }

    /** Takes the player next to the nearest palm, looking at its trunk. */
    private static int palm(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        BlockPos c = p.blockPosition();
        for (int r = 2; r < 64; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) {
                        continue;
                    }
                    int x = c.getX() + dx;
                    int z = c.getZ() + dz;
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos foot = new BlockPos(x, top, z);
                    for (int k = 0; k < 4; k++) {
                        BlockPos log = foot.below(k);
                        if (level.getBlockState(log).is(com.naufraghi.block.ModBlocks.PALM_LOG) && !level.getBlockState(log.below())
                                .is(com.naufraghi.block.ModBlocks.PALM_LOG)) {
                            // stand two blocks away on the ground, facing the trunk
                            for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                                int sx = x + d[0];
                                int sz = z + d[1];
                                int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
                                if (Math.abs(sy - log.getY()) <= 2 && level.getFluidState(new BlockPos(sx, sy - 1, sz)).isEmpty()) {
                                    float yaw = (float) Math.toDegrees(Math.atan2(-d[0], d[1])) + 180.0F;
                                    p.teleportTo(level, sx + 0.5, sy, sz + 0.5, java.util.Set.of(), yaw, 0.0F, true);
                                    source.sendSuccess(() -> Component.literal("Palma: " + x + " " + log.getY() + " " + z), false);
                                    return 1;
                                }
                            }
                        }
                    }
                }
            }
        }
        source.sendFailure(Component.literal("Nessuna palma vicina"));
        return 0;
    }

    /** A shark in deep water in front of the player, 20 blocks out (for tests and videos). */
    /** An anaconda 7 blocks in front of the player (with foto: still, for pictures). */
    private static int anaconda(CommandSourceStack source, boolean still) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        net.minecraft.world.phys.Vec3 look = p.getViewVector(1.0F);
        net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
        net.minecraft.world.phys.Vec3 at = p.position().add(flat.scale(7.0));
        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, BlockPos.containing(at));
        float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90.0F;
        boolean water = level.getFluidState(top.below()).is(net.minecraft.tags.FluidTags.WATER);
        var a = com.naufraghi.raft.AnacondaSpawner.spawn(level, new net.minecraft.world.phys.Vec3(at.x, top.getY() - (water ? 0.45 : 0.0), at.z), yaw);
        if (a == null) {
            return 0;
        }
        if (still) {
            a.setNoAi(true);
            a.setPersistenceRequired();
        }
        source.sendSuccess(() -> Component.literal("Anaconda a " + (int) at.x + " " + (int) at.z), false);
        return 1;
    }

    /** A monkey three blocks in front of who asks: wild, or already a friend of theirs. */
    private static int monkey(CommandSourceStack source, boolean friend) {
        net.minecraft.server.level.ServerLevel level = source.getLevel();
        net.minecraft.world.phys.Vec3 at = source.getPosition();
        net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(0.0F, source.getRotation().y);
        com.naufraghi.entity.Monkey m = com.naufraghi.entity.ModEntities.MONKEY.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (m == null) {
            return 0;
        }
        m.snapTo(at.x + look.x * 3.0, at.y, at.z + look.z * 3.0, source.getRotation().y + 180.0F, 0.0F);
        level.addFreshEntity(m);
        if (friend && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
            m.befriend(p);
        } else if (!friend) {
            m.provoke(); // the one asked for by command steals at once (the wild ones of the island seldom do)
        }
        source.sendSuccess(() -> Component.literal(friend ? "Una scimmia amica." : "Una scimmia selvatica."), false);
        return 1;
    }

    private static int shark(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        net.minecraft.world.phys.Vec3 look = p.getViewVector(1.0F);
        net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
        for (int d = 20; d <= 40; d += 4) {
            net.minecraft.world.phys.Vec3 at = p.position().add(flat.scale(d));
            BlockPos b = BlockPos.containing(at.x, level.getSeaLevel() - 4, at.z);
            if (level.getFluidState(b).is(net.minecraft.tags.FluidTags.WATER)) {
                float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90.0F;
                var s = com.naufraghi.raft.SharkSpawner.spawn(level, new net.minecraft.world.phys.Vec3(at.x, level.getSeaLevel() - 1.5, at.z), yaw);
                if (s != null) {
                    source.sendSuccess(() -> Component.literal("Squalo a " + (int) at.x + " " + (int) at.z), false);
                    return 1;
                }
            }
        }
        source.sendFailure(Component.literal("Davanti a te non c'è acqua abbastanza profonda"));
        return 0;
    }

    /** A raft of side x side tiles on the water in front of the player (for tests and videos). */
    private static int raft(CommandSourceStack source, int side) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        net.minecraft.world.phys.Vec3 look = p.getViewVector(1.0F);
        net.minecraft.world.phys.Vec3 at = p.position().add(look.x * (side + 2), 0, look.z * (side + 2));
        com.naufraghi.entity.Raft r = com.naufraghi.entity.Raft.launch(level, new net.minecraft.world.phys.Vec3(at.x, level.getSeaLevel() - 1, at.z));
        if (r == null) {
            source.sendFailure(Component.literal("Qui non c'è acqua"));
            return 0;
        }
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                if (!r.hasTile(x, z)) {
                    r.addTile(x, z, com.naufraghi.entity.Raft.LOG);
                }
            }
        }
        source.sendSuccess(() -> Component.literal("Zattera a " + (int) r.getX() + " " + (int) r.getZ()), false);
        return 1;
    }

    private static void set(BufferedImage img, int x, int y, int rgb) {
        if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) {
            img.setRGB(x, y, rgb);
        }
    }

    private static int rgb(float r, float g, float b) {
        return (int) (Math.max(0, Math.min(1, r)) * 255) << 16 | (int) (Math.max(0, Math.min(1, g)) * 255) << 8 | (int) (Math.max(0, Math.min(1, b)) * 255);
    }
}
