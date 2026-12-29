package com.catena.client;

import com.catena.ModSounds;
import com.catena.client.rope.ChainRope;
import com.catena.client.rope.ChainRopes;
import com.catena.data.ModData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The noises that go on: a chain dragged on the ground, one with somebody hanging from it, the hum of the electric one. */
public final class ChainLoops {
    private ChainLoops() {
    }

    private static final double HEAR = 22.0;

    private enum Kind {
        DRAG, HANG, BUZZ
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        float want;
        int silent;

        Loop(SoundEvent event, Vec3 at) {
            super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.move(at);
        }

        void move(Vec3 at) {
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.volume += (this.want - this.volume) * 0.25F;
            this.silent = this.volume < 0.012F ? this.silent + 1 : 0;
            if (this.silent > 30) {
                this.stop();
            }
        }

        void end() {
            this.stop();
        }
    }

    private static final Map<String, Loop> LOOPS = new HashMap<>();

    public static void reset() {
        LOOPS.values().forEach(Loop::end);
        LOOPS.clear();
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }
        List<String> heard = new ArrayList<>();
        Vec3 ear = mc.gameRenderer.mainCamera().position();
        boolean electric = ClientGame.chains().electric();
        for (ClientGame.Link l : ClientGame.links()) {
            ChainRope r = ChainRopes.rope(l);
            if (r == null) {
                continue;
            }
            int m = r.nodes / 2;
            Vec3 mid = new Vec3(r.rx[m], r.ry[m], r.rz[m]);
            if (mid.distanceToSqr(ear) > HEAR * HEAR) {
                continue;
            }
            String key = key(l.a().getUUID(), l.b().getUUID());
            float slide = (float) (Mth.clamp((r.sliding - 0.6) / 4.0, 0.0, 1.0) * Mth.clamp(r.lying * 3.0, 0.0, 1.0));
            want(mc, heard, Kind.DRAG, key, mid, slide * 0.55F);
            boolean hangs = hangs(l.a(), l.b()) || hangs(l.b(), l.a());
            want(mc, heard, Kind.HANG, key, mid, hangs ? 0.6F : 0.0F);
            want(mc, heard, Kind.BUZZ, key, mid, electric ? 0.35F + 0.4F * ChainPhysics.tension(l) : 0.0F);
        }
        LOOPS.entrySet().removeIf(e -> {
            if (!heard.contains(e.getKey())) {
                e.getValue().want = 0.0F;
            }
            return e.getValue().isStopped();
        });
    }

    private static boolean hangs(Player low, Player high) {
        return high.getY() - low.getY() > 1.0 && !low.onGround() && !low.isInWater() && !low.onClimbable();
    }

    private static String key(UUID a, UUID b) {
        return a + ":" + b;
    }

    private static void want(Minecraft mc, List<String> heard, Kind kind, String key, Vec3 at, float volume) {
        String k = kind + ":" + key;
        Loop loop = LOOPS.get(k);
        if (loop == null) {
            if (volume < 0.05F) {
                return;
            }
            loop = new Loop(kind == Kind.DRAG ? ModSounds.DRAG : kind == Kind.HANG ? ModSounds.HANG : ModSounds.BUZZ, at);
            LOOPS.put(k, loop);
            mc.getSoundManager().play(loop);
        }
        heard.add(k);
        loop.want = volume;
        loop.move(at);
    }

    /** Is this player a walking disaster? Flies say so. */
    public static boolean stinks(Player p) {
        return ModData.state(p).stink();
    }
}
