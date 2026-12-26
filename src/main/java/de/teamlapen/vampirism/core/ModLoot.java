package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.world.loot.conditions.StakeCondition;
import de.teamlapen.vampirism.world.loot.conditions.AdjustableLevelCondition;
import de.teamlapen.vampirism.world.loot.conditions.TentSpawnerCondition;
import de.teamlapen.vampirism.world.loot.conditions.WeakHumanHeartLootCondition;
import de.teamlapen.vampirism.world.loot.functions.AddBookNbtFunction;
import de.teamlapen.vampirism.world.loot.functions.RefinementSetFunction;
import de.teamlapen.vampirism.world.loot.functions.SetItemBloodChargeFunction;
import de.teamlapen.vampirism.world.loot.functions.SetOilFunction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/**
 * Registers Vampirism's custom loot condition types and loot function types into
 * the vanilla {@link BuiltInRegistries}.
 *
 * <p>Ported from Forge {@code de.teamlapen.vampirism.core.ModLoot} (DeferredRegister
 * replaced by direct Registry.register calls for Fabric compatibility).
 *
 * <p>Phase 10M registers only the two types required by entities/vampire.json:
 * <ul>
 *   <li>{@code vampirism:with_stake} — {@link StakeCondition}</li>
 *   <li>{@code vampirism:add_refinement_set} — {@link RefinementSetFunction}</li>
 * </ul>
 * Phase 53C adds:
 * <ul>
 *   <li>{@code vampirism:set_item_blood_charge} — {@link SetItemBloodChargeFunction}</li>
 * </ul>
 * Other Forge loot types (with_oil_item, faction, smelting global modifier) remain deferred.
 *
 * <p>Must be called during mod initialization before resource loading.
 * Called from {@link de.teamlapen.vampirism.VampirismModFabric#registerContent()}.
 */
public final class ModLoot {

    /** Condition type ID {@code vampirism:with_stake}. Set after {@link #register()}. */
    public static LootItemConditionType WITH_STAKE;

    /** Condition type ID {@code vampirism:adjustable_level}. Set after {@link #register()}. */
    public static LootItemConditionType ADJUSTABLE_LEVEL;

    /** Function type ID {@code vampirism:add_refinement_set}. Set after {@link #register()}. */
    public static LootItemFunctionType ADD_REFINEMENT_SET;
    /** Function type ID {@code vampirism:add_book_nbt}. Set after {@link #register()}. */
    public static LootItemFunctionType ADD_BOOK_NBT;
    /** Function type ID {@code vampirism:set_item_blood_charge}. Set after {@link #register()}. */
    public static LootItemFunctionType SET_ITEM_BLOOD_CHARGE;
    /** Function type ID {@code vampirism:set_oil}. Set after {@link #register()}. */
    public static LootItemFunctionType SET_OIL;
    /** Condition type ID {@code vampirism:is_tent_spawner}. Set after {@link #register()}. */
    public static LootItemConditionType IS_TENT_SPAWNER;
    /** Runtime per-world condition for experimental weak-human-heart loot. */
    public static LootItemConditionType WEAK_HUMAN_HEART_LOOT_ENABLED;

    private ModLoot() {}

    public static void register() {
        WITH_STAKE = Registry.register(
                BuiltInRegistries.LOOT_CONDITION_TYPE,
                new ResourceLocation("vampirism", "with_stake"),
                new LootItemConditionType(new StakeCondition.Serializer()));

        ADJUSTABLE_LEVEL = Registry.register(
                BuiltInRegistries.LOOT_CONDITION_TYPE,
                new ResourceLocation("vampirism", "adjustable_level"),
                new LootItemConditionType(new AdjustableLevelCondition.Serializer()));

        ADD_REFINEMENT_SET = Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                new ResourceLocation("vampirism", "add_refinement_set"),
                new LootItemFunctionType(new RefinementSetFunction.Serializer()));

        ADD_BOOK_NBT = Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                new ResourceLocation("vampirism", "add_book_nbt"),
                new LootItemFunctionType(new AddBookNbtFunction.Serializer()));

        SET_ITEM_BLOOD_CHARGE = Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                new ResourceLocation("vampirism", "set_item_blood_charge"),
                new LootItemFunctionType(new SetItemBloodChargeFunction.Serializer()));

        SET_OIL = Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                new ResourceLocation("vampirism", "set_oil"),
                new LootItemFunctionType(new SetOilFunction.Serializer()));

        IS_TENT_SPAWNER = Registry.register(
                BuiltInRegistries.LOOT_CONDITION_TYPE,
                new ResourceLocation("vampirism", "is_tent_spawner"),
                new LootItemConditionType(new TentSpawnerCondition.Serializer()));

        WEAK_HUMAN_HEART_LOOT_ENABLED = Registry.register(
                BuiltInRegistries.LOOT_CONDITION_TYPE,
                new ResourceLocation("vampirism", "weak_human_heart_loot_enabled"),
                new LootItemConditionType(new WeakHumanHeartLootCondition.LootSerializer()));
    }
}
