#version 330
#extension GL_ARB_separate_shader_objects : require

// The same block as minecraft:globals.glsl (post shaders cannot #moj_import, and a post shader that
// does not compile sends the player back to the title screen). Every pass gets it (bindDefaultUniforms).
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    float GlintAlpha;
    vec3 CameraOffset;
    float GameTime;
    vec2 ScreenSize;
    int MenuBlurRadius;
    int UseRgss;
};

// Strabismus: the eyes do not point the same way, so a second image floats beside the real one,
// drifting nearer and further. GameTime wraps every 20 minutes: every wave below fits a whole number
// of times in that span, so nothing jumps.
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float TAU = 6.28318530718;

float wave(float cycles) {
    return sin(TAU * cycles * GameTime);
}

void main() {
    // 0..1: how far apart the two images are (7.5 s and about 18 s waves, plus a slow 60 s one)
    float apart = clamp(0.5 + 0.32 * wave(160.0) + 0.22 * wave(67.0) + 0.16 * wave(20.0), 0.0, 1.0);
    vec2 offset = vec2(mix(0.014, 0.06, apart), 0.007 * wave(113.0) + 0.003 * wave(257.0));
    vec3 real = texture(InSampler, texCoord).rgb;
    vec2 at = texCoord + offset;
    // the ghost fades out where it would come from outside the screen
    float inside = smoothstep(0.0, 0.03, at.x) * smoothstep(0.0, 0.03, 1.0 - at.x)
            * smoothstep(0.0, 0.03, at.y) * smoothstep(0.0, 0.03, 1.0 - at.y);
    vec3 ghost = texture(InSampler, clamp(at, 0.0, 1.0)).rgb;
    fragColor = vec4(mix(real, ghost, 0.46 * inside), 1.0);
}
