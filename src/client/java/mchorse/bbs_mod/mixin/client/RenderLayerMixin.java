package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.graphics.BBSNativeDraw;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PreparedRenderType.class)
public class RenderLayerMixin
{
    @Inject(method = "drawFromBuffer(Lnet/minecraft/client/renderer/StagedVertexBuffer$ExecuteInfo;)V", at = @At("HEAD"), cancellable = true)
    private void onDraw(StagedVertexBuffer.ExecuteInfo info, CallbackInfo callback)
    {
        if (BBSNativeDraw.draw((PreparedRenderType) (Object) this, info))
        {
            callback.cancel();
        }
    }
}
