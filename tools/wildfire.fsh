#version 150

// Periodic flow in material space. All octaves return to their starting point after one loop.
in vec2 uv;
out vec4 fragColor;
uniform float Phase;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(.1031, .1030, .0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float flow(vec2 p, float period) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 y = mod(i.y + vec2(0, 1), period);
    vec2 a = vec2(i.x, y.x), b = vec2(i.x, y.y);
    return mix(mix(hash(a), hash(a + vec2(1,0)), f.x),
               mix(hash(b), hash(b + vec2(1,0)), f.x), f.y) - .5;
}

void main() {
    float h = uv.y;
    float angle = 6.2831853 * Phase;
    float x = 2.0 * uv.x - 1.0;
    // Carry a broad roll up the plume, then pull the finer filaments round its shoulders.
    float roll = sin(3.0 * angle - 6.4 * h + .8 * sin(angle - h * 3.0));
    float turn = flow(vec2(14.23 + h * .8, h * 2.6 - Phase * 6.0), 6.0);
    x += h * (.19 * roll + .38 * turn + .055 * sin(7.0 * angle - h * 14.0));
    vec2 p = vec2(x * 3.4 + 6.84, h * 3.0 - Phase * 8.0);
    float billow = flow(p * .5 + 3.3, 4.0);
    float eddy = flow(p + vec2(1.7 * billow, .9 * billow), 8.0);
    p += vec2(1.45 * billow + .55 * eddy, eddy - .55 * billow);
    float tongue = flow(p + vec2(1.6, .27), 8.0);
    float fringe = flow(p * 2.0 + vec2(1.8 * tongue, .53), 16.0);
    float vein = flow(p * 4.0 + vec2(.85 * fringe, 1.4 * eddy), 32.0);
    float detail = flow(p * 8.0 + .95 * vein, 64.0);
    float turbulent = .42 * eddy + .52 * tongue + .29 * fringe + .15 * vein + .08 * detail;
    // Stretch eddies into thin folds. Their outer edge can pinch off above the core.
    float lane = x + (.15 + .42 * h) * billow + .14 * eddy;
    float folded = abs(lane + h * (.22 * fringe + .13 * vein));
    float fuel = .90 - h * .96 - (1.32 + .48 * h) * folded;
    fuel += (.59 + .73 * h) * turbulent;
    float split = smoothstep(.16, .58, h);
    float seam = flow(vec2(p.x * 2.6 + .6 * vein, p.y + .27 * eddy), 8.0);
    float lip = abs(folded - (.47 - .26 * h + .26 * tongue));
    float wisp = .39 - .52 * h - 2.48 * lip + .51 * seam + .26 * billow + .18 * vein;
    fuel += split * (.29 * seam + .19 * vein - .04);
    fuel = max(fuel, wisp - .11 * (1.0 - split));
    // Thin hot rims survive as the core breaks into separate tongues.
    float edge = smoothstep(-.08, .16, fuel);
    float hot = smoothstep(.08, .66, fuel - .17 * h + .10 * fringe);
    float rim = 1.0 - smoothstep(.0, .14, abs(fuel - .06));
    vec3 color = mix(vec3(1.0, .27, .025), vec3(1.0, .70, .13),
                     smoothstep(-.045, .28, fuel) + .18 * rim);
    color = mix(color, vec3(1.0, .99, .90), hot);
    float halo = .12 * exp(-abs(fuel) * 6.0) * (1.0 - h);
    // Break up the contact line without lifting the whole flame off the fuel.
    float pocket = .08 * eddy + .16 * tongue + .08 * fringe + .045 * vein;
    float root = smoothstep(.0, .145, h + pocket) * smoothstep(.0, .046, h);
    color = mix(vec3(1., .43, .055), color, smoothstep(-.025, .18, h + pocket));
    float mask = root * (1.0 - smoothstep(.80, 1.0, h))
               * (1.0 - smoothstep(.77, 1.0, abs(2.0 * uv.x - 1.0)));
    fragColor = vec4(color, (edge + halo) * mask);
}
