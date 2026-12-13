package de.teamlapen.vampirism.core;

import com.google.common.collect.ImmutableSet;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.villager.VampirismVillagerTrades;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.Holder;

/** Forge-compatible Vampirism POIs, professions, and their trade pools. */
public final class ModVillage {
    public static PoiType HUNTER_TOTEM;
    public static PoiType VAMPIRE_TOTEM;
    public static PoiType NO_FACTION_TOTEM;
    public static PoiType CHURCH_ALTAR;

    public static VillagerProfession VAMPIRE_EXPERT;
    public static VillagerProfession HUNTER_EXPERT;
    public static VillagerProfession PRIEST;

    public static final VillagerTrades.ItemListing[] CONVERTED_TRADES =
            VampirismVillagerTrades.convertedVillagerTrades();

    private static boolean registered;

    private ModVillage() {
    }

    /** Call after blocks, items, and sounds have been registered. */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        HUNTER_TOTEM = PointOfInterestHelper.register(id("hunter_totem"), 1, 1,
                allStates(ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER, ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER_CRAFTED));
        VAMPIRE_TOTEM = PointOfInterestHelper.register(id("vampire_totem"), 1, 1,
                allStates(ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE, ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED));
        NO_FACTION_TOTEM = PointOfInterestHelper.register(id("no_faction_totem"), 1, 1,
                allStates(ModBlocks.TOTEM_TOP, ModBlocks.TOTEM_TOP_CRAFTED));
        CHURCH_ALTAR = PointOfInterestHelper.register(id("church_altar"), 1, 1,
                allStates(ModBlocks.ALTAR_CLEANSING));

        VAMPIRE_EXPERT = registerProfession("vampire_expert",
                holder -> holder.is(ModTags.PoiTypes.IS_VAMPIRE),
                holder -> holder.is(ModTags.PoiTypes.IS_VAMPIRE), null);
        HUNTER_EXPERT = registerProfession("hunter_expert",
                holder -> holder.is(ModTags.PoiTypes.IS_HUNTER),
                holder -> holder.is(ModTags.PoiTypes.IS_HUNTER), null);
        PRIEST = registerProfession("priest",
                holder -> holder.value() == CHURCH_ALTAR,
                holder -> holder.value() == CHURCH_ALTAR, ModSounds.BLESSING_MUSIC);

        registerTrades(VAMPIRE_EXPERT, VampirismVillagerTrades.vampireExpertTrades());
        registerTrades(HUNTER_EXPERT, VampirismVillagerTrades.hunterExpertTrades());
        registerTrades(PRIEST, VampirismVillagerTrades.priestTrades());
    }

    private static VillagerProfession registerProfession(String path,
                                                         Predicate<Holder<PoiType>> heldJobSite,
                                                         Predicate<Holder<PoiType>> acquirableJobSite,
                                                         net.minecraft.sounds.SoundEvent workSound) {
        ResourceLocation id = id(path);
        VillagerProfession profession = new VillagerProfession(id.toString(), heldJobSite, acquirableJobSite,
                ImmutableSet.<Item>of(), ImmutableSet.<Block>of(), workSound);
        return Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, id, profession);
    }

    private static void registerTrades(VillagerProfession profession,
                                      java.util.Map<Integer, VillagerTrades.ItemListing[]> tradesByLevel) {
        tradesByLevel.forEach((level, listings) -> TradeOfferHelper.registerVillagerOffers(profession, level,
                offers -> offers.addAll(Arrays.asList(listings))));
    }

    private static Set<BlockState> allStates(Block... blocks) {
        return Arrays.stream(blocks)
                .flatMap(block -> block.getStateDefinition().getPossibleStates().stream())
                .collect(ImmutableSet.toImmutableSet());
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }
}
