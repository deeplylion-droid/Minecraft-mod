package com.claudetto.bot;

import com.claudetto.Claudetto;
import com.claudetto.body.Body;
import com.claudetto.brain.Brain;
import com.claudetto.config.Config;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** ClaudettoWGF as a player: joining, the per-tick body, dying and coming back, leaving. */
public final class Bots {
    /** UUIDs of the bots that are online now (read every tick by mixins: keep it cheap). */
    private static final Set<UUID> ONLINE = ConcurrentHashMap.newKeySet();
    /** Ticks until the bot presses "respawn" after dying. */
    private static final int RESPAWN_DELAY = 50;
    /** Chunks loaded around him before he appears: the radius vanilla uses for players (PrepareSpawnTask). */
    private static final int SPAWN_RADIUS = 3;

    private static @Nullable Body body;
    private static int deadTicks;
    private static long joinedAt;

    private Bots() {}

    public static UUID botId() {
        return UUIDUtil.createOfflinePlayerUUID(Config.get().nome);
    }

    public static boolean isBot(Player player) {
        return !ONLINE.isEmpty() && ONLINE.contains(player.getUUID());
    }

    public static @Nullable ServerPlayer bot(MinecraftServer server) {
        if (ONLINE.isEmpty()) return null;
        ServerPlayer player = server.getPlayerList().getPlayer(botId());
        return player != null && isBot(player) ? player : null;
    }

    public static @Nullable Body body() {
        return body;
    }

    public static long joinedAt() {
        return joinedAt;
    }

    /**
     * Brings the bot into the world: at his saved place, or next to {@code near} if he would be far from it.
     * Returns null (with the reason in the log) if he is already online or a real player has his name.
     */
    public static @Nullable ServerPlayer join(MinecraftServer server, @Nullable ServerPlayer near) {
        PlayerList list = server.getPlayerList();
        String name = Config.get().nome;
        UUID id = botId();
        ServerPlayer already = list.getPlayer(id);
        if (already != null) return isBot(already) ? already : null;

        GameProfile profile = BotSkin.profile(id, name);
        // All the skin layers (hat, jacket, sleeves...) visible, like a normal player would have
        ClientInformation info = new ClientInformation("it_it", 8, ChatVisiblity.FULL, true, 0x7F, HumanoidArm.RIGHT, false, true, ParticleStatus.MINIMAL);
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(Claudetto.LOG)) {
            Optional<ValueInput> input = list.loadPlayerData(new NameAndId(id, name))
                    .map(tag -> TagValueInput.create(reporter, server.registryAccess(), tag));
            ServerPlayer.SavedPosition saved = input.flatMap(tag -> tag.read(ServerPlayer.SavedPosition.MAP_CODEC))
                    .orElse(ServerPlayer.SavedPosition.EMPTY);

            ServerLevel level = saved.dimension().map(server::getLevel).orElse(null);
            Vec3 pos = saved.position().orElse(null);
            float yaw = saved.rotation().map(r -> r.x).orElse(0f);
            float pitch = saved.rotation().map(r -> r.y).orElse(0f);
            boolean nearHim = near != null && (level == null || pos == null || level != near.level() || pos.distanceTo(near.position()) > 64);
            if (nearHim) {
                level = (ServerLevel) near.level();
                pos = beside(near);
                yaw = near.getYRot() + 180f;
                pitch = 0f;
            }
            if (level == null || pos == null) {
                LevelData.RespawnData spawn = server.getWorldData().overworldData().getRespawnData();
                level = server.getLevel(spawn.dimension());
                if (level == null) level = server.overworld();
                BlockPos p = spawn.pos();
                level.getChunk(p);
                pos = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p));
                yaw = spawn.yaw();
            }
            // Like vanilla's PrepareSpawnTask: a spawn ticket keeps the chunks around him loaded until his own
            // player ticket takes over, then wait for their entities. Without loading them first, joining
            // where nobody is (from the console with nobody online, or far from everyone) waited for
            // entities that never came and the watchdog stopped the server after 60 seconds.
            ChunkPos chunk = ChunkPos.containing(BlockPos.containing(pos));
            level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, chunk, SPAWN_RADIUS);
            for (ChunkPos c : ChunkPos.rangeClosed(chunk, SPAWN_RADIUS).toList()) level.getChunk(c.x(), c.z());
            level.waitForEntities(chunk, SPAWN_RADIUS);

            ServerPlayer player = new ServerPlayer(server, level, profile, info);
            input.ifPresent(player::load);
            player.snapTo(pos, yaw, pitch);
            ONLINE.add(id);
            BotInbox.clear();
            try {
                list.placeNewPlayer(new BotConnection(), player, new CommonListenerCookie(profile, 0, info, false));
            } catch (RuntimeException e) {
                ONLINE.remove(id);
                throw e;
            }
            player.connection.resetPosition();
            input.ifPresent(tag -> {
                player.loadAndSpawnEnderPearls(tag);
                player.loadAndSpawnParentVehicle(tag);
            });
            // A real client says "world loaded" after joining: until then the player cannot be hurt
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
            body = new Body();
            deadTicks = 0;
            joinedAt = server.getTickCount();
            Claudetto.LOG.info("{} joined at {} in {}", name, BlockPos.containing(pos).toShortString(), level.dimension().identifier());
            BotSkin.sendToAll(server);
            runJoinCommands(server, player);
            Brain.onBotJoined(server, player);
            return player;
        }
    }

    /** Two blocks to the side of a player, at the height of his feet. */
    private static Vec3 beside(ServerPlayer near) {
        Vec3 look = Vec3.directionFromRotation(0, near.getYRot());
        Vec3 side = new Vec3(-look.z, 0, look.x).scale(1.6);
        Vec3 pos = near.position().add(side);
        Level level = near.level();
        BlockPos feet = BlockPos.containing(pos);
        boolean free = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
        return free ? pos : near.position();
    }

    private static void runJoinCommands(MinecraftServer server, ServerPlayer player) {
        for (String command : Config.get().comandi_entrata) {
            if (command == null || command.isBlank()) continue;
            String clean = command.startsWith("/") ? command.substring(1) : command;
            try {
                server.getCommands().performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER).withSuppressedOutput(), clean);
            } catch (RuntimeException e) {
                Claudetto.LOG.warn("Join command failed: {}", clean, e);
            }
        }
    }

    /** Takes the bot out of the world (his things are saved like a player's). */
    public static boolean leave(MinecraftServer server, Component reason) {
        ServerPlayer player = bot(server);
        if (player == null) return false;
        Brain.onBotLeaving(server, player);
        player.connection.disconnect(reason);
        return true;
    }

    /** Called by Fabric when a player is removed from the server: forgets the bot if it was him. */
    public static void onDisconnected(ServerPlayer player) {
        if (isBot(player)) {
            // Kicked or disconnected without /claudetto esci: his thinking stops here too
            MinecraftServer server = player.level().getServer();
            if (server != null) Brain.onBotLeaving(server, player);
            ONLINE.remove(player.getUUID());
            body = null;
            BotInbox.clear();
            Claudetto.LOG.info("{} left the game", player.getPlainTextName());
        }
    }

    /** From the ServerPlayer.tick mixin: the bot's own tick (a real player's would come from his client). */
    public static void tickBody(ServerPlayer player) {
        // Teleports must be confirmed like a client does, or the server keeps waiting for him. Only the last one
        // counts, and the movement check must start from where he is now (a confirmation from far away would be
        // "moved too quickly" and a new teleport, again and again).
        Integer teleport, last = null;
        while ((teleport = BotInbox.TELEPORTS.poll()) != null) last = teleport;
        if (last != null) {
            try {
                player.connection.resetPosition();
                player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(last,
                        player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
            } catch (RuntimeException ignored) {
                // An old teleport id after a respawn: nothing to confirm
            }
            BotInbox.TELEPORTS.clear();
        }
        if (player.isDeadOrDying() || player.isRemoved()) return;
        Body b = body;
        if (b != null) {
            try {
                b.tick(player);
            } catch (RuntimeException e) {
                Claudetto.LOG.error("The body of the bot failed: stopping what he was doing", e);
                b.stop();
            }
        }
        player.doTick();
        player.level().getChunkSource().move(player);
        player.connection.resetPosition();
    }

    /** End of every server tick: respawn and the brain. */
    public static void serverTick(MinecraftServer server) {
        ServerPlayer player = bot(server);
        if (player == null) {
            if (Config.get().entra_da_solo && ONLINE.isEmpty() && server.getTickCount() % 40 == 0) {
                ServerPlayer first = firstRealPlayer(server);
                if (first != null) join(server, first);   // next to him, if he left the game far away
            }
            return;
        }
        if (player.isDeadOrDying()) {
            if (++deadTicks >= RESPAWN_DELAY) {
                deadTicks = 0;
                player.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                ServerPlayer reborn = bot(server);
                if (reborn != null && body != null) body.onRespawn(reborn);
            }
        } else {
            deadTicks = 0;
        }
        Brain.serverTick(server, player);
        com.claudetto.sense.Lookout.tick(server, player);
    }

    public static boolean hasRealPlayers(MinecraftServer server) {
        return firstRealPlayer(server) != null;
    }

    private static @Nullable ServerPlayer firstRealPlayer(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!isBot(p) && !p.isSpectator()) return p;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!isBot(p)) return p;
        }
        return null;
    }

    public static void onStopping(MinecraftServer server) {
        ServerPlayer player = bot(server);
        if (player != null) Brain.onBotLeaving(server, player);
    }
}
