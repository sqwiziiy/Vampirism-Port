package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.vampirism.entity.TrainingDummyDamageTracker;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

public class TrainingDummyHunterEntity extends BasicHunterEntity {
    private static final TargetingConditions NEARBY_PLAYERS = TargetingConditions.forNonCombat().ignoreLineOfSight();
    private final TrainingDummyDamageTracker damageTracker = new TrainingDummyDamageTracker();

    public TrainingDummyHunterEntity(@NotNull EntityType<? extends BasicHunterEntity> type, @NotNull Level level) {
        super(type, level);
        this.disableImobConversion();
    }

    @Override
    public boolean hurt(@NotNull DamageSource damageSource, float amount) {
        if (!level().isClientSide && level() instanceof ServerLevel serverLevel) {
            for (Player player : serverLevel.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40.0D), candidate -> NEARBY_PLAYERS.test(this, candidate))) {
                player.displayClientMessage(Component.literal("Damage " + amount + " from " + damageSource.type().msgId()), false);
            }
            damageTracker.record(amount);
        }
        return super.hurt(damageSource, amount);
    }

    @Override
    protected void actuallyHurt(@NotNull DamageSource damageSource, float amount) {
        if (damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.actuallyHurt(damageSource, amount);
        }
    }

    @NotNull
    @Override
    protected InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        if (!level().isClientSide && hand == InteractionHand.MAIN_HAND) {
            if (!damageTracker.isRecording()) {
                player.displayClientMessage(Component.literal("Start recording"), false);
                damageTracker.start(tickCount);
            } else {
                player.displayClientMessage(Component.literal(
                        "Damage: " + damageTracker.damageTaken() + " - DPS: " + damageTracker.damagePerSecond(tickCount)), false);
                discard();
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void registerGoals() {
    }
}
