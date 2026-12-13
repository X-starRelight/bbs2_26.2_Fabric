package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4fc;

public interface BBSRenderCommand
{
    void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor);

    default BBSRenderCommand transform(Matrix4fc projection, Matrix4fc modelView)
    {
        throw new UnsupportedOperationException("This draw command cannot be transformed");
    }
}
