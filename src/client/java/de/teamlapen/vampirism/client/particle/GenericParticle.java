package de.teamlapen.vampirism.client.particle;

import de.teamlapen.vampirism.particle.GenericParticleOptions;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Renders the sprite selected by each individual particle option. */
@Environment(EnvType.CLIENT)
public final class GenericParticle extends TextureSheetParticle {

    private GenericParticle(ClientLevel level, double x, double y, double z,
                            double xSpeed, double ySpeed, double zSpeed,
                            GenericParticleOptions options, FabricSpriteProvider sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.lifetime = options.maxAge();
        this.xd *= options.speed();
        this.yd *= options.speed();
        this.zd *= options.speed();

        int color = options.color();
        this.rCol = (color >> 16 & 255) / 255.0F;
        this.gCol = (color >> 8 & 255) / 255.0F;
        this.bCol = (color & 255) / 255.0F;
        int alpha = color >> 24 & 255;
        if (alpha != 0) {
            this.alpha = alpha / 255.0F;
        }
        this.setSprite(sprites.getAtlas().getSprite(options.texture()));
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public static final class Factory implements ParticleProvider<GenericParticleOptions> {
        private final FabricSpriteProvider sprites;

        public Factory(FabricSpriteProvider sprites) {
            this.sprites = sprites;
        }

        @Override
        public @Nullable Particle createParticle(@NotNull GenericParticleOptions options,
                                                 @NotNull ClientLevel level,
                                                 double x, double y, double z,
                                                 double xSpeed, double ySpeed, double zSpeed) {
            return new GenericParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, options, sprites);
        }
    }
}
