package de.teamlapen.lib.lib.util;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.function.Supplier;

public abstract class ModDisplayItemGenerator implements CreativeModeTab.DisplayItemsGenerator {
    protected CreativeModeTab.Output output;
    protected CreativeModeTab.ItemDisplayParameters parameters;
    protected final Set<ItemLike> items;

    public ModDisplayItemGenerator(Set<ItemLike> allItems) {
        this.items = allItems;
    }

    @Override
    public void accept(CreativeModeTab.@NotNull ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        this.output = output;
        this.parameters = parameters;
        this.addItemsToOutput();
        this.items.forEach(output::accept);
    }

    protected abstract void addItemsToOutput();

    protected void add(ItemLike item) {
        this.items.remove(item);
        output.accept(item);
    }

    protected void add(ItemStack item) {
        this.items.remove(item.getItem());
        output.accept(item);
    }

    protected void addItem(Supplier<? extends Item> item) {
        add(item.get());
    }

    protected void addBlock(Supplier<? extends Block> item) {
        add(item.get());
    }

    protected <T extends ItemLike & CreativeTabItemProvider> void addGen(Supplier<T> item) {
        this.items.remove(item.get());
        item.get().generateCreativeTab(this.parameters, this.output);
    }

    public interface CreativeTabItemProvider {
        void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters, CreativeModeTab.Output output);
    }
}
