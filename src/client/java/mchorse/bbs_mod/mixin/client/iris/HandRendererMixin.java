package mchorse.bbs_mod.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import net.irisshaders.iris.pathways.HandRenderer;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(HandRenderer.class)
public class HandRendererMixin
{
    @ModifyArg(method = "setupGlState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"), index = 0)
    private Matrix4f bbs$projection(Matrix4f projection)
    {
        BBSFirstPersonRendering.projection(projection);

        return projection;
    }

    @WrapMethod(method = {"renderSolid", "renderTranslucent"})
    private void bbs$hands(Matrix4fc view, float tickDelta, Camera camera, CameraRenderState state, GameRenderer renderer, WorldRenderingPipeline pipeline, Operation<Void> original)
    {
        BBSFirstPersonRendering.begin();

        try
        {
            original.call(view, tickDelta, camera, state, renderer, pipeline);

            RenderTarget target = renderer.mainRenderTarget();

            BBSFirstPersonRendering.render(target.getColorTextureView(), target.getDepthTextureView());
        }
        finally
        {
            BBSFirstPersonRendering.end();
        }
    }
}
