#version 330

#moj_import <bbs:texture_uniforms.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;
#moj_import <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord0) * vertexColor;

    if (color.a < 0.1)
    {
        discard;
    }

    bbs_write_color(color * ColorModulator);
}
