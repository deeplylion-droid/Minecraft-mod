package com.catena.client.render;

import com.catena.client.ClientGame;
import com.catena.client.NameTags;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.game.MatchData;
import com.catena.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What the chain does to one player's look this frame, worked out when his render state is filled. */
public final class ChainVisual {
    public static final RenderStateDataKey<ChainVisual> KEY = RenderStateDataKey.create(() -> "catena:visual");
    /** The player in the inventory's little window is being drawn. */
    public static boolean inGui;

    /** The pose the player is drawn from, before the renderer turns and scales the model (the world's axes). */
    public final Matrix4f entityPose = new Matrix4f();
    public boolean hasEntityPose;
    public boolean gui;
    public int id;
    public float time;
    /** Shackles on the wrists. */
    public boolean left;
    public boolean right;
    public int rgb;
    public float leftPull;
    public float rightPull;
    public Vec3 leftDir = Vec3.ZERO;
    public Vec3 rightDir = Vec3.ZERO;
    public float hang;
    /** 0-1: on his back, dragged along; where to, and how far already. */
    public float sack;
    public Vec3 drag = Vec3.ZERO;
    public float slid;
    /** Ticks since the last yank given and taken. */
    public float gave = 1000.0F;
    public float took = 1000.0F;
    public HumanoidArm off = HumanoidArm.LEFT;
    public boolean ball;
    /** 0 = no need, 1-101 = how far he is with it. */
    public int need;
    public boolean stink;

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof Player p) || mc.level == null || p.level() != mc.level) {
            state.setData(KEY, null);
            return;
        }
        NameTags.extract(p, state);
        PlayerState ps = ModData.state(p);
        Net.Team team = ClientGame.team(p.getUUID());
        MatchData.Phase phase = ClientGame.phase();
        boolean chained = ClientGame.chained(p.getUUID());
        boolean inRace = team != null && !team.winner() && (phase == MatchData.Phase.RUNNING || phase == MatchData.Phase.FINISHED);
        if (!chained && !inRace && !ps.ball() && ps.need() == 0 && !ps.stink()) {
            state.setData(KEY, null);
            return;
        }
        ChainVisual v = new ChainVisual();
        v.gui = inGui;
        v.id = p.getId();
        long now = mc.level.getGameTime();
        v.time = now + partial;
        v.off = p.getMainArm().getOpposite();
        boolean two = ClientGame.mates(p.getUUID()).size() > 1;
        if (chained || inRace) {
            v.left = v.off == HumanoidArm.LEFT || two;
            v.right = v.off == HumanoidArm.RIGHT || two;
        }
        v.rgb = team == null ? 0xC0C0C0 : ClientGame.rgb(team.id());
        Anims.Anim a = Anims.get(p.getId());
        if (a != null && !v.gui) {
            v.leftPull = a.pull(HumanoidArm.LEFT, partial);
            v.rightPull = a.pull(HumanoidArm.RIGHT, partial);
            v.leftDir = a.dir(HumanoidArm.LEFT, partial);
            v.rightDir = a.dir(HumanoidArm.RIGHT, partial);
            v.hang = a.hang(partial);
            v.sack = a.sack(partial);
            v.drag = a.drag(partial);
            v.slid = a.slid(partial);
            v.gave = a.gave(now, partial);
            v.took = a.took(now, partial);
        }
        v.ball = ps.ball();
        v.need = ps.need();
        v.stink = ps.stink();
        state.setData(KEY, v);
    }
}
