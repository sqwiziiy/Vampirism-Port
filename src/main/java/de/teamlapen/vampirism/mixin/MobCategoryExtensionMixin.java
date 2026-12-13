package de.teamlapen.vampirism.mixin;

import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Adds the two vanilla-spawn-loop categories used by the original mod. */
@Mixin(MobCategory.class)
enum MobCategoryExtensionMixin {
    VAMPIRISM_PORT_HUNTER("vampirism_hunter", 15, false, false, 128),
    VAMPIRISM_PORT_VAMPIRE("vampirism_vampire", 30, false, false, 128);

    @Shadow
    MobCategoryExtensionMixin(String name, int maxInstancesPerChunk, boolean friendly, boolean persistent, int despawnDistance) {
    }
}
