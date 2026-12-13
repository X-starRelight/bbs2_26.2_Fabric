#version 330

in vec4 vertexColor;
#moj_import <bbs:transparency.glsl>

void main()
{
    bbs_write_color(vertexColor);
}
