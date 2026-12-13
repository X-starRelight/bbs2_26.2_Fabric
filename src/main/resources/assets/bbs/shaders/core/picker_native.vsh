#version 330

#moj_import <bbs:picker_native_uniforms.glsl>

in vec3 Position;
#ifdef HAS_COLOR
in vec4 Color;
#endif
#ifdef HAS_TEXTURE
in vec2 UV0;
#endif
#ifdef HAS_LIGHT_COORDS
in ivec2 UV2;
#endif

out float alpha;
out vec2 texCoord;
flat out int index;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    alpha = 1.0;
    texCoord = vec2(0.0);
    index = Target;
#ifdef HAS_COLOR
    alpha = Color.a;
#endif
#ifdef HAS_TEXTURE
    texCoord = UV0;
#endif
#ifdef HAS_LIGHT_COORDS
    index += UV2.x;
#endif
}
