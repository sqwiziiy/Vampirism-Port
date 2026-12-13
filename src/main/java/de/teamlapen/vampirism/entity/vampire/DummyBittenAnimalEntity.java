package de.teamlapen.vampirism.entity.vampire;

import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;

/**
 * Dummy spawner that creates a bitten animal and converts it shortly after spawn.
 */
public class DummyBittenAnimalEntity extends Mob {

    public static boolean spawnPredicate(EntityType<? extends DummyBittenAnimalEntity> entityType, @NotNull LevelAccessor world,
                                         MobSpawnType spawnReason, @NotNull BlockPos blockPos, RandomSource random) {
        return (world.getBlockState(blockPos.below()).getBlock() == Blocks.GRASS_BLOCK
                || world.getBlockState(blockPos.below()).is(ModTags.Blocks.CURSED_EARTH));
    }

    public static AttributeSupplier.Builder getAttributeBuilder() {
        return BasicVampireEntity.getAttributeBuilder();
    }

    public DummyBittenAnimalEntity(@NotNull EntityType<? extends DummyBittenAnimalEntity> type, @NotNull Level world) {
        super(type, world);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.tickCount > 4 && !this.level().isClientSide) {
            PathfinderMob entity;
            int rand = this.random.nextInt(3);
            entity = switch (rand) {
                case 0 -> EntityType.PIG.create(level());
                case 1 -> EntityType.SHEEP.create(level());
                default -> EntityType.COW.create(level());
            };
            if (entity == null) {
                return;
            }
            entity.copyPosition(this);
            IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(entity);
            if (creature != null && creature.canBecomeVampire()) {
                IConvertedCreature<?> converted = creature.makeVampire();
                if (converted instanceof ConvertedCreatureEntity<?> convertedCreature) {
                    convertedCreature.setCanDespawn();
                }
            }
            this.discard();
        }
    }
}
