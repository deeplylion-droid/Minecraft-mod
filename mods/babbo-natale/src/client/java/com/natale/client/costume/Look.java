package com.natale.client.costume;

import com.natale.role.Marks;
import com.natale.server.RoleTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a player's drawing needs from the costumes, copied into the render state each frame. */
public final class Look {
    public static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> "natale:look");
    /** The coal glyph of the badge font (U+E009). */
    private static final Component COAL = Component.literal(String.valueOf((char) 0xE009))
            .withStyle(Style.EMPTY.withFont(RoleTeams.BADGES).withColor(ChatFormatting.WHITE).withBold(false).withItalic(false));

    /** True while the inventory draws its little player (no swinging there). */
    public static boolean inGui;

    /** False when the player has no role (the data may be left over from an earlier frame). */
    public boolean active;
    public Role role = Role.BABBO;
    public boolean slim;
    public boolean gui;
    public int entityId;
    /** Wearing an elytra: the wings stay, Santa's sack goes (it would be in their way). */
    public boolean elytra;
    /** The player's skin (the elves' bare hands). */
    public Identifier skin = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");
    /** The real pitch while the model draws with the limited one. */
    public float realPitch;
    /** Santa's red handprint on an elf's bottom: how strong (0 = none) and on which cheek. */
    public float handprint;
    public boolean handprintRight;

    /** The costume of the player being drawn, or null if they have none. */
    public static @Nullable Look of(AvatarRenderState state) {
        Look look = state.getData(KEY);
        return look != null && look.active ? look : null;
    }

    /** AvatarRenderer.extractRenderState, TAIL. */
    public static void extract(Avatar entity, AvatarRenderState state) {
        Role role = ModData.role(entity);
        Look look = state.getData(KEY);
        if (role == null) {
            if (look != null) {
                look.active = false;
            }
            return;
        }
        if (look == null) {
            look = new Look();
            state.setData(KEY, look);
        }
        look.active = true;
        look.role = role;
        look.slim = state.skin.model() == PlayerModelType.SLIM;
        look.skin = state.skin.body().texturePath();
        look.gui = inGui;
        look.entityId = entity.getId();
        Marks marks = ModData.marks(entity);
        long since = Marks.since(marks.spankedAt(), entity.level().getGameTime());
        // bright red for ten seconds, then it fades away
        look.handprint = role.isElf() && since < Marks.HANDPRINT_TICKS ? (since < 200 ? 1.0F : 1.0F - (since - 200) / (float) (Marks.HANDPRINT_TICKS - 200)) : 0.0F;
        look.handprintRight = (marks.spankedAt() & 1L) == 0L;
        // on Santa's naughty list: a lump of coal after the name
        if (state.nameTag != null && ModData.naughty(entity)) {
            state.nameTag = state.nameTag.copy().append(" ").append(COAL);
        }
        Rig.clampYaw(state, role);
        // the costume is the outfit: armour, heads and capes are not drawn over it (an elytra still is)
        look.elytra = state.chestEquipment.has(DataComponents.GLIDER);
        state.headEquipment = ItemStack.EMPTY;
        if (!look.elytra) {
            state.chestEquipment = ItemStack.EMPTY;
        }
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.showCape = false;
        state.showExtraEars = false;
    }
}
