package mchorse.bbs_mod.mixin;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public class BBSMixinPlugin implements IMixinConfigPlugin
{
    /*
     * Plain SLF4J instead of Minecraft's LogUtils.getLogger() on purpose: this mixin plugin runs
     * before the game classes are loaded, so touching Minecraft's logger would pull game classes
     * in too early. Do not "unify" this with the rest of the mod.
     */
    private static final Logger LOGGER = LoggerFactory.getLogger("bbs");

    /*
     * SodiumWorldRendererMixin injects into SodiumWorldRenderer.drawChunkLayer() with a full
     * descriptor. If a Sodium release changes that signature the injection fails during class
     * transformation, which aborts the whole launch instead of only losing the world renderer
     * hook. The Sodium mixins are gated to the 0.9.x series, which is the version line we have
     * tested (0.9.2 and 0.9.4 were verified signature by signature); other versions are skipped
     * with a warning and everything else still works. The require = 0 annotation on the mixin
     * itself is the fallback that keeps a future signature change from aborting the launch.
     */
    private static volatile Boolean sodiumSupported;

    @Override
    public void onLoad(String mixinPackage)
    {}

    @Override
    public String getRefMapperConfig()
    {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName)
    {
        if (mixinClassName.startsWith("mchorse.bbs_mod.mixin.client.iris."))
        {
            return FabricLoader.getInstance().isModLoaded("iris");
        }

        if (mixinClassName.startsWith("mchorse.bbs_mod.mixin.client.sodium."))
        {
            return isSupportedSodium();
        }

        return true;
    }

    private static boolean isSupportedSodium()
    {
        if (sodiumSupported != null)
        {
            return sodiumSupported;
        }

        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer("sodium");

        if (container.isEmpty())
        {
            sodiumSupported = Boolean.FALSE;

            return false;
        }

        String version = container.get().getMetadata().getVersion().getFriendlyString();
        boolean supported = version.startsWith("0.9.");

        sodiumSupported = supported;

        if (!supported)
        {
            LOGGER.warn("BBS Sodium world renderer hooks are disabled because Sodium " + version + " has not been tested; world effects, morphs and chunk sync may not work");
        }

        return supported;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets)
    {}

    @Override
    public List<String> getMixins()
    {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo)
    {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo)
    {}
}
