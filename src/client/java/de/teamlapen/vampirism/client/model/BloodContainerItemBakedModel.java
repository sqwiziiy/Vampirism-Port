package de.teamlapen.vampirism.client.model;

import de.teamlapen.vampirism.blockentity.BloodContainerItemModelState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Inventory-only wrapper that selects a pre-baked fluid overlay while retaining the base item model. */
public final class BloodContainerItemBakedModel implements BakedModel {
    private final BakedModel baseModel;
    private final ItemOverrides overrides;

    private BloodContainerItemBakedModel(BakedModel baseModel, ItemOverrides overrides) {
        this.baseModel = baseModel;
        this.overrides = overrides;
    }

    public static BakedModel wrap(BakedModel baseModel, BlockModel sourceModel, ModelBaker baker,
                                  BakedModel[] fluidModels) {
        BakedModel[] itemModels = new BakedModel[BloodContainerItemModelState.MODEL_STATES];
        itemModels[BloodContainerItemModelState.EMPTY] = baseModel;
        for (int level = 1; level <= BloodContainerItemModelState.FLUID_LEVELS; level++) {
            itemModels[level] = new CompositeItemModel(baseModel, fluidModels[level - 1]);
            itemModels[BloodContainerItemModelState.FLUID_LEVELS + level] =
                    new CompositeItemModel(baseModel, fluidModels[BloodContainerItemModelState.FLUID_LEVELS + level - 1]);
        }
        ItemOverrides overrides = new BloodContainerItemOverrides(baker, sourceModel, itemModels, baseModel);
        return new BloodContainerItemBakedModel(baseModel, overrides);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return baseModel.getQuads(state, side, random);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return baseModel.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return baseModel.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return baseModel.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return baseModel.isCustomRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return baseModel.getParticleIcon();
    }

    @Override
    public ItemTransforms getTransforms() {
        return baseModel.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    private static final class BloodContainerItemOverrides extends ItemOverrides {
        private final BakedModel[] models;
        private final BakedModel fallback;

        private BloodContainerItemOverrides(ModelBaker baker, BlockModel sourceModel, BakedModel[] models,
                                            BakedModel fallback) {
            super(baker, sourceModel, List.of());
            this.models = models;
            this.fallback = fallback;
        }

        @Override
        public BakedModel resolve(BakedModel originalModel, ItemStack stack, ClientLevel level,
                                  LivingEntity entity, int seed) {
            int state = BloodContainerItemModelState.fromStack(stack);
            return state >= 0 && state < models.length && models[state] != null ? models[state] : fallback;
        }
    }

    private static final class CompositeItemModel implements BakedModel {
        private final BakedModel base;
        private final Map<Direction, List<BakedQuad>> faceQuads = new EnumMap<>(Direction.class);
        private final List<BakedQuad> unculledQuads;

        private CompositeItemModel(BakedModel base, BakedModel fluid) {
            this.base = base;
            this.unculledQuads = combine(base, fluid, null);
            for (Direction direction : Direction.values()) {
                faceQuads.put(direction, combine(base, fluid, direction));
            }
        }

        private static List<BakedQuad> combine(BakedModel base, BakedModel fluid, Direction side) {
            List<BakedQuad> baseQuads = base.getQuads(null, side, RandomSource.create(0L));
            List<BakedQuad> fluidQuads = fluid.getQuads(null, side, RandomSource.create(0L));
            ArrayList<BakedQuad> combined = new ArrayList<>(baseQuads.size() + fluidQuads.size());
            combined.addAll(baseQuads);
            combined.addAll(fluidQuads);
            return List.copyOf(combined);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            if (state != null) {
                return base.getQuads(state, side, random);
            }
            return side == null ? unculledQuads : faceQuads.get(side);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return base.useAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return base.isGui3d();
        }

        @Override
        public boolean usesBlockLight() {
            return base.usesBlockLight();
        }

        @Override
        public boolean isCustomRenderer() {
            return base.isCustomRenderer();
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return base.getParticleIcon();
        }

        @Override
        public ItemTransforms getTransforms() {
            return base.getTransforms();
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
