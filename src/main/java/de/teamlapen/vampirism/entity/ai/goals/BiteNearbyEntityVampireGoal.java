package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.vampire.IVampireMob;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

public class BiteNearbyEntityVampireGoal<T extends Mob & IVampireMob> extends Goal {

    private final T vampire;
    private @Nullable IExtendedCreatureVampirism creature;
    private int timer;

    public BiteNearbyEntityVampireGoal(T vampire) {
        this.vampire = vampire;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canContinueToUse() {
        return this.timer > 0
                && creature != null
                && creature.getEntity().isAlive()
                && creature.getEntity().getBoundingBox().intersects(getBiteBoundingBox());
    }

    @Override
    public boolean canUse() {
        if (vampire.wantsBlood()) {
            List<PathfinderMob> list = vampire.getCommandSenderWorld().getEntitiesOfClass(PathfinderMob.class, getBiteBoundingBox(),
                    EntitySelector.NO_SPECTATORS.and(entity -> entity != vampire && entity.isAlive()));
            if (list.size() > 1) {
                try {
                    list.sort((first, second) -> Double.compare(vampire.distanceToSqr(first), vampire.distanceToSqr(second)));
                } catch (IllegalArgumentException ignored) {
                    // Some modded entity equality implementations can violate comparator assumptions; skip sorting in that rare case.
                }
            }
            for (PathfinderMob target : list) {
                if (!vampire.getSensing().hasLineOfSight(target) || target.hasCustomName()) {
                    continue;
                }
                if (VampirismAPI.getExtendedCreatureVampirism(target).filter(this::canFeed).map(creature -> {
                    this.creature = creature;
                    return true;
                }).orElse(false)) {
                    return true;
                }
            }
        }
        creature = null;
        return false;
    }

    @Override
    public void start() {
        timer = 20 + vampire.getRandom().nextInt(20);
    }

    @Override
    public void stop() {
        creature = null;
    }

    @Override
    public void tick() {
        if (creature == null) {
            return;
        }
        PathfinderMob target = creature.getEntity();
        vampire.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(target.getX(), target.getY() + target.getEyeHeight(), target.getZ()));

        timer--;
        if (timer == 1 && canFeed(creature)) {
            int amount = creature.onBite(vampire);
            vampire.playSound(ModSounds.VAMPIRE_BITE().get(), 1, 1);
            vampire.drinkBlood(amount, creature.getBloodSaturation(), new DrinkBloodContext(target));
        }
    }

    protected boolean canFeed(@NotNull IExtendedCreatureVampirism creature) {
        return creature.canBeBitten(vampire)
                && !creature.hasPoisonousBlood()
                && (!(creature.getEntity() instanceof Villager) || creature.getBlood() > (creature.getMaxBlood() / 2f));
    }

    protected @NotNull AABB getBiteBoundingBox() {
        return vampire.getBoundingBox().inflate(0.5, 0.7, 0.5);
    }
}
