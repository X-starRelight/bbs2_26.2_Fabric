package mchorse.bbs_mod.mixin.client.iris;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import mchorse.bbs_mod.graphics.shader.BBSMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder", priority = 2000, remap = false)
public class GlCommandEncoderMixin
{
    @Shadow
    private RenderPipeline lastPipeline;

    @Inject(method = "trySetup", at = @At("HEAD"), order = 900, remap = false)
    private void onTrySetup(CallbackInfoReturnable<Boolean> info)
    {
        if (BBSMesh.hasModelViewOverride())
        {
            /* Iris refreshes its normal and inverse matrices only when the pipeline binds. */
            this.lastPipeline = null;
        }
    }
}
