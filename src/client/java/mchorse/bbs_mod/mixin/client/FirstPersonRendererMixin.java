package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class FirstPersonRendererMixin
{
    @Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
    private void bbs$arm(PoseStack pose, SubmitNodeCollector collector, int light, float equipProgress, float swingProgress, HumanoidArm arm, CallbackInfo info)
    {
        if (BBSFirstPersonRendering.submitArm(arm, pose))
        {
            info.cancel();
        }
    }
}
