// ALL CLEAR loading screen: the "Keystone signal" scene shader (Stage B).
//
// Drawn by a FancyMenu GLSL element that covers the artwork rectangle (16:9, fitted inside the
// screen). BuildLoadingScreen.java strips the comments, joins this file into one line and writes it
// into the Drippy layout, because FancyMenu layout values are single lines.
//
// Rules that follow from that (FancyMenu 3.9.14 GlslShaderRuntime):
//   * The file must start with "void mainImage(" and contain only that function: FancyMenu finds the
//     entry point with a start-of-line match, and on one line nothing may come before it. So there
//     are no helper functions, no global declarations and no # directives. Everything is inline.
//   * Only FancyMenu's built-in uniforms are used (iResolution, iTime, iChannel0..2).
//
// Inputs
//   iChannel0  clean-2560.jpg     the artwork with title, globe, rings and waveforms painted out
//   iChannel1  title-emissive.png the ALL CLEAR title as light (artwork minus clean), added back on top
//   iChannel2  landmask-96x48.png Natural Earth land, one texel per voxel column (equirectangular)
//
// Everything below works in artwork units: the source image is 1672 x 941, y grows downwards.
// Globe: centre (832, 417), radius 175. Title box: (380, 25) size 940 x 180.
// The waveforms are a separate element (keystone-waveform.glsl) so they can follow real progress.

void mainImage(out vec4 fragColor, in vec2 fragCoord)
{
    // Until FancyMenu has loaded all three textures it binds its missing-texture checkerboard and
    // reports a size of 0. Draw nothing until then: the static artwork underneath stays visible.
    if (iChannelResolution[0].x < 1.0 || iChannelResolution[1].x < 1.0 || iChannelResolution[2].x < 1.0)
    {
        fragColor = vec4(0.0);
        return;
    }

    vec2 res = iResolution.xy;
    vec2 P = vec2(fragCoord.x / res.x * 1672.0, (1.0 - fragCoord.y / res.y) * 941.0);
    float px = 1672.0 / res.x;
    float t = iTime;

    vec3 col = texture(iChannel0, P / vec2(1672.0, 941.0)).rgb;

    // Environment: the wall lamps breathe very gently, with a rare short power surge.
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    float lamp = smoothstep(0.30, 0.70, lum) * step(col.b * 1.8, col.r);
    float surgeSeed = floor(t * 0.7);
    float surge = step(0.94, fract(sin(surgeSeed * 17.31 + 2.3) * 43758.5453)) * exp(-fract(t * 0.7) * 16.0);
    col += col * lamp * (0.05 * sin(t * 1.3) + 0.03 * sin(t * 0.47 + 1.7) + 0.30 * surge);

    // Drifting dust, very faint.
    vec2 dp = vec2(P.x / 64.0 + 0.15 * sin(t * 0.11), P.y / 64.0 + t * 0.10);
    vec2 dc = floor(dp);
    vec2 df = fract(dp);
    float dh = fract(sin(dot(dc, vec2(127.1, 311.7))) * 43758.5453);
    vec2 dpos = vec2(0.15 + 0.7 * fract(dh * 7.13), 0.15 + 0.7 * fract(dh * 3.71));
    float dd = length((df - dpos) * 64.0);
    float dust = step(0.62, dh) * (1.0 - smoothstep(0.3, 1.5, dd)) * (0.5 + 0.5 * sin(t * (0.6 + dh) + dh * 30.0));
    col += vec3(1.0, 0.62, 0.30) * dust * 0.09;

    // Title: added back as light. Rare, restrained interference: a few bands slip sideways for a
    // fraction of a second, roughly every eight seconds. Very rarely the slipped band shows a cyan cast.
    vec2 tq = (P - vec2(380.0, 25.0)) / vec2(940.0, 180.0);
    if (tq.x > -0.06 && tq.x < 1.06 && tq.y > 0.0 && tq.y < 1.0)
    {
        float gSec = floor(t * 1.25);
        float gHash = fract(sin(gSec * 12.9898 + 4.1) * 43758.5453);
        float gOn = step(0.90, gHash) * step(fract(t * 1.25), 0.12) * step(2.0, t);
        float band = floor(tq.y * 18.0);
        float bHash = fract(sin(band * 78.233 + floor(t * 30.0) * 3.17) * 43758.5453);
        float shift = gOn * step(0.62, bHash) * (bHash - 0.81) * 0.05;
        vec2 tuv = vec2(tq.x - shift, tq.y);
        float inside = step(0.0, tuv.x) * step(tuv.x, 1.0);
        vec3 em = texture(iChannel1, clamp(tuv, 0.0, 1.0)).rgb * inside;
        float flick = 0.98 + 0.02 * sin(t * 1.9) + 0.01 * sin(t * 7.3);
        em *= flick * (1.0 - 0.25 * gOn * step(0.86, bHash));
        float anomaly = gOn * step(0.975, gHash) * step(0.80, bHash);
        em = mix(em, vec3(dot(em, vec3(0.333))) * vec3(0.44, 0.78, 0.83) * 1.5, anomaly * 0.55);
        col += em;
    }

    // Globe and radar, in globe units (radius 1.0 = 175 artwork units).
    vec2 g = (P - vec2(832.0, 417.0)) / 175.0;
    float r = length(g);
    float rp = r * 175.0;
    float gpx = px / 175.0;
    float globeIn = smoothstep(0.1, 1.4, t);
    float ringIn = smoothstep(0.3, 1.6, t);

    // Halo around the globe.
    float halo = exp(-max(r - 1.0, 0.0) * 9.0) * smoothstep(0.985, 1.0, r);
    col += vec3(1.0, 0.48, 0.13) * halo * 0.42 * globeIn;

    if (r < 1.0)
    {
        float z = sqrt(1.0 - r * r);
        vec3 n = vec3(g.x, -g.y, z);
        float tilt = 0.21;
        vec3 w = vec3(n.x, n.y * cos(tilt) + n.z * sin(tilt), -n.y * sin(tilt) + n.z * cos(tilt));
        // Americas face the viewer at t = 0 (as in the artwork); one turn every 28 seconds.
        float lon = atan(w.x, w.z) - 1.40 - t * 0.22440;
        float lat = asin(clamp(w.y, -1.0, 1.0));
        vec2 cellF = vec2(fract((lon + 3.14159265) / 6.28318531) * 96.0, clamp((1.57079633 - lat) / 3.14159265, 0.0, 0.9999) * 48.0);
        vec2 cell = floor(cellF);
        vec2 cf = cellF - cell;
        float land = step(0.5, texture(iChannel2, (cell + 0.5) / vec2(96.0, 48.0)).r);
        float landW = step(0.5, texture(iChannel2, (vec2(mod(cell.x - 1.0, 96.0), cell.y) + 0.5) / vec2(96.0, 48.0)).r);
        float landN = step(0.5, texture(iChannel2, (vec2(cell.x, max(cell.y - 1.0, 0.0)) + 0.5) / vec2(96.0, 48.0)).r);
        float hsh = fract(sin(dot(cell, vec2(12.9898, 78.233))) * 43758.5453);

        vec3 L = normalize(vec3(-0.45, 0.55, 0.70));
        float diff = max(dot(n, L), 0.0);

        // Ocean: dark charcoal panels with an orange graticule every 30 degrees.
        vec3 ocean = vec3(0.115, 0.120, 0.125) * (0.55 + 0.80 * diff);
        float seam = 1.0 - smoothstep(0.0, 0.05, min(min(cf.x, 1.0 - cf.x), min(cf.y, 1.0 - cf.y)));
        ocean *= 1.0 - 0.25 * seam;
        float shade = max(landW * (1.0 - smoothstep(0.18, 0.34, cf.x)), landN * (1.0 - smoothstep(0.18, 0.34, cf.y)));
        ocean *= 1.0 - 0.50 * shade;
        float dLon = abs(fract(lon / 0.5235988 + 0.5) - 0.5) * 0.5235988 * 175.0 * cos(lat) * z;
        float dLat = abs(fract(lat / 0.5235988 + 0.5) - 0.5) * 0.5235988 * 175.0 * z;
        float grid = 1.0 - smoothstep(0.35, 0.35 + px * 1.3, min(dLon, dLat));

        // Land: raised orange voxel columns, lit from the upper left.
        vec3 landCol = mix(vec3(0.85, 0.40, 0.10), vec3(1.0, 0.68, 0.32), 0.20 + 0.55 * hsh);
        landCol *= 0.38 + 0.52 * diff;
        float bevelHi = min((1.0 - smoothstep(0.0, 0.16, cf.y)) + (1.0 - smoothstep(0.0, 0.16, cf.x)), 1.0);
        float bevelLo = min(smoothstep(0.82, 1.0, cf.y) + smoothstep(0.82, 1.0, cf.x), 1.0);
        landCol *= 1.0 + 0.30 * bevelHi - 0.45 * bevelLo;
        landCol += vec3(1.0, 0.82, 0.54) * 0.08 * hsh * diff;

        vec3 gcol = mix(ocean + vec3(0.91, 0.46, 0.14) * grid * 0.30, landCol, land);
        float fres = pow(1.0 - z, 2.5);
        gcol += vec3(1.0, 0.55, 0.18) * fres * (0.80 - 0.45 * land);
        gcol *= 0.94 + 0.06 * sin(P.y * 1.1 - t * 4.0);

        // The Earth display comes up with a scan from the top when this stage starts.
        float reveal = smoothstep(0.0, 0.08, globeIn * 1.15 - (P.y - 242.0) / 350.0);
        float a = (1.0 - smoothstep(1.0 - gpx * 1.5, 1.0, r)) * reveal;
        float scanLine = (1.0 - smoothstep(0.0, 0.02, abs(globeIn * 1.15 - (P.y - 242.0) / 350.0))) * (1.0 - globeIn);
        col = mix(col, gcol, a) + vec3(1.0, 0.73, 0.40) * scanLine * 0.8;
    }

    if (r > 0.95 && r < 1.62)
    {
        vec3 ringCol = vec3(0.91, 0.46, 0.14);
        vec3 hiCol = vec3(1.0, 0.73, 0.40);
        vec3 headCol = vec3(1.0, 0.82, 0.54);
        vec3 em = vec3(0.0);
        float ang = atan(g.y, g.x);

        // Inner dotted ring (r 210): 72 dots, a larger one every 30 degrees; one turn per 11 s.
        float aIn = ang - t * 0.57120;
        float iIdx = floor(aIn / 6.28318531 * 72.0);
        float sIn = fract(aIn / 6.28318531 * 72.0);
        float bigF = 1.0 - step(0.5, mod(iIdx, 6.0));
        float dotR = mix(1.0, 1.9, bigF);
        float alongIn = abs(sIn - 0.5) * 0.08726646 * 210.0;
        em += ringCol * (1.0 - smoothstep(dotR, dotR + px * 1.2, length(vec2(alongIn, rp - 210.0)))) * 0.85;

        // Outer segmented ring (r 241): six long arcs and six short ones; one turn per 20 s the other way.
        float aOut = ang + t * 0.31416;
        float sct = fract(aOut / 6.28318531 * 6.0);
        float arcOn = step(0.06, sct) * step(sct, 0.62) + 0.55 * step(0.72, sct) * step(sct, 0.85);
        em += mix(ringCol, hiCol, 0.35) * arcOn * (1.0 - smoothstep(2.0, 2.0 + px * 1.2, abs(rp - 241.0))) * 0.9;

        // Static scale (r 256): hairline circle with a tick every 5 degrees, longer every 30.
        float tIdx = floor(ang / 6.28318531 * 72.0 + 0.5);
        float tAlong = abs(ang / 6.28318531 * 72.0 - tIdx) * 0.08726646 * 256.0;
        float tLen = mix(4.0, 9.0, 1.0 - step(0.5, mod(tIdx, 6.0)));
        em += ringCol * (1.0 - smoothstep(0.6, 0.6 + px, tAlong)) * step(256.0, rp) * step(rp, 256.0 + tLen) * 0.40;
        em += ringCol * (1.0 - smoothstep(0.5, 0.5 + px, abs(rp - 256.0))) * 0.18;

        // Radar sweep: a comet on r 224 with a faint wedge behind it; one turn per 5 s.
        float sa = t * 1.25664;
        float behind = mod(sa - ang, 6.28318531);
        float comet = exp(-behind * 2.2) * (1.0 - smoothstep(1.6, 1.6 + px * 1.5, abs(rp - 224.0)));
        em += mix(ringCol, headCol, exp(-behind * 8.0)) * comet * 1.1;
        em += ringCol * exp(-behind * 4.0) * 0.07 * step(180.0, rp) * step(rp, 250.0);

        // Signal markers on the outer ring light up as the sweep passes.
        for (int i = 0; i < 5; i++)
        {
            float am = -2.6 + float(i) * 1.2566 + 0.25 * sin(float(i) * 3.0);
            vec2 mp = vec2(cos(am), sin(am)) * 241.0;
            vec2 q = abs(P - vec2(832.0, 417.0) - mp);
            float since = mod(sa - am, 6.28318531);
            float mv = 1.0 - smoothstep(3.4, 3.4 + px * 1.5, q.x + q.y);
            em += mix(ringCol * 0.45, headCol, exp(-since * 1.6)) * mv;
        }

        // A signal pulse leaves the globe every 6 s.
        float pf = fract(t / 6.0);
        em += hiCol * (1.0 - smoothstep(1.0, 1.0 + px * 2.0, abs(rp - (178.0 + pf * 105.0)))) * (1.0 - pf) * (1.0 - pf) * 0.30;

        col += em * ringIn;
    }

    fragColor = vec4(col, 1.0);
}
