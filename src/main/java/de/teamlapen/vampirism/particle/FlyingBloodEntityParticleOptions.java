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
import org.jetbrains.annotations.NotNull;

/**
 * Particle options for FlyingBloodEntityParticle
 * Stores entity ID to follow and movement mode
 */
public record FlyingBloodEntityParticleOptions(
        int entity,
        boolean direct
) implements ParticleOptions {

    /**
     * CODEC for data serialization
     */
    public static final Codec<FlyingBloodEntityParticleOptions> CODEC = RecordCodecBuilder.create((instance) -> instance
            .group(
                    Codec.INT.fieldOf("e").forGetter(FlyingBloodEntityParticleOptions::entity),
                    Codec.BOOL.fieldOf("d").forGetter(FlyingBloodEntityParticleOptions::direct))
            .apply(instance, FlyingBloodEntityParticleOptions::new));

    /**
     * DESERIALIZER for network packets and commands
     */
    public static final ParticleOptions.Deserializer<FlyingBloodEntityParticleOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @NotNull
        @Override
        public FlyingBloodEntityParticleOptions fromCommand(@NotNull ParticleType<FlyingBloodEntityParticleOptions> particleType, @NotNull StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            int entity = reader.readInt();
            reader.expect(' ');
            boolean direct = reader.readBoolean();
            return new FlyingBloodEntityParticleOptions(entity, direct);
        }

        @NotNull
        @Override
        public FlyingBloodEntityParticleOptions fromNetwork(@NotNull ParticleType<FlyingBloodEntityParticleOptions> particleType, @NotNull FriendlyByteBuf buffer) {
            return new FlyingBloodEntityParticleOptions(buffer.readVarInt(), buffer.readBoolean());
        }
    };

    @Override
    public void writeToNetwork(@NotNull FriendlyByteBuf buffer) {
        buffer.writeVarInt(entity);
        buffer.writeBoolean(direct);
    }

    @NotNull
    @Override
    public ParticleType<?> getType() {
        return ModParticles.FLYING_BLOOD_ENTITY;
    }

    @NotNull
    @Override
    public String writeToString() {
        return BuiltInRegistries.PARTICLE_TYPE.getKey(this.getType()) + " " + entity + " " + direct;
    }
}
