package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.textures.GpuSampler;
import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.client.BBSWorldRendering;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
public class ChunkSectionsToRenderMixin
{
    @Inject(method = "renderGroup", at = @At("HEAD"), cancellable = true)
    private void bbs$chromaTerrain(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo info)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        if (environment.chroma() && !environment.terrain())
        {
            BBSWorldRendering.render(group);
            info.cancel();
        }
    }

    @Inject(method = "renderGroup", at = @At("TAIL"))
    private void bbs$renderGroup(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo info)
    {
        BBSWorldRendering.render(group);
    }
}
