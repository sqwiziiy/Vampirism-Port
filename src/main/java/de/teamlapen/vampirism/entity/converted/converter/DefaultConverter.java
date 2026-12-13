package de.teamlapen.vampirism.entity.converted.converter;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.api.entity.convertible.Converter;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import de.teamlapen.vampirism.core.ModConverters;
import de.teamlapen.vampirism.entity.converted.DefaultConvertingHandler;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public class DefaultConverter implements Converter {

    public static final Codec<DefaultConverter> CODEC = Codec.unit(new DefaultConverter());

    @Override
    public IConvertingHandler<?> createHandler() {
        return createHandler(null);
    }

    @Override
    public IConvertingHandler<?> createHandler(@Nullable ResourceLocation texture) {
        return new DefaultConvertingHandler<>(null, texture);
    }

    @Override
    public Codec<? extends Converter> codec() {
        return ModConverters.DEFAULT_CONVERTER.get();
    }
}
