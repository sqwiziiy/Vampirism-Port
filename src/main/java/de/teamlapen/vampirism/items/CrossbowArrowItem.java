package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.entity.vampire.IVampireMob;
import de.teamlapen.vampirism.api.items.IEntityCrossbowArrow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.util.DamageHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;

/**
 * Ammo for the crossbows. Has different subtypes with different base damage/names/special effects.
 *
 * Phase 10V: SPITFIRE block-fire effect deferred (requires ModBlocks.ALCHEMICAL_FIRE).
 * Phase 11A: SPITFIRE block-fire placement implemented using ModBlocks.ALCHEMICAL_FIRE.
 * TELEPORT and VAMPIRE_KILLER effects are fully ported.
 */
public class CrossbowArrowItem extends ArrowItem implements IVampirismCrossbowArrow<CrossbowArrowEntity> {

    private static final boolean CROSSBOW_TOOLTIP_DEBUG = Boolean.getBoolean("vampirism.crossbowTooltipDebug");
    private final EnumArrowType type;

    public CrossbowArrowItem(EnumArrowType type) {
        super(new Properties());
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack itemStack, @Nullable Level world, List<Component> textComponents, TooltipFlag tooltipFlag) {
        if (CROSSBOW_TOOLTIP_DEBUG) {
            String key = "entity.vampirism.crossbow_arrow";
            String resolved = Component.translatable(key).getString();
            boolean exists = !resolved.equals(key);
            tooltipDebug("crossbow_arrow_translation_audit key={} existsBefore={} existsAfter={} text={}",
                    key, "unknown", exists, resolved);
            tooltipDebug("crossbow_regression_guard case=arrow_translation result={}", exists ? "pass" : "fail");
        }
        switch (type) {
            case SPITFIRE -> textComponents.add(Component.translatable("item.vampirism.crossbow_arrow_spitfire.tooltip").withStyle(ChatFormatting.GRAY));
            case VAMPIRE_KILLER -> textComponents.add(Component.translatable("item.vampirism.crossbow_arrow_vampire_killer.tooltip").withStyle(ChatFormatting.GRAY));
            case TELEPORT -> textComponents.add(Component.translatable("item.vampirism.crossbow_arrow_teleport.tooltip").withStyle(ChatFormatting.GRAY));
        }
    }

    @NotNull
    @Override
    public AbstractArrow createArrow(@NotNull Level level, @NotNull ItemStack stack, @NotNull LivingEntity entity) {
        CrossbowArrowEntity arrowEntity = new CrossbowArrowEntity(level, entity, stack);
        arrowEntity.setEffectsFromItem(stack);
        arrowEntity.setBaseDamage(type.baseDamage * VampirismConfig.BALANCE.crossbowDamageMult.get());
        if (this.type == EnumArrowType.SPITFIRE) {
            arrowEntity.setSecondsOnFire(100);
        }
        if (entity instanceof Player) {
            arrowEntity.pickup = type == EnumArrowType.NORMAL ? AbstractArrow.Pickup.ALLOWED : AbstractArrow.Pickup.DISALLOWED;
        }
        return arrowEntity;
    }

    public EnumArrowType getType() {
        return type;
    }

    public int getItemTintColor(int tintIndex) {
        return CrossbowArrowTint.getColor(type.color, tintIndex);
    }

    @Override
    public boolean isCanBeInfinite() {
        return type == EnumArrowType.NORMAL || VampirismConfig.BALANCE.allowInfiniteSpecialArrows.get();
    }

    /**
     * Called when the {@link CrossbowArrowEntity} hits a block.
     * SPITFIRE fire placement deferred (requires ModBlocks.ALCHEMICAL_FIRE).
     */
    @Override
    public void onHitBlock(ItemStack arrow, @NotNull BlockPos blockPos, IEntityCrossbowArrow arrowEntity, @Nullable Entity shootingEntity) {
        CrossbowArrowEntity entity = (CrossbowArrowEntity) arrowEntity;
        switch (type) {
            case SPITFIRE -> {
                if (!entity.level().isClientSide) {
                    for (int dx = -1; dx < 2; dx++) {
                        for (int dy = -2; dy < 2; dy++) {
                            for (int dz = -1; dz < 2; dz++) {
                                BlockPos pos = blockPos.offset(dx, dy, dz);
                                if (entity.level().getBlockState(pos).canBeReplaced()
                                        && entity.level().getBlockState(pos.below()).isFaceSturdy(entity.level(), pos.below(), Direction.UP)
                                        && entity.getRNG().nextInt(4) != 0) {
                                    entity.level().setBlockAndUpdate(pos, ModBlocks.ALCHEMICAL_FIRE.defaultBlockState());
                                }
                            }
                        }
                    }
                }
            }
            case TELEPORT -> {
                if (shootingEntity != null) {
                    if (!shootingEntity.level().isClientSide && shootingEntity.isAlive()) {
                        if (shootingEntity instanceof ServerPlayer player) {
                            if (player.connection.isAcceptingMessages()
                                    && player.level() == entity.level()
                                    && !player.isSleeping()) {
                                if (player.isPassenger()) {
                                    player.stopRiding();
                                }
                                player.teleportTo(blockPos.getX(), blockPos.getY(), blockPos.getZ());
                                player.fallDistance = 0.0F;
                                DamageHandler.hurtVanilla(player, DamageSources -> DamageSources.fall(), 1);
                            }
                        } else {
                            shootingEntity.teleportTo(blockPos.getX(), blockPos.getY(), blockPos.getZ());
                            shootingEntity.fallDistance = 0.0F;
                        }
                    }
                }
            }
        }
    }

    /**
     * Called when the {@link CrossbowArrowEntity} hits an entity.
     */
    @Override
    public void onHitEntity(ItemStack arrow, LivingEntity entity, IEntityCrossbowArrow arrowEntity, Entity shootingEntity) {
        if (type == EnumArrowType.VAMPIRE_KILLER) {
            if (entity instanceof IVampireMob) {
                float max = entity.getMaxHealth();
                if (max < VampirismConfig.BALANCE.arrowVampireKillerMaxHealth.get()) {
                    DamageHandler.hurtVanilla(entity, damageSources -> damageSources.arrow((AbstractArrow) arrowEntity, shootingEntity), max);
                }
            }
        }
    }

    public enum EnumArrowType implements StringRepresentable {
        NORMAL("normal", 2.0, 0xFFFFFF),
        VAMPIRE_KILLER("vampire_killer", 0.5, 0x7A0073),
        SPITFIRE("spitfire", 0.5, 0xFF2211),
        TELEPORT("teleport", 0.5, 0x0b4d42);

        public final int color;
        final String name;
        final double baseDamage;

        EnumArrowType(String name, double baseDamage, int color) {
            this.name = name;
            this.baseDamage = baseDamage;
            this.color = color;
        }

        public @NotNull String getName() {
            return this.getSerializedName();
        }

        @NotNull
        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static void tooltipDebug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW TOOLTIP DEBUG] " + formatted);
    }
}
