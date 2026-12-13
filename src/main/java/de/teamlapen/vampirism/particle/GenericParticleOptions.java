package de.teamlapen.vampirism.particle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.core.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/** Dynamic atlas-sprite, lifetime, color and velocity options for the generic particle. */
public record GenericParticleOptions(ResourceLocation texture, int maxAge, int color, float speed)
        implements ParticleOptions {

    public static final Codec<GenericParticleOptions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("t").forGetter(GenericParticleOptions::texture),
            Codec.INT.fieldOf("a").forGetter(GenericParticleOptions::maxAge),
            Codec.INT.fieldOf("c").forGetter(GenericParticleOptions::color),
            Codec.FLOAT.fieldOf("s").forGetter(GenericParticleOptions::speed)
    ).apply(instance, GenericParticleOptions::new));

    public static final ParticleOptions.Deserializer<GenericParticleOptions> DESERIALIZER =
            new ParticleOptions.Deserializer<>() {
                @Override
                public @NotNull GenericParticleOptions fromCommand(
                        @NotNull ParticleType<GenericParticleOptions> type,
                        @NotNull StringReader reader) throws CommandSyntaxException {
                    reader.expect(' ');
                    ResourceLocation texture = ResourceLocation.read(reader);
                    reader.expect(' ');
                    int maxAge = reader.readInt();
                    reader.expect(' ');
                    int color = reader.readInt();
                    float speed = 1.0F;
                    if (reader.canRead()) {
                        reader.expect(' ');
                        speed = reader.readFloat();
                    }
                    return new GenericParticleOptions(texture, maxAge, color, speed);
                }

                @Override
                public @NotNull GenericParticleOptions fromNetwork(
                        @NotNull ParticleType<GenericParticleOptions> type,
                        @NotNull FriendlyByteBuf buffer) {
                    return new GenericParticleOptions(buffer.readResourceLocation(), buffer.readVarInt(),
                            buffer.readVarInt(), buffer.readFloat());
                }
            };

    public GenericParticleOptions(ResourceLocation texture, int maxAge, int color) {
        this(texture, maxAge, color, 1.0F);
    }

    @Override
    public void writeToNetwork(@NotNull FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(texture);
        buffer.writeVarInt(maxAge);
        buffer.writeVarInt(color);
        buffer.writeFloat(speed);
    }

    @Override
    public @NotNull ParticleType<?> getType() {
        return ModParticles.GENERIC;
    }

    @Override
    public @NotNull String writeToString() {
        return BuiltInRegistries.PARTICLE_TYPE.getKey(getType()) + " " + texture + " " + maxAge + " " + color + " " + speed;
    }
}
