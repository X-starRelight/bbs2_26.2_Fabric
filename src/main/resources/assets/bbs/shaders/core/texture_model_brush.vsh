#version 330

#moj_import <bbs:texture_model_brush_uniforms.glsl>

in vec3 Position;
in vec2 UV0;


out vec2 texCoord;
out vec4 projected;

void main()
{
    projected = CameraProjection * ModelViewMat * vec4(Position, 1.0);
    gl_Position = projected;
    texCoord = UV0;
}
