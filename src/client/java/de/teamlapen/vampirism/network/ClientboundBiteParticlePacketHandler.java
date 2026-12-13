package de.teamlapen.vampirism.network;

import de.teamlapen.lib.lib.util.UtilLib;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/** Client-only rendering for the transient successful-bite particle event. */
@Environment(EnvType.CLIENT)
public final class ClientboundBiteParticlePacketHandler {

    private ClientboundBiteParticlePacketHandler() {}

    public static void install() {
        ClientboundBiteParticlePacket.clientHandler = ClientboundBiteParticlePacketHandler::handle;
    }

    private static void handle(@NotNull ClientboundBiteParticlePacket message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || message.biterEntityId() < 0 || message.victimEntityId() < 0) {
            return;
        }

        Entity rawBiter = minecraft.level.getEntity(message.biterEntityId());
        if (!(rawBiter instanceof Player biter)) {
            return;
        }

        Entity victim = minecraft.level.getEntity(message.victimEntityId());
        if (victim != null) {
            UtilLib.spawnParticles(minecraft.level, ParticleTypes.CRIT,
                    victim.getX(), victim.getY(), victim.getZ(),
                    biter.getX() - victim.getX(), biter.getY() - victim.getY(), biter.getZ() - victim.getZ(),
                    10, 1);
        }

        for (int i = 0; i < 16; i++) {
            Vec3 velocity = new Vec3((biter.getRandom().nextFloat() - 0.5D) * 0.1D,
                    Math.random() * 0.1D + 0.1D, 0.0D)
                    .xRot(-biter.getXRot() * (float) Math.PI / 180F)
                    .yRot(-biter.getYRot() * (float) Math.PI / 180F);
            double yOffset = (double) (-biter.getRandom().nextFloat()) * 0.6D - 0.3D;
            Vec3 position = new Vec3(((double) biter.getRandom().nextFloat() - 0.5D) * 0.3D,
                    yOffset, 0.6D)
                    .xRot(-biter.getXRot() * (float) Math.PI / 180.0F)
                    .yRot(-biter.getYRot() * (float) Math.PI / 180.0F)
                    .add(biter.getX(), biter.getY() + biter.getEyeHeight(), biter.getZ());

            minecraft.level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.APPLE)),
                    position.x, position.y, position.z, velocity.x, velocity.y + 0.05D, velocity.z);
        }
    }
}
