#version 330 core

in vec2 v_TexCoord;
in vec2 v_OneTexel;

uniform sampler2D CurrentMask;
uniform sampler2D SwingMask;

layout(std140) uniform HandData {
    vec4 edgeSize;
    vec4 material;
};

out vec4 color;

const vec2 steps[8] = vec2[](vec2(0, 1), vec2(0.707, 0.707), vec2(1, 0), vec2(0.707, -0.707),
                             vec2(0, -1), vec2(-0.707, -0.707), vec2(-1, 0), vec2(-0.707, 0.707));

void main() {
    vec4 center = texture(CurrentMask, v_TexCoord);
    float outline = 0.0;
    float halo = 0.0;
    float echo = 0.0;
    if (center.a < 0.01) {
        for (int i = 0; i < 8; ++i) {
            vec2 stepUv = steps[i] * v_OneTexel;
            outline = max(outline, texture(CurrentMask, v_TexCoord + stepUv * edgeSize.x).a);
            halo += texture(CurrentMask, v_TexCoord + stepUv * edgeSize.y * 0.48).a;
            halo += texture(CurrentMask, v_TexCoord + stepUv * edgeSize.y * 0.82).a * 0.42;
            if (material.z > 0.0) {
                echo += texture(SwingMask, v_TexCoord + stepUv * material.w).a / 8.0;
            }
        }
    }
    vec3 tint = vec3(0.66, 0.48, 1.0) * edgeSize.w;
    if (center.a > 0.01) {
        vec3 detail = mix(tint, center.rgb * tint, material.y);
        color = vec4(detail, clamp(center.a * material.x, 0.0, 1.0));
    } else {
        float edge = outline * 0.9 + halo * 0.105 * edgeSize.z;
        color = vec4(mix(tint, vec3(0.25, 0.72, 1.0), echo * 0.6), clamp(edge + echo * material.z, 0.0, 1.0));
    }
}
