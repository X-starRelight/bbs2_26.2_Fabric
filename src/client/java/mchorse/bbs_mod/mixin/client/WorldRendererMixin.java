package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSWorldEnvironment;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class WorldRendererMixin
{
    @ModifyArg(method = "lambda$render$0", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/blaze3d/textures/GpuTexture;D)V"), index = 1)
    private Vector4fc bbs$chromaClear(Vector4fc original)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        return environment.chroma() ? environment.color() : original;
    }

    @Inject(method = "addSkyPass", at = @At("HEAD"), cancellable = true)
    private void bbs$chromaSky(CallbackInfo info)
    {
        if (BBSWorldEnvironment.current().chroma())
        {
            info.cancel();
        }
    }
}
