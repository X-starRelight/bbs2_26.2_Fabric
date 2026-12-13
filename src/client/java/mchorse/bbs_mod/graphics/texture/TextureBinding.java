package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;

public record TextureBinding(GpuTextureView view, GpuSampler sampler) {}
