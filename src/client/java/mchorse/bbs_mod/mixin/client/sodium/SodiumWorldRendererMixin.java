package mchorse.bbs_mod.mixin.client.sodium;

import com.mojang.blaze3d.textures.GpuSampler;
import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public class SodiumWorldRendererMixin
{
    /*
     * All three injections below use require = 0 on purpose. bbs.client.mixins.json keeps
     * defaultRequire = 1, so a Sodium release that changes drawChunkLayer() or setupTerrain()
     * would raise InjectionError during class transformation and abort the whole launch. With
     * require = 0 a signature change only degrades to a missing hook instead. The annotations
     * and both Sodium versions we ship against (0.9.2 and 0.9.4, checked with javap) agree on
     * these signatures, so this is a safety net for future Sodium releases rather than a
     * current requirement.
     */

    /*
     * Sodium cancels ChunkSectionsToRender.renderGroup() at HEAD and draws the chunk layer from
     * here instead, so the vanilla TAIL injection in ChunkSectionsToRenderMixin never runs while
     * Sodium is installed. BBS world geometry therefore has to be drawn from this method.
     */
    @Inject(
        method = "drawChunkLayer(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lnet/caffeinemc/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDDLcom/mojang/blaze3d/textures/GpuSampler;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void bbs$terrain(ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double x, double y, double z, GpuSampler sampler, CallbackInfo info)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        if (environment.chroma() && !environment.terrain())
        {
            BBSWorldRendering.render(group);
            info.cancel();
        }
    }

    /*
     * Runs once per group, just like the vanilla TAIL injection. A cancelled HEAD injection
     * returns before this point, so the chroma branch above cannot render twice.
     */
    @Inject(
        method = "drawChunkLayer(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;Lnet/caffeinemc/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDDLcom/mojang/blaze3d/textures/GpuSampler;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void bbs$renderGroup(ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double x, double y, double z, GpuSampler sampler, CallbackInfo info)
    {
        BBSWorldRendering.render(group);
    }

    @ModifyVariable(method = "setupTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private boolean bbs$waitForChunks(boolean updateChunksImmediately)
    {
        return updateChunksImmediately || ChunkRecordingSync.isSynchronizing();
    }
}
