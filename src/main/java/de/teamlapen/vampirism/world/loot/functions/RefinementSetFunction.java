package de.teamlapen.vampirism.world.loot.functions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.core.ModLoot;
import de.teamlapen.vampirism.items.RefinementItem;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class RefinementSetFunction extends LootItemConditionalFunction {
    private static final boolean REFINEMENT_DEBUG = Boolean.getBoolean("vampirism.refinementDebug");

    public static @NotNull Builder<?> builder(@Nullable IFaction<?> faction) {
        return simpleBuilder(conditions -> new RefinementSetFunction(conditions, faction));
    }

    public static @NotNull Builder<?> builder() {
        return simpleBuilder(conditions -> new RefinementSetFunction(conditions, null));
    }

    @Nullable
    public final IFaction<?> faction;

    public RefinementSetFunction(@NotNull LootItemCondition @NotNull [] conditionsIn,
                                 @Nullable IFaction<?> faction) {
        super(conditionsIn);
        this.faction = faction;
    }

    @NotNull
    @Override
    public LootItemFunctionType getType() {
        return ModLoot.ADD_REFINEMENT_SET;
    }

    @NotNull
    @Override
    protected ItemStack run(@NotNull ItemStack stack, @NotNull LootContext context) {
        if (stack.getItem() instanceof IRefinementItem refinementItem) {
            IRefinementSet set = RefinementItem.getRandomRefinementForItem(faction, refinementItem);
            if (set != null) {
                refinementItem.applyRefinementSet(stack, set);
                debug("loot add_refinement_set item={} faction={} set={} stack={}",
                        stack.getItem(), faction == null ? "<any>" : faction.getID(), RegUtil.id(set), stack);
            } else {
                debug("loot add_refinement_set item={} faction={} result=missing_set",
                        stack.getItem(), faction == null ? "<any>" : faction.getID());
            }
        } else {
            debug("loot add_refinement_set skipped item={} reason=not_refinement", stack.getItem());
        }
        return stack;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (REFINEMENT_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM REFINEMENT DEBUG] " + message, args);
        }
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<RefinementSetFunction> {

        @NotNull
        @Override
        public RefinementSetFunction deserialize(@NotNull JsonObject json,
                                                 @NotNull JsonDeserializationContext context,
                                                 @NotNull LootItemCondition @NotNull [] conditionsIn) {
            IFaction<?> faction = null;
            if (json.has("faction")) {
                String string = json.get("faction").getAsString();
                faction = VampirismAPI.factionRegistry().getFactionByID(new ResourceLocation(string));
                if (faction == null) {
                    throw new IllegalStateException("Faction " + string + " does not exist");
                }
            }
            return new RefinementSetFunction(conditionsIn, faction);
        }

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull RefinementSetFunction function,
                              @NotNull JsonSerializationContext context) {
            super.serialize(json, function, context);
            if (function.faction != null) {
                json.addProperty("faction", function.faction.getID().toString());
            }
        }
    }
}
