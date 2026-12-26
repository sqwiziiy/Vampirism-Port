package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.VampirismComponentKeys;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Player.class)
public abstract class PlayerDbnoPoseMixin {
    // DBNO uses the sleeping dimensions but is not bed sleep. The normal player
    // pose tick otherwise dirties STANDING even on the server, after END_WORLD_TICK.
    // Preserve only an already-applied downed pose; never initiate or end an episode here.
    @ModifyArg(method = "updatePlayerPose()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setPose(Lnet/minecraft/world/entity/Pose;)V"),
            index = 0, require = 1)
    private Pose vampirism$preserveDownedPose(Pose vanilla) {
        Player player = (Player) (Object) this;
        if (vanilla == Pose.SLEEPING || player.getPose() != Pose.SLEEPING
                || !player.isAlive() || player.isSpectator()) return vanilla;
        var vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        return vampire != null && vampire.isDBNO() ? Pose.SLEEPING : vanilla;
    }
}
