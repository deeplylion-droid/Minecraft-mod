package com.dolci.client.render;

import com.dolci.DolciMod;
import com.dolci.npc.Customer;
import com.dolci.npc.Look;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The accessories of the customers (glasses, moustache, hats, scarf, the thief's mask, the rich man's top hat...).
 * Boxes and texture come from {@code geometry/looks.json} and {@code textures/entity/looks.png}: each piece is
 * attached to a part of the villager model (head, body, arms, legs) and follows it.
 */
public class LooksLayer extends RenderLayer<Customer, CustomerModel> {
    private static final ResourceLocation GEOMETRY = DolciMod.id("geometry/looks.json");
    private static final ResourceLocation TEXTURE = DolciMod.id("textures/entity/looks.png");
    private static final String[] PARENTS = {"head", "body", "arms", "right_leg", "left_leg"};

    private record Piece(Look look, ModelPart part) {
    }

    private final Map<String, ModelPart> holders = new LinkedHashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    private ModelPart root;

    public LooksLayer(RenderLayerParent<Customer, CustomerModel> parent, ResourceManager resources) {
        super(parent);
        try {
            load(resources);
        } catch (Exception e) {
            DolciMod.LOGGER.error("Could not read the customers' accessories ({})", GEOMETRY, e);
            root = null;
        }
    }

    private void load(ResourceManager resources) throws Exception {
        Optional<Resource> res = resources.getResource(GEOMETRY);
        if (res.isEmpty()) {
            return;
        }
        JsonObject json;
        try (Reader reader = res.get().openAsReader()) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        JsonArray size = json.getAsJsonArray("texture");
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition top = mesh.getRoot();
        Map<String, PartDefinition> parentDefs = new LinkedHashMap<>();
        for (String p : PARENTS) {
            parentDefs.put(p, top.addOrReplaceChild(p, CubeListBuilder.create(), PartPose.ZERO));
        }
        JsonObject looks = json.getAsJsonObject("looks");
        Map<String, Map<String, CubeListBuilder>> builders = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : looks.entrySet()) {
            for (JsonElement el : entry.getValue().getAsJsonArray()) {
                JsonObject box = el.getAsJsonObject();
                String parent = box.has("parent") ? box.get("parent").getAsString() : "head";
                if (!parentDefs.containsKey(parent)) {
                    continue;
                }
                CubeListBuilder b = builders.computeIfAbsent(parent, k -> new LinkedHashMap<>())
                        .computeIfAbsent(entry.getKey(), k -> CubeListBuilder.create());
                JsonArray uv = box.getAsJsonArray("uv");
                JsonArray from = box.getAsJsonArray("from");
                JsonArray s = box.getAsJsonArray("size");
                float inflate = box.has("inflate") ? box.get("inflate").getAsFloat() : 0.0F;
                b.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt());
                if (box.has("mirror") && box.get("mirror").getAsBoolean()) {
                    b.mirror();
                } else {
                    b.mirror(false);
                }
                if (box.has("faces")) {
                    // a flat piece (glasses, a bow, a hat brim): only the faces asked for, so its two sides never fight
                    java.util.Set<net.minecraft.core.Direction> faces = java.util.EnumSet.noneOf(net.minecraft.core.Direction.class);
                    for (JsonElement f : box.getAsJsonArray("faces")) {
                        net.minecraft.core.Direction d = net.minecraft.core.Direction.byName(f.getAsString());
                        if (d != null) {
                            faces.add(d);
                        }
                    }
                    b.addBox(from.get(0).getAsFloat(), from.get(1).getAsFloat(), from.get(2).getAsFloat(),
                            s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat(), faces);
                } else {
                    b.addBox(from.get(0).getAsFloat(), from.get(1).getAsFloat(), from.get(2).getAsFloat(),
                            s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat(), new CubeDeformation(inflate));
                }
            }
        }
        for (Map.Entry<String, Map<String, CubeListBuilder>> byParent : builders.entrySet()) {
            PartDefinition holder = parentDefs.get(byParent.getKey());
            for (Map.Entry<String, CubeListBuilder> piece : byParent.getValue().entrySet()) {
                holder.addOrReplaceChild(piece.getKey(), piece.getValue(), PartPose.ZERO);
            }
        }
        root = LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt()).bakeRoot();
        for (String p : PARENTS) {
            ModelPart holder = root.getChild(p);
            holders.put(p, holder);
            Map<String, CubeListBuilder> byPiece = builders.get(p);
            if (byPiece == null) {
                continue;
            }
            for (String name : byPiece.keySet()) {
                for (Look look : Look.values()) {
                    if (look.piece().equals(name)) {
                        pieces.add(new Piece(look, holder.getChild(name)));
                    }
                }
            }
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Customer customer, float limbSwing, float limbSwingAmount,
            float partial, float ageInTicks, float headYaw, float headPitch) {
        if (root == null || customer.looks() == 0 || customer.isInvisible()) {
            return;
        }
        ModelPart model = getParentModel().root();
        for (Map.Entry<String, ModelPart> h : holders.entrySet()) {
            h.getValue().copyFrom(model.getChild(h.getKey()));
        }
        for (Piece p : pieces) {
            p.part().visible = customer.has(p.look());
        }
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
                LivingEntityRenderer.getOverlayCoords(customer, 0.0F));
    }
}
