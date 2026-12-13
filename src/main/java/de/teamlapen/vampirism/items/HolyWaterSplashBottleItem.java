package de.teamlapen.vampirism.items;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.blocks.HolyWaterEffectConsumer;
import de.teamlapen.vampirism.entity.ThrowableItemEntity;
import de.teamlapen.vampirism.util.DamageHandler;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Throwable holy water bottle. On impact it splashes vampire/undead targets and
 * lets blocks that consume holy water react to the bottle tier.
 */
public class HolyWaterSplashBottleItem extends HolyWaterBottleItem implements ThrowableItemEntity.IVampirismThrowableItem {

    public HolyWaterSplashBottleItem(@NotNull TIER tier) {
        super(tier, new Properties());
    }

    @Override
    public void onImpact(@NotNull ThrowableItemEntity entity, ItemStack stack, @NotNull HitResult result, boolean remote) {
        if (!remote) {
            impactEntities(entity, result);
            impactBlocks(entity, stack);
            entity.level().levelEvent(2002, entity.blockPosition(), PotionUtils.getColor(Potions.MUNDANE));
        }
    }

    protected void impactEntities(@NotNull ThrowableItemEntity bottleEntity, @NotNull HitResult result) {
        AABB impactArea = bottleEntity.getBoundingBox().inflate(4.0D, 2.0D, 4.0D);
        List<LivingEntity> entities = bottleEntity.level().getEntitiesOfClass(LivingEntity.class, impactArea);
        @Nullable Entity thrower = bottleEntity.getOwner();

        for (LivingEntity entity : entities) {
            if (thrower instanceof Player source && entity instanceof Player target && !source.canHarmPlayer(target)) {
                continue;
            }
            DamageHandler.affectEntityHolyWaterSplash(entity, getStrength(getVampirismTier()),
                    bottleEntity.distanceToSqr(entity), result.getType() == HitResult.Type.ENTITY,
                    thrower instanceof LivingEntity livingThrower ? livingThrower : null);
        }
    }

    protected void impactBlocks(@NotNull ThrowableItemEntity bottleEntity, @NotNull ItemStack stack) {
        int size = switch (getVampirismTier()) {
            case NORMAL -> 1;
            case ENHANCED -> 2;
            case ULTIMATE -> 3;
        };
        AABB impactArea = bottleEntity.getBoundingBox().inflate(size);
        Level level = bottleEntity.level();
        UtilLib.forEachBlockPos(impactArea, pos -> {
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();
            if (block instanceof HolyWaterEffectConsumer consumer) {
                consumer.onHolyWaterEffect(level, state, pos, stack, getVampirismTier());
            }
        });
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW,
                SoundSource.NEUTRAL, 0.5F, 0.4F / (player.getRandom().nextFloat() * 0.4F + 0.8F));

        if (!level.isClientSide) {
            ThrowableItemEntity throwable = new ThrowableItemEntity(level, player);
            ItemStack throwStack = stack.copy();
            throwStack.setCount(1);
            throwable.setItem(throwStack);
            throwable.shootFromRotation(player, player.getXRot(), player.getYRot(), -20.0F, 0.5F, 1.0F);
            level.addFreshEntity(throwable);
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return new InteractionResultHolder<>(InteractionResult.SUCCESS, stack);
    }
}
