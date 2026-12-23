package dev.nyx.forge.game.mixin;

import dev.nyx.forge.game.Bridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.Options", remap = false)
public abstract class OptionsMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void nyx$startFabric(CallbackInfo info) {
        Bridge.start();
    }
}
