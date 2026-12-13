package de.teamlapen.vampirism.modcompat.guide;

import de.maxanier.guideapi.api.IPage;
import de.maxanier.guideapi.entry.EntryItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Simple bullet point text entry
 */
public class EntryText extends EntryItemStack {
    public EntryText(List<IPage> pageList, Component name) {
        super(pageList, name, new ItemStack(Items.WRITABLE_BOOK));
    }

}
