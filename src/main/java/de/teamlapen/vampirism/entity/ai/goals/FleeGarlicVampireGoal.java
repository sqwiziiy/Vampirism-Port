package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * Forge-compatible garlic avoidance goal for vampire mobs.
 */
public class FleeGarlicVampireGoal extends FleeGoal {

    private final @NotNull VampireBaseEntity vampire;

    public FleeGarlicVampireGoal(@NotNull VampireBaseEntity vampire, double movementSpeed, boolean restrictHome) {
        super(vampire, movementSpeed, restrictHome);
        this.vampire = vampire;
    }

    @Override
    protected boolean isPositionAcceptable(@NotNull Level world, @NotNull BlockPos pos) {
        return vampire.doesResistGarlic(Helper.getGarlicStrengthAt(world, pos));
    }

    @Override
    protected boolean shouldFlee() {
        return vampire.isGettingGarlicDamage(vampire.level()) != EnumStrength.NONE;
    }
}
