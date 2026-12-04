package com.naufraghi.client.quest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Board;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Chapters;
import com.naufraghi.quest.Quests;
import com.naufraghi.shell.ShellKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Tobia's board: the model, and on it, from the group's progress: every shell of the collection in
 * its niche (the one just delivered flies in spinning), the wanted item and the progress bar on the
 * two mission cards, the wax seals of the completed ones, "Giorno N" on the hanging sign, the
 * trophies on the shelf. Positions are the model's pixels (see the design notes): +x is the board's
 * right, which is the left of who looks at it.
 */
public class BoardRenderer extends EntityRenderer<Board, BoardRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/board.png");
    private static final Identifier GLOW = Naufraghi.id("textures/entity/board_glow.png");
    private static final float PX = 1.0F / 16.0F;
    /** The front of the two mission cards, forward of the board's centre (px). */
    private static final float CARD = 1.8F;
    /** Where the shells hang: on the pegs, just clear of the panel. */
    private static final float SHELL_OUT = 3.25F;
    private static final int INK = 0xFF2B1D10;
    private static final int BAR = 0xFF5FB04A;
    private static final int BAR_DONE = 0xFFE9B93A;
    private static final Map<Item, ItemStack> ICONS = new HashMap<>();

    public static class State extends EntityRenderState {
        public float yaw;
        public float time;
        public float pop = 1.0F;
        public int shells;
        public int pinning = -1;
        public float pinAge;
        public boolean chapter;
        public boolean daily;
        public boolean done;
        public boolean dailyDone;
        public float progress;
        public float dailyProgress;
        public int trophies;
        public int day;
        public boolean night;
        public float seal = 1.0F;
        public float dailySeal = 1.0F;
        public final ItemStackRenderState[] shell = new ItemStackRenderState[ShellKind.COUNT];
        public final ItemStackRenderState chapterIcon = new ItemStackRenderState();
        public final ItemStackRenderState dailyIcon = new ItemStackRenderState();
        public final ItemStackRenderState[] trophy = new ItemStackRenderState[Quests.TROPHIES];

        State() {
            for (int i = 0; i < this.shell.length; i++) {
                this.shell[i] = new ItemStackRenderState();
            }
            for (int i = 0; i < this.trophy.length; i++) {
                this.trophy[i] = new ItemStackRenderState();
            }
        }
    }

    private final Model model;
    private final ItemModelResolver itemModels;

    public BoardRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/board.bbmodel")));
        this.itemModels = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private static ItemStack icon(Item item) {
        return ICONS.computeIfAbsent(item, ItemStack::new);
    }

    @Override
    public void extractRenderState(Board e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.time = e.level().getGameTime() + partial;
        s.pop = e.popScale(partial);
        s.night = e.level().isDarkOutside();
        s.seal = ClientQuests.seal(ClientQuests.sealedAt, e.level().getGameTime(), partial);
        s.dailySeal = ClientQuests.seal(ClientQuests.dailySealedAt, e.level().getGameTime(), partial);
        Net.QuestState q = ClientQuests.state;
        s.shells = q.shells();
        s.day = q.day();
        s.trophies = q.trophies();
        for (int i = 0; i < ShellKind.COUNT; i++) {
            if ((s.shells & (1 << i)) != 0) {
                this.itemModels.updateForNonLiving(s.shell[i], ClientQuests.shell(i), ItemDisplayContext.FIXED, e);
            }
        }
        s.pinning = -1;
        if (ClientQuests.pinning >= 0) {
            float age = e.level().getGameTime() - ClientQuests.pinnedAt + partial;
            if (age >= 0.0F && age < 18.0F) {
                s.pinning = ClientQuests.pinning;
                s.pinAge = age;
            }
        }
        Chapters.Chapter c = q.chapter() >= 0 && q.chapter() < Chapters.ALL.size() ? Chapters.ALL.get(q.chapter()) : null;
        s.chapter = c != null;
        s.done = q.done();
        if (c != null) {
            s.progress = Mth.clamp(q.progress() / (float) Math.max(1, c.count()), 0.0F, 1.0F);
            this.itemModels.updateForNonLiving(s.chapterIcon, icon(c.icon()), ItemDisplayContext.FIXED, e);
        }
        Chapters.Daily d = q.daily() >= 0 && q.daily() < Chapters.DAILIES.size() ? Chapters.DAILIES.get(q.daily()) : null;
        s.daily = d != null;
        s.dailyDone = q.dailyDone();
        if (d != null) {
            s.dailyProgress = Mth.clamp(q.dailyProgress() / (float) Math.max(1, d.count()), 0.0F, 1.0F);
            this.itemModels.updateForNonLiving(s.dailyIcon, icon(d.icon()), ItemDisplayContext.FIXED, e);
        }
        for (int i = 0; i < s.trophy.length; i++) {
            if ((s.trophies & (1 << i)) != 0) {
                this.itemModels.updateForNonLiving(s.trophy[i], icon(Quests.trophyItem(i)), ItemDisplayContext.FIXED, e);
            }
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(Board e, float partialTicks) {
        return e.getBoundingBox().inflate(1.8, 0.6, 1.8);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.scale(s.pop, s.pop, s.pop);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                s.outlineColor);
        // the ship's lamp is always lit
        collector.submitModel(this.model, s, poseStack, RenderTypes.eyes(GLOW), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        poseStack.popPose();
        if (s.pop < 0.99F) {
            super.submit(s, poseStack, collector, camera);
            return;
        }
        // on the board: x towards the viewer's right, y up, z out of the panel
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, -s.yaw);
        for (int i = 0; i < ShellKind.COUNT; i++) {
            if ((s.shells & (1 << i)) == 0) {
                continue;
            }
            float bx = 18.0F - 6.0F * (i % ShellKind.ROW);
            float by = 30.3F - 7.0F * (i / ShellKind.ROW);
            float out = SHELL_OUT;
            float scale = 0.36F;
            float spin = 0.0F;
            if (i == s.pinning) {
                // it flies in from in front of the board, spinning, and lands with a little bounce
                float t = Mth.clamp(s.pinAge / 12.0F, 0.0F, 1.0F);
                float ease = 1.0F - (1.0F - t) * (1.0F - t);
                out += (1.0F - ease) * 18.0F;
                by += (1.0F - ease) * 5.0F;
                scale *= 1.0F + (1.0F - ease) * 1.4F + (s.pinAge > 12.0F ? Mth.sin((s.pinAge - 12.0F) / 6.0F * Mth.PI) * 0.25F : 0.0F);
                spin = (1.0F - ease) * 540.0F;
            }
            item(poseStack, collector, s.shell[i], s, bx, by, out, scale, spin, false);
        }
        if (s.chapter) {
            item(poseStack, collector, s.chapterIcon, s, -16.0F, 29.5F, CARD + 0.6F, 0.3F, 0.0F, false);
            this.bar(poseStack, collector, s, -19.5F, -12.5F, 23.95F, 24.55F, s.progress, s.done);
        }
        if (s.daily) {
            item(poseStack, collector, s.dailyIcon, s, -16.0F, 16.5F, CARD + 0.5F, 0.24F, 0.0F, false);
            this.bar(poseStack, collector, s, -19.5F, -12.5F, 12.15F, 12.75F, s.dailyProgress, s.dailyDone);
        }
        for (int i = 0; i < s.trophy.length; i++) {
            if ((s.trophies & (1 << i)) != 0) {
                // side by side along the shelf, each turned its own way
                item(poseStack, collector, s.trophy[i], s, 16.0F - 32.0F / (s.trophy.length - 1) * i, 8.85F, 4.25F, s.trophy.length > 5 ? 0.27F : 0.3F,
                        25.0F - i * 37.0F, true);
            }
        }
        // the day on the hanging sign
        Font font = Minecraft.getInstance().font;
        Component day = Component.translatable("naufraghi.day", s.day);
        poseStack.pushPose();
        poseStack.translate(0.0F, 36.9F * PX, (3.5F + 0.06F) * PX);
        // the plank holds 14 x 2.6 px: the font is 8 high, and long numbers are squeezed
        float ts = PX * Math.min(0.3F, 13.4F / Math.max(1, font.width(day)));
        poseStack.scale(ts, -ts, ts);
        collector.submitText(poseStack, -font.width(day) / 2.0F, -3.5F, day.getVisualOrderText(), false, Font.DisplayMode.NORMAL,
                LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 3), INK, 0, 0);
        poseStack.popPose();
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    /** An item at a spot of the board given in model pixels (x to the board's right, y up, out of the panel). */
    private static void item(PoseStack poseStack, SubmitNodeCollector collector, ItemStackRenderState item, State s, float bx, float by, float out,
                             float scale, float spin, boolean lying) {
        poseStack.pushPose();
        poseStack.translate(-bx * PX, by * PX, out * PX);
        if (lying) {
            poseStack.rotateDegrees(Axis.YP, spin);
            poseStack.rotateDegrees(Axis.XP, -90.0F);
        } else {
            // a FIXED item shows its picture towards -z: turned to face who looks at the board
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            poseStack.rotateDegrees(Axis.ZP, spin);
        }
        poseStack.scale(scale, scale, scale);
        item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
    }

    /** The fill of a progress bar painted on a card (model pixels). */
    private void bar(PoseStack poseStack, SubmitNodeCollector collector, State s, float xLeft, float xRight, float y0, float y1, float k, boolean done) {
        if (k <= 0.001F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, (CARD + 0.05F) * PX);
        poseStack.scale(PX, -PX, PX);
        // the viewer's left is the board's +x: the bar fills from the viewer's left
        float u0 = -xRight;
        float u1 = u0 + (xRight - xLeft) * k;
        collector.submitTextBackground(poseStack, u0, -y1, u1, -y0, done ? BAR_DONE : BAR, Font.DisplayMode.NORMAL,
                LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 2));
        poseStack.popPose();
    }

    static final class Model extends EntityModel<State> {
        private final @Nullable ModelPart stampMain;
        private final @Nullable ModelPart stampDaily;
        private final @Nullable ModelPart lantern;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.stampMain = bb.find("stamp_main");
            this.stampDaily = bb.find("stamp_daily");
            this.lantern = bb.find("lantern");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            if (this.stampMain != null) {
                this.stampMain.visible = s.chapter && s.done;
                this.stampMain.xScale = this.stampMain.yScale = this.stampMain.zScale = s.seal;
            }
            if (this.stampDaily != null) {
                this.stampDaily.visible = s.daily && s.dailyDone;
                this.stampDaily.xScale = this.stampDaily.yScale = this.stampDaily.zScale = s.dailySeal;
            }
            if (this.lantern != null) {
                this.lantern.zRot += Mth.sin(s.time * 0.06F) * 0.07F;
                this.lantern.xRot += Mth.sin(s.time * 0.045F + 1.0F) * 0.04F;
            }
        }
    }
}
