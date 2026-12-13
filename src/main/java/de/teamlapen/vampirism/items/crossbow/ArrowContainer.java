package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.api.items.IArrowContainer;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Tech crossbow ammunition package.
 */
public class ArrowContainer extends Item implements IArrowContainer {

    private static final String TAG_ARROWS = "arrows";

    private final int maxCount;
    private final Predicate<ItemStack> arrowPredicate;

    public ArrowContainer(@NotNull Properties properties, int maxCount, @NotNull Predicate<ItemStack> arrowPredicate) {
        super(properties);
        this.maxCount = maxCount;
        this.arrowPredicate = arrowPredicate;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltips,
                                @NotNull TooltipFlag flag) {
        getArrows(stack).stream().map(ItemStack::getItem).collect(Collectors.groupingBy(item -> item))
                .forEach((item, items) -> tooltips.add(item.getName(item.getDefaultInstance()).copy()
                        .append(" " + items.size())));
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return super.getName(stack).copy().append(" (" + getArrows(stack).size() + "/" + maxCount + ")");
    }

    @Override
    public Collection<ItemStack> getArrows(@NotNull ItemStack container) {
        ListTag arrows = container.getOrCreateTag().getList(TAG_ARROWS, Tag.TAG_COMPOUND);
        return arrows.stream().map(tag -> ItemStack.of((CompoundTag) tag)).collect(Collectors.toList());
    }

    @Override
    public boolean addArrow(@NotNull ItemStack container, @NotNull ItemStack arrow) {
        CompoundTag tag = container.getOrCreateTag();
        ListTag arrows = tag.getList(TAG_ARROWS, Tag.TAG_COMPOUND);
        if (arrows.size() >= maxCount || !canContainArrow(container, arrow)) {
            return false;
        }
        ItemStack single = arrow.copy();
        single.setCount(1);
        arrows.add(single.save(new CompoundTag()));
        tag.put(TAG_ARROWS, arrows);
        return true;
    }

    @Override
    public void addArrows(@NotNull ItemStack container, @NotNull Collection<ItemStack> arrowStacks) {
        for (ItemStack arrowStack : arrowStacks) {
            if (!addArrow(container, arrowStack)) {
                return;
            }
        }
    }

    @Override
    public Collection<ItemStack> getAndRemoveArrows(@NotNull ItemStack container) {
        Collection<ItemStack> arrows = getArrows(container);
        removeArrows(container);
        return arrows;
    }

    @Override
    public void removeArrows(@NotNull ItemStack container) {
        container.getOrCreateTag().remove(TAG_ARROWS);
    }

    @Override
    public boolean removeArrow(@NotNull ItemStack container, @NotNull ItemStack arrow) {
        CompoundTag tag = container.getOrCreateTag();
        ListTag arrows = tag.getList(TAG_ARROWS, Tag.TAG_COMPOUND);
        for (int i = 0; i < arrows.size(); i++) {
            if (ItemStack.matches(ItemStack.of(arrows.getCompound(i)), arrow)) {
                arrows.remove(i);
                tag.put(TAG_ARROWS, arrows);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isDiscardedOnUse(@NotNull ItemStack container) {
        return false;
    }

    @Override
    public int getMaxArrows(@NotNull ItemStack container) {
        return maxCount;
    }

    @Override
    public boolean canBeRefilled(@NotNull ItemStack container) {
        return true;
    }

    @Override
    public boolean canContainArrow(@NotNull ItemStack container, @NotNull ItemStack arrow) {
        return arrowPredicate.test(arrow);
    }

    @Override
    public boolean overrideOtherStackedOnMe(@NotNull ItemStack container, @NotNull ItemStack otherStack,
                                            @NotNull Slot slot, @NotNull ClickAction action,
                                            @NotNull Player player, @NotNull SlotAccess access) {
        if (action == ClickAction.SECONDARY && slot.allowModification(player)) {
            if (!otherStack.isEmpty()) {
                int inserted = addArrows(container, otherStack);
                if (inserted > 0) {
                    playInsertSound(player);
                    otherStack.shrink(inserted);
                }
            }
            return true;
        }
        return false;
    }

    private int addArrows(@NotNull ItemStack container, @NotNull ItemStack otherStack) {
        int inserted = 0;
        if (otherStack.getItem() instanceof IVampirismCrossbowArrow<?> && canContainArrow(container, otherStack)) {
            inserted = Math.min(otherStack.getCount(), getMaxArrows(container) - getArrows(container).size());
            List<ItemStack> arrows = new ArrayList<>();
            for (int i = 0; i < inserted; i++) {
                ItemStack copy = otherStack.copy();
                copy.setCount(1);
                arrows.add(copy);
            }
            addArrows(container, arrows);
        }
        return inserted;
    }

    private void playInsertSound(@NotNull Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }
}
