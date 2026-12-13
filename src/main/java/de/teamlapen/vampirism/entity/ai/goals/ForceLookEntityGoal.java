package de.teamlapen.vampirism.entity.ai.goals;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Makes entities look at their interaction target (e.g., trainer looking at trainee, TaskMaster looking at player).
 */
public class ForceLookEntityGoal<T extends Mob & ForceLookEntityGoal.TaskOwner> extends LookAtPlayerGoal {
    private final @NotNull T theTrainer;

    /**
     * @param theTrainer Entity that implements TaskOwner interface
     */
    public ForceLookEntityGoal(@NotNull T theTrainer) {
        super(theTrainer, Player.class, 8.0F);
        this.theTrainer = theTrainer;
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    /**
     * Returns whether the goal should begin execution.
     */
    public boolean canUse() {
        return this.theTrainer.getForceLookTarget().map(t -> this.lookAt = t).isPresent();
    }

    /**
     * Interface used by {@link ForceLookEntityGoal}
     */
    public interface TaskOwner {
        /**
         * @return The player currently being interacted with or empty
         */
        @NotNull
        Optional<Player> getForceLookTarget();
    }
}
