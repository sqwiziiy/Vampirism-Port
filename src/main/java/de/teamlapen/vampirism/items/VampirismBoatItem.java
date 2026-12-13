package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.entity.IVampirismBoat;
import de.teamlapen.vampirism.entity.VampirismBoatEntity;
import de.teamlapen.vampirism.entity.VampirismChestBoatEntity;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

public class VampirismBoatItem extends Item {

    private static final Predicate<Entity> ENTITY_PREDICATE = EntitySelector.NO_SPECTATORS.and(Entity::isPickable);

    private final IVampirismBoat.BoatType type;
    private final boolean hasChest;

    public VampirismBoatItem(IVampirismBoat.BoatType type, boolean hasChest, @NotNull Properties properties) {
        super(properties);
        this.type = type;
        this.hasChest = hasChest;
    }

    public IVampirismBoat.BoatType getType() {
        return type;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        HitResult hitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hitResult.getType() == HitResult.Type.MISS) {
            return InteractionResultHolder.pass(stack);
        }

        Vec3 view = player.getViewVector(1.0F);
        List<Entity> entities = level.getEntities(player,
                player.getBoundingBox().expandTowards(view.scale(5.0D)).inflate(1.0D),
                ENTITY_PREDICATE);
        if (!entities.isEmpty()) {
            Vec3 eye = player.getEyePosition();
            for (Entity entity : entities) {
                AABB bounds = entity.getBoundingBox().inflate(entity.getPickRadius());
                if (bounds.contains(eye)) {
                    return InteractionResultHolder.pass(stack);
                }
            }
        }

        if (hitResult.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }

        IVampirismBoat boat = getBoat(level, hitResult);
        Entity boatEntity = (Entity) boat;
        boat.setType(this.type);
        boatEntity.setYRot(player.getYRot());
        if (!level.noCollision(boatEntity, boatEntity.getBoundingBox())) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            level.addFreshEntity(boatEntity);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, hitResult.getLocation());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private @NotNull IVampirismBoat getBoat(@NotNull Level level, @NotNull HitResult hitResult) {
        Vec3 pos = hitResult.getLocation();
        return hasChest
                ? new VampirismChestBoatEntity(level, pos.x, pos.y, pos.z)
                : new VampirismBoatEntity(level, pos.x, pos.y, pos.z);
    }
}
