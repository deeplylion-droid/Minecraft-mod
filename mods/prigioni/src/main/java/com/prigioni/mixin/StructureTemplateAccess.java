package com.prigioni.mixin;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The blocks of a template, for the prison that rebuilds itself block by block. */
@Mixin(StructureTemplate.class)
public interface StructureTemplateAccess {
    @Accessor("palettes")
    List<StructureTemplate.Palette> prigioni$palettes();
}
