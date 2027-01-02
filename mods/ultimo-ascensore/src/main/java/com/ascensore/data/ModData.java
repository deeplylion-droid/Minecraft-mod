package com.ascensore.data;

import com.ascensore.Ascensore;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class ModData {
    private ModData() {
    }

    /** What is waiting for a player outside the lift. */
    public static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Ascensore.id("bagaglio"), b -> b.persistent(Stash.CODEC).copyOnDeath());

    public static void init() {
    }
}
