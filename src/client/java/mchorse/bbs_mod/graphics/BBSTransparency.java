package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import mchorse.bbs_mod.graphics.shader.BBSShader;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

public final class BBSTransparency implements AutoCloseable
{
    public enum Phase
    {
        OPAQUE, TRANSLUCENT
    }

    private static final ThreadLocal<Phase> CURRENT = new ThreadLocal<>();

    public static boolean shouldRender(BBSShader.DrawState state)
    {
        return shouldRender(state.blend().isPresent());
    }

    public static boolean shouldRender(RenderPipeline pipeline)
    {
        for (ColorTargetState state : pipeline.getColorTargetStates())
        {
            if (state != null && state.blendFunction().isPresent())
            {
                return shouldRender(true);
            }
        }

        return shouldRender(false);
    }

    private static boolean shouldRender(boolean translucent)
    {
        Phase phase = CURRENT.get();

        return phase == null || translucent == (phase == Phase.TRANSLUCENT);
    }

    public static void offscreen(Runnable draw)
    {
        Phase previous = CURRENT.get();

        CURRENT.remove();

        try
        {
            draw.run();
        }
        finally
        {
            if (previous == null)
            {
                CURRENT.remove();
            }
            else
            {
                CURRENT.set(previous);
            }
        }
    }

    public static RenderPass createPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, GpuTextureView depth)
    {
        return encoder.createRenderPass(label, color, Optional.empty(), depth, OptionalDouble.empty());
    }

    public static RenderPipeline pipeline(RenderPipeline source)
    {
        return source;
    }

    private final Phase previous;

    public BBSTransparency(Phase phase)
    {
        this.previous = CURRENT.get();
        CURRENT.set(phase);
    }

    @Override
    public void close()
    {
        if (this.previous == null)
        {
            CURRENT.remove();
        }
        else
        {
            CURRENT.set(this.previous);
        }
    }
}
