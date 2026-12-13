package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.blockentity.AltarInfusionBlockEntity;
import de.teamlapen.vampirism.blockentity.AltarInspirationBlockEntity;
import de.teamlapen.vampirism.blockentity.AlchemyTableBlockEntity;
import de.teamlapen.vampirism.blockentity.AlchemicalCauldronBlockEntity;
import de.teamlapen.vampirism.blockentity.BatCageBlockEntity;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.blockentity.BloodGrinderBlockEntity;
import de.teamlapen.vampirism.blockentity.CoffinBlockEntity;
import de.teamlapen.vampirism.blockentity.FogDiffuserBlockEntity;
import de.teamlapen.vampirism.blockentity.GarlicDiffuserBlockEntity;
import de.teamlapen.vampirism.blockentity.MotherTrophyBlockEntity;
import de.teamlapen.vampirism.blockentity.PedestalBlockEntity;
import de.teamlapen.vampirism.blockentity.PotionTableBlockEntity;
import de.teamlapen.vampirism.blockentity.SieveBlockEntity;
import de.teamlapen.vampirism.blockentity.SunscreenBeaconBlockEntity;
import de.teamlapen.vampirism.blockentity.TentBlockEntity;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.blockentity.MotherBlockEntity;
import de.teamlapen.vampirism.blockentity.VulnerableRemainsBlockEntity;
import de.teamlapen.vampirism.blockentity.VampireBeaconBlockEntity;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * BlockEntity type registration for Vampirism Fabric Port.
 *
 * <p>Phase 11C: CoffinBlockEntity — required by all 16 CoffinBlock colour variants.
 * Must be registered AFTER ModBlocks.register() so that COFFIN_BLOCKS is populated.
 *
 * <p>Phase 12A: AltarInfusionBlockEntity added.
 */
public final class ModBlockEntities {

    /**
     * Shared BlockEntityType for all coffin colour variants.
     * Covers all 16 DyeColor variants registered in {@link ModBlocks}.
     */
    public static BlockEntityType<CoffinBlockEntity> COFFIN;

    /** BlockEntityType for the Altar of Infusion. Registered in Phase 12A. */
    public static BlockEntityType<AltarInfusionBlockEntity> ALTAR_INFUSION;
    
    /** BlockEntityType for the Altar of Inspiration. Registered in Phase 13A7f. */
    public static BlockEntityType<AltarInspirationBlockEntity> ALTAR_INSPIRATION;
    
    public static BlockEntityType<BloodContainerBlockEntity> BLOOD_CONTAINER;
    public static BlockEntityType<PedestalBlockEntity> BLOOD_PEDESTAL;
    public static BlockEntityType<BatCageBlockEntity> BAT_CAGE;
    
    /** Phase 15B: Blood Grinder BlockEntity */
    public static BlockEntityType<BloodGrinderBlockEntity> BLOOD_GRINDER;
    
    /** Phase 15B: Blood Sieve BlockEntity */
    public static BlockEntityType<SieveBlockEntity> SIEVE;

    /** Phase 15D: Alchemical Cauldron BlockEntity */
    public static BlockEntityType<AlchemicalCauldronBlockEntity> ALCHEMICAL_CAULDRON;

    /** Phase 17A: Village totem top BlockEntity. */
    public static BlockEntityType<TotemBlockEntity> TOTEM;

    /** Phase 67C: Tent BlockEntity (hunter spawner). */
    public static BlockEntityType<TentBlockEntity> TENT;

    /** Phase 67D: Ancient Trophy block entity for the animated ghost trophy renderer. */
    public static BlockEntityType<MotherTrophyBlockEntity> MOTHER_TROPHY;
    public static BlockEntityType<MotherBlockEntity> MOTHER;
    public static BlockEntityType<VulnerableRemainsBlockEntity> VULNERABLE_REMAINS;

    /** Phase 42: Garlic Diffuser BlockEntity — handles garlic radius and fuel. */
    public static BlockEntityType<GarlicDiffuserBlockEntity> GARLIC_DIFFUSER;

    /** Phase 42: Potion Table BlockEntity (stub — brewing logic deferred). */
    public static BlockEntityType<PotionTableBlockEntity> POTION_TABLE;
    public static BlockEntityType<AlchemyTableBlockEntity> ALCHEMY_TABLE;
    public static BlockEntityType<FogDiffuserBlockEntity> FOG_DIFFUSER;
    public static BlockEntityType<SunscreenBeaconBlockEntity> SUNSCREEN_BEACON;
    public static BlockEntityType<VampireBeaconBlockEntity> VAMPIRE_BEACON;

    private ModBlockEntities() {}

    /**
     * Registers all block entity types.
     * Must be called from {@link de.teamlapen.vampirism.VampirismModFabric#registerContent()}
     * AFTER {@link ModBlocks#register()} so that {@link CoffinBlock#COFFIN_BLOCKS} is populated.
     */
    public static void register() {
        Block[] coffinBlocks = CoffinBlock.COFFIN_BLOCKS.values().toArray(new Block[0]);
        COFFIN = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "coffin"),
                BlockEntityType.Builder.of(CoffinBlockEntity::new, coffinBlocks).build(null)
        );

        // Phase 12A: AltarInfusionBlockEntity
        ALTAR_INFUSION = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "altar_infusion"),
                BlockEntityType.Builder.of(AltarInfusionBlockEntity::new, ModBlocks.ALTAR_INFUSION).build(null)
        );

        // Phase 13A7f: AltarInspirationBlockEntity
        ALTAR_INSPIRATION = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "altar_inspiration"),
                BlockEntityType.Builder.of(AltarInspirationBlockEntity::new, ModBlocks.ALTAR_INSPIRATION).build(null)
        );

        BLOOD_CONTAINER = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "blood_container"),
                BlockEntityType.Builder.of(BloodContainerBlockEntity::new, ModBlocks.BLOOD_CONTAINER).build(null)
        );

        BLOOD_PEDESTAL = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "blood_pedestal"),
                BlockEntityType.Builder.of(PedestalBlockEntity::new, ModBlocks.BLOOD_PEDESTAL).build(null)
        );

        BAT_CAGE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "bat_cage"),
                BlockEntityType.Builder.of(BatCageBlockEntity::new, ModBlocks.BAT_CAGE).build(null)
        );

        // Phase 15B: Blood Grinder
        BLOOD_GRINDER = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "blood_grinder"),
                BlockEntityType.Builder.of(BloodGrinderBlockEntity::new, ModBlocks.BLOOD_GRINDER).build(null)
        );

        // Phase 15B: Blood Sieve
        SIEVE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "sieve"),
                BlockEntityType.Builder.of(SieveBlockEntity::new, ModBlocks.BLOOD_SIEVE).build(null)
        );

        ALCHEMICAL_CAULDRON = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "alchemical_cauldron"),
                BlockEntityType.Builder.of(AlchemicalCauldronBlockEntity::new, ModBlocks.ALCHEMICAL_CAULDRON).build(null)
        );

        TOTEM = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "totem"),
                BlockEntityType.Builder.of(TotemBlockEntity::new,
                        ModBlocks.TOTEM_TOP,
                        ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE,
                        ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER,
                        ModBlocks.TOTEM_TOP_CRAFTED,
                        ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED,
                        ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER_CRAFTED).build(null)
        );

        // Phase 67C: Tent BlockEntity (hunter spawner for 2x2 tent main block)
        TENT = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "tent"),
                BlockEntityType.Builder.of(TentBlockEntity::new, ModBlocks.TENT_MAIN).build(null)
        );

        MOTHER_TROPHY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "mother_trophy"),
                BlockEntityType.Builder.of(MotherTrophyBlockEntity::new, ModBlocks.MOTHER_TROPHY).build(null)
        );

        MOTHER = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "mother"),
                BlockEntityType.Builder.of(MotherBlockEntity::new, ModBlocks.MOTHER).build(null)
        );

        VULNERABLE_REMAINS = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "vulnerable_remains"),
                BlockEntityType.Builder.of(VulnerableRemainsBlockEntity::new, ModBlocks.ACTIVE_VULNERABLE_REMAINS).build(null)
        );

        // Phase 42: Garlic Diffuser (all three tiers share one BlockEntityType)
        GARLIC_DIFFUSER = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "garlic_diffuser"),
                BlockEntityType.Builder.of(GarlicDiffuserBlockEntity::new,
                        ModBlocks.GARLIC_DIFFUSER_NORMAL,
                        ModBlocks.GARLIC_DIFFUSER_IMPROVED,
                        ModBlocks.GARLIC_DIFFUSER_WEAK).build(null)
        );

        // Phase 42: Potion Table (stub BE — brewing deferred)
        POTION_TABLE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "potion_table"),
                BlockEntityType.Builder.of(PotionTableBlockEntity::new,
                        ModBlocks.POTION_TABLE).build(null)
        );

        ALCHEMY_TABLE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "alchemical_table"),
                BlockEntityType.Builder.of(AlchemyTableBlockEntity::new,
                        ModBlocks.ALCHEMY_TABLE).build(null)
        );

        FOG_DIFFUSER = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "fog_diffuser"),
                BlockEntityType.Builder.of(FogDiffuserBlockEntity::new,
                        ModBlocks.FOG_DIFFUSER).build(null)
        );

        SUNSCREEN_BEACON = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "sunscreen_beacon"),
                BlockEntityType.Builder.of(SunscreenBeaconBlockEntity::new,
                        ModBlocks.SUNSCREEN_BEACON).build(null)
        );

        VAMPIRE_BEACON = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation("vampirism", "vampire_beacon"),
                BlockEntityType.Builder.of(VampireBeaconBlockEntity::new,
                        ModBlocks.VAMPIRE_BEACON).build(null)
        );
    }
}
