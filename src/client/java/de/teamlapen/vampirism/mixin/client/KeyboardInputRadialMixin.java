package de.teamlapen.vampirism.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.teamlapen.vampirism.client.gui.screens.SelectActionRadialScreen;
import de.teamlapen.vampirism.client.gui.screens.SelectMinionTaskRadialScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputRadialMixin {

    // The packaged 1.20.1 client loads this target under its intermediary name.
    // Using the exact intermediary selector avoids the client-source-set refmap
    // leaving the Mojang-mapped name unresolved at runtime.
    @Inject(method = "method_3129(ZF)V", at = @At("TAIL"), remap = false)
    private void vampirism$restoreGameplayMovementInRadial(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof SelectActionRadialScreen<?>)
                && !(minecraft.screen instanceof SelectMinionTaskRadialScreen)) {
            return;
        }

        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        Options options = minecraft.options;
        long window = minecraft.getWindow().getWindow();
        Input input = (Input) (Object) this;
        input.up = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyUp.saveString()).getValue());
        input.down = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyDown.saveString()).getValue());
        input.left = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyLeft.saveString()).getValue());
        input.right = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyRight.saveString()).getValue());
        input.forwardImpulse = input.up == input.down ? 0.0F : input.up ? 1.0F : -1.0F;
        input.leftImpulse = input.left == input.right ? 0.0F : input.left ? 1.0F : -1.0F;
        input.jumping = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyJump.saveString()).getValue());
        input.shiftKeyDown = InputConstants.isKeyDown(window, InputConstants.getKey(options.keyShift.saveString()).getValue());

        if (player.isMovingSlowly()) {
            input.leftImpulse *= 0.3F;
            input.forwardImpulse *= 0.3F;
        }
    }
}
