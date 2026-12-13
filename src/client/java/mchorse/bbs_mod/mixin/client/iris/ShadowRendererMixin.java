package mchorse.bbs_mod.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mchorse.bbs_mod.utils.iris.IrisShadowRendering;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ShadowRenderer.class)
public class ShadowRendererMixin
{
    @WrapMethod(method = "renderShadows")
    private void bbs$shadows(LevelRendererAccessor renderer, Camera camera, CameraRenderState state, Operation<Void> original)
    {
        IrisShadowRendering.clear();

        try
        {
            original.call(renderer, camera, state);
            IrisShadowRendering.render();
        }
        finally
        {
            IrisShadowRendering.clear();
        }
    }
}
