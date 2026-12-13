#version 330

#moj_import <bbs:structure_uniforms.glsl>
#moj_import <bbs:fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out vec2 vertexDistance;
out vec2 texCoord0;
out vec4 vertexColor;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = bbs_fog_distance(ModelViewMat, IViewRotMat, Position);
    texCoord0 = UV0;
    vertexColor = Color * texelFetch(Sampler2, clamp(ivec2(Light & 65535, Light >> 16) / 16, ivec2(0), textureSize(Sampler2, 0) - 1), 0);
}
