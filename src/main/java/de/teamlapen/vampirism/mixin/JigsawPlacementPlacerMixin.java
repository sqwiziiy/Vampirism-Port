package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.world.gen.VillageJigsawLimiter;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Iterator;
import java.util.List;

@Mixin(targets = "net.minecraft.class_3778$class_4182", remap = false)
public abstract class JigsawPlacementPlacerMixin {

    @Shadow(remap = false)
    @Final
    private List<? super PoolElementStructurePiece> field_18704;

    @Redirect(
            method = "method_19306(Lnet/minecraft/class_3790;Lorg/apache/commons/lang3/mutable/MutableObject;IZLnet/minecraft/class_5539;Lnet/minecraft/class_7138;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 1),
            remap = false
    )
    private @NotNull Object vampirism$skipRepeatedLimitedPiece(@NotNull Iterator<StructurePoolElement> iterator) {
        while (iterator.hasNext()) {
            StructurePoolElement piece = iterator.next();
            if (!VillageJigsawLimiter.shouldSkip(this.field_18704, piece)) {
                return piece;
            }
        }
        return EmptyPoolElement.INSTANCE;
    }
}
