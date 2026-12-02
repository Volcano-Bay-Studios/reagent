in vec4 vertexColor;
in vec3 viewNormal;
in vec3 viewPosition;
in vec3 localPosition;
in vec3 worldNormal;

uniform vec2 Centre;
uniform vec3 SurfaceNormal;
uniform float Phase;
uniform float Swirl;
uniform float Stir;
uniform float Fresnel;

const float PIXELS = 1.0;

out vec4 fragColor;

void main() {
    float facing = abs(dot(normalize(viewNormal), normalize(-viewPosition)));
    float fresnel = Fresnel * pow(1.0 - facing, 3.0);
    vec4 color = vertexColor;

    float surface = dot(SurfaceNormal, SurfaceNormal) > 0.5 ? smoothstep(0.96, 0.995, dot(normalize(worldNormal), SurfaceNormal)) : 0.0;
    vec2 p = (floor(localPosition.xz * PIXELS) + 0.5) / PIXELS - Centre;
    float r = length(p);
    float c = cos(Swirl);
    float s = sin(Swirl);
    p = mat2(c, s, -s, c) * p;
    float wave = 0.5 * sin(p.x * 0.6 + Phase) + 0.5 * sin(p.y * 0.7 - Phase * 0.8);
    wave = floor(wave * 1.5 + 0.5) / 1.5;
    color.rgb *= 1.0 + surface * wave * (0.03 + 0.02 * Stir);
    color.rgb *= 1.0 - surface * Stir * 0.1 * exp(-r * r * 0.5);

    color.rgb += fresnel * 0.12;
    color.a = mix(color.a, 1.0, fresnel * 0.5);
    fragColor = color;
}
