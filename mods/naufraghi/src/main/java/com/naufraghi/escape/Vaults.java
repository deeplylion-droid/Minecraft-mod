package com.naufraghi.escape;

import com.mojang.serialization.Codec;
import com.naufraghi.Naufraghi;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Buildings nobody can dig into (the sunken temple: its seal opens with pearls, not with a pickaxe): their
 * boxes, saved on the overworld and known to every client (so that the client does not even start breaking).
 */
public final class Vaults extends SavedData {
    public static final Codec<Vaults> CODEC = CompoundTag.CODEC.xmap(Vaults::new, Vaults::save);
    public static final SavedDataType<Vaults> TYPE = new SavedDataType<>(Naufraghi.id("vaults"), Vaults::new, CODEC, null);

    private final List<BoundingBox> boxes = new ArrayList<>();
    /** What the client was told (the server's list, mirrored). */
    private static volatile List<BoundingBox> client = List.of();

    public Vaults() {
    }

    private Vaults(CompoundTag t) {
        t.getIntArray("boxes").ifPresent(a -> {
            for (int i = 0; i + 5 < a.length; i += 6) {
                this.boxes.add(new BoundingBox(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]));
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("boxes", flat(this.boxes));
        return t;
    }

    public static int[] flat(List<BoundingBox> boxes) {
        int[] a = new int[boxes.size() * 6];
        for (int i = 0; i < boxes.size(); i++) {
            BoundingBox b = boxes.get(i);
            a[i * 6] = b.minX();
            a[i * 6 + 1] = b.minY();
            a[i * 6 + 2] = b.minZ();
            a[i * 6 + 3] = b.maxX();
            a[i * 6 + 4] = b.maxY();
            a[i * 6 + 5] = b.maxZ();
        }
        return a;
    }

    public static List<BoundingBox> unflat(int[] a) {
        List<BoundingBox> out = new ArrayList<>();
        for (int i = 0; i + 5 < a.length; i += 6) {
            out.add(new BoundingBox(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]));
        }
        return out;
    }

    public static Vaults get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void add(ServerLevel level, BoundingBox box) {
        Vaults v = get(level);
        v.boxes.add(box);
        v.setDirty();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            sync(p);
        }
    }

    public static void sync(ServerPlayer p) {
        if (ServerPlayNetworking.canSend(p, com.naufraghi.net.Net.VaultBoxes.TYPE)) {
            ServerPlayNetworking.send(p, new com.naufraghi.net.Net.VaultBoxes(flat(get((ServerLevel) p.level()).boxes)));
        }
    }

    public static void received(int[] flat) {
        client = unflat(flat);
    }

    public static boolean isProtected(Level level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        List<BoundingBox> list = level instanceof ServerLevel s ? get(s).boxes : client;
        for (BoundingBox b : list) {
            if (b.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> player.isCreative() || !isProtected(level, pos));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                !player.isCreative() && !player.isSpectator() && isProtected(level, pos) ? InteractionResult.FAIL : InteractionResult.PASS);
    }
}
