package mchorse.bbs_mod.utils.iris;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSWorldRenderContext;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSScene;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws BBS geometry straight into Iris's shadow map.
 *
 * <p>26.2 has no resumable render pass, so a pass can't be opened around Iris's shadow
 * rendering and continued later. Instead the shadow renderer hands its depth texture to
 * {@link #setShadowTarget(GpuTexture)}, and BBS opens its own pass on that depth
 * texture with a dummy color attachment. Nothing is ever written into the main target.</p>
 */
public final class IrisShadowRendering
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long ERROR_LOG_INTERVAL_NANOS = 10_000_000_000L;

    private static final List<BBSRenderCommand> COMMANDS = new ArrayList<>();

    /** Iris-owned shadow depth, and the view BBS draws through. */
    private static GpuTexture shadowDepth;
    private static GpuTextureView shadowDepthView;

    /** BBS-owned color attachment, so the depth-only pass never needs the main target. */
    private static GpuTexture dummyColor;
    private static GpuTextureView dummyColorView;
    private static int dummyWidth;
    private static int dummyHeight;

    /** A persistent failure must not log every frame. Only the render thread touches this class. */
    private static final Map<String, Long> LAST_ERROR_LOG_NANOS = new HashMap<>();

    public static void setShadowTarget(GpuTexture depth)
    {
        try
        {
            setShadowTargetUnchecked(depth);
        }
        catch (RuntimeException e)
        {
            logFailure("install Iris's shadow depth target", e);
            /* Never break Iris's shadow pass: fall back to not drawing any BBS geometry. */
            clearShadowTarget();
        }
    }

    private static void setShadowTargetUnchecked(GpuTexture depth)
    {
        if (depth == null || depth.isClosed())
        {
            clearShadowTarget();

            return;
        }

        /*
         * The depth texture is authoritative: ShadowRenderer.RESOLUTION is only refreshed
         * inside renderShadows() and can still be zero or one frame behind when the target is
         * installed. Width and height are read separately so non-square targets work too.
         */
        int width = depth.getWidth(0);
        int height = depth.getHeight(0);

        if (width <= 0 || height <= 0)
        {
            clearShadowTarget();

            return;
        }

        /*
         * The depth view is closed after every shadow pass, so it can never be reused here:
         * always recreate it. The dummy color, which outlives passes, is cached by size.
         */
        clearShadowTarget();

        GpuTextureView depthView = RenderSystem.getDevice().createTextureView(depth);

        try
        {
            createDummyColor(width, height);
        }
        catch (RuntimeException e)
        {
            closeQuietly(depthView);

            throw e;
        }

        shadowDepth = depth;
        shadowDepthView = depthView;
    }

    private static void createDummyColor(int width, int height)
    {
        if (dummyColor != null && !dummyColor.isClosed()
            && dummyColorView != null && !dummyColorView.isClosed()
            && dummyWidth == width && dummyHeight == height)
        {
            return;
        }

        closeDummyColor();

        /*
         * Film commands are captured with RGBA8_UNORM (see renderFilms) and match this
         * attachment. Entity commands carry the main target's color format; 26.2's GL
         * GlCommandEncoder does not validate the color attachment format when recording a draw
         * (only buffers and state), so they still draw. Using the main format here would only
         * multiply the VRAM this BBS-owned dummy target costs.
         */
        GpuTexture color = RenderSystem.getDevice().createTexture(
            "BBS shadow color",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM,
            width, height, 1, 1
        );
        GpuTextureView view;

        try
        {
            view = RenderSystem.getDevice().createTextureView(color);
        }
        catch (RuntimeException e)
        {
            closeQuietly(color);

            throw e;
        }

        dummyColor = color;
        dummyColorView = view;
        dummyWidth = width;
        dummyHeight = height;
    }

    /** Never throws: this runs from failure handlers, which must not break Iris's shadow pass. */
    private static void closeDummyColor()
    {
        GpuTextureView view = dummyColorView;
        GpuTexture color = dummyColor;

        dummyColorView = null;
        dummyColor = null;
        dummyWidth = 0;
        dummyHeight = 0;

        closeQuietly(view);
        closeQuietly(color);
    }

    /** Stops drawing until the next shadow pass installs a target. Never closes Iris textures. */
    public static void clearShadowTarget()
    {
        GpuTextureView view = shadowDepthView;

        shadowDepthView = null;
        shadowDepth = null;

        /* Never throws: this runs from failure handlers, which must not break Iris's shadow pass. */
        closeQuietly(view);
    }

    /** Releases every texture BBS owns. Iris textures are only ever dropped, not closed. */
    public static void close()
    {
        clearShadowTarget();
        closeDummyColor();
    }

    /** Per-resource cleanup failures are non-fatal: the field is dropped either way. */
    private static void closeQuietly(GpuTextureView view)
    {
        if (view == null)
        {
            return;
        }

        try
        {
            view.close();
        }
        catch (RuntimeException ignored)
        {}
    }

    private static void closeQuietly(GpuTexture texture)
    {
        if (texture == null)
        {
            return;
        }

        try
        {
            texture.close();
        }
        catch (RuntimeException ignored)
        {}
    }

    public static void clear()
    {
        COMMANDS.clear();
    }

    public static void submit(BBSScene scene, PoseStack stack)
    {
        /* Nothing would be drawn, so don't transform a batch only to drop it. */
        if (!hasShadowTarget())
        {
            return;
        }

        /*
         * Called during Iris's shadow entity pass: a BBS transform failure must not break the
         * shadow pass, so log it (throttled) and leave the already queued batch alone.
         */
        try
        {
            COMMANDS.addAll(scene.place(ShadowRenderer.PROJECTION, stack.last().pose()));
        }
        catch (RuntimeException e)
        {
            logFailure("submit geometry to Iris's shadow map", e);
        }
    }

    public static void renderFilms(Matrix4f view, Matrix4f projection, double x, double y, double z, float tickDelta)
    {
        /*
         * This is the Iris shadow render callback: it must never abort Iris's shadow pass, so
         * build the scene and draw it inside the guarded block and drop the batch on failure.
         */
        if (!hasShadowTarget())
        {
            COMMANDS.clear();

            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        PoseStack stack = new PoseStack();

        stack.mulPose(view);

        /*
         * Capture with RGBA8_UNORM so the commands match the dummy color attachment this shadow
         * pass renders into (see createDummyColor).
         */
        try (BBSRenderContext context = new BBSRenderContext(projection, new Matrix4f(), GpuFormat.RGBA8_UNORM, true))
        {
            context.setInverseViewRotation(new Matrix3f(view).invert());
            BBSRendering.renderCoolStuff(new BBSWorldRenderContext(stack, minecraft.gameRenderer.mainCamera(), tickDelta));
            COMMANDS.addAll(context.snapshot());
        }
        catch (RuntimeException e)
        {
            logFailure("build the cool-stuff scene for Iris's shadow map (queued shadow geometry dropped)", e);
            COMMANDS.clear();

            return;
        }

        render();
    }

    public static void render()
    {
        if (COMMANDS.isEmpty())
        {
            return;
        }

        /*
         * Validate the target before copying the batch. A missing target drops the queued
         * geometry instead of leaving it to leak into the next shadow pass.
         */
        if (!hasShadowTarget())
        {
            COMMANDS.clear();

            return;
        }

        GpuTextureView color = dummyColorView;
        GpuTextureView depth = shadowDepthView;
        List<BBSRenderCommand> commands = List.copyOf(COMMANDS);

        COMMANDS.clear();

        try
        {
            BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), color, depth);
        }
        catch (RuntimeException e)
        {
            logFailure("draw BBS geometry into Iris's shadow map (queued shadow geometry dropped)", e);
        }
    }

    private static boolean hasShadowTarget()
    {
        GpuTextureView color = dummyColorView;
        GpuTextureView depth = shadowDepthView;

        return color != null && !color.isClosed()
            && depth != null && !depth.isClosed()
            && shadowDepth != null && !shadowDepth.isClosed();
    }

    private static void logFailure(String action, Throwable error)
    {
        long now = System.nanoTime();
        Long last = LAST_ERROR_LOG_NANOS.get(action);

        if (last != null && now - last < ERROR_LOG_INTERVAL_NANOS)
        {
            return;
        }

        LAST_ERROR_LOG_NANOS.put(action, now);
        LOGGER.warn("BBS failed to {}", action, error);
    }

    private IrisShadowRendering()
    {}
}
