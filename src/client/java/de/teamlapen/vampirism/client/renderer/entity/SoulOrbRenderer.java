package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.entity.SoulOrbEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class SoulOrbRenderer extends ThrownItemRenderer<SoulOrbEntity> {

    public SoulOrbRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(@NotNull SoulOrbEntity entity, @NotNull Frustum camera, double camX, double camY, double camZ) {
        boolean visible = true;
        if (Minecraft.getInstance().player != null) {
            visible = !entity.isInvisibleTo(Minecraft.getInstance().player);
        }
        return visible && super.shouldRender(entity, camera, camX, camY, camZ);
    }
}
