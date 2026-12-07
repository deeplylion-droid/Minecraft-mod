package com.natale.boss;

/** Added to the Ender Dragon by {@code EnderDragonMixin}: how perched the Giant Reindeer is (both sides). */
public interface ReindeerBoss {
    /** 0 flying, 1 down on its front knees on the portal, eased (see {@link ReindeerShape#ease}). */
    float natale$perch(float partialTicks);
}
