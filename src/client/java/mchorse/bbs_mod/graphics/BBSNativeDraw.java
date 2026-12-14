package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.ScissorState;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.texture.TextureBinding;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.graphics.shader.BBSNativePicker;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4fc;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class BBSNativeDraw implements BBSRenderCommand
{
    private static final ThreadLocal<BBSNativeDraw> CURRENT = new ThreadLocal<>();
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<>();

    private static RenderBuffers buffers;
    private static FeatureRenderDispatcher renderer;

    private final PoseStack.Pose pose;
    private final BiConsumer<PoseStack, SubmitNodeCollector> submit;
    private final Environment environment;
    private final BBSShader.DrawState state;
    private final Color tint;
    private final int target;
    private final Settings settings;
    private final Map<BBSShader, GpuBufferSlice> pickerUniforms = new IdentityHashMap<>();
    private Scope activeScope;
    private GpuTextureView originalTexture;

    public static VertexConsumer wrap(VertexConsumer consumer)
    {
        BBSNativeDraw draw = CURRENT.get();

        if (draw == null)
        {
            return consumer;
        }

        VertexConsumer tinted = new RecolorVertexConsumer(consumer, draw.tint);

        return draw.activeScope == null ? tinted : draw.activeScope.wrap(tinted);
    }

    public static int getPickingTarget()
    {
        BBSNativeDraw draw = CURRENT.get();

        return draw == null ? -1 : draw.target;
    }

    public static boolean isActive()
    {
        return CURRENT.get() != null;
    }

    public static boolean draw(PreparedRenderType type, StagedVertexBuffer.ExecuteInfo info)
    {
        BBSNativeDraw draw = CURRENT.get();

        if (draw == null)
        {
            return false;
        }

        draw.drawLayer(type, info);

        return true;
    }

    public static void closeRenderer()
    {
        if (renderer != null)
        {
            renderer.close();
            renderer = null;
        }

        if (buffers != null)
        {
            buffers.fixedBufferPack().close();
            buffers.close();
            buffers = null;
        }

        PIPELINES.clear();
    }

    private static FeatureRenderDispatcher renderer()
    {
        if (renderer == null)
        {
            Minecraft minecraft = Minecraft.getInstance();

            buffers = new RenderBuffers(0);
            renderer = new FeatureRenderDispatcher(buffers, minecraft.getModelManager(), minecraft.getAtlasManager(), minecraft.font, minecraft.gameRenderer.gameRenderState());
        }

        return renderer;
    }

    private static GpuBufferSlice upload(CommandEncoder encoder, ByteBuffer data)
    {
        return encoder.transientMemory().uploadGpu(data, RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), GpuBuffer.USAGE_UNIFORM);
    }

    public BBSNativeDraw(PoseStack.Pose pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Environment environment, BBSShader.DrawState state, Color tint, int target)
    {
        this(pose, submit, environment, state, tint, target, new Settings(null, false, null));
    }

    public BBSNativeDraw(PoseStack.Pose pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Environment environment, BBSShader.DrawState state, Color tint, int target, Settings settings)
    {
        this.pose = pose.copy();
        this.submit = submit;
        this.environment = environment;
        this.state = state;
        this.tint = tint.copy();
        this.target = target;
        this.settings = settings;
    }

    @Override
    public BBSNativeDraw transform(Matrix4fc projection, Matrix4fc modelView)
    {
        Environment environment = new Environment(new Matrix4f(projection).mul(this.environment.projection()), new Matrix4f(modelView).mul(this.environment.modelView()), this.environment.light0(), this.environment.light1(), this.environment.fogColor(), this.environment.fogEnvironmentalStart(), this.environment.fogEnvironmentalEnd(), this.environment.fogRenderDistanceStart(), this.environment.fogRenderDistanceEnd(), this.environment.inverseViewRotation());

        return new BBSNativeDraw(this.pose, this.submit, environment, this.state, this.tint, this.target, this.settings);
    }

    @Override
    public void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        if (CURRENT.get() != null)
        {
            throw new IllegalStateException("Native BBS draws cannot nest during preparation");
        }

        GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType projectionType = RenderSystem.getProjectionType();
        GpuBufferSlice fog = RenderSystem.getShaderFog();
        GpuBufferSlice lights = RenderSystem.getShaderLights();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();

        /* Minecraft measures fog before applying the view rotation. */
        Matrix4f view = new Matrix4f(this.environment.inverseViewRotation()).invert();
        Matrix4f transform = new Matrix4f(this.environment.inverseViewRotation()).mul(this.environment.modelView());

        modelView.pushMatrix();
        modelView.set(view);
        CURRENT.set(this);

        List<BBSRenderCommand> children;

        /*
         * BBS submission may change the render-type scissor, and prepareFrame() may throw while
         * it initializes resources. The outer state therefore has to be captured before any of
         * it runs and restored from the outermost finally, so every exception path puts it back.
         */
        ScissorState previousScissor = new ScissorState(RenderSystem.getScissorStateForRenderTypeDraws());
        GpuTextureView previousColor = RenderSystem.outputColorTextureOverride;
        GpuTextureView previousDepth = RenderSystem.outputDepthTextureOverride;

        try (Scope scope = this.settings.scope() == null ? null : this.settings.scope().get())
        {
            this.activeScope = scope;
            this.prepareUniforms(encoder, view);

            PoseStack stack = new PoseStack();
            SubmitNodeStorage storage = new SubmitNodeStorage();

            stack.mulPose(transform);
            stack.mulPose(this.pose.pose());
            stack.last().normal().set(transform.normal(new Matrix3f()).mul(this.pose.normal()));

            try (BBSRenderContext context = new BBSRenderContext(this.environment.projection(), view, this.state.colorFormat(), this.state.depth().isPresent()))
            {
                context.setCull(this.state.cull());
                context.setColorMask(this.state.colorMask());
                context.setInverseViewRotation(this.environment.inverseViewRotation());
                context.setBlend(this.state.blend().orElse(null));
                context.setColor(this.tint.r, this.tint.g, this.tint.b, this.tint.a);
                context.setLights(this.environment.light0(), this.environment.light1());
                context.setFog(this.environment.fogEnvironmentalStart(), this.environment.fogEnvironmentalEnd(), this.environment.fogRenderDistanceStart(), this.environment.fogRenderDistanceEnd(), this.environment.fogColor());

                if (this.state.depth().isPresent())
                {
                    context.setDepthFunction(this.state.depth().get().depthTest());
                    context.setDepthWrite(this.state.depth().get().writeDepth());
                }

                this.submit.accept(stack, storage);
                children = context.snapshot();
            }

            /*
             * prepareFrame() may throw while it initializes resources. Everything the overrides
             * and the scissor touch is restored by the outer finally, and a scissor that was
             * already enabled by an outer caller must be restored instead of being disabled.
             */
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;

            if (scissor != null)
            {
                RenderSystem.enableScissorForRenderTypeDraws(scissor.left(), scissor.top(), scissor.width(), scissor.height());
            }

            try (FeatureRenderDispatcher.PreparedFrame frame = renderer().prepareFrame(storage))
            {
                frame.executeSolid();
                frame.executeTranslucent();
                frame.executeTranslucentAfterTerrain();
                frame.executeAlwaysOnTop();
            }

            buffers.endFrame();
        }
        catch (RuntimeException | Error e)
        {
            closeRenderer();

            throw e;
        }
        finally
        {
            RenderSystem.getScissorStateForRenderTypeDraws().setFrom(previousScissor);
            RenderSystem.outputColorTextureOverride = previousColor;
            RenderSystem.outputDepthTextureOverride = previousDepth;
            this.pickerUniforms.clear();
            this.activeScope = null;
            this.originalTexture = null;
            CURRENT.remove();
            modelView.popMatrix();
            RenderSystem.setProjectionMatrix(projection, projectionType);
            RenderSystem.setShaderFog(fog);
            RenderSystem.setShaderLights(lights);
        }

        BBSRenderContext.render(children, encoder, color, depth, scissor);
    }

    private void prepareUniforms(CommandEncoder encoder, Matrix4fc modelView)
    {
        ByteBuffer projection = encoder.transientMemory().allocateCpu(RenderSystem.PROJECTION_MATRIX_UBO_SIZE, 16L);
        ByteBuffer lighting = encoder.transientMemory().allocateCpu(Lighting.UBO_SIZE, 16L);
        ByteBuffer fog = encoder.transientMemory().allocateCpu(FogRenderer.FOG_UBO_SIZE, 16L);

        projection = Std140Builder.intoBuffer(projection).putMat4f(this.environment.projection()).get();
        lighting = Std140Builder.intoBuffer(lighting).putVec3(new Vector3f(this.environment.light0()).mul(this.environment.inverseViewRotation())).putVec3(new Vector3f(this.environment.light1()).mul(this.environment.inverseViewRotation())).get();
        fog = Std140Builder.intoBuffer(fog).putVec4(this.environment.fogColor()).putFloat(this.environment.fogEnvironmentalStart()).putFloat(this.environment.fogEnvironmentalEnd()).putFloat(this.environment.fogRenderDistanceStart()).putFloat(this.environment.fogRenderDistanceEnd()).putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE).get();

        RenderSystem.setProjectionMatrix(upload(encoder, projection), this.environment.projection().m33() == 0F ? ProjectionType.PERSPECTIVE : ProjectionType.ORTHOGRAPHIC);
        RenderSystem.setShaderLights(upload(encoder, lighting));
        RenderSystem.setShaderFog(upload(encoder, fog));

        if (this.target >= 0)
        {
            for (BBSShader shader : BBSNativePicker.all())
            {
                shader.getUniform("ModelViewMat").set(modelView);
                shader.getUniform("ProjMat").set(this.environment.projection());
                shader.getUniform("Target").set(this.target);
                this.pickerUniforms.put(shader, shader.snapshot().upload(encoder.transientMemory(), RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment()));
            }
        }
    }

    private void drawLayer(PreparedRenderType type, StagedVertexBuffer.ExecuteInfo info)
    {
        RenderPipeline source = type.pipeline();
        RenderPipeline pipeline;
        BBSShader picker = null;

        if (this.target >= 0)
        {
            /* No vertex format means there is nothing to pick or draw. */
            if (source.getVertexFormatBinding(0) == null)
            {
                return;
            }

            picker = BBSNativePicker.get(source.getVertexFormatBinding(0), this.settings.boneIds());

            BBSShader.DrawState picking = new BBSShader.DrawState(source.getPrimitiveTopology(), this.state.cull() && source.isCull(), Optional.empty(), this.state.depth(), this.state.colorFormat(), this.state.colorMask());

            /*
             * getVertexFormatBindings() is a fixed 16 slot array where unused buffers are null.
             * List.of() spreads its argument into varargs and rejects null elements, so the list
             * has to keep the nulls (and their indices) or the vertex bindings would shift.
             */
            pipeline = picker.pipeline(picking, Arrays.asList(source.getVertexFormatBindings()));
        }
        else
        {
            pipeline = this.pipeline(source);

            if (!BBSTransparency.shouldRender(pipeline))
            {
                return;
            }

            pipeline = BBSTransparency.pipeline(pipeline);
        }

        RenderTarget target = type.outputTarget().getRenderTarget();
        GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        GpuTextureView depth = target.useDepth ? (RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView()) : null;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass pass = encoder.createRenderPass(() -> "BBS " + type.pipeline(), color, Optional.empty(), depth, OptionalDouble.empty()))
        {
            pass.setPipeline(pipeline);

            ScissorState scissor = type.scissorState();

            if (scissor.enabled())
            {
                pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            }

            if (picker == null)
            {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", type.dynamicTransforms());
            }
            else
            {
                pass.setUniform(BBSShader.UNIFORM_BLOCK, this.pickerUniforms.get(picker));
            }

            pass.setVertexBuffer(0, info.vertexBuffer().slice());

            for (PreparedRenderType.Texture texture : type.textures())
            {
                if (this.target < 0 || texture.name().equals("Sampler0"))
                {
                    if (this.settings.texture() != null && texture.name().equals("Sampler0"))
                    {
                        if (this.originalTexture == null && this.settings.sourceTexture() == null)
                        {
                            this.originalTexture = texture.textureView();
                        }

                        if (texture.textureView() == (this.settings.sourceTexture() == null ? this.originalTexture : this.settings.sourceTexture()))
                        {
                            pass.bindTexture(texture.name(), this.settings.texture().view(), this.settings.texture().sampler());

                            continue;
                        }
                    }

                    pass.bindTexture(texture.name(), texture.textureView(), texture.sampler());
                }
            }

            pass.setIndexBuffer(info.indexBuffer(), info.indexType());
            pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        }
    }

    private RenderPipeline pipeline(RenderPipeline source)
    {
        /* Depth-only pipelines need a disabled color target to match the BBS render pass. */
        ColorTargetState[] colorTargets = source.getColorTargetStates();
        ColorTargetState original = colorTargets.length == 0 ? null : colorTargets[0];
        Optional<BlendFunction> blend = original == null ? Optional.empty() : original.blendFunction();
        int colorMask = original == null ? ColorTargetState.WRITE_NONE : original.writeMask() & this.state.colorMask();

        if (colorMask != ColorTargetState.WRITE_NONE && this.tint.a < 1F && blend.isEmpty())
        {
            blend = Optional.of(BlendFunction.TRANSLUCENT);
        }

        ColorTargetState color = new ColorTargetState(blend, this.state.colorFormat(), colorMask);
        DepthStencilState depth = source.getDepthStencilState();

        if (this.state.depth().isEmpty())
        {
            depth = null;
        }
        else if (depth != null)
        {
            DepthStencilState requested = this.state.depth().get();
            CompareOp function = requested.depthTest() == CompareOp.GREATER_THAN_OR_EQUAL ? depth.depthTest() : requested.depthTest();

            depth = new DepthStencilState(function, depth.writeDepth() && requested.writeDepth(), depth.depthBiasScaleFactor(), depth.depthBiasConstant());
        }

        boolean cull = this.state.cull() && source.isCull();

        if (color.equals(original) && Objects.equals(depth, source.getDepthStencilState()) && cull == source.isCull())
        {
            return source;
        }

        return PIPELINES.computeIfAbsent(new PipelineKey(source, color, depth, cull), key -> new NativePipeline(key, PIPELINES.size()));
    }

    public record Environment(Matrix4fc projection, Matrix4fc modelView, Vector3fc light0, Vector3fc light1, Vector4fc fogColor, float fogEnvironmentalStart, float fogEnvironmentalEnd, float fogRenderDistanceStart, float fogRenderDistanceEnd, Matrix3fc inverseViewRotation)
    {
        public Environment(Matrix4fc projection, Matrix4fc modelView, Vector3fc light0, Vector3fc light1, Vector4fc fogColor, float fogEnvironmentalStart, float fogEnvironmentalEnd, float fogRenderDistanceStart, float fogRenderDistanceEnd)
        {
            this(projection, modelView, light0, light1, fogColor, fogEnvironmentalStart, fogEnvironmentalEnd, fogRenderDistanceStart, fogRenderDistanceEnd, new Matrix3f());
        }

        public Environment
        {
            projection = new Matrix4f(projection);
            modelView = new Matrix4f(modelView);
            light0 = new Vector3f(light0);
            light1 = new Vector3f(light1);
            fogColor = new Vector4f(fogColor);
            inverseViewRotation = new Matrix3f(inverseViewRotation);
        }
    }

    private record PipelineKey(RenderPipeline source, ColorTargetState color, DepthStencilState depth, boolean cull)
    {}

    public record Settings(Supplier<Scope> scope, boolean boneIds, TextureBinding texture, GpuTextureView sourceTexture)
    {
        public Settings(Supplier<Scope> scope, boolean boneIds, TextureBinding texture)
        {
            this(scope, boneIds, texture, null);
        }
    }

    public interface Scope extends AutoCloseable
    {
        default VertexConsumer wrap(VertexConsumer consumer)
        {
            return consumer;
        }

        @Override
        void close();
    }

    private static final class NativePipeline extends RenderPipeline
    {
        private NativePipeline(PipelineKey key, int index)
        {
            super(Identifier.fromNamespaceAndPath("bbs", "pipeline/native/" + index), key.source().getVertexShader(), key.source().getFragmentShader(), key.source().getShaderDefines(), key.source().getBindGroupLayouts(), new ColorTargetState[] {key.color()}, key.depth(), key.source().getPolygonMode(), key.cull(), key.source().getVertexFormatBindings(), key.source().getPrimitiveTopology(), key.source().getSortKey());

            if (FabricLoader.getInstance().isModLoaded("iris"))
            {
                IrisUtils.copyPipeline(key.source(), this);
            }
        }
    }
}
