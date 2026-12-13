package de.teamlapen.vampirism.items;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Blood buckets mirror Forge's Fluid-backed buckets: their custom Fluid is not
 * a FlowingFluid, so Forge's BucketItem refuses world placement.
 */
public final class VampirismFluidBucketItem extends BucketItem {

    public VampirismFluidBucketItem(Fluid fluid, Item.Properties properties) {
        super(fluid, properties);
    }

    @Override
    public boolean emptyContents(Player player, Level level, BlockPos pos, BlockHitResult hitResult) {
        return false;
    }
}
