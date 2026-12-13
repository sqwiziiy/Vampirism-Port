package de.teamlapen.lib.proxy;

import de.teamlapen.lib.network.ClientboundUpdateEntityPacket;
import de.teamlapen.lib.util.ISoundReference;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface IProxy {

    @NotNull
    ISoundReference createMasterSoundReference(SoundEvent event, float volume, float pinch);

    @NotNull
    ISoundReference createSoundReference(SoundEvent event, SoundSource category, BlockPos pos, float volume, float pinch);

    @NotNull
    ISoundReference createSoundReference(SoundEvent event, SoundSource category, double x, double y, double z, float volume, float pinch);

    String getActiveLanguage();

    @Nullable
    Level getWorldFromKey(ResourceKey<Level> dimension);

    default void handleUpdateEntityPacket(ClientboundUpdateEntityPacket msg) {
    }
}
