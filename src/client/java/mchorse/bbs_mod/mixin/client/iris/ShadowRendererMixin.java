package mchorse.bbs_mod.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mchorse.bbs_mod.utils.iris.IrisShadowRendering;
import net.irisshaders.iris.gui.option.IrisVideoSettings;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shadows.ShadowRenderTargets;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShadowRenderer.class)
public class ShadowRendererMixin
{
    @Shadow
    private ShadowRenderTargets targets;

    @WrapMethod(method = "renderShadows")
    private void bbs$shadows(LevelRendererAccessor renderer, Camera camera, CameraRenderState state, Operation<Void> original)
    {
        /*
         * Iris returns right away when the overridden shadow distance is zero, so installing the
         * shadow target would only pay for a view that this pass never draws into. The cached
         * dummy color is deliberately kept, so re-enabling shadows does not allocate it again.
         */
        if (IrisVideoSettings.getOverriddenShadowDistance(IrisVideoSettings.shadowDistance) == 0)
        {
            IrisShadowRendering.clearShadowTarget();
            original.call(renderer, camera, state);

            return;
        }

        IrisShadowRendering.clear();

        try
        {
            IrisShadowRendering.setShadowTarget(this.targets.getDepthTexture());
            original.call(renderer, camera, state);
        }
        finally
        {
            IrisShadowRendering.clear();
            IrisShadowRendering.clearShadowTarget();
        }
    }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lnet/minecraft/client/renderer/SubmitNodeStorage;)V", shift = At.Shift.AFTER))
    private void bbs$renderEntities(CallbackInfo info)
    {
        if (ShadowRenderer.ACTIVE)
        {
            IrisShadowRendering.render();
        }
    }

    /*
     * Fallback for shadow paths that do not reach renderGroup; render() is an idempotent no-op
     * when the batch is already empty.
     */
    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;renderGroup(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lcom/mojang/blaze3d/textures/GpuSampler;)V", ordinal = 1, shift = At.Shift.AFTER))
    private void bbs$renderTranslucents(CallbackInfo info)
    {
        if (ShadowRenderer.ACTIVE)
        {
            IrisShadowRendering.render();
        }
    }
}
