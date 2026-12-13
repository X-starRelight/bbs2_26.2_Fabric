#version 330

#moj_import <bbs:film_downsample_uniforms.glsl>

in vec3 Position;
in vec2 UV0;

void main()
{
    gl_Position = vec4(Position, 1.0);
}
