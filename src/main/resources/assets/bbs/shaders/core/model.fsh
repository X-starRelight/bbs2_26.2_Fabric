#version 330

#moj_import <bbs:model_uniforms.glsl>

#moj_import <bbs:fog.glsl>

uniform sampler2D Sampler0;

in vec2 vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
in vec4 normal;

#moj_import <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord0);

    if (color.a < 0.1)
    {
        discard;
    }

#ifdef BBS_PREMULTIPLIED
    color.rgb /= color.a;
#endif

    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;

    bbs_write_color(bbs_apply_fog(color, vertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor));
}