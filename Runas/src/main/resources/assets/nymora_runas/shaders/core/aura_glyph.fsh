#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float ink = texture(Sampler0, texCoord0).a;
    if (ink < 0.08) discard;
    fragColor = vec4(vertexColor.rgb, vertexColor.a * ink) * ColorModulator;
}
