#version 150

uniform sampler2D Sampler0;
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    vec4 flame = texture(Sampler0, uv) * tint;
    float a = flame.a;
    // Warm filaments stay orange as the hot centers overlap in screen space.
    vec3 emission = flame.rgb * mix(vec3(1.0), flame.rgb, vec3(0.0, .58, 1.0));
    emission *= vec3(1.0, .97, .69);
    fragColor = vec4(emission * (a + .48 * a * (1.0 - a)), a);
}
