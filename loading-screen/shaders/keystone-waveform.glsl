// ALL CLEAR loading screen: the communications waveforms either side of the globe (Stage B).
//
// A separate FancyMenu GLSL element over the artwork band x 268..1404, y 334..486 (artwork units,
// source image 1672 x 941). Same single-line rules as keystone-scene.glsl: one mainImage, no helpers,
// no globals, no # directives.
//
// Signal strength comes from real loading progress without any custom uniform: the layout sets the
// element's opacity multiplier to 0.45 + 0.55 * min(1, progress / 60). FancyMenu passes that to the
// shader as fmOpacity (and multiplies the output alpha by it), so the waveform is dim and quiet when
// loading starts and bright and busy once the signal is "acquired". The layout also lowers the
// element's time scale to 0.4 from 95 %, which settles the motion while the connection is established.
// The waveform is decoration: it never claims a progress value of its own.

void mainImage(out vec4 fragColor, in vec2 fragCoord)
{
    vec2 res = iResolution.xy;
    vec2 P = vec2(268.0 + fragCoord.x / res.x * 1136.0, 334.0 + (1.0 - fragCoord.y / res.y) * 152.0);
    float px = 1136.0 / res.x;
    float t = iTime;
    float s = clamp((fmOpacity - 0.45) / 0.55, 0.0, 1.0);

    float side = step(832.0, P.x);
    float x0 = mix(290.0, 1015.0, side);
    float x1 = mix(652.0, 1385.0, side);
    float spacing = 10.4;
    float k = floor((P.x - x0) / spacing);
    float bx = x0 + (k + 0.5) * spacing;
    float valid = step(x0, P.x) * step(P.x, x1);

    // Envelope as in the artwork: a tall cluster on each side, a smaller one further out.
    float peak = mix(484.0, 1172.0, side);
    float peak2 = mix(372.0, 1290.0, side);
    float env = 0.08 + exp(-pow((bx - peak) / 48.0, 2.0)) + 0.35 * exp(-pow((bx - peak2) / 34.0, 2.0));

    float h1 = fract(sin((k + side * 97.0) * 12.9898) * 43758.5453);
    float h2 = fract(sin((k + side * 97.0) * 78.233) * 43758.5453);
    float osc = 0.55 + 0.30 * sin(t * (2.0 + 3.0 * h1) + h2 * 6.28) + 0.15 * sin(t * (5.0 + 4.0 * h2) + h1 * 6.28);

    // Pulses travel outward from the globe; brief interference bursts scramble the bars.
    float dg = abs(bx - 832.0) - 180.0;
    float pulse = exp(-pow((dg - fract(t / 2.6) * 520.0) / 26.0, 2.0)) * (0.35 + 0.65 * s);
    float burst = step(0.93, fract(sin(floor(t * 2.0) * 41.7) * 43758.5453)) * step(fract(t * 2.0), 0.30);
    float noiseH = fract(sin((k + floor(t * 25.0)) * 91.3 + side) * 43758.5453);
    float amp = env * (0.30 + 0.70 * s) * mix(osc, noiseH, burst * 0.8) + pulse * 0.35 * env;

    float halfH = 2.0 + 58.0 * amp;
    float dx = abs(P.x - bx);
    float dy = abs(P.y - 410.0);
    float bw = 1.3 + 0.9 * smoothstep(0.3, 0.8, env);
    float bar = (1.0 - smoothstep(bw, bw + px * 1.2, dx)) * (1.0 - smoothstep(halfH, halfH + px * 1.2, dy)) * valid;
    vec2 q = max(vec2(dx - bw, dy - halfH), 0.0);
    float glow = exp(-length(q) / 5.0) * 0.30 * valid;
    float dotv = (1.0 - smoothstep(1.1, 1.1 + px, length(vec2(dx, dy)))) * valid;
    float hair = (1.0 - smoothstep(0.4, 0.4 + px, dy)) * 0.22 * valid;

    float core = (1.0 - smoothstep(0.0, halfH + 0.001, dy)) * bar;
    vec3 c = mix(vec3(0.91, 0.46, 0.14), vec3(1.0, 0.80, 0.52), core * 0.6);
    float a = clamp(bar + glow + dotv + hair, 0.0, 1.0);
    float ends = smoothstep(x0, x0 + 30.0, P.x) * (1.0 - smoothstep(x1 - 12.0, x1, P.x));
    fragColor = vec4(c, a * ends);
}
