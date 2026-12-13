package de.teamlapen.vampirism.core;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.convertible.Converter;
import de.teamlapen.vampirism.entity.converted.converter.DefaultConverter;
import de.teamlapen.vampirism.entity.converted.converter.SpecialConverter;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Registers entity converter codecs into vampirism:converting_handler.
 *
 * <p>This is the Fabric equivalent of Forge ModEntities.CONVERTING_HELPER
 * entries "default" and "special".
 */
public final class ModConverters {

    public static Supplier<Codec<? extends Converter>> DEFAULT_CONVERTER;
    public static Supplier<Codec<? extends Converter>> SPECIAL_CONVERTER;

    private ModConverters() {
    }

    public static void register() {
        Registry<Codec<? extends Converter>> registry = VampirismRegistries.ENTITY_CONVERTER.get();
        DEFAULT_CONVERTER = reg(registry, "default", DefaultConverter.CODEC);
        SPECIAL_CONVERTER = reg(registry, "special", SpecialConverter.CODEC);
    }

    private static <T extends Codec<? extends Converter>> Supplier<T> reg(Registry<Codec<? extends Converter>> registry,
                                                                          String path,
                                                                          T value) {
        Registry.register(registry, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path), value);
        return () -> value;
    }
}