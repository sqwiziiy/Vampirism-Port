package de.teamlapen.vampirism.entity.action;

import com.google.common.collect.Lists;
import de.teamlapen.vampirism.api.entity.actions.EntityActionEntry;
import de.teamlapen.vampirism.api.entity.actions.IActionHandlerEntity;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.IInstantAction;
import de.teamlapen.vampirism.api.entity.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Server-side runtime for entity actions used by {@link IFactionEntity} mobs.
 *
 * <p>Actions are selected from the owning entity's available action list while
 * it is targeting a player. The handler manages pre-activation, duration, and
 * cooldown timers and delegates execution to registered instant/lasting actions.
 */
public class ActionHandlerEntity<T extends PathfinderMob & IEntityActionUser> implements IActionHandlerEntity {

    private final T entity;
    private final List<IEntityAction> availableActions;
    private int preActivation = 0;
    private int cooldown = 0;
    private int duration = 0;
    private float minimumHealthThreshold;
    @Nullable
    private IEntityAction action;
    private boolean isPlayerTarget;

    public ActionHandlerEntity(@NotNull T entity) {
        this.entity = entity;
        this.availableActions = entity.getAvailableActions();
    }

    @Override
    public void deactivateAction() {
        deactivateAction(null);
    }

    @Nullable
    public IEntityAction getAction() {
        return action;
    }

    public void handle() {
        if (!entity.level().isClientSide && availableActions != null && !availableActions.isEmpty()) {
            if (entity.getTarget() instanceof Player) {
                if (isPlayerTarget) {
                    updateHandler();
                } else {
                    startExecuting();
                    isPlayerTarget = true;
                }
            } else if (isPlayerTarget) {
                isPlayerTarget = false;
                deactivateAction();
            }
        }
    }

    @Override
    public boolean isActionActive(IEntityAction action) {
        return this.action != null && this.action.equals(action) && duration > 0;
    }

    public boolean isPlayerTarget() {
        return isPlayerTarget;
    }

    public void read(@NotNull CompoundTag tag) {
        if (tag.contains("activeAction")) {
            deactivateAction(RegUtil.getEntityAction(new ResourceLocation(tag.getString("activeAction"))));
            isPlayerTarget = true;
        }
    }

    public void startExecuting() {
        action = null;
        cooldown = 50;
        duration = -1;
        preActivation = -1;
    }

    public void write(@NotNull CompoundTag tag) {
        if (isPlayerTarget() && action != null) {
            tag.putString("activeAction", RegUtil.id(action).toString());
        }
    }

    @SuppressWarnings("unchecked")
    private void activateAction() {
        if (action instanceof ILastingAction<?>) {
            ((ILastingAction<T>) action).activate(entity);
        } else if (action instanceof IInstantAction<?>) {
            ((IInstantAction<T>) action).activate(entity);
        }
    }

    private void cancelActivation() {
        preActivation = -1;
        duration = -1;
        cooldown = 100;
    }

    @Nullable
    private IEntityAction chooseNewAction() {
        List<EntityActionEntry> entries = Lists.newArrayList();
        int weightSum = 0;
        for (IEntityAction entry : availableActions) {
            int weight = entry.getWeight(entity);
            if (weight > 0) {
                entries.add(new EntityActionEntry(weight, entry));
                weightSum += weight;
            }
        }
        if (weightSum > 0) {
            return WeightedRandom.getRandomItem(entity.getRandom(), entries, weightSum)
                    .map(EntityActionEntry::getAction)
                    .orElse(null);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void deactivateAction(@Nullable IEntityAction actionIn) {
        IEntityAction action = actionIn != null ? actionIn : this.action;
        if (action instanceof ILastingAction<?>) {
            ((ILastingAction<T>) action).deactivate(entity);
        }
    }

    @SuppressWarnings("unchecked")
    private void updateAction() {
        if (action instanceof ILastingAction<?>) {
            ((ILastingAction<T>) action).onUpdate(entity, duration);
        }
    }

    @SuppressWarnings("unchecked")
    private void updateHandler() {
        if (preActivation == 0) {
            activateAction();
            preActivation--;
        } else if (preActivation > 0) {
            updatePreAction();
            preActivation--;
            if (entity.getHealth() < minimumHealthThreshold) {
                cancelActivation();
            }
        } else if (duration == 0) {
            deactivateAction();
            duration--;
        } else if (duration > 0) {
            duration--;
            updateAction();
        } else if (cooldown > 0) {
            cooldown--;
        } else {
            action = chooseNewAction();
            if (action == null) {
                cancelActivation();
                return;
            }
            cooldown = action.getCooldown(entity.getEntityLevel());
            preActivation = action.getPreActivationTime();
            minimumHealthThreshold = (float) (entity.getHealth()
                    - entity.getMaxHealth() * VampirismConfig.BALANCE.eaHealthThreshold.get());
            if (action instanceof ILastingAction<?>) {
                duration = ((ILastingAction<T>) action).getDuration(entity.getEntityLevel());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void updatePreAction() {
        if (action instanceof ILastingAction<?>) {
            ((ILastingAction<T>) action).updatePreAction(entity, preActivation);
        } else if (action instanceof IInstantAction<?>) {
            ((IInstantAction<T>) action).updatePreAction(entity, preActivation);
        }
    }
}
