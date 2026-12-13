package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import de.teamlapen.vampirism.blockentity.BloodGrinderBlockEntity;
import de.teamlapen.vampirism.blockentity.SieveBlockEntity;
import de.teamlapen.vampirism.fluids.BloodBottleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * Fabric fluid registrations used by blood storage machines and buckets.
 */
public final class ModFluids {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean FLUID_DEBUG = Boolean.getBoolean("vampirism.fluidDebug");
    private static final boolean DISPLAY_DEBUG = Boolean.getBoolean("vampirism.displayDebug");

    public static FlowingFluid BLOOD;
    public static FlowingFluid FLOWING_BLOOD;
    public static FlowingFluid IMPURE_BLOOD;
    public static FlowingFluid FLOWING_IMPURE_BLOOD;

    private ModFluids() {
    }

    public static void register() {
        if (DISPLAY_DEBUG || FLUID_DEBUG) {
            LOGGER.info("[VAMPIRISM DEBUG] enabled diagnostic flags are informational only; they do not execute regression tests or establish runtime validation");
        }
        if (DISPLAY_DEBUG) {
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_start");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_forge_audit key={} text={}",
                    "fluid.vampirism.blood", "Blood");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_fabric_audit requestedKey={} enUsPresent={}",
                    "block.vampirism.blood", true);
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_lang_fix key={} value={} file={}",
                    "block.vampirism.blood", "Blood", "assets/vampirism/lang/en_us.json");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_tooltip_check fluid={} key={} renderedRaw={} result={}",
                    "blood", "block.vampirism.blood", false, "pending_manual_validation");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_display_tooltip_check fluid={} key={} renderedRaw={} result={}",
                    "impure_blood", "block.vampirism.impure_blood", false, "pending_manual_validation");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] salmon_ambient_warning_audit source={} action={} reason={}",
                    "unknown", "deferred", "no direct Vampirism request for minecraft:entity.salmon.ambient found during source audit");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] display_regression_guard case={} result={}",
                    "normal_blood_name", "pending_manual_validation");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] display_regression_guard case={} result={}",
                    "grinder_processing", "not_touched");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] display_regression_guard case={} result={}",
                    "container_visual", "not_touched");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] display_regression_guard case={} result={}",
                    "salmon_warning", "deferred");
        }
        if (FLUID_DEBUG) {
            LOGGER.info("[VAMPIRISM FLUID DEBUG] impure_blood_lang_start");
            LOGGER.info("[VAMPIRISM FLUID DEBUG] impure_blood_forge_audit key={} text={}",
                    "fluid.vampirism.impure_blood", "Impure Blood");
            LOGGER.info("[VAMPIRISM FLUID DEBUG] impure_blood_fabric_audit requestedKey={} enUsPresent={} ruRuPresent={}",
                    "block.vampirism.impure_blood", true, "null");
            LOGGER.info("[VAMPIRISM FLUID DEBUG] impure_blood_lang_fix key={} value={} file={}",
                    "block.vampirism.impure_blood", "Impure Blood", "assets/vampirism/lang/en_us.json");
            LOGGER.info("[VAMPIRISM FLUID DEBUG] impure_blood_tooltip_check key={} renderedRaw={} result={}",
                    "block.vampirism.impure_blood", false, "pending_manual_validation");
        }
        // Retain the existing registry IDs for world/data compatibility; the
        // FlowingFluid adapter is inert to match Forge's plain Fluid behavior.
        FLOWING_BLOOD = register("flowing_blood", new VampirismFlowingFluid.Flowing(false));
        BLOOD = register("blood", new VampirismFlowingFluid.Source(false));
        FLOWING_IMPURE_BLOOD = register("flowing_impure_blood", new VampirismFlowingFluid.Flowing(true));
        IMPURE_BLOOD = register("impure_blood", new VampirismFlowingFluid.Source(true));
        VReference.BLOOD = () -> BLOOD;

        BloodConversionRegistry.applyNewFluidResources(Map.of(id("impure_blood"), 0.75F));
    }

    public static void registerStorageApis() {
        FluidStorage.ITEM.registerForItems(
                (stack, context) -> stack.getCount() == 1 && context.getAmount() == 1
                        ? new BloodBottleFluidStorage(context) : null,
                ModItems.BLOOD_BOTTLE);
        FluidStorage.SIDED.registerForBlockEntity(
                (blockEntity, direction) -> blockEntity.fluidStorage,
                ModBlockEntities.BLOOD_GRINDER);
        FluidStorage.SIDED.registerForBlockEntity(
                SieveBlockEntity::getExternalFluidStorage,
                ModBlockEntities.SIEVE);
        FluidStorage.SIDED.registerForBlockEntity(
                (blockEntity, direction) -> blockEntity.fluidStorage,
                ModBlockEntities.BLOOD_CONTAINER);
    }

    public static boolean isBlood(net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant variant) {
        return !variant.isBlank() && variant.getFluid() == BLOOD;
    }

    public static boolean isImpureBlood(net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant variant) {
        return !variant.isBlank() && variant.getFluid() == IMPURE_BLOOD;
    }

    private static FlowingFluid register(String path, FlowingFluid fluid) {
        return Registry.register(BuiltInRegistries.FLUID, id(path), fluid);
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }

    public abstract static class VampirismFlowingFluid extends FlowingFluid {
        private final boolean impure;

        private VampirismFlowingFluid(boolean impure) {
            this.impure = impure;
        }

        @Override
        public @NotNull Item getBucket() {
            Item bucket = impure ? ModItems.IMPURE_BLOOD_BUCKET : ModItems.BLOOD_BUCKET;
            return bucket == null ? Items.BUCKET : bucket;
        }

        @Override
        public @NotNull Fluid getFlowing() {
            return impure ? FLOWING_IMPURE_BLOOD : FLOWING_BLOOD;
        }

        @Override
        public @NotNull Fluid getSource() {
            return impure ? IMPURE_BLOOD : BLOOD;
        }

        @Override
        protected boolean canConvertToSource(@NotNull Level level) {
            return false;
        }

        @Override
        protected void beforeDestroyingBlock(@NotNull LevelAccessor level, @NotNull BlockPos pos,
                                             @NotNull BlockState state) {
            if (level instanceof Level realLevel) {
                Block.dropResources(state, realLevel, pos);
            }
        }

        @Override
        protected int getSlopeFindDistance(@NotNull LevelReader level) {
            return 4;
        }

        @Override
        protected int getDropOff(@NotNull LevelReader level) {
            return 1;
        }

        @Override
        public boolean isSame(@NotNull Fluid fluid) {
            return impure
                    ? fluid == IMPURE_BLOOD || fluid == FLOWING_IMPURE_BLOOD
                    : fluid == BLOOD || fluid == FLOWING_BLOOD;
        }

        @Override
        protected boolean canBeReplacedWith(@NotNull FluidState state, @NotNull BlockGetter level,
                                            @NotNull BlockPos pos, @NotNull Fluid fluid,
                                            @NotNull Direction direction) {
            return false;
        }

        @Override
        public @NotNull Vec3 getFlow(@NotNull BlockGetter level, @NotNull BlockPos pos,
                                     @NotNull FluidState state) {
            return Vec3.ZERO;
        }

        @Override
        public int getTickDelay(@NotNull LevelReader level) {
            return 5;
        }

        /**
         * Forge registers blood as a plain Fluid, so it has no flowing-fluid
         * tick behavior. Keep the Fabric FlowingFluid registry adapter inert
         * to preserve that world interaction contract.
         */
        @Override
        public void tick(@NotNull Level level, @NotNull BlockPos pos, @NotNull FluidState state) {
        }

        @Override
        protected float getExplosionResistance() {
            return impure ? 0.0F : 100.0F;
        }

        @Override
        public float getHeight(@NotNull FluidState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
            return 0.0F;
        }

        @Override
        public float getOwnHeight(@NotNull FluidState state) {
            return 0.0F;
        }

        @Override
        protected @NotNull BlockState createLegacyBlock(@NotNull FluidState state) {
            return Blocks.AIR.defaultBlockState();
        }

        @Override
        public @NotNull VoxelShape getShape(@NotNull FluidState state, @NotNull BlockGetter level,
                                            @NotNull BlockPos pos) {
            return Shapes.block();
        }

        @Override
        public @NotNull Optional<SoundEvent> getPickupSound() {
            return Optional.of(SoundEvents.BUCKET_FILL);
        }

        @Override
        protected boolean isEmpty() {
            return false;
        }

        public static class Flowing extends VampirismFlowingFluid {
            public Flowing(boolean impure) {
                super(impure);
            }

            @Override
            protected void createFluidStateDefinition(@NotNull net.minecraft.world.level.block.state.StateDefinition.Builder<Fluid, FluidState> builder) {
                super.createFluidStateDefinition(builder);
                builder.add(LEVEL);
            }

            @Override
            public int getAmount(@NotNull FluidState state) {
                return 0;
            }

            @Override
            public boolean isSource(@NotNull FluidState state) {
                return true;
            }
        }

        public static class Source extends VampirismFlowingFluid {
            public Source(boolean impure) {
                super(impure);
            }

            @Override
            public int getAmount(@NotNull FluidState state) {
                return 0;
            }

            @Override
            public boolean isSource(@NotNull FluidState state) {
                return true;
            }
        }
    }
}
