package de.teamlapen.vampirism.api;

import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampireVision;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.level.material.Fluid;

/**
 * Holds constants (or at init set variables)
 */
public class VReference {

    /**
     * One blood in the players blood stats represents this amount of mB fluid blood
     */
    public static final int FOOD_TO_FLUID_BLOOD = 100;

    /**
     * Plant type for plants that grow on cursed earth;
     */
    public static final String VAMPIRE_PLANT_TYPE = "vampirism_vampire"; // TODO Phase 4: use Fabric plant type equivalent
    /**
     * Enchantment type for crossbows
     */
    /**
     * Enchantment type for crossbows.
     * TODO Phase 4: register a custom EnchantmentCategory via Fabric mixin enum extension for IVampirismCrossbow.
     */
    public static final EnchantmentCategory CROSSBOW_ENCHANTMENT = EnchantmentCategory.CROSSBOW;

    public static java.util.function.Supplier<Fluid> BLOOD; // TODO Phase 4: set to registry lookup for vampirism:blood fluid
    /**
     * Hunter creatures are of this creature type.
     */
    public static final MobCategory HUNTER_CREATURE_TYPE = MobCategory.valueOf("VAMPIRISM_PORT_HUNTER");

    /**
     * Vampire creatures are of this creature type.
     */
    public static final MobCategory VAMPIRE_CREATURE_TYPE = MobCategory.valueOf("VAMPIRISM_PORT_VAMPIRE");
    /**
     * Vampire creatures have this creature attribute.
     * Don't know why this exists alongside EnumCreatureType, but this is used by enchantments
     */
    @SuppressWarnings("InstantiationOfUtilityClass")
    public static MobType VAMPIRE_CREATURE_ATTRIBUTE = new MobType();
    /**
     * Vampire Player Faction
     * Filled during pre-init.
     */
    public static IPlayableFaction<IVampirePlayer> VAMPIRE_FACTION;
    /**
     * Hunter Player Faction
     * Filled during pre-init.
     */
    public static IPlayableFaction<IHunterPlayer> HUNTER_FACTION;
    public static IVampireVision vision_nightVision;
    public static IVampireVision vision_bloodVision;
}
