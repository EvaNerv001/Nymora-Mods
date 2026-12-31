#version 150
// IMPACT FRAME da Sobrecarga do Celestial (estilo mangá): a cena vira PRETO E BRANCO de alto contraste
// com CONTORNOS de tinta (bordas pelo gradiente da luminância). Invert = 1: tudo invertido (fundo preto, linhas brancas).
uniform sampler2D InSampler;
uniform float Invert;
in vec2 texCoord;
in vec2 oneTexel;
out vec4 fragColor;
float lum(vec2 uv) { return dot(texture(InSampler, uv).rgb, vec3(0.299, 0.587, 0.114)); }
void main() {
    float l = lum(texCoord);
    vec2 o = oneTexel * 1.5;
    float gx = lum(texCoord + vec2(o.x, 0.0)) - lum(texCoord - vec2(o.x, 0.0));
    float gy = lum(texCoord + vec2(0.0, o.y)) - lum(texCoord - vec2(0.0, o.y));
    float edge = smoothstep(0.06, 0.14, length(vec2(gx, gy)));
    float v = smoothstep(0.42, 0.50, l);       // claro vira branco, escuro vira preto
    v = min(v, 1.0 - edge);                    // contorno preto por cima
    if (Invert > 0.5) v = 1.0 - v;
    fragColor = vec4(vec3(v), 1.0);
}
