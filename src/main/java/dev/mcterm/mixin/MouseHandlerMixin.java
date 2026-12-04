package dev.mcterm.mixin;

import dev.mcterm.client.RemoteScreen;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's MouseHandler#grabMouse() closes the current screen via Gui#setScreen(null).
 * That makes "grab the mouse and show a custom screen" impossible: the screen is gone the
 * moment we ask for a grabbed cursor. While ComputerScreen is entering grabbed mode we skip
 * that single call so the screen stays open.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Inject(
            method = "grabMouse",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"),
            cancellable = true)
    private void mccomputer$keepScreenOnGrab(CallbackInfo ci) {
        if (RemoteScreen.keepScreenOnGrab) {
            ci.cancel();
        }
    }
}
