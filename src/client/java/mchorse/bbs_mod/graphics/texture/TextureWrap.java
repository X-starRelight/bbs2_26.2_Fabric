package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.textures.AddressMode;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public enum TextureWrap
{
    REPEAT(AddressMode.REPEAT, GL11.GL_REPEAT),
    CLAMP_TO_EDGE(AddressMode.CLAMP_TO_EDGE, GlConst.GL_CLAMP_TO_EDGE),
    CLAMP_TO_BORDER(AddressMode.CLAMP_TO_EDGE, GL13.GL_CLAMP_TO_BORDER);

    public final AddressMode mode;
    public final int gl;

    private TextureWrap(AddressMode mode, int gl)
    {
        this.mode = mode;
        this.gl = gl;
    }
}
