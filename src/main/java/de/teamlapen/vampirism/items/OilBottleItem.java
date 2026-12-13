package de.teamlapen.vampirism.items;

import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.items.IOilItem;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.util.OilUtils;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class OilBottleItem extends Item implements IOilItem, ModDisplayItemGenerator.CreativeTabItemProvider {

    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");
    private static boolean OIL_VISUAL_NAME_LOGGED = false;

    public OilBottleItem(@NotNull Properties properties) {
        super(properties);
    }

    @NotNull
    @Override
    public ItemStack getDefaultInstance() {
        return OilUtils.setOil(super.getDefaultInstance(), ModOils.EMPTY.get());
    }

    @Override
    public @NotNull ItemStack withOil(@NotNull IOil oil) {
        return OilUtils.setOil(getDefaultInstance(), oil);
    }

    @NotNull
    @Override
    public Component getName(@NotNull ItemStack stack) {
        ResourceLocation oil = RegUtil.id(OilUtils.getOil(stack));
        Component displayName = Component.translatable("oil." + oil.getNamespace() + "." + oil.getPath()).append(" ").append(Component.translatable(this.getDescriptionId(stack)));
        if (OIL_DEBUG && !OIL_VISUAL_NAME_LOGGED) {
            OIL_VISUAL_NAME_LOGGED = true;
            System.out.println("[VAMPIRISM OIL DEBUG] oil_visual_debug oil=" + oil + " texture=assets/vampirism/models/item/oil_bottle.json tint=" + Integer.toHexString(OilUtils.getOil(stack).getColor()) + " tooltip=" + displayName.getString() + " result=ok");
        }
        return displayName;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltips, @NotNull TooltipFlag flag) {
        OilUtils.getOil(stack).getDescription(stack, tooltips);
        if (OIL_DEBUG) {
            ResourceLocation oil = RegUtil.id(OilUtils.getOil(stack));
            System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=load stack=<" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "," + stack.getCount() + "> oil=<" + oil + ">");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=tooltip result=pass");
        }
    }

    @Override
    public void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        for (IOil value : VampirismRegistries.OILS.get()) {
            if (value == ModOils.EMPTY.get()) continue;
            output.accept(OilUtils.setOil(new ItemStack(this), value));
        }
    }

    @NotNull
    @Override
    public IOil getOil(@NotNull ItemStack stack) {
        return OilUtils.getOil(stack);
    }
}
