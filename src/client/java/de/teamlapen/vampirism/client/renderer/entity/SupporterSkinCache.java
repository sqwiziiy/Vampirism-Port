package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/** Client cache for the public player skins referenced by supporter profiles. */
@Environment(EnvType.CLIENT)
public final class SupporterSkinCache {
    public record Skin(ResourceLocation texture, boolean slimArms) {}

    private static final Skin DEFAULT_SKIN = new Skin(DefaultPlayerSkin.getDefaultSkin(), false);
    private static final Map<String, AtomicReference<Skin>> SKINS = new ConcurrentHashMap<>();

    private SupporterSkinCache() {}

    public static Skin get(String username) {
        if (username == null || username.isBlank() || "none".equals(username)) {
            return DEFAULT_SKIN;
        }
        return SKINS.computeIfAbsent(username, SupporterSkinCache::requestSkin).get();
    }

    private static AtomicReference<Skin> requestSkin(String username) {
        AtomicReference<Skin> result = new AtomicReference<>(DEFAULT_SKIN);
        SkullBlockEntity.updateGameprofile(new GameProfile(null, username), profile -> {
            Minecraft minecraft = Minecraft.getInstance();
            Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures =
                    minecraft.getSkinManager().getInsecureSkinInformation(profile);
            MinecraftProfileTexture skinTexture = textures.get(MinecraftProfileTexture.Type.SKIN);
            if (skinTexture != null) {
                result.set(new Skin(minecraft.getSkinManager().registerTexture(
                        skinTexture, MinecraftProfileTexture.Type.SKIN),
                        "slim".equals(skinTexture.getMetadata("model"))));
                return;
            }

            UUID profileId = profile.getId();
            if (profileId != null) {
                result.set(new Skin(DefaultPlayerSkin.getDefaultSkin(profileId),
                        "slim".equals(DefaultPlayerSkin.getSkinModelName(profileId))));
            }
        });
        return result;
    }
}
