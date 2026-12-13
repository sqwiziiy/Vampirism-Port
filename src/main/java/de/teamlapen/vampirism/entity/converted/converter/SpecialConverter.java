package de.teamlapen.vampirism.entity.converted.converter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.api.entity.convertible.Converter;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import de.teamlapen.vampirism.api.entity.convertible.ICurableConvertedCreature;
import de.teamlapen.vampirism.core.ModConverters;
import de.teamlapen.vampirism.entity.converted.SpecialConvertingHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class SpecialConverter<T extends PathfinderMob, Z extends PathfinderMob & ICurableConvertedCreature<T>> implements Converter {

    public static final Codec<SpecialConverter<?, ?>> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("converted_type").forGetter(i -> i.convertedType)
    ).apply(instance, SpecialConverter::new));

    private final EntityType<Z> convertedType;

    @SuppressWarnings("unchecked")
    private SpecialConverter(EntityType<?> convertedType) {
        this.convertedType = (EntityType<Z>) convertedType;
    }

    public SpecialConverter(Supplier<? extends EntityType<Z>> convertedType) {
        this.convertedType = convertedType.get();
    }

    @Override
    public IConvertingHandler<?> createHandler() {
        return createHandler(null);
    }

    @Override
    public IConvertingHandler<?> createHandler(@Nullable ResourceLocation texture) {
        return new SpecialConvertingHandler<>(() -> this.convertedType, texture);
    }

    @Override
    public Codec<? extends Converter> codec() {
        return ModConverters.SPECIAL_CONVERTER.get();
    }
}
