package de.teamlapen.vampirism.client.particle;

import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FlyingBloodParticle extends TextureSheetParticle {

    private final double destX;
    private final double destY;
    private final double destZ;
    private final boolean direct;

    public FlyingBloodParticle(@NotNull ClientLevel world, double posX, double posY, double posZ,
                               double destX, double destY, double destZ, int maxAge, boolean direct,
                               @NotNull SpriteSet sprites, float scale) {
        super(world, posX, posY, posZ);
        this.lifetime = maxAge;
        this.destX = destX;
        this.destY = destY;
        this.destZ = destZ;
        this.direct = direct;
        this.rCol = 0.95F;
        this.gCol = 0.05F;
        this.bCol = 0.05F;

        double wayX = destX - this.x;
        double wayY = destY - this.y;
        double wayZ = destZ - this.z;
        if (direct) {
            this.xd = wayX / maxAge;
            this.yd = wayY / maxAge;
            this.zd = wayZ / maxAge;
        } else {
            this.xd = (this.level.random.nextDouble() / 10 - 0.05) + wayX / lifetime;
            this.yd = (this.level.random.nextDouble() / 10 - 0.01) + wayY / lifetime;
            this.zd = (this.level.random.nextDouble() / 10 - 0.05) + wayZ / lifetime;
        }

        this.pickSprite(sprites);
        this.scale(scale);
        this.hasPhysics = false;
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        double wayX = destX - this.x;
        double wayY = destY - this.y;
        double wayZ = destZ - this.z;

        int ticksLeft = this.lifetime - this.age;
        if (direct || ticksLeft < this.lifetime / 1.2) {
            this.xd = wayX / ticksLeft;
            this.yd = wayY / ticksLeft;
            this.zd = wayZ / ticksLeft;
        }
        this.move(this.xd, this.yd, this.zd);

        if (++this.age >= this.lifetime) {
            this.remove();
        }
    }

    public static class Factory implements ParticleProvider<FlyingBloodParticleOptions> {
        private final SpriteSet sprites;

        public Factory(@NotNull SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public @Nullable Particle createParticle(@NotNull FlyingBloodParticleOptions options,
                                                 @NotNull ClientLevel world,
                                                 double x, double y, double z,
                                                 double xSpeed, double ySpeed, double zSpeed) {
            return new FlyingBloodParticle(world, x, y, z, options.targetX(), options.targetY(), options.targetZ(),
                    options.maxAge(), options.direct(), this.sprites, options.scale());
        }
    }
}
