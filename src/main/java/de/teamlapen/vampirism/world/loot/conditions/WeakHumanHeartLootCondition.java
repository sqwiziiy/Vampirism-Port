package de.teamlapen.vampirism.world.loot.conditions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModLoot;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import org.jetbrains.annotations.NotNull;

/**
 * Runtime world toggle for the experimental weak-heart loot. Evaluate it when
 * rolling loot, not on resource reload (which can precede world config loading).
 * This condition consumes no RNG, so disabling the fallback consumes no extra roll.
 */
public final class WeakHumanHeartLootCondition implements LootItemCondition {
    private static final WeakHumanHeartLootCondition INSTANCE = new WeakHumanHeartLootCondition();

    private WeakHumanHeartLootCondition() {}

    public static LootItemCondition.Builder builder() {
        return () -> INSTANCE;
    }

    @NotNull
    @Override
    public LootItemConditionType getType() {
        return ModLoot.WEAK_HUMAN_HEART_LOOT_ENABLED;
    }

    @Override
    public boolean test(@NotNull LootContext context) {
        return VampirismConfig.SERVER.experimentalWeakHumanHeartLoot.get();
    }

    public static final class LootSerializer implements Serializer<WeakHumanHeartLootCondition> {
        @NotNull
        @Override
        public WeakHumanHeartLootCondition deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context) {
            return INSTANCE;
        }

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull WeakHumanHeartLootCondition condition,
                              @NotNull JsonSerializationContext context) {
            // The currently loaded world config is authoritative; no value is captured here.
        }
    }
}
