package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * Item with different injection types.
 */
public class InjectionItem extends Item {
    private final TYPE type;

    public InjectionItem(@NotNull TYPE type) {
        super(new Properties());
        this.type = type;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (type == TYPE.SANGUINARE) {
            player.displayClientMessage(
                    Component.literal("Please use a ").append(Component.translatable(ModBlocks.MED_CHAIR.getDescriptionId())),
                    true
            );
        }
        return new InteractionResultHolder<>(InteractionResult.PASS, stack);
    }

    public enum TYPE implements StringRepresentable {
        EMPTY("empty"),
        GARLIC("garlic"),
        SANGUINARE("sanguinare"),
        ZOMBIE_BLOOD("zombie_blood");

        private final String name;

        TYPE(String name) {
            this.name = name;
        }

        public @NotNull String getName() {
            return this.getSerializedName();
        }

        @Override
        public @NotNull String getSerializedName() {
            return name;
        }
    }
}
