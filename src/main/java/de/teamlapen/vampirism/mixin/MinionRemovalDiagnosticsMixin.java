package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.MinionLifecycleDiagnostics;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes the final vanilla removal reason without changing entity lifecycle behavior. */
@Mixin(Entity.class)
public abstract class MinionRemovalDiagnosticsMixin {
    @Inject(method = "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("HEAD"))
    private void vampirism$logMinionRemoval(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof MinionInventoryAccess minion) {
            MinionLifecycleDiagnostics.logRemoval(entity, minion, reason, "entity_set_removed");
        }
    }
}
