package de.teamlapen.vampirism.items;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import org.jetbrains.annotations.NotNull;

/**
 * Base class for all Vampirism sword items.
 * Provides translation key normalization to remove tier suffixes (_normal, _enhanced, _ultimate).
 */
public class VampirismSwordItem extends SwordItem {
    private String translationKey;

    public VampirismSwordItem(@NotNull Tier material, int attackDamageIn, float attackSpeedIn, @NotNull Properties builder) {
        super(material, attackDamageIn, attackSpeedIn, builder);
    }

    @NotNull
    @Override
    protected String getOrCreateDescriptionId() {
        if (this.translationKey == null) {
            this.translationKey = super.getOrCreateDescriptionId().replaceAll("_normal|_enhanced|_ultimate", "");
        }
        return this.translationKey;
    }
}
