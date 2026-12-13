package de.teamlapen.vampirism.gametest.mixin;

import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(NaturalSpawner.class)
public interface NaturalSpawnerAccessors {
    @Accessor("SPAWNING_CATEGORIES")
    static MobCategory[] vampirism$getSpawningCategories() {
        throw new AssertionError("Mixin accessor stub");
    }
}
