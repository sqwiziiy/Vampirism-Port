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

/**
 * Particle options for FlyingBloodParticle
 * Stores target coordinates, lifetime, movement mode, texture and scale
 */
public record FlyingBloodParticleOptions(
        int maxAge,
        boolean direct,
        double targetX,
        double targetY,
        double targetZ,
        ResourceLocation texture,
        float scale
) implements ParticleOptions {

    /**
     * CODEC for data serialization
     */
    public static final Codec<FlyingBloodParticleOptions> CODEC = RecordCodecBuilder.create((instance) -> instance
            .group(
                    Codec.INT.fieldOf("ma").forGetter(FlyingBloodParticleOptions::maxAge),
                    Codec.BOOL.fieldOf("d").forGetter(FlyingBloodParticleOptions::direct),
                    Codec.DOUBLE.fieldOf("tx").forGetter(FlyingBloodParticleOptions::targetX),
                    Codec.DOUBLE.fieldOf("ty").forGetter(FlyingBloodParticleOptions::targetY),
                    Codec.DOUBLE.fieldOf("tz").forGetter(FlyingBloodParticleOptions::targetZ),
                    ResourceLocation.CODEC.fieldOf("tex").forGetter(FlyingBloodParticleOptions::texture),
                    Codec.FLOAT.fieldOf("s").forGetter(FlyingBloodParticleOptions::scale))
            .apply(instance, FlyingBloodParticleOptions::new));

    /**
     * DESERIALIZER for network packets and commands
     */
    public static final ParticleOptions.Deserializer<FlyingBloodParticleOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @NotNull
        @Override
        public FlyingBloodParticleOptions fromCommand(@NotNull ParticleType<FlyingBloodParticleOptions> particleType, @NotNull StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            int maxAge = reader.readInt();
            reader.expect(' ');
            boolean direct = reader.readBoolean();
            reader.expect(' ');
            double targetX = reader.readDouble();
            reader.expect(' ');
            double targetY = reader.readDouble();
            reader.expect(' ');
            double targetZ = reader.readDouble();
            reader.expect(' ');
            ResourceLocation texture = ResourceLocation.read(reader);
            reader.expect(' ');
            float scale = reader.readFloat();
            return new FlyingBloodParticleOptions(maxAge, direct, targetX, targetY, targetZ, texture, scale);
        }

        @NotNull
        @Override
        public FlyingBloodParticleOptions fromNetwork(@NotNull ParticleType<FlyingBloodParticleOptions> particleType, @NotNull FriendlyByteBuf buffer) {
            return new FlyingBloodParticleOptions(
                    buffer.readVarInt(),
                    buffer.readBoolean(),
                    buffer.readDouble(),
                    buffer.readDouble(),
                    buffer.readDouble(),
                    buffer.readResourceLocation(),
                    buffer.readFloat()
            );
        }
    };

    @Override
    public void writeToNetwork(@NotNull FriendlyByteBuf buffer) {
        buffer.writeVarInt(maxAge);
        buffer.writeBoolean(direct);
        buffer.writeDouble(targetX);
        buffer.writeDouble(targetY);
        buffer.writeDouble(targetZ);
        buffer.writeResourceLocation(texture);
        buffer.writeFloat(scale);
    }

    @NotNull
    @Override
    public ParticleType<?> getType() {
        return ModParticles.FLYING_BLOOD;
    }

    @NotNull
    @Override
    public String writeToString() {
        return BuiltInRegistries.PARTICLE_TYPE.getKey(this.getType()) + " " + maxAge + " " + direct + " " + targetX + " " + targetY + " " + targetZ + " " + texture + " " + scale;
    }
}
