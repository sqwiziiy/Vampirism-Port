package de.teamlapen.vampirism.world.loot.conditions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.core.ModLoot;
import de.teamlapen.vampirism.items.StakeItem;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import org.jetbrains.annotations.NotNull;

/**
 * Loot condition {@code vampirism:with_stake}: passes when the killing player
 * is holding a {@link StakeItem} in their main hand.
 *
 * <p>Ported from Forge {@code de.teamlapen.vampirism.world.loot.conditions.StakeCondition}.
 * In Phase 10M no StakeItem is registered, so this condition always evaluates to
 * {@code false} — the {@code vampire_blood_bottle} loot pool remains dormant until
 * the stake item is ported.
 */
public class StakeCondition implements LootItemCondition {

    public static @NotNull Builder builder(LootContext.EntityTarget target) {
        return () -> new StakeCondition(target);
    }

    private final LootContext.EntityTarget target;

    public StakeCondition(LootContext.EntityTarget targetIn) {
        this.target = targetIn;
    }

    @NotNull
    @Override
    public LootItemConditionType getType() {
        return ModLoot.WITH_STAKE;
    }

    @Override
    public boolean test(@NotNull LootContext context) {
        Entity entity = context.getParamOrNull(target.getParam());
        if (entity instanceof Player player) {
            ItemStack active = player.getMainHandItem();
            return !active.isEmpty() && active.getItem() instanceof StakeItem;
        }
        return false;
    }

    public static class Serializer implements net.minecraft.world.level.storage.loot.Serializer<StakeCondition> {

        @NotNull
        @Override
        public StakeCondition deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context) {
            return new StakeCondition(
                    GsonHelper.getAsObject(json, "entity", context, LootContext.EntityTarget.class));
        }

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull StakeCondition value,
                              @NotNull JsonSerializationContext context) {
            json.add("entity", context.serialize(value.target));
        }
    }
}
