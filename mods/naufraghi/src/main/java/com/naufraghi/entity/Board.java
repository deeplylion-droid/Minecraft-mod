package com.naufraghi.entity;

import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tobia's board: the shell collection, the missions, the day counter, the trophies, all drawn on it
 * in 3D from the group's progress (so any board shows the same things). Right click with a shell
 * or with something Tobia asked for delivers it; with anything else it opens the board's screen.
 * Where it stands is the camp: Tobia lives around it. It can be moved like every structure (crouch
 * and hit it twice).
 */
public class Board extends Structure {
    /** Width, height and thickness of the box that can be clicked (blocks). */
    public static final double WIDTH = 3.0;
    public static final double HEIGHT = 2.9;
    public static final double DEPTH = 0.7;
    private float boxYaw = Float.NaN;

    public Board(EntityType<? extends Board> type, Level level) {
        super(type, level);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.BOARD);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        Vec3 front = this.local(0.0, 0.0, 0.6);
        if (!Quests.interact(sp, stack, null, front)) {
            Quests.sync(sp);
            Net.send(sp, new Net.OpenBoard());
        }
        return InteractionResult.SUCCESS;
    }

    /** A thin, wide box along the board (it always faces one of the four directions). */
    @Override
    protected AABB makeBoundingBox(Vec3 pos) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        boolean alongZ = Math.abs(Mth.sin(yaw)) > Math.abs(Mth.cos(yaw));
        double hx = alongZ ? DEPTH / 2.0 : WIDTH / 2.0;
        double hz = alongZ ? WIDTH / 2.0 : DEPTH / 2.0;
        return new AABB(pos.x - hx, pos.y, pos.z - hz, pos.x + hx, pos.y + HEIGHT, pos.z + hz);
    }

    @Override
    public void tick() {
        if (this.boxYaw != this.getYRot()) {
            if (!this.level().isClientSide()) {
                this.setYRot(Math.round(this.getYRot() / 90.0F) * 90.0F);
            }
            this.boxYaw = this.getYRot();
            this.setBoundingBox(this.makeBoundingBox(this.position()));
        }
        super.tick();
    }

    @Override
    protected void serverTick(ServerLevel level) {
        // where the board stands is the camp
        if (this.tickCount % 40 == 2 && this.onGround()) {
            QuestBook book = QuestBook.get(level.getServer());
            if (!this.blockPosition().equals(book.camp()) || book.campYaw != this.getYRot()) {
                book.setCamp(this.blockPosition(), this.getYRot());
            }
        }
    }
}
