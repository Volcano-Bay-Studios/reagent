// Liquid in vessels and pour streams. Positions are camera relative and normals world aligned, both made on the CPU.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 LocalMat;
uniform float LightBlock;
uniform float LightSky;

out vec4 vertexColor;
out vec3 viewNormal;
out vec3 viewPosition;
out vec3 localPosition;
out vec3 worldNormal;

float diffuse(vec3 normal) {
    vec3 squared = normal * normal;
    return squared.x * 0.6 + squared.z * 0.8 + squared.y * (normal.y > 0.0 ? 1.0 : 0.5);
}

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    vec3 normal = normalize(Normal);
    vec4 lightColor = texture(Sampler2, clamp(vec2(LightBlock, LightSky) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
    vertexColor = vec4(Color.rgb * lightColor.rgb * diffuse(normal), Color.a);
    viewNormal = mat3(ModelViewMat) * normal;
    viewPosition = view.xyz;
    localPosition = (LocalMat * vec4(Position, 1.0)).xyz;
    worldNormal = normal;
}
