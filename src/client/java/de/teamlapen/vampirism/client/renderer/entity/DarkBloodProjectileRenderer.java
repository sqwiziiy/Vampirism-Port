package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Renderer for {@link DarkBloodProjectileEntity}.
 *
 * <p>This projectile has no visible model or texture; it relies entirely on
 * particle effects spawned server-side. The renderer is registered only to
 * satisfy {@link net.minecraft.client.renderer.entity.EntityRenderDispatcher}
 * which requires every registered EntityType to have a renderer present
 * client-side.
 *
 * <p>Ported from Forge {@code DarkBloodProjectileRenderer} (Vampirism 1.20.1).
 */
@Environment(EnvType.CLIENT)
public class DarkBloodProjectileRenderer extends EntityRenderer<DarkBloodProjectileEntity> {

    public DarkBloodProjectileRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context);
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull DarkBloodProjectileEntity entity) {
        // No texture — projectile is invisible (visual effect via particles only)
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }
}
