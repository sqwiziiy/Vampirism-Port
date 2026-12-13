package de.teamlapen.vampirism.core;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.particle.FlyingBloodEntityParticleOptions;
import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public final class ModParticles {

    public static ParticleType<FlyingBloodParticleOptions> FLYING_BLOOD;
    public static ParticleType<FlyingBloodEntityParticleOptions> FLYING_BLOOD_ENTITY;
    public static ParticleType<GenericParticleOptions> GENERIC;

    private ModParticles() {
    }

    public static void register() {
        FLYING_BLOOD = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                new ResourceLocation("vampirism", "flying_blood"),
                new ParticleType<FlyingBloodParticleOptions>(false, FlyingBloodParticleOptions.DESERIALIZER) {
                    @Override
                    public @NotNull Codec<FlyingBloodParticleOptions> codec() {
                        return FlyingBloodParticleOptions.CODEC;
                    }
                });

        FLYING_BLOOD_ENTITY = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                new ResourceLocation("vampirism", "flying_blood_entity"),
                new ParticleType<FlyingBloodEntityParticleOptions>(false, FlyingBloodEntityParticleOptions.DESERIALIZER) {
                    @Override
                    public @NotNull Codec<FlyingBloodEntityParticleOptions> codec() {
                        return FlyingBloodEntityParticleOptions.CODEC;
                    }
                });

        GENERIC = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                new ResourceLocation("vampirism", "generic"),
                new ParticleType<GenericParticleOptions>(false, GenericParticleOptions.DESERIALIZER) {
                    @Override
                    public @NotNull Codec<GenericParticleOptions> codec() {
                        return GenericParticleOptions.CODEC;
                    }
                });
    }

    public static void spawnParticlesClient(Level worldIn, @NotNull ParticleOptions particle,
                                            double x, double y, double z,
                                            double xSpeed, double ySpeed, double zSpeed,
                                            int count, double maxDist, @NotNull RandomSource rand) {
        for (int i = 0; i < count; i++) {
            worldIn.addParticle(particle,
                    x + maxDist * (2 * rand.nextDouble() - 1),
                    y + (2 * rand.nextDouble() - 1) * maxDist,
                    z + (2 * rand.nextDouble() - 1) * maxDist,
                    xSpeed, ySpeed, zSpeed);
        }
    }

    public static void spawnParticlesClient(Level worldIn, @NotNull ParticleOptions particle,
                                            double x, double y, double z,
                                            int count, double maxDist, @NotNull RandomSource rand) {
        spawnParticlesClient(worldIn, particle, x, y, z, 0.0D, 0.0D, 0.0D, count, maxDist, rand);
    }

    public static void spawnParticleClient(@NotNull Level worldIn, @NotNull ParticleOptions particle,
                                           double x, double y, double z) {
        spawnParticleClient(worldIn, particle, x, y, z, 0.0D, 0.0D, 0.0D);
    }

    public static void spawnParticleClient(@NotNull Level worldIn, @NotNull ParticleOptions particle,
                                           double x, double y, double z,
                                           double xSpeed, double ySpeed, double zSpeed) {
        worldIn.addParticle(particle, x, y, z, xSpeed, ySpeed, zSpeed);
    }

    public static int spawnParticlesServer(Level worldIn, @NotNull ParticleOptions particle,
                                           double posX, double posY, double posZ,
                                           int particleCount, double xOffset, double yOffset,
                                           double zOffset, double speed) {
        if (worldIn instanceof ServerLevel serverLevel) {
            return serverLevel.sendParticles(particle, posX, posY, posZ, particleCount,
                    xOffset, yOffset, zOffset, speed);
        }
        return 0;
    }
}
