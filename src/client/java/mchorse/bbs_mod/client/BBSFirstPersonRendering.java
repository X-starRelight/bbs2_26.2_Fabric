package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSScene;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

public final class BBSFirstPersonRendering
{
    private static final List<BBSRenderCommand> COMMANDS = new ArrayList<>();
    private static final Matrix4f PROJECTION = new Matrix4f();

    private static BBSScene rightArm;
    private static BBSScene leftArm;
    private static boolean active;
    private static int depth;

    public static void extract()
    {
        rightArm = null;
        leftArm = null;

        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;

        if (player == null)
        {
            return;
        }

        Morph morph = Morph.getMorph(player);

        if (morph == null || morph.getForm() == null)
        {
            return;
        }

        FormRenderer<?> renderer = FormUtilsClient.getRenderer(morph.getForm());

        if (renderer == null)
        {
            return;
        }

        int light = minecraft.getEntityRenderDispatcher().getPackedLightCoords(player, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));

        rightArm = capture(renderer, player, light, InteractionHand.MAIN_HAND);
        leftArm = capture(renderer, player, light, InteractionHand.OFF_HAND);
    }

    private static BBSScene capture(FormRenderer<?> renderer, AbstractClientPlayer player, int light, InteractionHand hand)
    {
        boolean[] replaced = new boolean[1];
        BBSScene scene = BBSScene.capture((PoseStack stack) -> replaced[0] = renderer.renderArm(stack, light, player, hand));

        return replaced[0] ? scene : null;
    }

    public static boolean submitArm(HumanoidArm arm, PoseStack stack)
    {
        BBSScene scene = arm == HumanoidArm.RIGHT ? rightArm : leftArm;

        if (scene == null)
        {
            return false;
        }

        submit(scene, stack);

        return true;
    }

    public static void submit(BBSScene scene, PoseStack stack)
    {
        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewStack()).mul(stack.last().pose());

        COMMANDS.addAll(scene.place(PROJECTION, matrix));
    }

    public static void projection(Matrix4fc projection)
    {
        PROJECTION.set(projection);
    }

    public static void begin()
    {
        if (depth++ == 0)
        {
            COMMANDS.clear();
            active = true;
        }
    }

    public static boolean isActive()
    {
        return active;
    }

    public static void render(GpuTextureView color, GpuTextureView depth)
    {
        if (COMMANDS.isEmpty())
        {
            return;
        }

        List<BBSRenderCommand> commands = List.copyOf(COMMANDS);

        COMMANDS.clear();
        BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), color, depth);
    }

    public static void end()
    {
        if (depth > 0 && --depth == 0)
        {
            COMMANDS.clear();
            active = false;
        }
    }

    private BBSFirstPersonRendering()
    {}
}
