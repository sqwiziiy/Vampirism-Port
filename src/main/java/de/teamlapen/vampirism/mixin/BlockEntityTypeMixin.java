package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to add custom sign blocks to vanilla BlockEntityType.SIGN and BlockEntityType.HANGING_SIGN.
 * This is required for custom signs to render properly in the world and avoid "invalid for ticking" warnings.
 */
@Mixin(BlockEntityType.class)
public class BlockEntityTypeMixin {
    
    /**
     * Inject into isValid() to allow our custom sign blocks.
     * This is called when the game checks if a block is valid for a BlockEntityType.
     */
    @Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
    private void vampirism$allowCustomSignBlocks(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        BlockEntityType<?> self = (BlockEntityType<?>) (Object) this;
        
        // Allow custom blocks for SIGN block entity type
        if (self == BlockEntityType.SIGN) {
            if (state.is(ModBlocks.DARK_SPRUCE_SIGN) ||
                state.is(ModBlocks.DARK_SPRUCE_WALL_SIGN) ||
                state.is(ModBlocks.CURSED_SPRUCE_SIGN) ||
                state.is(ModBlocks.CURSED_SPRUCE_WALL_SIGN)) {
                cir.setReturnValue(true);
            }
        }
        
        // Allow custom blocks for HANGING_SIGN block entity type
        if (self == BlockEntityType.HANGING_SIGN) {
            if (state.is(ModBlocks.DARK_SPRUCE_HANGING_SIGN) ||
                state.is(ModBlocks.DARK_SPRUCE_WALL_HANGING_SIGN) ||
                state.is(ModBlocks.CURSED_SPRUCE_HANGING_SIGN) ||
                state.is(ModBlocks.CURSED_SPRUCE_WALL_HANGING_SIGN)) {
                cir.setReturnValue(true);
            }
        }
    }
}
