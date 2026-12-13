#version 330

#moj_import <bbs:texture_model_pick_uniforms.glsl>

in vec3 Position;
in vec2 UV0;


out vec2 texCoord;

void main()
{
    gl_Position = CameraProjection * ModelViewMat * vec4(Position, 1.0);
    texCoord = UV0;
}
