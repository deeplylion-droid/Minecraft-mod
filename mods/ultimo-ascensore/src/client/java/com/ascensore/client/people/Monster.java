package com.ascensore.client.people;

import com.ascensore.Ascensore;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The model of one kind of monster and how it moves. */
public final class Monster {
    public final Kind kind;
    public final BbModel model;
    /** The same bones twice: the faces that wear the person's skin, and the ones that are only its own. */
    public final Pass skin;
    public final Pass flesh;
    private final BbModel.Animation turn;
    private final BbModel.Animation run;
    private final BbModel.Animation stand;
    private final BbModel.Animation door;
    private final BbModel.Animation strike;

    /** Read in the background while the screen is black: the moment in which it shows itself must not be the one in which the game stops to read a file. */
    private static final Map<String, CompletableFuture<@Nullable Monster>> ALL = new ConcurrentHashMap<>();

    private Monster(Kind kind, BbModel model) {
        this.kind = kind;
        this.model = model;
        this.skin = new Pass(0);
        this.flesh = new Pass(1);
        this.turn = model.animation("rivela");
        this.run = model.animation("vai");
        this.stand = model.animation("fermo");
        this.door = model.animation("porta");
        this.strike = model.animation("attacco");
    }

    public static void clear() {
        ALL.clear();
    }

    /** All of them, before they are needed. */
    public static void warm() {
        for (Kind k : Kind.all()) {
            ask(k.id());
        }
    }

    public static @Nullable Monster of(String id) {
        return ask(id).join();
    }

    private static CompletableFuture<@Nullable Monster> ask(String id) {
        ResourceManager files = Minecraft.getInstance().getResourceManager();
        return ALL.computeIfAbsent(id, i -> CompletableFuture.supplyAsync(() -> read(i, files), Util.backgroundExecutor()));
    }

    private static @Nullable Monster read(String id, ResourceManager files) {
        Kind k = Kind.byId(id);
        if (k == null) {
            return null;
        }
        try {
            return new Monster(k, BbModel.load(files, Ascensore.id("mostri/" + id + ".json")));
        } catch (RuntimeException e) {
            Ascensore.LOG.error("The monster {} cannot be drawn", id, e);
            return null;
        }
    }

    /** Where the middle of the face is now: put in {@code out} the position in the space of the model (px, y down, as drawn). */
    public void pose(PersonaState s) {
        for (net.minecraft.client.model.geom.ModelPart p : this.model.bones.values()) {
            p.resetPose();
            p.visible = true;
        }
        float t = s.actAge / 20.0F;
        switch (s.act) {
            case Persona.TURN -> this.turn.apply(t, 1.0F);
            case Persona.RUSH -> {
                float k = Mth.clamp(s.actAge / 4.0F, 0.0F, 1.0F);
                if (this.kind.hangs()) {
                    BbModel.mix(this.door, 0.0F, this.run, t, k);
                } else {
                    BbModel.mix(this.turn, this.turn.length, this.run, s.stride / Math.max(0.3F, this.kind.step()) * this.run.length, k);
                }
            }
            case Persona.CREEP -> {
                // the same steps, very slow: and now and then it stops for a moment
                this.run.apply(s.stride / Math.max(0.3F, this.kind.step()) * this.run.length, 1.0F);
            }
            case Persona.AT_DOOR -> {
                if (this.kind.hangs()) {
                    BbModel.mix(this.stand, Persona.SEEK / 20.0F, this.door, t, Mth.clamp(s.actAge / 6.0F, 0.0F, 1.0F));
                } else {
                    BbModel.mix(this.run, s.stride / Math.max(0.3F, this.kind.step()) * this.run.length, this.door, t, Mth.clamp(s.actAge / 4.0F, 0.0F, 1.0F));
                }
            }
            case Persona.STRIKE -> this.strike.apply(t, 1.0F);
            default -> this.stand.apply(this.kind.hangs() ? t : (s.ageInTicks + s.seed * 7) / 20.0F, 1.0F);
        }
        this.model.hideShrunk();
    }

    /** Draws only the faces of one of the two textures. */
    public final class Pass extends Model<PersonaState> {
        private final int texture;

        Pass(int texture) {
            super(Monster.this.model.root, RenderTypes::entityCutout);
            this.texture = texture;
        }

        @Override
        public void setupAnim(PersonaState s) {
            Monster.this.pose(s);
            BbModel.drawing = this.texture;
        }
    }
}
