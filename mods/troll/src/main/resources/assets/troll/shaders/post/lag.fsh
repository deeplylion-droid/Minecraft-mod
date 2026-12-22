#version 330
#extension GL_ARB_separate_shader_objects : require

// The same block as minecraft:globals.glsl (post shaders cannot #moj_import, and a post shader that
// does not compile sends the player back to the title screen).
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    float GlintAlpha;
    vec3 CameraOffset;
    float GameTime;
    vec2 ScreenSize;
    int MenuBlurRadius;
    int UseRgss;
};

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// A connection that cannot keep up: big squares, some of them late, colours washed out.
void main() {
    float ticks = GameTime * 24000.0;
    float t = floor(ticks * 0.35);
    vec2 cells = vec2(150.0, 84.0);
    vec2 cell = floor(texCoord * cells);
    vec2 uv = (cell + 0.5) / cells;
    vec3 col = hash(cell + t) > 0.72 ? texture(InSampler, texCoord).rgb : texture(InSampler, uv).rgb;
    if (hash(cell + 31.0 + t) > 0.93) {
        col = texture(InSampler, fract(uv + vec2(0.03, 0.0))).rgb;
    }
    float grey = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(grey) * vec3(0.85, 0.9, 1.05), 0.65) * 0.88;
    fragColor = vec4(col, 1.0);
}
