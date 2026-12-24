package de.teamlapen.vampirism.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Alternate jigsaw generators (including Lithostitched 1.4.11) bypass the vanilla
 * candidate loop. They still submit the accepted pieces of each new structure start
 * to its own builder. Our injected totem is a standalone leaf, with no child pool.
 * Never scan world blocks, alter NBT of saved starts, or remove player-built totems.
 */
@Mixin(StructurePiecesBuilder.class)
public abstract class VillageTotemCollectorMixin {
    @Unique
    private static final ResourceLocation VAMPIRISM_TOTEM_TEMPLATE = new ResourceLocation("vampirism", "village/totem");

    @Shadow @Final private List<StructurePiece> pieces;

    @Inject(method = "addPiece", at = @At("HEAD"), cancellable = true)
    private void vampirism$keepFirstTotemPiece(StructurePiece candidate, CallbackInfo ci) {
        if (!vampirism$isTotem(candidate)) return;
        // Consult pieces actually accepted, not proposed templates or a global location cache.
        // In particular a cleared builder / separate village starts with a fresh allowance.
        for (StructurePiece accepted : this.pieces) {
            if (vampirism$isTotem(accepted)) {
                ci.cancel();
                return;
            }
        }
    }

    @Unique
    private static boolean vampirism$isTotem(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece pooled
                && pooled.getElement() instanceof SinglePoolElementTemplateAccessor single
                && VAMPIRISM_TOTEM_TEMPLATE.equals(single.vampirism$template().left().orElse(null));
    }
}
