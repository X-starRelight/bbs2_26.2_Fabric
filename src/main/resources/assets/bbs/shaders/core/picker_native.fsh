#version 330

#ifdef HAS_TEXTURE
uniform sampler2D Sampler0;
#endif

in float alpha;
in vec2 texCoord;
flat in int index;
out vec4 fragColor;

void main()
{
    float opacity = alpha;
#ifdef HAS_TEXTURE
    opacity *= texture(Sampler0, texCoord).a;
#endif
    if (opacity < 0.1)
    {
        discard;
    }
    fragColor = vec4(float(index & 0xff), float((index >> 8) & 0xff), float((index >> 16) & 0xff), 255.0) / 255.0;
}
