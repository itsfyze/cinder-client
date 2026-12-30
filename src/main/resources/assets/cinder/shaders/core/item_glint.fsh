#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 glintUv;
in vec2 fogDistance;

out vec4 fragColor;

void main() {
    vec4 glint = texture(Sampler0, glintUv);
    float pattern = max(max(glint.r, glint.g), glint.b) * glint.a;
    float waves = 0.5 + 0.5 * sin(glintUv.x * 12.56637 + sin(glintUv.y * 18.84956) * 1.6);
    vec3 plasma = mix(vec3(0.91, 0.17, 1.0), vec3(0.15, 0.88, 1.0), waves);
    float plasmaAmount = TextureMat[0][2];
    vec3 palette = mix(vec3(0.76, 0.55, 1.0), plasma, plasmaAmount);
    pattern = mix(pattern, max(pattern, smoothstep(0.48, 0.94, waves) * 0.58), plasmaAmount);
    float fog = total_fog_value(fogDistance.x, fogDistance.y, FogEnvironmentalStart,
                                FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    float strength = TextureMat[2][3] * GlintAlpha * (1.0 - fog) * pattern;
    fragColor = vec4(palette * TextureMat[2].rgb * sqrt(max(0.0, strength)) * ColorModulator.rgb, 1.0);
}
