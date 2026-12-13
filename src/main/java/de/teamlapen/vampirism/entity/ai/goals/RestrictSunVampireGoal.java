package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;

public class RestrictSunVampireGoal<T extends PathfinderMob & IVampire> extends Goal {

    private final T vampire;
    private boolean cache;

    public RestrictSunVampireGoal(T creature) {
        this.vampire = creature;
    }

    @Override
    public boolean canUse() {
        if (vampire.tickCount % 10 == 3) {
            cache = VampirismAPI.sundamageRegistry().hasSunDamage(vampire.level(), vampire.blockPosition())
                    && !isInArtificialVampireFogArea();
        }
        return cache && vampire.getCommandSenderWorld().isDay() && !vampire.isIgnoringSundamage();
    }

    @Override
    public void start() {
        if (this.vampire.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setAvoidSun(true);
        }
    }

    @Override
    public void stop() {
        if (this.vampire.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setAvoidSun(false);
        }
    }

    private boolean isInArtificialVampireFogArea() {
        return VampirismAPI.getVampirismWorld(vampire.level())
                .map(world -> world.isInsideArtificialVampireFogArea(vampire.blockPosition()))
                .orElse(false);
    }
}
