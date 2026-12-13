package de.teamlapen.vampirism.world.loot.conditions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.api.difficulty.IAdjustableLevel;
import de.teamlapen.vampirism.core.ModLoot;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import org.jetbrains.annotations.NotNull;

/**
 * Loot condition used by Vampire Baron loot tables to select the matching Pure Blood tier.
 */
public class AdjustableLevelCondition implements LootItemCondition {

    private final int levelTest;
    private final LootContext.EntityTarget target;

    public AdjustableLevelCondition(int level, LootContext.EntityTarget target) {
        this.levelTest = level;
        this.target = target;
    }

    @NotNull
    @Override
    public LootItemConditionType getType() {
        return ModLoot.ADJUSTABLE_LEVEL;
    }

    @Override
    public boolean test(@NotNull LootContext context) {
        Entity entity = context.getParamOrNull(target.getParam());
        if (entity instanceof IAdjustableLevel adjustable) {
            return levelTest == -1 || adjustable.getEntityLevel() == levelTest;
        }
        return false;
    }

    public static class Serializer implements net.minecraft.world.level.storage.loot.Serializer<AdjustableLevelCondition> {

        @NotNull
        @Override
        public AdjustableLevelCondition deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context) {
            return new AdjustableLevelCondition(
                    json.has("level") ? GsonHelper.getAsInt(json, "level") : -1,
                    GsonHelper.getAsObject(json, "entity", context, LootContext.EntityTarget.class));
        }

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull AdjustableLevelCondition value,
                              @NotNull JsonSerializationContext context) {
            json.add("level", context.serialize(value.levelTest));
            json.add("entity", context.serialize(value.target));
        }
    }
}
