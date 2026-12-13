package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameRenderer.class)
public class FirstPersonGameRendererMixin
{
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lnet/minecraft/client/renderer/Projection;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"), index = 0)
    private Projection bbs$projection(Projection projection)
    {
        BBSFirstPersonRendering.projection(projection.getMatrix(new Matrix4f()));

        return projection;
    }

    @WrapMethod(method = "renderItemInHand")
    private void bbs$hands(CameraRenderState camera, float partialTick, Matrix4fc modelView, Operation<Void> original)
    {
        BBSFirstPersonRendering.begin();

        try
        {
            original.call(camera, partialTick, modelView);

            RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();

            BBSFirstPersonRendering.render(target.getColorTextureView(), target.getDepthTextureView());
        }
        finally
        {
            BBSFirstPersonRendering.end();
        }
    }
}
