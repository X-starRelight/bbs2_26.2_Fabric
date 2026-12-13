#version 330

#moj_import <bbs:structure_uniforms.glsl>
#moj_import <bbs:fog.glsl>

uniform sampler2D Sampler0;

in vec2 vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;
#moj_import <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord0);

    if (color.a < AlphaCutoff)
    {
        discard;
    }

    if (AlphaCutoff > 0.0)
    {
        color.a = 1.0;
    }

    color *= vertexColor * ColorModulator;

    bbs_write_color(bbs_apply_fog(color, vertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor));
}
