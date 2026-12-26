package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Fabric port of Forge's Dark Blood projectile action and its refinement effects. */
public class DarkBloodProjectileAction extends DefaultVampireAction {

    public DarkBloodProjectileAction() {
        super();
    }

    @Override
    public int getCooldown(@NotNull IVampirePlayer player) {
        // Round base decimal seconds upward to the next tick, without a binary floating-point
        // multiplication rounding an exact 0.05-second boundary up by an extra tick.
        int cooldown = BigDecimal.valueOf(VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get())
                .multiply(BigDecimal.valueOf(20)).setScale(0, RoundingMode.CEILING).intValueExact();
        if (player.getSkillHandler().isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_AOE.get())) {
            // Keep the existing refinement multiplication and narrowing to integer ticks so
            // previously valid whole-second settings retain exactly the same cooldown.
            cooldown *= VampirismConfig.BALANCE.vrDarkBloodProjectileAOECooldownMod.get();
        }
        return cooldown;
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaDarkBloodProjectileEnabled.get();
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    @Override
    protected boolean activate(@NotNull IVampirePlayer player, ActivationContext context) {
        Player shooter = player.getRepresentingPlayer();
        float directDamage = VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get().floatValue();
        float indirectDamage = directDamage * 0.5F;
        float speed = 0.95F;
        if (player.getSkillHandler().isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_DAMAGE.get())) {
            float modifier = VampirismConfig.BALANCE.vrDarkBloodProjectileDamageMod.get().floatValue();
            directDamage *= modifier;
            indirectDamage *= modifier;
        }
        if (player.getSkillHandler().isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_SPEED.get())) {
            speed = 1.4F;
        }

        if (player.getSkillHandler().isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_AOE.get())) {
            for (int i = 0; i < 32; i++) {
                Vec3 direction = getRotationVector(shooter.getViewXRot(1.0F), shooter.getViewYRot(1.0F) + i * 11.25F);
                DarkBloodProjectileEntity projectile = createProjectile(shooter, shooter.position(), 0.0D,
                        direction, false, 0.0F, 0.0F, 0.95F);
                projectile.setMaxTicks(7);
                projectile.excludeShooter();
                if (i == 0) {
                    projectile.setDamage(0.0F, directDamage);
                    projectile.explode(VampirismConfig.BALANCE.vrDarkBloodProjectileAOERange.get(), null);
                }
            }
        } else {
            boolean goThrough = player.getSkillHandler()
                    .isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_PENETRATION.get());
            createProjectile(shooter, shooter.position(), shooter.getEyeHeight() * 0.9D,
                    shooter.getViewVector(1.0F), goThrough, directDamage, indirectDamage, speed);
            if (player.getSkillHandler().isRefinementEquipped(ModRefinements.DARK_BLOOD_PROJECTILE_MULTI_SHOT.get())) {
                createProjectile(shooter, shooter.position(), shooter.getEyeHeight() * 0.9D,
                        getVectorForRotation(shooter.getViewXRot(1.0F), shooter.getViewYRot(1.0F) + 30.0F),
                        goThrough, directDamage, indirectDamage, speed);
                createProjectile(shooter, shooter.position(), shooter.getEyeHeight() * 0.9D,
                        getVectorForRotation(shooter.getViewXRot(1.0F), shooter.getViewYRot(1.0F) - 30.0F),
                        goThrough, directDamage, indirectDamage, speed);
            }
        }
        return true;
    }

    private @NotNull DarkBloodProjectileEntity createProjectile(@NotNull Player shooter, @NotNull Vec3 position,
            double height, @NotNull Vec3 direction, boolean goThrough, float directDamage,
            float indirectDamage, float speed) {
        DarkBloodProjectileEntity projectile = new DarkBloodProjectileEntity(shooter.getCommandSenderWorld(),
                position.x + direction.x, position.y + height, position.z + direction.z,
                direction.x, direction.y, direction.z);
        projectile.setMotionFactor(speed);
        projectile.setOwner(shooter);
        projectile.setDamage(directDamage, indirectDamage);
        if (goThrough) {
            projectile.setGothrough(true);
        }
        shooter.getCommandSenderWorld().addFreshEntity(projectile);
        return projectile;
    }

    private @NotNull Vec3 getRotationVector(float pitch, float yaw) {
        float f = pitch * ((float) Math.PI / 180.0F);
        float f1 = -yaw * ((float) Math.PI / 180.0F);
        float f2 = Mth.cos(f1);
        float f3 = Mth.sin(f1);
        float f4 = Mth.cos(f);
        return new Vec3(f3 * f4, 0.0D, f2 * f4);
    }

    private @NotNull Vec3 getVectorForRotation(float pitch, float yaw) {
        float f = pitch * ((float) Math.PI / 180.0F);
        float f1 = -yaw * ((float) Math.PI / 180.0F);
        float f2 = Mth.cos(f1);
        float f3 = Mth.sin(f1);
        float f4 = Mth.cos(f);
        float f5 = Mth.sin(f);
        return new Vec3(f3 * f4, -f5, f2 * f4);
    }
}
