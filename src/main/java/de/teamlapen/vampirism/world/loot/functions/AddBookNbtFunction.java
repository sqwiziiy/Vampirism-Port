package de.teamlapen.vampirism.world.loot.functions;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import de.teamlapen.vampirism.api.entity.VampireBookLootProvider;
import de.teamlapen.vampirism.core.ModLoot;
import de.teamlapen.vampirism.items.VampireBookItem;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Loot function {@code vampirism:add_book_nbt}.
 *
 * <p>Writes the book title and author selected for this loot context.
 */
public class AddBookNbtFunction extends LootItemConditionalFunction {

    public static @NotNull Builder<?> builder() {
        return simpleBuilder(AddBookNbtFunction::new);
    }

    public AddBookNbtFunction(LootItemCondition @NotNull [] conditions) {
        super(conditions);
    }

    @NotNull
    @Override
    public LootItemFunctionType getType() {
        return ModLoot.ADD_BOOK_NBT;
    }

    @NotNull
    @Override
    public ItemStack run(@NotNull ItemStack stack, @NotNull LootContext context) {
        Entity victim = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        Optional<String> bookId = victim instanceof VampireBookLootProvider provider
                ? provider.getBookLootId() : Optional.empty();
        VampireBookManager manager = VampireBookManager.getInstance();
        VampireBookManager.BookContext book = bookId
                .map(manager::getBookContextById)
                .orElseGet(() -> manager.getRandomBook(context.getRandom()));
        stack.setTag(VampireBookItem.createTagFromContext(book));
        return stack;
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<AddBookNbtFunction> {

        @NotNull
        @Override
        public AddBookNbtFunction deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context,
                                              LootItemCondition @NotNull [] conditions) {
            return new AddBookNbtFunction(conditions);
        }
    }
}
