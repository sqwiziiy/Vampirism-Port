package de.teamlapen.vampirism.world.loot.functions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import de.teamlapen.vampirism.api.items.IBloodChargeable;
import de.teamlapen.vampirism.core.ModLoot;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.jetbrains.annotations.NotNull;

/**
 * Function to set the charge of any {@link de.teamlapen.vampirism.api.items.IBloodChargeable}
 * 
 * Ported from Forge: de.teamlapen.vampirism.world.loot.functions.SetItemBloodChargeFunction
 */
public class SetItemBloodChargeFunction extends LootItemConditionalFunction {

    public static @NotNull Builder<?> builder(NumberProvider numberProvider) {
        return simpleBuilder((conditions) -> new SetItemBloodChargeFunction(conditions, numberProvider));
    }

    /**
     * In blood mB
     */
    private final NumberProvider charge;

    /**
     * In blood mB
     */
    private SetItemBloodChargeFunction(LootItemCondition @NotNull [] conditions, NumberProvider charge) {
        super(conditions);
        this.charge = charge;
    }

    @NotNull
    @Override
    public LootItemFunctionType getType() {
        return ModLoot.SET_ITEM_BLOOD_CHARGE;
    }

    @NotNull
    @Override
    public ItemStack run(@NotNull ItemStack stack, @NotNull LootContext context) {
        if (stack.getItem() instanceof IBloodChargeable bloodChargeable) {
            bloodChargeable.charge(stack, charge.getInt(context));
        }
        return stack;
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<SetItemBloodChargeFunction> {
        @NotNull
        @Override
        public SetItemBloodChargeFunction deserialize(@NotNull JsonObject jsonObject, @NotNull JsonDeserializationContext jsonDeserializationContext, @NotNull LootItemCondition[] lootConditions) {
            NumberProvider charge = GsonHelper.getAsObject(jsonObject, "charge", jsonDeserializationContext, NumberProvider.class);
            return new SetItemBloodChargeFunction(lootConditions, charge);
        }

        @Override
        public void serialize(@NotNull JsonObject jsonObject, @NotNull SetItemBloodChargeFunction lootFunction, @NotNull JsonSerializationContext jsonSerializationContext) {
            super.serialize(jsonObject, lootFunction, jsonSerializationContext);
            jsonObject.add("charge", jsonSerializationContext.serialize(lootFunction.charge));
        }
    }
}
