#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;

out vec2 glintUv;
out vec2 fogDistance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    glintUv = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
    fogDistance = vec2(fog_spherical_distance(Position), fog_cylindrical_distance(Position));
}
