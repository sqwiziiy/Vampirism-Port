package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.config.WorldConfigTemplate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;

@Mixin(Minecraft.class)
public abstract class NewWorldConfigTemplateMixin {
    // The audited new-world callers pass true; a world reopened from disk passes false.
    @Inject(method = "doWorldLoad", at = @At("HEAD"), require = 1)
    private void vampirism$initializeNewWorldTemplate(String levelId, LevelStorageSource.LevelStorageAccess storage,
                                                     PackRepository packs, WorldStem stem, boolean newWorld,
                                                     CallbackInfo ci) {
        if (!newWorld) return;
        try {
            WorldConfigTemplate.initializeNewWorld(storage.getLevelPath(LevelResource.ROOT));
        } catch (IOException | SecurityException invalid) {
            // Preserve the template and all existing world data, and report a skipped
            // template loudly without failing vanilla world creation.
            LogManager.getLogger("Vampirism Config").warn("New-world template not applied; vanilla creation continues", invalid);
            Minecraft client = (Minecraft) (Object) this;
            net.minecraft.client.gui.components.toasts.SystemToast.add(client.getToasts(),
                    net.minecraft.client.gui.components.toasts.SystemToast.SystemToastIds.WORLD_ACCESS_FAILURE,
                    Component.literal("Vampirism"), Component.translatable("gui.vampirism.config.template_failed"));
        }
    }
}
