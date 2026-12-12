#version 150

in vec2 uv;
out vec4 fragColor;
uniform float Phase;

float hash(vec3 p) {
    p = fract(p * vec3(.1031, .1030, .0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec3 x = vec3(1,0,0), y = x.zxy, z = x.yzx;
    return mix(mix(mix(hash(i), hash(i+x), f.x), mix(hash(i+y), hash(i+x+y), f.x), f.y),
               mix(mix(hash(i+z), hash(i+x+z), f.x), mix(hash(i+y+z), hash(i+x+y+z), f.x), f.y), f.z);
}

void main() {
    float angle = Phase * 6.2831853;
    vec2 q = uv * 2.0 - 1.0;
    vec3 p = vec3(q * 2.2, 5.0) + vec3(.18 * cos(angle), .58 * sin(angle), .80 * cos(angle));
    float roll = noise(p + 1.8);
    p += vec3(roll, -roll, .3 * roll);
    float body = noise(p);
    float fine = noise(p * 2.2 + body);
    float soot = .42 * body + .26 * fine + .17 * noise(p * 4.3 + fine)
               + .09 * noise(p * 8.6) + .06 * noise(p * 17.2);
    float r2 = dot(q, q);
    float mask = smoothstep(.18, .62, soot + .17 - .49 * r2 + .23 * (roll - .5));
    float alpha = mask * (1.0 - smoothstep(.33, 1.0, r2));
    float scatter = .37 * body + .38 * fine + .25 * roll;
    vec3 color = mix(vec3(.24, .23, .22), vec3(.77, .76, .73), smoothstep(.22, .78, scatter));
    fragColor = vec4(color, alpha);
}
