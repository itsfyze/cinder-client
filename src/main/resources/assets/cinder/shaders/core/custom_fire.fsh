#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 atlasUv;
in vec2 flameUv;
in float overlayOpacity;

out vec4 fragColor;

float noise(vec2 cell) {
    return fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
}

void main() {
    vec4 sprite = texture(Sampler0, atlasUv);
    vec4 animation = TextureMat[1];
    float inferno = TextureMat[2][0];
    float quality = TextureMat[2][1];
    vec2 p = flameUv;
    float ripple = sin(p.y * 19.0 + p.x * 6.0 - animation.x * 5.0);
    p.x += ripple * 0.035 * animation.w;
    float tongues = sin(p.x * 27.0 + sin(p.y * 8.0 - animation.x * 4.0) * 1.7);
    float height = 0.62 + tongues * 0.16 + sin(p.x * 46.0 + animation.x * 2.0) * 0.08;
    float shape = 1.0 - smoothstep(height - 0.09, height + 0.06, p.y);
    float heat = clamp(1.03 - p.y * 1.08 + tongues * 0.14 + animation.y * 0.2, 0.0, 1.0);
    vec3 hot = mix(vec3(0.92, 0.08, 0.05), vec3(0.94, 0.16, 0.53), inferno);
    vec3 core = mix(hot, vec3(1.0, 0.78, 0.33), heat);
    vec3 flame = mix(sprite.rgb, core, 0.37 + inferno * 0.49);
    float alpha = mix(sprite.a, max(sprite.a * 0.62, shape * 0.92), inferno);
    if (quality > 0.5 && animation.z > 0.0) {
        vec2 ember = vec2(p.x * (12.0 + quality * 6.0), p.y * 10.0 - animation.x * 2.0);
        float spark = step(0.94, noise(floor(ember))) * (1.0 - smoothstep(0.04, 0.17, length(fract(ember) - 0.5)));
        spark *= smoothstep(0.2, 0.55, p.y) * (1.0 - smoothstep(0.82, 1.0, p.y)) * animation.z;
        flame = mix(flame, vec3(1.0, 0.78, 0.30), clamp(spark, 0.0, 1.0));
        alpha = max(alpha, spark * 0.75);
    }
    flame *= (0.81 + min(animation.y, 1.5) * 0.29) * TextureMat[0].rgb;
    fragColor = vec4(flame * ColorModulator.rgb, clamp(alpha * overlayOpacity, 0.0, 1.0));
}
