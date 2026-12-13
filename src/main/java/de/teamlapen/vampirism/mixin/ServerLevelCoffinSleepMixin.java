package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.CoffinSleepHandler;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireCrowdControlHandler;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * Phase 25G: Added VampireCrowdControlHandler.tick() to maintain Freeze and Fear effects.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelCoffinSleepMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void vampirism$skipCoffinSleepToNight(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        CoffinSleepHandler.trySkipToNight(level);
        
        // Phase 25G: Tick crowd control effects (Freeze, Fear)
        VampireCrowdControlHandler.tick(level);
    }
}
