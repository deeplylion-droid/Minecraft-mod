#version 330
#extension GL_ARB_separate_shader_objects : require

// The world after a death: almost no colour, a red cast, the colours split at the edges, dark red corners.
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform DeathConfig {
    float Amount;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 centre = texCoord - vec2(0.5);
    float edge = dot(centre, centre);
    vec2 split = centre * 0.012 * Amount * (0.3 + edge * 3.0);
    float r = texture(InSampler, texCoord + split).r;
    float g = texture(InSampler, texCoord).g;
    float b = texture(InSampler, texCoord - split).b;
    vec3 color = vec3(r, g, b);
    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    vec3 grey = mix(color, vec3(luma), 0.85 * Amount);
    vec3 red = grey * vec3(1.12, 0.78, 0.74);
    float vignette = smoothstep(0.12, 0.62, edge * 1.6);
    red = mix(red, vec3(0.22, 0.0, 0.0), vignette * 0.8 * Amount);
    fragColor = vec4(red, 1.0);
}
