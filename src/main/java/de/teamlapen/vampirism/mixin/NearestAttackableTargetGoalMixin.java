package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.ai.goals.NearestTargetGoalModifier;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Predicate;

@Mixin(NearestAttackableTargetGoal.class)
public abstract class NearestAttackableTargetGoalMixin implements NearestTargetGoalModifier {
    @Shadow @Final protected Class<?> targetType;
    @Shadow protected TargetingConditions targetConditions;

    @Unique
    private boolean vampirism$ignoreVampiresApplied;

    @Unique
    private boolean vampirism$ignoreFactionEntitiesApplied;

    @Override
    public Class<?> vampirism$getTargetType() {
        return targetType;
    }

    @Override
    public void vampirism$ignoreVampires() {
        if (vampirism$ignoreVampiresApplied) {
            return;
        }

        Predicate<LivingEntity> selector = entity -> !PlayerStealthHelper.isProtectedFromVampirismMobTargeting(entity);
        Predicate<LivingEntity> existingSelector =
                ((TargetingConditionsSelectorAccessor) (Object) targetConditions).vampirism$getSelector();
        if (existingSelector != null) {
            selector = selector.and(existingSelector);
        }
        targetConditions.selector(selector);
        vampirism$ignoreVampiresApplied = true;
    }

    @Override
    public void vampirism$ignoreFactionEntities() {
        if (vampirism$ignoreFactionEntitiesApplied) {
            return;
        }

        Predicate<LivingEntity> selector = entity -> !(entity instanceof IFactionEntity);
        Predicate<LivingEntity> existingSelector =
                ((TargetingConditionsSelectorAccessor) (Object) targetConditions).vampirism$getSelector();
        if (existingSelector != null) {
            selector = selector.and(existingSelector);
        }
        targetConditions.selector(selector);
        vampirism$ignoreFactionEntitiesApplied = true;
    }
}
