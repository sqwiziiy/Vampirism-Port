package de.teamlapen.vampirism.world.loot.functions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.core.ModLoot;
import de.teamlapen.vampirism.util.OilUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Loot function {@code vampirism:set_oil}: applies either a fixed or random registered oil.
 */
public class SetOilFunction extends LootItemConditionalFunction {

    private final @Nullable IOil oil;
    private final boolean random;

    public SetOilFunction(LootItemCondition @NotNull [] conditions, @Nullable IOil oil, boolean random) {
        super(conditions);
        this.oil = oil;
        this.random = random;
    }

    @NotNull
    @Override
    public LootItemFunctionType getType() {
        return ModLoot.SET_OIL;
    }

    @NotNull
    @Override
    protected ItemStack run(@NotNull ItemStack stack, @NotNull LootContext context) {
        IOil selected = this.oil;
        if (this.random) {
            List<IOil> oils = StreamSupport.stream(VampirismRegistries.OILS.get().spliterator(), false).toList();
            selected = oils.stream()
                    .skip((long) (oils.size() * context.getRandom().nextDouble()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No oils registered"));
        }
        if (selected == null) {
            throw new IllegalStateException("Either random or oil must be set");
        }
        OilUtils.setOil(stack, selected);
        return stack;
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<SetOilFunction> {

        @Override
        public void serialize(@NotNull JsonObject json, @NotNull SetOilFunction function,
                              @NotNull JsonSerializationContext context) {
            super.serialize(json, function, context);
            if (function.random) {
                json.addProperty("random", true);
            } else if (function.oil != null) {
                ResourceLocation id = VampirismRegistries.OILS.get().getKey(function.oil);
                if (id == null) {
                    throw new IllegalStateException("Oil is not registered: " + function.oil);
                }
                json.addProperty("id", id.toString());
            } else {
                throw new IllegalStateException("Either random or oil must be set");
            }
        }

        @NotNull
        @Override
        public SetOilFunction deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context,
                                          LootItemCondition @NotNull [] conditions) {
            if (json.has("random") && GsonHelper.getAsBoolean(json, "random")) {
                return new SetOilFunction(conditions, null, true);
            }
            if (json.has("id")) {
                String id = GsonHelper.getAsString(json, "id");
                IOil oil = VampirismRegistries.OILS.get().get(ResourceLocation.tryParse(id));
                if (oil == null) {
                    throw new JsonSyntaxException("Unknown oil " + id);
                }
                return new SetOilFunction(conditions, oil, false);
            }
            throw new JsonSyntaxException("Either random or oil must be set");
        }
    }
}
