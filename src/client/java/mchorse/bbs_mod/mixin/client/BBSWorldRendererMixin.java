package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.graphics.DepthPicker;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LevelRenderer.class)
public class BBSWorldRendererMixin
{
    @WrapMethod(method = "render")
    private void bbs$render(GraphicsResourceAllocator resources, DeltaTracker delta, boolean outline, CameraRenderState camera, Matrix4fc projection, GpuBufferSlice fog, Vector4f fogColor, boolean sky, Operation<Void> original)
    {
        BBSWorldRendering.begin(camera);

        try
        {
            original.call(resources, delta, outline, camera, projection, fog, fogColor, sky);
            DepthPicker.INSTANCE.fulfill();
        }
        finally
        {
            BBSWorldRendering.end();
        }
    }
}
