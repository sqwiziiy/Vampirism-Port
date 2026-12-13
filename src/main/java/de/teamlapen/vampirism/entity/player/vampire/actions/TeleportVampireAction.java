package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.AreaParticleCloudEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/**
 * Teleport action - teleports player to look target.
 * Fabric port of Forge TeleportVampireAction. F58 restores the source cloud and sounds after a successful teleport;
 * the existing Fabric range and cooldown behavior remains outside this bounded change.
 */
public class TeleportVampireAction extends DefaultVampireAction {

    public TeleportVampireAction() {
        super();
    }

    @Override
    public boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        Player player = vampire.getRepresentingPlayer();
        
        int dist = VampirismConfig.BALANCE.vaTeleportMaxDistance.get().intValue();
        if (vampire.getSkillHandler().isRefinementEquipped(ModRefinements.TELEPORT_DISTANCE.get())) {
            dist *= VampirismConfig.BALANCE.vrTeleportDistanceMod.get();
        }
        HitResult target = UtilLib.getPlayerLookingSpot(player, dist);
        
        double ox = player.getX();
        double oy = player.getY();
        double oz = player.getZ();
        
        if (target.getType() == HitResult.Type.MISS) {
            player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 1, 1);
            return false;
        }
        
        BlockPos pos = null;
        if (target.getType() == HitResult.Type.BLOCK) {
            if (player.getCommandSenderWorld().getBlockState(((BlockHitResult) target).getBlockPos()).blocksMotion()) {
                pos = ((BlockHitResult) target).getBlockPos().above();
            }
        } else if (target.getType() == HitResult.Type.ENTITY) {
            if (player.getCommandSenderWorld().getBlockState(((EntityHitResult) target).getEntity().blockPosition()).blocksMotion()) {
                pos = ((EntityHitResult) target).getEntity().blockPosition();
            }
        }
        
        if (pos != null) {
            player.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
            if (player.getCommandSenderWorld().containsAnyLiquid(player.getBoundingBox()) || 
                !player.getCommandSenderWorld().isUnobstructed(player)) {
                pos = null;
            }
        }
        
        if (pos == null) {
            player.setPos(ox, oy, oz);
            player.playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1, 1);
            return false;
        }
        
        if (player instanceof ServerPlayer playerMp) {
            playerMp.removeVehicle();
            playerMp.teleportTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
            if (playerMp.level() instanceof ServerLevel serverLevel) {
                AreaParticleCloudEntity cloud = ModEntities.PARTICLE_CLOUD.create(serverLevel);
                if (cloud != null) {
                    cloud.setPos(ox, oy, oz);
                    cloud.setRadius(0.7F);
                    cloud.setHeight(player.getBbHeight());
                    cloud.setDuration(5);
                    cloud.setSpawnRate(15.0F);
                    serverLevel.addFreshEntity(cloud);
                }
                serverLevel.playSound(null, ox, oy, oz, ModSounds.TELEPORT_AWAY, SoundSource.PLAYERS, 1.0F, 1.0F);
                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.TELEPORT_HERE, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        
        return true;
    }

    @Override
    public int getCooldown(@NotNull IVampirePlayer player) {
        return (int) ((player.getSkillHandler().isRefinementEquipped(ModRefinements.TELEPORT_DISTANCE.get()) ? 0.5D : 1.0D)
                * VampirismConfig.BALANCE.vaTeleportCooldown.get() * 20);
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaTeleportEnabled.get();
    }
}
