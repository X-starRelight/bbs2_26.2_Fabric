package mchorse.bbs_mod.mixin.client;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.shaders.ShaderType;
import mchorse.bbs_mod.client.CoreShaderOpacity;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(ShaderManager.class)
public class ShaderManagerMixin
{
    /* 26.2 reads the shader source through Resource#openAsReader instead of Resource#readAllAsString */
    @ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE", target = "Lorg/apache/commons/io/IOUtils;toString(Ljava/io/Reader;)Ljava/lang/String;"))
    private static String bbs$shaderOpacity(String source, Identifier location, Resource resource, ShaderType type, Map<Identifier, Resource> resources, ImmutableMap.Builder<?, ?> output)
    {
        return CoreShaderOpacity.fixOpacity(location, source);
    }
}
