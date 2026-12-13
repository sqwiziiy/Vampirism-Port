package de.teamlapen.vampirism.client.particle;

import de.teamlapen.vampirism.particle.FlyingBloodEntityParticleOptions;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Flying blood particle that follows an entity
 * Used for ritual effects where particles need to track moving entities
 */
@Environment(EnvType.CLIENT)
public class FlyingBloodEntityParticle extends TextureSheetParticle {
    private static final int MAX_AGE = 60;

    private final @NotNull Entity entity;

    public FlyingBloodEntityParticle(@NotNull ClientLevel world, double posX, double posY, double posZ,
                                     @NotNull Entity entity, boolean direct, @NotNull SpriteSet sprites) {
        super(world, posX, posY, posZ, 0D, 0D, 0D);

        this.entity = entity;
        this.rCol = 0.95F;
        this.gCol = 0.05F;
        this.bCol = 0.05F;

        if (direct) {
            this.lifetime = MAX_AGE / 2;
        } else {
            this.lifetime = MAX_AGE;
        }

        if (direct) {
            this.xd = ((this.level.random.nextDouble() - 0.5F) / 5f);
            this.yd = (this.level.random.nextDouble() / 5f);
            this.zd = ((this.level.random.nextDouble() - 0.5F) / 5f);
        } else {
            this.xd = (this.level.random.nextDouble() - 0.5);
            this.yd = (this.level.random.nextDouble() + 0.2);
            this.zd = (this.level.random.nextDouble() - 0.5);
        }

        this.pickSprite(sprites);
        this.hasPhysics = false;
    }

    @NotNull
    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        double wayX = entity.getX() - this.x;
        double wayY = entity.getY() + entity.getEyeHeight() - this.y;
        double wayZ = entity.getZ() - this.z;

        int tleft = this.lifetime - this.age;
        if (tleft < this.lifetime / 2) {
            this.xd = wayX / tleft;
            this.yd = wayY / tleft;
            this.zd = wayZ / tleft;
        }

        this.move(this.xd, this.yd, this.zd);

        if (++this.age >= this.lifetime) {
            this.remove();
        }
    }

    @Environment(EnvType.CLIENT)
    public static class Factory implements ParticleProvider<FlyingBloodEntityParticleOptions> {
        private final SpriteSet sprites;

        public Factory(@NotNull SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Nullable
        @Override
        public Particle createParticle(@NotNull FlyingBloodEntityParticleOptions options,
                                       @NotNull ClientLevel world,
                                       double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            Entity e = world.getEntity(options.entity());
            if (e == null) {
                e = Minecraft.getInstance().player;
            }
            if (e == null) {
                e = Minecraft.getInstance().cameraEntity;
            }
            if (e == null) {
                return null;
            }
            return new FlyingBloodEntityParticle(world, x, y, z, e, options.direct(), this.sprites);
        }
    }
}
