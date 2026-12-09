package com.dolci.client.render;

import com.dolci.npc.Customer;
import com.dolci.npc.Look;
import com.dolci.shop.Sales;
import com.dolci.sweet.Effects;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** The villager model, with the gestures of the customers: eating, carrying the register, feeling sick, waving. */
public class CustomerModel extends VillagerModel<Customer> {
    /** The looks that cover the head: the profession's own hat is hidden under them. */
    private static final int HATS = Look.mask(Look.HAT, Look.FEDORA, Look.BEANIE, Look.TOP_HAT, Look.BOATER);
    private final ModelPart head;
    private final ModelPart arms;
    private final ModelPart hat;
    private final ModelPart hatRim;
    private boolean coveredHead;

    public CustomerModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.arms = root.getChild("arms");
        this.hat = head.getChild("hat");
        this.hatRim = hat.getChild("hat_rim");
    }

    @Override
    public void hatVisible(boolean visible) {
        super.hatVisible(visible);
        if (coveredHead) {
            hat.visible = false;
            hatRim.visible = false;
        }
    }

    public ModelPart arms() {
        return arms;
    }

    @Override
    public void setupAnim(Customer e, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch) {
        super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch);
        coveredHead = (e.looks() & HATS) != 0;
        hatVisible(true);
        if (e.carrying()) {
            arms.xRot = -2.75F + Mth.sin(ageInTicks * 0.9F) * 0.08F;
            arms.y = -0.5F;
            return;
        }
        if (Effects.get(e) != null) {
            return;
        }
        float t = e.stateAge(ageInTicks - e.tickCount);
        switch (e.state()) {
            case BUY -> {
                if (t >= Sales.EAT_START && t < Sales.EAT_END) {
                    head.xRot = 0.25F + Mth.abs(Mth.sin(t * 0.8F)) * 0.25F;
                    arms.xRot = -1.0F;
                }
            }
            case SICK -> {
                head.zRot = Mth.sin(t * 1.1F) * 0.12F;
                head.xRot = 0.35F;
                arms.xRot = -0.25F;
            }
            case INSPECT -> {
                arms.xRot = -1.05F + Mth.sin(t * 0.5F) * 0.05F;
                head.xRot = Math.max(head.xRot, 0.3F);
            }
            case TAUNT -> arms.xRot = -2.4F + Mth.sin(t * 0.7F) * 0.45F;
            case VENDOR -> {
                if (((int) t / 40) % 3 == 0) {
                    arms.xRot = -2.3F + Mth.sin(t * 0.8F) * 0.5F;
                }
            }
            case WAIT -> {
                if (e.role() == Customer.Role.RICH) {
                    head.xRot = -0.15F;
                }
            }
            default -> {
            }
        }
    }
}
