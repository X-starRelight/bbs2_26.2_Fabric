package mchorse.bbs_mod.mixin.client.iris;

import com.mojang.blaze3d.opengl.GlRenderPipeline;
import mchorse.bbs_mod.graphics.shader.BBSMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder", remap = false)
public class GlCommandEncoderMixin
{
    @Shadow
    private GlRenderPipeline lastPipeline;

    @Inject(method = "setupDraw(Lcom/mojang/blaze3d/opengl/GlRenderPass;)V", at = @At("HEAD"), remap = false)
    private void onSetupDraw(CallbackInfo info)
    {
        if (BBSMesh.hasModelViewOverride())
        {
            /* Iris refreshes its normal and inverse matrices only when the pipeline binds. */
            this.lastPipeline = null;
        }
    }
}
