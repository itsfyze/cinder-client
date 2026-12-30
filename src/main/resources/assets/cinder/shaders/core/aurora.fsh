#version 330 core

in vec2 v_TexCoord;
in vec2 v_OneTexel;

layout(std140) uniform AuroraData {
    vec4 view;
    vec4 weather;
    vec4 style;
};

out vec4 color;

float ribbon(float angle, float elevation, float t, float offset, float softness) {
    float curve = 0.20 + offset + sin(angle * 2.0 + t * 0.18) * 0.09
                + sin(angle * 5.0 - t * 0.12 + offset * 10.0) * 0.052;
    float y = elevation - curve;
    float intensity = exp(-abs(y) * mix(34.0, 10.0, softness));
    float pleats = 0.59 + 0.27 * sin(angle * 18.0 + cos(angle * 9.0 + t * 0.14) * 2.5);
    return intensity * pleats;
}

void main() {
    vec2 plane = (v_TexCoord * 2.0 - 1.0) * vec2(view.z, 1.0) * view.w;
    float elevation = atan(plane.y, sqrt(1.0 + plane.x * plane.x)) - view.y;
    float angle = atan(plane.x) + view.x;
    float softness = clamp(weather.z, 0.0, 1.0);
    float base = ribbon(angle, elevation, weather.x, 0.0, softness);
    float second = style.z > 0.5 ? ribbon(angle + 0.24, elevation, weather.x * 0.7, 0.15, softness) * 0.68 : 0.0;
    float third = style.z > 1.5 ? ribbon(angle - 0.6, elevation, weather.x * 0.85, 0.29, softness) * 0.38 : 0.0;
    vec3 teal = mix(vec3(0.27, 0.61, 0.95), vec3(0.16, 0.91, 0.62), style.y);
    vec3 purple = mix(vec3(0.69, 0.30, 1.0), vec3(0.41, 0.78, 0.98), style.y);
    float stars = 0.0;
    if (style.x > 0.0 && elevation > 0.03) {
        vec2 cells = vec2(angle, elevation) * 100.0;
        float hash = fract(sin(dot(floor(cells), vec2(128.27, 311.27))) * 43758.54);
        stars = step(0.987, hash) * (1.0 - smoothstep(0.03, 0.14, length(fract(cells) - 0.5))) * style.x;
    }
    float horizon = style.w > 0.5 ? smoothstep(-0.14, 0.09, elevation) : smoothstep(0.0, 0.17, elevation);
    float strength = clamp((base + second + third) * weather.y * 0.66 + stars * 0.65, 0.0, 0.77);
    vec3 tint = (teal * (base + third) + purple * second + vec3(0.92, 0.92, 1.0) * stars)
              / max(0.001, base + second + third + stars);
    color = vec4(tint, strength * horizon * (1.0 - weather.w * 0.82));
}
