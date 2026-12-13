package de.teamlapen.vampirism.world.loot.conditions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.blockentity.TentBlockEntity;
import de.teamlapen.vampirism.core.ModLoot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Loot condition {@code vampirism:is_tent_spawner}.
 *
 * <p>Returns true only when the broken block is a {@link TentBlockEntity} with
 * {@code isSpawner()==true}, matching Forge behaviour exactly.
 */
public class TentSpawnerCondition implements LootItemCondition {

    private static final Logger LOGGER = LogManager.getLogger(TentSpawnerCondition.class);
    private static final TentSpawnerCondition INSTANCE = new TentSpawnerCondition();

    public static @NotNull Builder builder() {
        return () -> INSTANCE;
    }

    @NotNull
    @Override
    public LootItemConditionType getType() {
        return ModLoot.IS_TENT_SPAWNER;
    }

    @Override
    public boolean test(@NotNull LootContext context) {
        BlockEntity t = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
        boolean debug = Boolean.getBoolean("vampirism.tentDebug");
        
        if (t instanceof TentBlockEntity tent) {
            boolean isSpawner = tent.isSpawner();
            if (debug) {
                LOGGER.info("TENT_DEBUG_LOOT_CONDITION blockentity={} class=TentBlockEntity isSpawner={} result={}",
                        tent.getBlockPos(), isSpawner, isSpawner);
            }
            return isSpawner;
        }
        
        if (debug) {
            String className = t != null ? t.getClass().getSimpleName() : "null";
            LOGGER.info("TENT_DEBUG_LOOT_CONDITION blockentity_class={} result=false",
                    className);
        }
        return false;
    }

    public static class Serializer implements net.minecraft.world.level.storage.loot.Serializer<TentSpawnerCondition> {

        @NotNull
        @Override
        public TentSpawnerCondition deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context) {
            return INSTANCE;
        }

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull TentSpawnerCondition value,
                              @NotNull JsonSerializationContext context) {
        }
    }
}
