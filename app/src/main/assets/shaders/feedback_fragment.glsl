            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            varying vec2 vUv;
            uniform sampler2D uPrevTex;
            uniform sampler2D uAudioTex;
            uniform float uTime;
            uniform vec2 uRes;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat
            uniform float uPreset;
            uniform float uPrevPreset;
            uniform float uBlend;
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale
            uniform vec4 uFxA;       // x=symmetry, y=spaceWarp, z=trailMode, w=simulationLayer
            uniform vec4 uBeatFx;    // x=beatAmp, y=beatMask(0..63), z=effBaseBeat, w=effColorBeat
            uniform vec4 uSceneFx;   // x=effectSize, y=effectDirection, z=themeScape(0..4), w=brightnessScale
            uniform float uPerfQuality; // 0.0=FAST, 0.5=BALANCED, 1.0=ULTRA

            const float PI = 3.14159265;
            const float TAU = 6.28318530;

            vec3 hsv2rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            vec3 rgb2hsv(vec3 c) {
                vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
                vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
                vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
                float d = q.x - min(q.w, q.y);
                float e = 0.0001;
                return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
            }

            // Smooth Reinhard soft shoulder to prevent whiteout while keeping vivid color
            vec3 softClip(vec3 c) {
                c = max(c, vec3(0.0));
                return c / (vec3(1.0) + c * 0.92);
            }

            vec3 applyColorMode(vec3 col, float mode, float beatHue, float beat, float treb) {
                col = max(col, vec3(0.0));
                float lum = dot(col, vec3(0.299, 0.587, 0.114));
                if (mode < 0.5) {
                    // 0: RAINBOW — signature palette + smooth music/beat hue drift
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 0.42 + treb * 0.04);
                    hsv.y = clamp(hsv.y * 1.04, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 1.5) {
                    // 1: BEAT SHIFT — energetic beat-triggered palette rotation
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 1.25 + clamp(beat, 0.0, 1.0) * 0.14);
                    hsv.y = clamp(hsv.y * 1.08, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 2.5) {
                    // 2: CYBER — neon cyan, electric violet, hot magenta
                    float phase = clamp(lum * 1.12 + clamp(beat, 0.0, 1.0) * 0.15, 0.0, 1.0);
                    vec3 cA = vec3(0.04, 0.85, 0.98);
                    vec3 cB = vec3(0.95, 0.14, 0.74);
                    vec3 cC = vec3(0.58, 0.92, 1.0);
                    vec3 pal = mix(cA, cB, smoothstep(0.08, 0.65, phase));
                    pal = mix(pal, cC, smoothstep(0.70, 1.0, phase));
                    return pal * lum * 1.08;
                } else if (mode < 3.5) {
                    // 3: FIRE — deep crimson, ember orange, solar gold
                    float phase = clamp(lum * 1.20 + clamp(beat, 0.0, 1.0) * 0.10, 0.0, 1.0);
                    vec3 cA = vec3(0.92, 0.10, 0.03);
                    vec3 cB = vec3(1.0, 0.48, 0.05);
                    vec3 cC = vec3(1.0, 0.90, 0.34);
                    vec3 pal = mix(cA, cB, smoothstep(0.05, 0.55, phase));
                    pal = mix(pal, cC, smoothstep(0.58, 0.98, phase));
                    return pal * lum * 1.08;
                } else if (mode < 4.5) {
                    // 4: PHOSPHOR — classic CRT emerald green & mint highlight
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.0, 0.86, 0.28), vec3(0.52, 0.98, 0.74), smoothstep(0.45, 0.98, phase));
                    return pal * lum * 1.10;
                } else if (mode < 5.5) {
                    // 5: VAPORWAVE — sunset pink, soft lavender, mint teal
                    float phase = clamp(lum * 1.15 + clamp(beat, 0.0, 1.0) * 0.10, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.08, 0.88, 0.80), vec3(0.98, 0.32, 0.70), smoothstep(0.15, 0.75, phase));
                    return pal * lum * 1.08;
                } else if (mode < 6.5) {
                    // 6: ARCTIC ICE — deep glacier blue to crystalline cyan
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.06, 0.40, 0.95), vec3(0.68, 0.94, 1.0), smoothstep(0.20, 0.95, phase));
                    return pal * lum * 1.08;
                } else if (mode < 7.5) {
                    // 7: RETRO AMBER — classic monochrome amber CRT
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.90, 0.42, 0.02), vec3(1.0, 0.82, 0.36), smoothstep(0.35, 0.98, phase));
                    return pal * lum * 1.10;
                } else if (mode < 8.5) {
                    // 8: THERMAL IR — indigo -> magenta -> orange -> gold
                    float phase = clamp(lum * 1.12 + clamp(beat, 0.0, 1.0) * 0.08, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.18, 0.05, 0.62), vec3(0.92, 0.12, 0.46), smoothstep(0.05, 0.45, phase));
                    pal = mix(pal, vec3(1.0, 0.88, 0.24), smoothstep(0.45, 0.92, phase));
                    return pal * lum * 1.10;
                } else {
                    // 9: MONO SILVER — crisp high-contrast platinum monochrome
                    return vec3(lum * 1.04, lum * 1.06, lum * 1.10);
                }
            }

            vec2 applySymmetryCoord(vec2 p, float symMode) {
                if (symMode < 0.5) return p;
                if (symMode < 1.5) return vec2(abs(p.x), p.y);
                if (symMode < 2.5) return vec2(p.x, abs(p.y));
                if (symMode < 3.5) return abs(p);
                float folds = (symMode < 4.5) ? 6.0 : ((symMode < 5.5) ? 8.0 : 12.0);
                float r = length(p);
                float a = atan(p.y, p.x + 0.0001);
                float seg = 6.2831853 / folds;
                a = mod(a + 6.2831853, seg);
                a = abs(a - seg * 0.5);
                return vec2(cos(a), sin(a)) * r;
            }

            vec3 renderSimulationLayer(float simMode, vec2 p, float t, vec4 audio, vec2 tilt) {
                if (simMode < 0.5) return vec3(0.0);
                float bass = audio.x;
                float mid = audio.y;
                float treb = audio.z;
                float beat = audio.w;
                if (simMode < 1.5) {
                    float m = 2.0 + floor(bass * 4.0 + 0.5);
                    float n = 3.0 + floor(mid * 5.0 + 0.5) + 0.5 * sin(t * 0.6);
                    vec2 q = p * 1.45 + tilt * 0.25;
                    float ch = cos(m * 3.14159 * q.x) * cos(n * 3.14159 * q.y) - cos(n * 3.14159 * q.x) * cos(m * 3.14159 * q.y);
                    float line = exp(-abs(ch) * (10.0 - beat * 2.5));
                    vec3 c = hsv2rgb(vec3(fract(0.55 + mid * 0.35 + t * 0.04), 0.85, 0.92));
                    return c * line * (0.55 + beat * 0.30);
                } else if (simMode < 2.5) {
                    vec2 c1 = vec2(sin(t * 0.6) * 0.45, cos(t * 0.5) * 0.35) + tilt * 0.2;
                    vec2 c2 = vec2(cos(t * 0.7) * 0.48, -sin(t * 0.45) * 0.40);
                    vec2 c3 = vec2(0.0, 0.0);
                    float w1 = sin(length(p - c1) * (18.0 + bass * 10.0) - t * 6.0);
                    float w2 = sin(length(p - c2) * (22.0 + mid * 10.0) - t * 5.2);
                    float w3 = sin(length(p - c3) * (26.0 + treb * 12.0) - t * 7.5);
                    float sum = (w1 + w2 + w3) / 3.0;
                    float crest = pow(max(sum * 0.5 + 0.5, 0.0001), 4.0);
                    vec3 c = hsv2rgb(vec3(fract(0.52 + sum * 0.18 + t * 0.03), 0.88, 0.92));
                    return c * crest * (0.50 + bass * 0.35);
                } else if (simMode < 3.5) {
                    vec2 q = p * 2.1 + tilt * 0.45;
                    for (int i = 0; i < 3; i++) {
                        float fi = float(i) + 1.0;
                        q += vec2(sin(q.y * 1.9 + t * 0.8 * fi + bass * 2.0), cos(q.x * 1.9 - t * 0.7 * fi + mid * 2.0)) * 0.32;
                    }
                    float bands = 0.5 + 0.5 * sin(q.x * 3.0 + q.y * 2.4 + t);
                    vec3 c = hsv2rgb(vec3(fract(bands * 0.55 + t * 0.05 + beat * 0.1), 0.90, 0.88));
                    return c * smoothstep(0.30, 0.92, bands) * (0.48 + bass * 0.35);
                } else if (simMode < 4.5) {
                    float r = length(p);
                    float a = atan(p.y, p.x + 0.0001);
                    float spikes = sin(a * 12.0 + t * 1.8) * cos(r * 14.0 - t * 3.5 - bass * 5.0);
                    float h = spikes * (0.35 + bass * 0.55);
                    float rim = smoothstep(0.15, 0.85, abs(h));
                    float spec = pow(max(0.5 + 0.5 * sin(a * 6.0 + tilt.x * 4.0 + h * 5.0), 0.0001), 8.0);
                    vec3 metal = vec3(0.14, 0.18, 0.24) * rim + vec3(0.70, 0.84, 0.98) * spec * (0.48 + beat * 0.40);
                    return metal * exp(-r * 0.75);
                } else {
                    vec2 q = p * 5.5;
                    float f1 = sin(q.x + sin(q.y * 1.4 + t * 0.7) * 2.2) * cos(q.y + cos(q.x * 1.3 - t * 0.6) * 2.2);
                    float f2 = sin((q.x + q.y) * 0.9 - t * 0.9 + bass * 3.0);
                    float pat = smoothstep(-0.08, 0.08, f1 + f2 * 0.35);
                    float edge = exp(-abs(f1 + f2 * 0.35) * 14.0);
                    vec3 c = hsv2rgb(vec3(fract(0.82 + pat * 0.28 + t * 0.03), 0.88, 0.88));
                    return c * (edge * 0.65 + pat * 0.20) * (0.48 + mid * 0.38);
                }
            }

            float specAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).r;
            }

            float waveLAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).g * 2.0 - 1.0;
            }

            float waveRAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).b * 2.0 - 1.0;
            }

            float waveAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).a * 2.0 - 1.0;
            }

            vec2 rot2d(vec2 p, float a) {
                float c = cos(a);
                float s = sin(a);
                return vec2(p.x * c - p.y * s, p.x * s + p.y * c);
            }

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float noise2d(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            float fbmFog(vec2 p, float t) {
                float v = 0.0;
                float amp = 0.52;
                vec2 q = p;
                for (int i = 0; i < 3; i++) {
                    v += amp * noise2d(q + vec2(t * 0.22, -t * 0.14));
                    q = rot2d(q * 2.05, 0.45) + vec2(1.7, 2.3);
                    amp *= 0.5;
                }
                return v;
            }

            // Distance to continuous 2D line segment (eliminates dotted/broken laser or scope chains)
            float sdSegment(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.00001), 0.0, 1.0);
                return length(pa - ba * h);
            }

            // Signed distance to regular N-sided polygon of radius r
            float sdPolygon(vec2 p, float r, float sides) {
                float a = atan(p.y, p.x) + PI;
                float seg = TAU / sides;
                float d = cos(floor(0.5 + a / seg) * seg - a) * length(p);
                return d - r;
            }

            // Signed distance to a diamond / rhombus
            float sdDiamond(vec2 p, vec2 b) {
                vec2 q = abs(p);
                return (q.x / b.x + q.y / b.y - 1.0) * min(b.x, b.y) * 0.7;
            }

            // Crisp, controlled feedback warp UV & decay (.xy = uv, .z = decay)
            vec3 warpForPreset(float pid, vec2 uv, vec2 p, float t, vec4 a) {
                vec2 c = uv - 0.5;
                float r = length(p);

                if (pid < 0.5) {
                    // 0: HYPER TUNNEL — receding radial pull into vanishing point
                    float zoom = 0.980 - a.x * 0.008 - a.w * 0.005;
                    float twist = 0.004 * sin(t * 0.55) + a.y * 0.003;
                    vec2 w = rot2d(c * zoom, twist);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 1.5) {
                    // 1: LIQUID PLASMA — gentle organic curl drift
                    vec2 flow = vec2(sin(uv.y * 9.0 + t * 0.8), cos(uv.x * 9.0 - t * 0.7)) * 0.0022;
                    vec2 w = rot2d(c * 0.995, 0.002 * cos(t * 0.5)) + flow;
                    return vec3(w + 0.5, 0.74);
                } else if (pid < 2.5) {
                    // 2: WARP STARFIELD — spiraling hyperspace streak pull
                    float zoom = 0.976 - a.x * 0.008 - a.w * 0.006;
                    float slipTwist = 0.008 + 0.006 / (r + 0.35);
                    vec2 w = rot2d(c * zoom, slipTwist);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 3.5) {
                    // 3: INFERNO EQ — upward turbulent advection matching real rising flames
                    float turbX = sin(uv.y * 28.0 - t * 7.2 + uv.x * 16.0) * (0.0032 + a.x * 0.0022);
                    float riseY = 0.009 + a.x * 0.005;
                    return vec3(uv.x + turbX, uv.y - riseY, 0.54);
                } else if (pid < 4.5) {
                    // 4: KALEIDOSCOPE — crisp slow geometric rotation
                    float zoom = 0.992 - a.x * 0.004;
                    vec2 w = rot2d(c * zoom, 0.004 + a.z * 0.003);
                    return vec3(w + 0.5, 0.74);
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — crisp low-persistence CRT
                    return vec3(uv.x, uv.y - 0.001, 0.56);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — clean subtle phosphor halo
                    return vec3(c * 0.994 + 0.5, 0.72);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — smooth spiral pull
                    float zoom = 0.989 - a.x * 0.005;
                    float swirl = 0.008 + a.y * 0.005 + 0.003 / (r + 0.35);
                    vec2 w = rot2d(c * zoom, swirl);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — calm radial flare drift
                    float blast = 0.989 - a.x * 0.005 - a.w * 0.004;
                    return vec3(rot2d(c * blast, 0.002) + 0.5, 0.72);
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — clean crisp air persistence so beams stay razor sharp
                    return vec3(uv, 0.52);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — authentic crisp CRT phosphor persistence
                    return vec3(c * 0.997 + 0.5, 0.78);
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — crisp gentle downward rain trail
                    float drip = 0.0045 + a.z * 0.0025;
                    return vec3(uv.x, uv.y + drip, 0.76);
                } else if (pid < 12.5) {
                    // 12: COSMIC NEBULA — gentle gravitational swirl
                    float zoom = 0.993 - a.x * 0.004;
                    float swirl = 0.003 + a.y * 0.003 + 0.0015 / (r + 0.45);
                    return vec3(rot2d(c * zoom, swirl) + 0.5, 0.74);
                } else if (pid < 13.5) {
                    // 13: ACID TRIP — melting psychedelic liquid warp
                    vec2 melt = vec2(
                        sin(uv.y * 14.0 + t * 1.4 + a.x * 1.8),
                        cos(uv.x * 14.0 - t * 1.2 + a.y * 1.8)
                    ) * (0.0038 + a.w * 0.0028);
                    vec2 w = rot2d(c * (0.991 - a.x * 0.004), 0.006 * sin(t * 0.6)) + melt;
                    return vec3(w + 0.5, 0.76);
                } else if (pid < 14.5) {
                    // 14: OCEAN WAVES — low persistence so crests and foam stay razor crisp
                    float swellX = sin(uv.y * 14.0 - t * 1.5) * (0.0018 + a.x * 0.0015);
                    return vec3(uv.x + swellX, uv.y - 0.001, 0.40);
                } else if (pid < 15.5) {
                    // 15: CLOUD ISLAND — crisp 3D anime rotating island
                    return vec3(uv, 0.18);
                } else if (pid < 16.5) {
                    // 16: AURORA FJORD — gentle upward shimmering curtain lift
                    float shimmer = sin(uv.x * 14.0 + t * 1.0) * 0.0014;
                    return vec3(uv.x + shimmer, uv.y + 0.0025 + a.z * 0.0015, 0.58);
                } else {
                    // 17: FRACTAL LOTUS — breathing sacred-geometry expansion
                    float breathe = 0.992 - a.x * 0.005 - a.w * 0.003;
                    return vec3(rot2d(c * breathe, 0.004 * cos(t * 0.45)) + 0.5, 0.74);
                }
            }

            // === 15: ANIME 3D FLOATING CLOUD ISLAND HELPERS ===
            float ciCoastRad(vec2 xz) {
                float a = atan(xz.y, xz.x);
                return 2.55
                    + 0.045 * sin(a * 4.0 + 0.45)
                    + 0.024 * cos(a * 7.0 - 1.10);
            }

            float ciAngleDiff(float a, float b) {
                return abs(mod(a - b + PI, TAU) - PI);
            }

            vec2 ciWaterMask(vec2 xz, float r, float rad) {
                float rn = clamp(r / max(rad, 0.001), 0.0, 1.5);
                float a = atan(xz.y, xz.x);
                // Procedural flat-earth continents surrounded by a vast world ocean
                float contNoise = noise2d(xz * 0.95 + vec2(1.4, -0.8)) * 0.65
                                + noise2d(xz * 2.10 - vec2(2.3, 1.7)) * 0.35;
                // Central polar highland + 4 major surrounding continental lobes
                float centerLand = smoothstep(0.30, 0.14, rn);
                float ringContinents = smoothstep(0.46, 0.62, contNoise + 0.14 * cos(a * 3.0 - 0.4) * smoothstep(0.20, 0.65, rn))
                                     * smoothstep(0.90, 0.72, rn)
                                     * smoothstep(0.18, 0.32, rn);
                float landMask = clamp(max(centerLand, ringContinents), 0.0, 1.0);
                // Outer world ocean moat inside the glacial rim wall
                float oceanMask = (1.0 - landMask) * smoothstep(0.94, 0.86, rn);
                // 4 cardinal edge spillways breaching the outer ice wall into waterfalls
                float d1 = ciAngleDiff(a, 0.45);
                float d2 = ciAngleDiff(a, 2.02);
                float d3 = ciAngleDiff(a, -1.12);
                float d4 = ciAngleDiff(a, -2.69);
                float minAng = min(min(d1, d2), min(d3, d4));
                float arcDist = minAng * max(r, 0.40);
                float spillM = smoothstep(0.15, 0.07, arcDist) * smoothstep(0.76, 0.88, rn);
                return vec2(clamp(max(oceanMask, spillM), 0.0, 1.0), spillM);
            }

            vec4 ciTopSurface(vec2 xz, float r, float rad) {
                float rn = clamp(r / max(rad, 0.001), 0.0, 1.5);
                float edgeFade = smoothstep(1.02, 0.84, rn);

                float meadow = 0.11 + 0.065 * noise2d(xz * 1.6 + vec2(1.3, 2.7))
                             + 0.032 * noise2d(xz * 4.2 - vec2(0.8, 1.1));

                // Central polar peak + continental mountain ranges spread across the flat-earth disc
                vec2 m1 = xz - vec2(-0.18, -0.22);
                float d1 = length(m1);
                float ridge1 = 0.09 * abs(sin(atan(m1.y, m1.x) * 4.0 + d1 * 4.0));
                float peak1 = 0.62 * exp(-d1 * d1 * 2.1) * (1.0 + ridge1);

                vec2 m2 = xz - vec2(1.15, -0.55);
                float d2 = length(m2);
                float peak2 = 0.44 * exp(-d2 * d2 * 2.4) * (1.0 + 0.08 * sin(atan(m2.y, m2.x) * 3.0));

                vec2 m3 = xz - vec2(-1.05, 0.85);
                float peak3 = 0.38 * exp(-dot(m3, m3) * 2.5);

                vec2 m4 = xz - vec2(0.78, 1.05);
                float peak4 = 0.34 * exp(-dot(m4, m4) * 2.8);

                float crag = 0.052 * noise2d(xz * 6.0) * smoothstep(0.14, 0.48, peak1 + peak2 + peak3 + peak4);
                float mtnH = (peak1 + peak2 + peak3 + peak4 + crag) * edgeFade;

                // Iconic Flat-Earth Outer Ice Wall / Perimeter Rim Ridge
                vec2 wm = ciWaterMask(xz, r, rad);
                float rimWall = smoothstep(0.86, 0.93, rn) * smoothstep(1.01, 0.96, rn) * (1.0 - wm.y * 0.92);
                float iceRidge = rimWall * (0.20 + 0.08 * noise2d(xz * 5.2 + vec2(2.1, -1.3)));

                float baseH = meadow * edgeFade + mtnH + iceRidge;

                float waterMask = wm.x * smoothstep(0.28, 0.12, mtnH) * (1.0 - rimWall * 0.85);
                float waterY = 0.075;
                baseH = mix(baseH, waterY, waterMask);

                float forestZone = smoothstep(0.09, 0.14, baseH)
                                 * smoothstep(0.36, 0.20, baseH)
                                 * smoothstep(0.84, 0.72, rn)
                                 * (1.0 - waterMask);
                float canopy = noise2d(xz * 7.5 + vec2(3.1, 1.7)) * 0.65
                             + noise2d(xz * 16.0 - vec2(2.4, 4.2)) * 0.35;
                float treeMask = smoothstep(0.45, 0.63, canopy) * forestZone;
                float treeBump = treeMask * (0.045 + 0.032 * noise2d(xz * 22.0));

                return vec4(baseH + treeBump, waterMask, treeMask, mtnH);
            }

            vec2 ciIslandMap(vec3 q, float t, float bass) {
                float r = length(q.xz);
                float rad = ciCoastRad(q.xz);
                float rn = r / max(rad, 0.001);

                vec4 surf = ciTopSurface(q.xz, r, rad);
                float topY = surf.x;

                // Wide flat-bottomed tectonic crust slab (Flat Earth profile)
                float slab = pow(max(0.0, 1.0 - rn * rn), 0.34);
                float strata = 0.038 * sin(q.y * 18.0 + noise2d(q.xz * 3.2) * 2.8);
                float rockCrag = 0.09 * noise2d(q.xz * 2.4 + vec2(0.7, 2.1))
                               + 0.045 * noise2d(q.xz * 6.5);
                float botY = -0.68 * slab - 0.10 * exp(-r * r * 1.4) + (rockCrag + strata) * smoothstep(0.08, 0.55, rn);

                float dSide = (r - rad) * 0.78;
                float dTop = (q.y - topY) * 0.62;
                float dBot = (botY - q.y) * 0.65;
                float dIsland = max(dSide, max(dTop, dBot));

                vec3 sp = q - vec3(0.16, 0.24, 0.06);
                float dSpire = max(length(sp.xz) - (0.042 - clamp(sp.y, 0.0, 0.24) * 0.14), abs(sp.y - 0.11) - 0.13);

                vec2 res = vec2(dIsland, 0.0);
                if (dSpire < res.x) {
                    res = vec2(dSpire, 2.0);
                }

                for (int k = 0; k < 3; k++) {
                    float fk = float(k);
                    float ang = fk * 2.12 + t * (0.14 + fk * 0.03);
                    float orbitR = 2.95 + fk * 0.22;
                    float oy = -0.18 - fk * 0.16 + sin(t * 1.1 + fk * 2.3) * 0.07 + bass * 0.025;
                    vec3 rp = q - vec3(cos(ang) * orbitR, oy, sin(ang) * orbitR);
                    float sz = 0.14 - fk * 0.022;
                    vec3 sr = rp / vec3(1.15, 0.95, 1.0);
                    float dRock = (length(sr) - sz + 0.025 * sin(rp.x * 18.0) * cos(rp.z * 18.0)) * 0.85;
                    if (dRock < res.x) {
                        res = vec2(dRock, 1.0);
                    }
                }
                return res;
            }

            vec3 ciCalcNormal(vec3 q, float t, float bass) {
                vec2 e = vec2(0.012, -0.012);
                return normalize(
                    e.xyy * ciIslandMap(q + e.xyy, t, bass).x +
                    e.yyx * ciIslandMap(q + e.yyx, t, bass).x +
                    e.yxy * ciIslandMap(q + e.yxy, t, bass).x +
                    e.xxx * ciIslandMap(q + e.xxx, t, bass).x
                );
            }

            vec3 ciRenderCloudIsland(vec2 p, float t, float bass, float mid, float treb, float beat, vec4 tilt) {
                float camAng = t * 0.21 + tilt.x * 1.35;
                float camPitch = clamp(0.60 - tilt.y * 0.34, 0.24, 0.96);
                float camDist = 4.55 - bass * 0.12;
                float bob = sin(t * 0.85) * 0.042 + bass * 0.022;

                vec3 ro = vec3(
                    sin(camAng) * cos(camPitch),
                    sin(camPitch),
                    cos(camAng) * cos(camPitch)
                ) * camDist;
                vec3 ta = vec3(0.0, 0.04 + bob, 0.0);
                vec3 cw = normalize(ta - ro);
                vec3 cu = normalize(cross(cw, vec3(0.0, 1.0, 0.0)));
                vec3 cv = cross(cu, cw);
                vec3 rd = normalize(p.x * cu + p.y * cv + 1.48 * cw);

                // 5 Tailored Island Biomes (uSceneFx.z):
                // 0=TROPICAL LAGOON, 1=SAKURA SHRINE, 2=VOLCANIC CALDERA, 3=GLACIER CITADEL, 4=GOLDEN SUNSET
                float scape = uSceneFx.z;
                vec3 sunDir = normalize(vec3(0.68, 0.44, -0.58));
                if (scape > 3.5) {
                    sunDir = normalize(vec3(0.78, 0.24, -0.58));
                }
                float skyH = clamp(rd.y * 0.88 + 0.26, 0.0, 1.0);
                vec3 zenithCol = vec3(0.05, 0.20, 0.56) + vec3(0.02, 0.04, 0.08) * mid;
                vec3 midSkyCol = vec3(0.16, 0.48, 0.82);
                vec3 horizCol = vec3(0.86, 0.62, 0.44);
                vec3 sunHaloCol = vec3(0.95, 0.72, 0.42);
                vec3 sunCoreCol = vec3(1.0, 0.92, 0.74);
                if (scape > 0.5 && scape < 1.5) {
                    // 1: SAKURA SHRINE — rose-violet twilight sky
                    zenithCol = vec3(0.16, 0.09, 0.36) + vec3(0.03, 0.02, 0.06) * mid;
                    midSkyCol = vec3(0.56, 0.28, 0.54);
                    horizCol = vec3(0.94, 0.64, 0.72);
                    sunHaloCol = vec3(0.98, 0.58, 0.72);
                    sunCoreCol = vec3(1.0, 0.88, 0.92);
                } else if (scape >= 1.5 && scape < 2.5) {
                    // 2: VOLCANIC CALDERA — dramatic obsidian & glowing ember sky
                    zenithCol = vec3(0.08, 0.03, 0.06) + vec3(0.04, 0.015, 0.01) * mid;
                    midSkyCol = vec3(0.30, 0.08, 0.09);
                    horizCol = vec3(0.82, 0.30, 0.10);
                    sunHaloCol = vec3(0.98, 0.36, 0.08);
                    sunCoreCol = vec3(1.0, 0.76, 0.34);
                } else if (scape >= 2.5 && scape < 3.5) {
                    // 3: GLACIER CITADEL — crisp arctic sapphire & aurora sky
                    zenithCol = vec3(0.02, 0.09, 0.24) + vec3(0.01, 0.05, 0.07) * mid;
                    midSkyCol = vec3(0.08, 0.34, 0.56);
                    horizCol = vec3(0.54, 0.82, 0.92);
                    sunHaloCol = vec3(0.46, 0.90, 0.96);
                    sunCoreCol = vec3(0.88, 0.98, 1.0);
                } else if (scape >= 3.5) {
                    // 4: GOLDEN SUNSET — rich amber-magenta golden hour
                    zenithCol = vec3(0.14, 0.08, 0.30) + vec3(0.04, 0.02, 0.05) * mid;
                    midSkyCol = vec3(0.62, 0.24, 0.34);
                    horizCol = vec3(0.98, 0.58, 0.24);
                    sunHaloCol = vec3(1.0, 0.62, 0.22);
                    sunCoreCol = vec3(1.0, 0.92, 0.64);
                }
                vec3 sky = mix(horizCol, midSkyCol, smoothstep(0.02, 0.42, skyH));
                sky = mix(sky, zenithCol, smoothstep(0.38, 0.96, skyH));

                // Sun disc + soft biome halo + arctic aurora ribbon on Glacier Citadel
                float sunAmt = max(dot(rd, sunDir), 0.0);
                sky += sunHaloCol * pow(sunAmt, 7.0) * 0.32;
                sky += sunCoreCol * pow(sunAmt, 105.0) * 0.66;
                if (scape >= 2.5 && scape < 3.5 && rd.y > 0.06) {
                    float aur = pow(0.5 + 0.5 * sin(rd.x * 7.5 + t * 0.6 + sin(rd.z * 4.0) * 1.4), 3.0);
                    sky += mix(vec3(0.08, 0.90, 0.56), vec3(0.42, 0.30, 0.95), clamp(rd.y * 1.8, 0.0, 1.0)) * aur * smoothstep(0.06, 0.36, rd.y) * 0.32;
                }

                if (rd.y > 0.02) {
                    vec2 skyUv = rd.xz / (rd.y + 0.22);
                    float cirrus = fbmFog(skyUv * 1.2 + vec2(t * 0.04, 0.0), t * 0.12);
                    float cBand = smoothstep(0.54, 0.82, cirrus) * smoothstep(0.02, 0.25, rd.y) * smoothstep(0.88, 0.32, rd.y);
                    sky = mix(sky, vec3(0.92, 0.88, 0.84), cBand * 0.36);
                }

                // Surrounding sunlit turquoise-cobalt ocean & cumulus cloud ring below the island
                vec3 col = sky;
                if (rd.y < 0.08) {
                    float planeT = (-1.15 - ro.y) / min(rd.y, -0.025);
                    if (planeT > 0.0 && planeT < 35.0) {
                        vec3 cp = ro + rd * planeT;
                        vec2 cuv = cp.xz * 0.26 + vec2(t * 0.06, -t * 0.03);
                        float c1 = fbmFog(cuv, t * 0.15);
                        float c2 = fbmFog(cuv * 2.1 + vec2(3.7, -1.9), t * 0.20);
                        float puffs = clamp(c1 * 0.70 + c2 * 0.40, 0.0, 1.0);
                        float cloudShade = smoothstep(0.32, 0.80, puffs);
                        float seaWave = 0.5 + 0.5 * sin(cp.x * 2.2 - t * 1.1 + cp.z * 1.5);
                        vec3 seaBase = mix(vec3(0.04, 0.24, 0.46), vec3(0.08, 0.46, 0.66), seaWave);
                        vec3 cShadow = vec3(0.30, 0.40, 0.62);
                        vec3 cLit = vec3(0.88, 0.86, 0.84);
                        vec3 cGold = sunHaloCol * pow(sunAmt, 4.0) * 0.34;
                        if (scape > 0.5 && scape < 1.5) {
                            seaBase = mix(vec3(0.16, 0.14, 0.34), vec3(0.34, 0.22, 0.48), seaWave);
                            cShadow = vec3(0.38, 0.26, 0.48);
                            cLit = vec3(0.94, 0.82, 0.88);
                        } else if (scape >= 1.5 && scape < 2.5) {
                            seaBase = mix(vec3(0.12, 0.04, 0.06), vec3(0.42, 0.12, 0.05), seaWave);
                            cShadow = vec3(0.22, 0.12, 0.14);
                            cLit = vec3(0.76, 0.46, 0.34);
                        } else if (scape >= 2.5 && scape < 3.5) {
                            seaBase = mix(vec3(0.03, 0.16, 0.32), vec3(0.12, 0.42, 0.62), seaWave);
                            cShadow = vec3(0.26, 0.44, 0.64);
                            cLit = vec3(0.86, 0.94, 0.98);
                        } else if (scape >= 3.5) {
                            seaBase = mix(vec3(0.16, 0.10, 0.24), vec3(0.46, 0.22, 0.26), seaWave);
                            cShadow = vec3(0.42, 0.24, 0.36);
                            cLit = vec3(0.96, 0.80, 0.62);
                        }
                        vec3 cloudCol = mix(cShadow, cLit, cloudShade) + cGold;
                        vec3 surfaceBelow = mix(seaBase, cloudCol, smoothstep(0.28, 0.62, puffs) * 0.78);
                        // Sun reflection shimmer on the water below
                        surfaceBelow += vec3(0.98, 0.82, 0.56) * pow(sunAmt, 14.0) * (0.35 + treb * 0.20);
                        float distFog = exp(-planeT * 0.065);
                        float horizonBlend = smoothstep(0.08, -0.09, rd.y);
                        col = mix(col, mix(horizCol * 0.90, surfaceBelow, distFog), horizonBlend * 0.92);
                    }
                }

                vec3 oc = ro - vec3(0.0, bob, 0.0);
                float bProj = dot(oc, rd);
                float cSphere = dot(oc, oc) - 3.35 * 3.35;
                float disc = bProj * bProj - cSphere;

                float hitT = 100.0;
                float hitId = -1.0;
                vec3 hitPos = vec3(0.0);

                if (disc > 0.0) {
                    float tStart = max(0.2, -bProj - sqrt(disc));
                    float tEnd = min(12.8, -bProj + sqrt(disc));
                    float tm = tStart;
                    float minStep = mix(0.044, 0.028, clamp(uPerfQuality, 0.0, 1.0));
                    float hitEps = mix(0.012, 0.008, clamp(uPerfQuality, 0.0, 1.0));
                    for (int i = 0; i < 36; i++) {
                        if (uPerfQuality < 0.35 && i >= 26) break;
                        vec3 pos = ro + rd * tm;
                        vec3 q = pos - vec3(0.0, bob, 0.0);
                        vec2 h = ciIslandMap(q, t, bass);
                        if (h.x < hitEps) {
                            hitT = tm;
                            hitId = h.y;
                            hitPos = q;
                            break;
                        }
                        tm += max(h.x * 0.82, minStep);
                        if (tm > tEnd) break;
                    }
                }

                if (hitId >= 0.0) {
                    vec3 n = ciCalcNormal(hitPos, t, bass);
                    float ndl = dot(n, sunDir);
                    float cel = smoothstep(-0.08, 0.14, ndl) * 0.75 + smoothstep(0.45, 0.68, ndl) * 0.25;
                    float rim = pow(clamp(1.0 - max(dot(n, -rd), 0.0), 0.0, 1.0), 3.0);

                    vec3 matCol = vec3(0.42, 0.34, 0.30);
                    if (hitId < 0.5) {
                        float r = length(hitPos.xz);
                        float rad = ciCoastRad(hitPos.xz);
                        float rn = r / max(rad, 0.001);
                        vec4 surf = ciTopSurface(hitPos.xz, r, rad);
                        float waterMask = surf.y;
                        float treeMask = surf.z;
                        float mtnH = surf.w;

                        float strataBand = 0.5 + 0.5 * sin(hitPos.y * 24.0 + noise2d(hitPos.xz * 5.2) * 2.8);
                        vec3 cliffLit = mix(vec3(0.52, 0.40, 0.30), vec3(0.36, 0.28, 0.32), strataBand);
                        vec3 cliffDark = vec3(0.18, 0.16, 0.28);

                        float upMask = smoothstep(0.32, 0.64, n.y) * smoothstep(-0.02, 0.08, hitPos.y);
                        vec3 grassCol = mix(vec3(0.12, 0.58, 0.28), vec3(0.38, 0.78, 0.32), noise2d(hitPos.xz * 4.2));

                        // Warm sandy coastal rim around outer plateau edge
                        float sandMask = smoothstep(0.74, 0.96, rn) * smoothstep(0.24, 0.08, mtnH) * (1.0 - waterMask);
                        vec3 sandCol = vec3(0.88, 0.76, 0.50);

                        float sakura = smoothstep(0.58, 0.74, noise2d(hitPos.xz * 3.1 + vec2(5.2, -2.1)));
                        vec3 pineCol = mix(vec3(0.05, 0.40, 0.22), vec3(0.18, 0.62, 0.30), cel);
                        vec3 sakuraCol = mix(vec3(0.88, 0.46, 0.64), vec3(0.98, 0.74, 0.84), cel);
                        vec3 treeCol = mix(pineCol, sakuraCol, sakura * 0.55);

                        float rockSlope = smoothstep(0.24, 0.44, mtnH);
                        vec3 mtnRock = mix(vec3(0.30, 0.32, 0.42), vec3(0.48, 0.45, 0.54), strataBand);
                        float snowMask = smoothstep(0.42, 0.55, hitPos.y + n.y * 0.08);
                        vec3 snowCol = mix(vec3(0.68, 0.78, 0.90), vec3(0.92, 0.92, 0.90), cel);

                        // Biome material overrides
                        if (scape > 0.5 && scape < 1.5) {
                            // 1: SAKURA SHRINE
                            grassCol = mix(vec3(0.18, 0.48, 0.30), vec3(0.46, 0.64, 0.42), noise2d(hitPos.xz * 4.2));
                            treeCol = mix(sakuraCol, vec3(0.98, 0.82, 0.88), 0.35 + sakura * 0.55);
                            cliffLit = mix(vec3(0.44, 0.34, 0.42), vec3(0.32, 0.24, 0.36), strataBand);
                            sandCol = vec3(0.88, 0.74, 0.72);
                        } else if (scape >= 1.5 && scape < 2.5) {
                            // 2: VOLCANIC CALDERA
                            float lavaCrack = pow(smoothstep(0.68, 0.94, strataBand), 2.0);
                            cliffLit = mix(vec3(0.20, 0.16, 0.18), vec3(0.12, 0.09, 0.11), strataBand) + vec3(0.96, 0.30, 0.04) * lavaCrack * (0.45 + bass * 0.35);
                            cliffDark = vec3(0.08, 0.06, 0.08);
                            grassCol = mix(vec3(0.16, 0.14, 0.15), vec3(0.28, 0.20, 0.16), noise2d(hitPos.xz * 4.2));
                            sandCol = vec3(0.24, 0.18, 0.16);
                            treeCol = mix(vec3(0.26, 0.14, 0.10), vec3(0.76, 0.24, 0.06), cel);
                            mtnRock = vec3(0.16, 0.13, 0.15);
                            snowCol = mix(vec3(0.92, 0.30, 0.06), vec3(1.0, 0.68, 0.18), cel);
                        } else if (scape >= 2.5 && scape < 3.5) {
                            // 3: GLACIER CITADEL
                            cliffLit = mix(vec3(0.36, 0.58, 0.78), vec3(0.54, 0.78, 0.92), strataBand);
                            cliffDark = vec3(0.12, 0.24, 0.44);
                            grassCol = mix(vec3(0.62, 0.80, 0.92), vec3(0.84, 0.93, 0.98), noise2d(hitPos.xz * 4.2));
                            sandCol = vec3(0.78, 0.92, 0.98);
                            treeCol = mix(vec3(0.10, 0.34, 0.42), vec3(0.58, 0.84, 0.94), cel);
                            mtnRock = mix(vec3(0.28, 0.46, 0.64), vec3(0.58, 0.78, 0.90), strataBand);
                            snowMask = smoothstep(0.22, 0.42, hitPos.y + n.y * 0.10);
                        } else if (scape >= 3.5) {
                            // 4: GOLDEN SUNSET
                            cliffLit = mix(vec3(0.62, 0.38, 0.24), vec3(0.44, 0.26, 0.28), strataBand);
                            grassCol = mix(vec3(0.48, 0.42, 0.14), vec3(0.78, 0.54, 0.18), noise2d(hitPos.xz * 4.2));
                            treeCol = mix(vec3(0.76, 0.34, 0.12), vec3(0.96, 0.64, 0.20), cel);
                            sandCol = vec3(0.94, 0.74, 0.44);
                        }

                        vec3 topMat = mix(grassCol, sandCol, sandMask * 0.85);
                        topMat = mix(topMat, treeCol, treeMask);
                        topMat = mix(topMat, mtnRock, rockSlope * (1.0 - treeMask * 0.7));
                        topMat = mix(topMat, snowCol, snowMask);
                        // Outer Flat-Earth Glacial Ice Wall / Perimeter Rim coloring
                        float iceWallRim = smoothstep(0.86, 0.93, rn) * (1.0 - waterMask);
                        vec3 rimIceCol = mix(vec3(0.68, 0.88, 0.98), vec3(0.92, 0.97, 1.0), cel);
                        if (scape > 0.5 && scape < 1.5) rimIceCol = mix(vec3(0.86, 0.72, 0.84), vec3(0.98, 0.90, 0.96), cel);
                        else if (scape >= 1.5 && scape < 2.5) rimIceCol = mix(vec3(0.24, 0.12, 0.14), vec3(0.98, 0.42, 0.10), cel);
                        else if (scape >= 3.5) rimIceCol = mix(vec3(0.90, 0.68, 0.44), vec3(1.0, 0.90, 0.70), cel);
                        topMat = mix(topMat, rimIceCol, iceWallRim * 0.88);

                        if (waterMask > 0.05) {
                            float ripple = 0.5 + 0.5 * sin(r * 28.0 - t * 6.5 + noise2d(hitPos.xz * 12.0) * 3.0);
                            vec3 waterCol = mix(vec3(0.04, 0.50, 0.74), vec3(0.24, 0.86, 0.94), ripple * 0.55 + 0.30);
                            if (scape >= 1.5 && scape < 2.5) {
                                // Glowing molten lava caldera lake
                                waterCol = mix(vec3(0.86, 0.18, 0.02), vec3(1.0, 0.78, 0.22), ripple * 0.65 + bass * 0.25);
                            } else if (scape >= 2.5 && scape < 3.5) {
                                waterCol = mix(vec3(0.22, 0.68, 0.90), vec3(0.74, 0.95, 1.0), ripple * 0.55 + 0.30);
                            } else if (scape >= 3.5) {
                                waterCol = mix(vec3(0.32, 0.22, 0.44), vec3(0.96, 0.64, 0.30), ripple * 0.55 + 0.30);
                            }
                            vec3 refl = reflect(rd, normalize(n + vec3(ripple * 0.06, 0.0, 0.0)));
                            float spec = pow(max(dot(refl, sunDir), 0.0), 32.0);
                            waterCol += sunCoreCol * spec * (0.58 + treb * 0.25);
                            float bankFoam = smoothstep(0.15, 0.45, waterMask) * smoothstep(0.85, 0.45, waterMask);
                            vec3 foamTint = (scape >= 1.5 && scape < 2.5) ? vec3(1.0, 0.56, 0.16) : vec3(0.88, 0.95, 0.98);
                            waterCol = mix(waterCol, foamTint, bankFoam * 0.42);
                            topMat = mix(topMat, waterCol, smoothstep(0.15, 0.55, waterMask));
                        }

                        vec3 cliffMat = mix(cliffDark, cliffLit, cel);
                        vec3 litTop = topMat * mix(vec3(0.45, 0.54, 0.76), vec3(0.96, 0.90, 0.82), cel);
                        matCol = mix(cliffMat, litTop, upMask);
                        matCol += vec3(0.95, 0.78, 0.54) * rim * 0.24 * smoothstep(-0.2, 0.5, ndl);
                        matCol += vec3(0.30, 0.42, 0.64) * smoothstep(0.0, -0.7, n.y) * 0.22;
                    } else if (hitId < 1.5) {
                        float moss = smoothstep(0.45, 0.72, n.y);
                        vec3 rock = mix(vec3(0.22, 0.18, 0.32), vec3(0.50, 0.38, 0.32), cel);
                        vec3 cap = mix(vec3(0.12, 0.48, 0.26), vec3(0.38, 0.76, 0.34), cel);
                        matCol = mix(rock, cap, moss) + vec3(0.95, 0.80, 0.58) * rim * 0.22;
                    } else {
                        vec3 spireCol = vec3(0.42, 0.86, 0.96);
                        if (scape > 0.5 && scape < 1.5) spireCol = vec3(0.94, 0.24, 0.32);
                        else if (scape >= 1.5 && scape < 2.5) spireCol = vec3(1.0, 0.44, 0.10);
                        else if (scape >= 2.5 && scape < 3.5) spireCol = vec3(0.68, 0.95, 1.0);
                        else if (scape >= 3.5) spireCol = vec3(1.0, 0.78, 0.32);
                        matCol = spireCol * (0.80 + beat * 0.26 + bass * 0.20)
                               + sunCoreCol * rim * 0.42;
                    }

                    float fogAmt = 1.0 - exp(-max(hitT - 2.2, 0.0) * 0.08);
                    col = mix(matCol, mix(midSkyCol, horizCol, 0.55), clamp(fogAmt, 0.0, 0.42));
                }

                for (int w = 0; w < 4; w++) {
                    float wfAng = (w == 0) ? 0.45 : ((w == 1) ? 2.02 : ((w == 2) ? -1.12 : -2.69));
                    vec2 dir2 = vec2(cos(wfAng), sin(wfAng));
                    float radW = ciCoastRad(dir2);
                    vec3 wfTop = vec3(dir2.x * (radW + 0.02), 0.09 + bob, dir2.y * (radW + 0.02));
                    float denom = dot(rd.xz, dir2);
                    if (abs(denom) > 0.05) {
                        float tw = dot(wfTop.xz - ro.xz, dir2) / denom;
                        if (tw > 0.2 && tw < hitT + 0.08) {
                            vec3 wp = ro + rd * tw;
                            vec2 tang = vec2(-dir2.y, dir2.x);
                            float lateral = dot(wp.xz - wfTop.xz, tang);
                            float fallY = wfTop.y - wp.y;
                            if (fallY > -0.04 && fallY < 1.75) {
                                float wfWidth = 0.068 + fallY * 0.028 + 0.012 * sin(fallY * 14.0 - t * 9.0);
                                float wfEdge = smoothstep(wfWidth, wfWidth * 0.15, abs(lateral));
                                float wfFade = smoothstep(-0.04, 0.08, fallY) * smoothstep(1.75, 1.10, fallY);
                                float streak = 0.62 + 0.38 * sin(fallY * 26.0 - t * 14.0 + lateral * 42.0);
                                float sparkle = pow(0.5 + 0.5 * sin(fallY * 45.0 - t * 18.0 + float(w) * 2.0), 3.0);
                                vec3 wfBase = vec3(0.32, 0.80, 0.94);
                                vec3 wfHi = vec3(0.90, 0.96, 1.0);
                                if (scape > 0.5 && scape < 1.5) { wfBase = vec3(0.66, 0.68, 0.94); wfHi = vec3(0.98, 0.86, 0.94); }
                                else if (scape >= 1.5 && scape < 2.5) { wfBase = vec3(0.96, 0.24, 0.04); wfHi = vec3(1.0, 0.84, 0.26); }
                                else if (scape >= 2.5 && scape < 3.5) { wfBase = vec3(0.42, 0.84, 0.98); wfHi = vec3(0.92, 0.99, 1.0); }
                                else if (scape >= 3.5) { wfBase = vec3(0.92, 0.56, 0.36); wfHi = vec3(1.0, 0.90, 0.72); }
                                vec3 wfCol = mix(wfBase, wfHi, streak * 0.70 + sparkle * 0.24);
                                float mistZone = smoothstep(0.85, 1.45, fallY) * smoothstep(1.75, 1.25, fallY);
                                float mistPuff = exp(-lateral * lateral * 14.0) * mistZone * (0.65 + 0.20 * sin(t * 2.5 + float(w)));
                                col = mix(col, wfCol, wfEdge * wfFade * (0.74 + treb * 0.14));
                                col += vec3(0.84, 0.90, 0.94) * 0.32 * mistPuff;
                            }
                        }
                    }
                }

                for (int b = 0; b < 7; b++) {
                    float fb = float(b);
                    float bAng = t * (0.34 + 0.04 * mod(fb, 3.0)) + fb * 0.92;
                    float bRad = 1.65 + 0.78 * sin(fb * 2.3) + 0.18 * sin(t * 0.6 + fb);
                    float bAlt = 0.58 + bob + 0.24 * cos(fb * 1.7 + t * 0.45);
                    vec3 bPos = vec3(cos(bAng) * bRad, bAlt, sin(bAng) * bRad);

                    vec3 toB = bPos - ro;
                    float tB = dot(toB, rd);
                    if (tB > 0.3 && tB < hitT) {
                        vec3 closest = ro + rd * tB;
                        vec3 diff = closest - bPos;
                        float bx = dot(diff, cu) * 18.0;
                        float by = dot(diff, cv) * 18.0;
                        float flap = sin(t * 8.5 + fb * 2.1) * 0.42;
                        float wingY = abs(bx) * 0.55 - bx * bx * (0.28 - flap * 0.45);
                        float birdDist = length(vec2(max(abs(bx) - 0.85, 0.0), (by - wingY) * 2.4));
                        float birdMask = smoothstep(0.22, 0.05, birdDist) * smoothstep(1.15, 0.25, abs(bx));
                        vec3 birdCol = mix(vec3(0.76, 0.84, 0.92), vec3(0.95, 0.92, 0.84), 0.5 + 0.5 * flap);
                        col = mix(col, birdCol, birdMask * 0.88);
                    }
                }

                return softClip(col);
            }

            // Crisp, title-faithful procedural scenes (0..8) with live audio-reactive backgrounds
            vec3 renderPresetA(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 0.5) {
                    // 0 (#1): HYPER TUNNEL — true receding 3D perspective tunnel with ribbed depth walls & speed streaks
                    float rSafe = max(r, 0.045);
                    float z = 0.62 / rSafe;
                    float travel = t * (2.6 + bass * 1.4) + beat * 0.35;
                    float tunnelZ = z + travel;

                    // Distinct live atmospheric tunnel background (deep indigo to violet horizon glow)
                    vec3 bg = mix(
                        vec3(0.02, 0.015, 0.08),
                        vec3(0.06, 0.03, 0.16) + vec3(0.05, 0.02, 0.08) * bass,
                        exp(-r * 1.65)
                    );
                    vec3 col = bg;

                    // Perspective octagonal ribbed rings rushing past camera
                    float depthFog = smoothstep(0.06, 0.26, r) * smoothstep(2.4, 0.12, r);
                    float ringFrac = abs(fract(tunnelZ * 0.55) - 0.5);
                    float rib = exp(-ringFrac * 26.0);

                    // Longitudinal tunnel wall rails converging sharply to vanishing point
                    float wallAng = fract((ang + sin(t * 0.22) * 0.25) / TAU * 12.0 + tunnelZ * 0.018);
                    float rail = exp(-abs(wallAng - 0.5) * 32.0);

                    // Wall shading gives true cylindrical 3D depth
                    float wallShade = 0.35 + 0.65 * pow(clamp(sin(ang * 6.0 + t * 0.4) * 0.5 + 0.5, 0.0, 1.0), 1.5);
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    vec3 wallHue = hsv2rgb(vec3(fract(0.56 + tunnelZ * 0.04 - t * 0.05 + uVisParams.w * 0.3), 0.90, 0.85));
                    vec3 ribHue = hsv2rgb(vec3(fract(0.84 - tunnelZ * 0.03 + t * 0.04), 0.88, 0.92));

                    col += wallHue * rail * (0.42 + sp * 0.35) * depthFog * wallShade;
                    col += ribHue * rib * (0.68 + bass * 0.30 + beat * 0.22) * depthFog;

                    // Radial speed streaks rushing past the viewer
                    float sCell = floor(angNorm * 24.0);
                    float sH = hash21(vec2(sCell, 3.7));
                    float streakZ = fract(tunnelZ * (0.28 + sH * 0.24) + sH * 5.0);
                    float streakAng = exp(-abs(fract(angNorm * 24.0) - 0.5) * 42.0);
                    float streakMask = smoothstep(0.65, 0.95, streakZ) * smoothstep(0.08, 0.32, r);
                    col += mix(vec3(0.22, 0.90, 1.0), vec3(1.0, 0.36, 0.86), sH) * streakAng * streakMask * (0.55 + treb * 0.30);

                    // Clean dark-rimmed vanishing point focal ring (never whites out!)
                    float vpRing = exp(-abs(r - (0.095 + bass * 0.025)) * 75.0) * (0.65 + beat * 0.25);
                    col += vec3(0.32, 0.92, 1.0) * vpRing;
                    return softClip(col);
                } else if (pid < 1.5) {
                    // 1 (#2): LIQUID PLASMA — rich flowing organic plasma currents + neon isolines over deep twilight abyss
                    vec3 bg = mix(vec3(0.015, 0.025, 0.09), vec3(0.04, 0.10, 0.18), 0.5 + 0.5 * p.y + mid * 0.15);
                    vec2 q = p * (2.6 + bass * 0.45);
                    float v1 = sin(q.x * 1.4 + t * 0.85 + sin(q.y * 1.6 - t * 0.65));
                    float v2 = cos(q.y * 1.5 - t * 0.78 + cos(q.x * 1.3 + t * 0.58));
                    float v3 = sin(length(q) * 2.3 - t * 1.05 + mid * 1.8);
                    float field = (v1 + v2 + v3) * 0.5;
                    float iso = abs(fract(field * 2.6) - 0.5);
                    float line = exp(-iso * 24.0) * (0.58 + treb * 0.30);
                    float glow = smoothstep(0.15, 0.95, 0.5 + 0.5 * sin(field * 3.1));
                    vec3 c1 = hsv2rgb(vec3(fract(field * 0.24 + t * 0.045 + 0.54), 0.90, 0.82));
                    vec3 c2 = hsv2rgb(vec3(fract(field * 0.18 + t * 0.035 + 0.78), 0.86, 0.38));
                    vec3 col = bg + c2 * glow * (0.55 + bass * 0.22) + c1 * line;
                    return softClip(col);
                } else if (pid < 2.5) {
                    // 2 (#3): WARP STARFIELD — 5 tailored space worlds + galactic dust band + 10-layer parallax warp stars
                    float scape = uSceneFx.z;
                    float dust = fbmFog(rot2d(p, t * 0.03) * 1.8, t * 0.12);
                    float dust2 = fbmFog(rot2d(p, -t * 0.02) * 3.4 + vec2(2.1, -1.3), t * 0.16);
                    vec3 spDeep = vec3(0.008, 0.012, 0.045);
                    vec3 spNeb = vec3(0.055, 0.028, 0.14);
                    vec3 spBand = vec3(0.03, 0.08, 0.16);
                    float hueBase = 0.54;
                    if (scape > 0.5 && scape < 1.5) { spDeep = vec3(0.006, 0.018, 0.065); spNeb = vec3(0.02, 0.09, 0.22); spBand = vec3(0.04, 0.16, 0.28); hueBase = 0.58; }
                    else if (scape >= 1.5 && scape < 2.5) { spDeep = vec3(0.045, 0.008, 0.020); spNeb = vec3(0.16, 0.025, 0.06); spBand = vec3(0.22, 0.05, 0.09); hueBase = 0.96; }
                    else if (scape >= 2.5 && scape < 3.5) { spDeep = vec3(0.006, 0.032, 0.028); spNeb = vec3(0.02, 0.12, 0.09); spBand = vec3(0.04, 0.18, 0.14); hueBase = 0.42; }
                    else if (scape >= 3.5) { spDeep = vec3(0.032, 0.018, 0.008); spNeb = vec3(0.14, 0.075, 0.02); spBand = vec3(0.20, 0.12, 0.04); hueBase = 0.10; }
                    vec3 bg = mix(spDeep, spNeb, smoothstep(0.28, 0.84, dust));
                    bg += spBand * exp(-abs(p.y + p.x * 0.35) * 2.2) * (0.55 + dust2 * 0.55 + mid * 0.35);
                    vec3 acc = bg;

                    float logR = log(max(r, 0.025));
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float slip1 = sin(ang * 5.0 - logR * 10.0 + t * (2.8 + bass * 1.1));
                    float slipRibbon = exp(-abs(slip1) * (12.0 + r * 10.0)) * smoothstep(0.06, 0.25, r) * smoothstep(1.55, 0.35, r);
                    vec3 slipCol = hsv2rgb(vec3(fract(hueBase + logR * 0.10 - t * 0.04), 0.86, 0.68));
                    acc += slipCol * slipRibbon * (0.36 + sp * 0.25);

                    for (int i = 0; i < 10; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 14.0 + fi * 2.0;
                        float shifted = angNorm * sectors + fi * 2.7;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = fract(h + t * (0.22 + h2 * 0.20 + bass * 0.10));
                        float starA = ((cellAng - fi * 2.7) + 0.5) / sectors * TAU - PI + starR * 0.18;
                        vec2 radDir = vec2(cos(starA), sin(starA));
                        vec2 starPos = radDir * starR * 1.38;
                        vec2 rel = p - starPos;

                        float d = length(rel);
                        float sz = 0.005 + starR * 0.010;
                        float twinkle = 0.78 + 0.22 * sin(t * 7.0 + h2 * 28.0);
                        float fadeIn = smoothstep(0.03, 0.22, starR);
                        float pt = exp(-d / sz) * fadeIn * twinkle;

                        float along = dot(rel, radDir);
                        float perp = length(rel - radDir * along);
                        float streakLen = 0.045 + starR * (0.11 + bass * 0.12 + beat * 0.09);
                        float inStreak = smoothstep(-streakLen, 0.0, along) * smoothstep(0.012, -0.002, along);
                        float streak = exp(-perp / (0.0026 + starR * 0.0036)) * inStreak * fadeIn * (0.50 + beat * 0.35);

                        float starHue = fract(hueBase + h2 * 0.24 + t * 0.02);
                        vec3 sCol = hsv2rgb(vec3(starHue, mix(0.22, 0.74, h), 0.90));
                        acc += sCol * (pt * 0.90 + streak * 0.65);
                    }
                    float hudR = 0.11 + bass * 0.05 + sp * 0.03;
                    vec3 hudCol = hsv2rgb(vec3(fract(hueBase + 0.04), 0.82, 0.96));
                    acc += hudCol * (exp(-abs(r - hudR) * 110.0) * (0.52 + beat * 0.30) + exp(-abs(r - hudR * 1.65) * 70.0) * 0.22);
                    return softClip(acc);
                } else if (pid < 3.5) {
                    // 3 (#4): INFERNO EQ — real layered turbulent flames rising organically from the bottom
                    float fx = uv.x;
                    float fy = uv.y;

                    // Warm dark charcoal-to-ember haze background pulsing gently with bass
                    vec3 bg = mix(
                        vec3(0.11, 0.025, 0.012) * (0.85 + bass * 0.45),
                        vec3(0.018, 0.010, 0.018),
                        smoothstep(0.0, 0.92, fy)
                    );

                    // Audio spectrum smoothly drives flame envelope height across X
                    float sp = specAt(clamp(fx, 0.0, 1.0));
                    float envCenter = 0.22 + sp * 0.56 + bass * 0.16;

                    // Multi-octave upward turbulent advection (real flickering tongues)
                    vec2 adv1 = vec2(fx * 5.8, fy * 4.2 - t * 3.1);
                    vec2 adv2 = vec2(fx * 11.5 + sin(fy * 6.0 - t * 4.5) * 0.45, fy * 7.8 - t * 5.2);
                    float n1 = fbmFog(adv1, t * 0.35);
                    float n2 = fbmFog(adv2, t * 0.55);
                    float sway = (n1 - 0.5) * 0.38 * smoothstep(0.0, 0.65, fy);

                    // Layered organic flame density shape
                    float flameCoreH = envCenter * (0.80 + 0.48 * n1 + 0.28 * n2);
                    float flameBody = clamp((flameCoreH - fy + sway * 0.30) / max(flameCoreH, 0.18), 0.0, 1.0);
                    float density = pow(flameBody, 1.15) * (0.72 + 0.55 * n2);

                    // Wispy upper flickering flame tongues
                    float tongueNoise = fbmFog(vec2(fx * 8.5 + sway, fy * 5.5 - t * 4.8), t * 0.4);
                    float tongues = smoothstep(0.32, 0.78, tongueNoise + (envCenter - fy) * 1.15)
                                  * smoothstep(envCenter + 0.26, envCenter - 0.08, fy)
                                  * smoothstep(0.02, 0.18, fy);
                    float fireTemp = clamp(density * 1.15 + tongues * 0.38, 0.0, 1.0);

                    // Authentic blackbody flame gradient: dark smoke/red -> deep crimson -> bright orange -> yellow-white hot core
                    vec3 smokeCol = vec3(0.14, 0.03, 0.02);
                    vec3 redCol = vec3(0.78, 0.09, 0.015);
                    vec3 orangeCol = vec3(0.98, 0.42, 0.03);
                    vec3 goldCol = vec3(1.0, 0.86, 0.28);
                    vec3 hotCoreCol = vec3(1.0, 0.96, 0.76);

                    vec3 fireCol = mix(smokeCol, redCol, smoothstep(0.08, 0.32, fireTemp));
                    fireCol = mix(fireCol, orangeCol, smoothstep(0.28, 0.58, fireTemp));
                    fireCol = mix(fireCol, goldCol, smoothstep(0.55, 0.82, fireTemp));
                    fireCol = mix(fireCol, hotCoreCol, smoothstep(0.80, 0.98, fireTemp) * smoothstep(0.38, 0.0, fy));

                    float alpha = smoothstep(0.06, 0.34, fireTemp);
                    vec3 col = mix(bg, fireCol, alpha);

                    // Soft dark smoke wisps rising above flame tips
                    float smokeMask = smoothstep(0.42, 0.82, n1) * smoothstep(envCenter - 0.06, envCenter + 0.20, fy) * smoothstep(0.98, envCenter + 0.16, fy);
                    col = mix(col, vec3(0.08, 0.045, 0.04), smokeMask * 0.42);

                    // Rising glowing embers / sparks
                    vec2 eGrid = vec2(fx * 22.0 + sin(t * 2.1 + fy * 8.0) * 0.35, fy * 16.0 - t * 3.8);
                    vec2 eId = floor(eGrid);
                    float eh = hash21(eId);
                    if (eh > 0.86) {
                        vec2 eLocal = fract(eGrid) - 0.5;
                        float ed = length(eLocal);
                        float emberMask = smoothstep(0.18, 0.03, ed) * smoothstep(0.95, 0.15, fy) * (0.45 + treb * 0.45);
                        col += vec3(1.0, 0.72, 0.20) * emberMask * 0.95;
                    }
                    return softClip(col);
                } else if (pid < 4.5) {
                    // 4 (#5): KALEIDOSCOPE — luminous jewel-toned royal-plum/teal backdrop + 8-fold mirror mandala
                    vec3 bg = mix(vec3(0.06, 0.018, 0.12), vec3(0.015, 0.06, 0.10), clamp(r * 0.72 + mid * 0.15, 0.0, 1.0));
                    float folds = 8.0;
                    float spinCenter = sin(t * 0.40) * 1.9;
                    float spinDelayed = sin((t - r * 0.62) * 0.40) * 1.9;
                    vec2 rp = rot2d(p, spinDelayed);
                    float kAng = mod(atan(rp.y, rp.x) + PI, TAU / folds);
                    kAng = abs(kAng - PI / folds);
                    vec2 kp = vec2(cos(kAng), sin(kAng)) * r;

                    float spAng = specAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    float spRad = specAt(clamp(r * 1.05, 0.0, 1.0));
                    float wv = waveAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    vec3 col = bg;

                    vec2 fp = kp * (1.85 + bass * 0.30);
                    float fracGlow = 0.0;
                    float fracFill = 0.0;
                    for (int i = 0; i < 3; i++) {
                        float fi = float(i);
                        fp = abs(fp) - vec2(0.30 + bass * 0.07 + fi * 0.04, 0.22 + mid * 0.06);
                        fp = rot2d(fp, spinCenter * 0.32 + fi * 0.55 + beat * 0.26);
                        fp *= 1.42;
                        float dEdge = abs(sdDiamond(fp, vec2(0.38 + spRad * 0.12, 0.26 + treb * 0.08)));
                        fracGlow += exp(-dEdge * (46.0 + fi * 16.0)) * (0.48 - fi * 0.10);
                        fracFill += smoothstep(0.03, -0.09, sdDiamond(fp, vec2(0.32, 0.22))) * (0.08 - fi * 0.018);
                    }
                    vec3 fractalCol = hsv2rgb(vec3(fract(r * 0.52 + t * 0.065 + kAng * 0.6 + spAng * 0.25), 0.90, 0.84));
                    col += fractalCol * (fracGlow + fracFill) * smoothstep(1.28, 0.12, r);

                    float rayLine = exp(-abs(kp.y) * (115.0 - spRad * 22.0)) * smoothstep(0.07, 0.20, r) * (0.46 + beat * 0.28);
                    col += hsv2rgb(vec3(fract(0.12 + t * 0.055 + r * 0.24), 0.84, 0.90)) * rayLine;

                    float waveMod = spAng * 0.10 + wv * 0.04 + 0.03 * cos(kAng * 8.0);
                    float r1 = 0.24 + bass * 0.05 + waveMod;
                    float r2 = 0.50 + mid * 0.06 + waveMod * 1.1;
                    float r3 = 0.74 + treb * 0.06 + waveMod;
                    col += vec3(0.22, 0.90, 0.96) * exp(-abs(r - r1) * 125.0) * (0.68 + beat * 0.22);
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.54), 0.88, 0.88)) * exp(-abs(r - r2) * 115.0) * 0.66;
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.84), 0.88, 0.84)) * exp(-abs(r - r3) * 105.0) * 0.58;
                    return softClip(col);
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — 5 tailored retro worlds + dual parallax mountain ridges, sliced sun & neon grid
                    float scape = uSceneFx.z;
                    float horizon = 0.50;
                    vec3 swGridA = vec3(0.0, 0.88, 0.98);
                    vec3 swGridB = vec3(0.95, 0.16, 0.72);
                    vec3 swSkyLow = vec3(0.42, 0.10, 0.30);
                    vec3 swSkyMid = vec3(0.14, 0.04, 0.26);
                    vec3 swSkyTop = vec3(0.02, 0.015, 0.09);
                    vec3 swSunBot = vec3(0.95, 0.14, 0.48);
                    vec3 swSunTop = vec3(1.0, 0.78, 0.18);
                    vec3 swRidgeCol = vec3(0.12, 0.94, 0.86);
                    if (scape > 0.5 && scape < 1.5) {
                        // 1: CYBER TOKYO — electric teal & hot neon pink
                        swGridA = vec3(0.06, 0.96, 0.76); swGridB = vec3(1.0, 0.14, 0.56);
                        swSkyLow = vec3(0.08, 0.26, 0.38); swSkyMid = vec3(0.04, 0.10, 0.24); swSkyTop = vec3(0.01, 0.02, 0.08);
                        swSunBot = vec3(0.98, 0.14, 0.68); swSunTop = vec3(0.20, 0.96, 0.94); swRidgeCol = vec3(0.98, 0.22, 0.72);
                    } else if (scape >= 1.5 && scape < 2.5) {
                        // 2: GOLDEN OUTRUN — desert amber & sunset gold
                        swGridA = vec3(1.0, 0.72, 0.16); swGridB = vec3(0.96, 0.26, 0.12);
                        swSkyLow = vec3(0.52, 0.22, 0.08); swSkyMid = vec3(0.24, 0.08, 0.14); swSkyTop = vec3(0.05, 0.02, 0.06);
                        swSunBot = vec3(0.96, 0.28, 0.06); swSunTop = vec3(1.0, 0.92, 0.44); swRidgeCol = vec3(1.0, 0.76, 0.22);
                    } else if (scape >= 2.5 && scape < 3.5) {
                        // 3: MIDNIGHT ARCTIC — glacial cyan & sapphire
                        swGridA = vec3(0.24, 0.92, 1.0); swGridB = vec3(0.28, 0.44, 0.98);
                        swSkyLow = vec3(0.08, 0.24, 0.42); swSkyMid = vec3(0.04, 0.09, 0.26); swSkyTop = vec3(0.01, 0.02, 0.07);
                        swSunBot = vec3(0.22, 0.62, 0.98); swSunTop = vec3(0.84, 0.98, 1.0); swRidgeCol = vec3(0.46, 0.94, 1.0);
                    } else if (scape >= 3.5) {
                        // 4: CRIMSON HORIZON — blood-red & obsidian
                        swGridA = vec3(1.0, 0.22, 0.18); swGridB = vec3(0.92, 0.06, 0.36);
                        swSkyLow = vec3(0.44, 0.06, 0.10); swSkyMid = vec3(0.18, 0.02, 0.08); swSkyTop = vec3(0.03, 0.008, 0.02);
                        swSunBot = vec3(0.88, 0.06, 0.14); swSunTop = vec3(1.0, 0.58, 0.16); swRidgeCol = vec3(1.0, 0.30, 0.22);
                    }
                    vec3 col;
                    if (uv.y < horizon) {
                        vec3 groundBg = mix(swSkyTop * 1.4, swSkyLow * 0.36, smoothstep(0.0, horizon, uv.y));
                        float depth = 0.26 / max(horizon - uv.y, 0.01);
                        float gx = (uv.x - 0.5) * depth * aspect;
                        float gz = depth + t * (1.45 + bass * 0.65);
                        float lx = abs(fract(gx * 0.9) - 0.5);
                        float lz = abs(fract(gz * 0.5) - 0.5);
                        float grid = max(exp(-lx * 46.0), exp(-lz * 40.0));
                        float fade = smoothstep(horizon, horizon - 0.16, uv.y);
                        vec3 gridCol = mix(swGridA, swGridB, clamp(uv.y * 1.9, 0.0, 1.0));
                        col = groundBg + gridCol * grid * fade * (0.76 + beat * 0.24);
                        // Horizon reflection glow on road
                        col += swGridB * exp(-abs(uv.x - 0.5) * 4.5) * smoothstep(0.0, horizon, uv.y) * 0.14;
                    } else {
                        float skyT = clamp((uv.y - horizon) / 0.50, 0.0, 1.0);
                        col = mix(swSkyLow + swSkyLow * 0.18 * bass, swSkyMid, smoothstep(0.0, 0.52, skyT));
                        col = mix(col, swSkyTop, smoothstep(0.45, 1.0, skyT));

                        vec2 sCell = floor(uv * 34.0);
                        float sh = hash21(sCell);
                        if (sh > 0.925 && skyT > 0.24) {
                            float sd = length(fract(uv * 34.0) - 0.5);
                            col += vec3(0.88, 0.92, 1.0) * exp(-sd * 16.0) * (0.55 + 0.45 * sin(t * 5.0 + sh * 40.0)) * skyT;
                        }

                        vec2 sp = vec2((uv.x - 0.5) * aspect, uv.y - (horizon + 0.17));
                        float sr = length(sp);
                        float sunR = 0.20 + bass * 0.022;
                        float sunMask = smoothstep(sunR + 0.005, sunR - 0.004, sr);
                        float slices = step(0.22, fract((uv.y - horizon) * 28.0 - t * 0.22)) + step(horizon + 0.23, uv.y);
                        vec3 sunCol = mix(swSunBot, swSunTop, clamp((uv.y - horizon) * 3.1, 0.0, 1.0));
                        col = mix(col, sunCol, sunMask * clamp(slices, 0.0, 1.0) * 0.92);
                        col += swSunBot * exp(-sr * 7.5) * 0.26;
                    }
                    // Dual parallax mountain ridges + neon FFT wireframe edges
                    float mBack = horizon + 0.04 + 0.08 * abs(sin(uv.x * 8.5 + 0.6)) + 0.03 * abs(cos(uv.x * 19.0));
                    if (uv.y >= horizon && uv.y < mBack) {
                        col = mix(col, swSkyTop * 1.8, 0.72);
                    }
                    float mBackLine = exp(-abs(uv.y - mBack) * 140.0) * 0.42;
                    float mH = horizon + specAt(abs(uv.x * 2.0 - 1.0)) * 0.18 + 0.028 * abs(sin(uv.x * 14.0));
                    if (uv.y >= horizon && uv.y < mH) {
                        col = mix(col, swSkyTop * 1.15, 0.92);
                    }
                    float hLine = exp(-abs(uv.y - horizon) * 150.0) * 0.70;
                    float mLine = exp(-abs(uv.y - mH) * 125.0) * 0.88;
                    col += swGridB * (hLine + mBackLine) + swRidgeCol * mLine;
                    return softClip(col);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — deep abyssal bioluminescent backdrop + drifting bokeh cells + 3D DNA double helix
                    vec3 bg = mix(vec3(0.012, 0.055, 0.095), vec3(0.015, 0.020, 0.075), clamp(abs(p.y) * 0.85, 0.0, 1.0));
                    bg += vec3(0.02, 0.08, 0.10) * exp(-abs(p.y) * 2.2) * (0.65 + bass * 0.35);
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        vec2 bp = vec2(sin(t * 0.22 + fi * 1.9) * 1.15, cos(t * 0.18 + fi * 2.7) * 0.72);
                        float bd = length(p - bp);
                        bg += vec3(0.05, 0.24, 0.28) * exp(-bd * 7.5) * (0.45 + mid * 0.25);
                    }
                    float x = uv.x * TAU * 1.8 - t * 1.2;
                    float sp = specAt(uv.x);
                    float amp = 0.24 + bass * 0.09 + sp * 0.08;
                    float y1 = sin(x) * amp;
                    float y2 = -sin(x) * amp;
                    float z1 = cos(x);
                    float z2 = -cos(x);
                    float g1 = exp(-abs(p.y - y1) * (100.0 - z1 * 20.0)) * (0.60 + 0.38 * z1);
                    float g2 = exp(-abs(p.y - y2) * (100.0 - z2 * 20.0)) * (0.60 + 0.38 * z2);
                    float rungDist = abs(fract(uv.x * 18.0 - t * 0.18) - 0.5);
                    float rungLine = exp(-rungDist * 38.0);
                    float between = step(min(y1, y2), p.y) * step(p.y, max(y1, y2));
                    float rung = rungLine * between * (0.34 + sp * 0.52);
                    float node1 = rungLine * exp(-abs(p.y - y1) * 65.0) * 0.72;
                    float node2 = rungLine * exp(-abs(p.y - y2) * 65.0) * 0.72;
                    vec3 c1 = vec3(0.06, 0.90, 0.70);
                    vec3 c2 = vec3(0.95, 0.22, 0.70);
                    vec3 cR = hsv2rgb(vec3(fract(uv.x * 0.8 + t * 0.05), 0.78, 0.78));
                    return softClip(bg + c1 * (g1 + node1 * 0.5) + c2 * (g2 + node2 * 0.5) + cR * rung);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — deep cosmic whirlpool gradient + 6-arm volumetric logarithmic spiral
                    vec3 bg = mix(vec3(0.08, 0.02, 0.14), vec3(0.012, 0.015, 0.06), smoothstep(0.05, 1.3, r));
                    float arms = 6.0;
                    float sp = specAt(clamp(r * 0.85, 0.0, 1.0));
                    float spiralPhase = ang * arms + log(max(r, 0.02)) * 9.5 - t * (1.8 + bass * 0.55);
                    float armLine = exp(-abs(sin(spiralPhase * 0.5)) * 16.0) * smoothstep(1.30, 0.12, r) * smoothstep(0.04, 0.14, r) * (0.58 + sp * 0.38);
                    float ringDist = abs(fract(r * 5.0 - t * 0.35) - 0.5);
                    float ringLine = exp(-ringDist * 30.0) * smoothstep(0.08, 0.22, r) * (0.24 + mid * 0.30);
                    float coreRing = exp(-abs(r - (0.09 + bass * 0.025)) * 115.0) * (0.76 + beat * 0.25);
                    vec3 armCol = hsv2rgb(vec3(fract(angNorm + r * 0.45 - t * 0.06), 0.88, 0.84));
                    vec3 ringCol = hsv2rgb(vec3(fract(0.55 + r * 0.3 + t * 0.04), 0.84, 0.72));
                    return softClip(bg + armCol * armLine + ringCol * ringLine + vec3(0.95, 0.80, 0.40) * coreRing);
                } else {
                    // 8: SOLAR CORONA — 5 tailored stellar eclipse worlds + magnetic coronal loops & diamond-ring glint
                    float scape = uSceneFx.z;
                    vec3 cBgIn = vec3(0.10, 0.03, 0.06);
                    vec3 cBgOut = vec3(0.015, 0.025, 0.085);
                    vec3 rimCol = vec3(1.0, 0.76, 0.24);
                    vec3 flareIn = vec3(0.98, 0.34, 0.04);
                    vec3 flareOut = vec3(0.84, 0.08, 0.26);
                    if (scape > 0.5 && scape < 1.5) {
                        // 1: BLUE GIANT
                        cBgIn = vec3(0.03, 0.07, 0.18); cBgOut = vec3(0.008, 0.018, 0.065);
                        rimCol = vec3(0.68, 0.94, 1.0); flareIn = vec3(0.14, 0.68, 1.0); flareOut = vec3(0.24, 0.22, 0.92);
                    } else if (scape >= 1.5 && scape < 2.5) {
                        // 2: BLOOD MOON
                        cBgIn = vec3(0.14, 0.015, 0.03); cBgOut = vec3(0.03, 0.006, 0.02);
                        rimCol = vec3(1.0, 0.28, 0.16); flareIn = vec3(0.92, 0.08, 0.12); flareOut = vec3(0.56, 0.02, 0.18);
                    } else if (scape >= 2.5 && scape < 3.5) {
                        // 3: EMERALD FLARE
                        cBgIn = vec3(0.02, 0.10, 0.08); cBgOut = vec3(0.008, 0.03, 0.05);
                        rimCol = vec3(0.52, 1.0, 0.76); flareIn = vec3(0.06, 0.88, 0.52); flareOut = vec3(0.08, 0.56, 0.84);
                    } else if (scape >= 3.5) {
                        // 4: BINARY GOLD
                        cBgIn = vec3(0.12, 0.07, 0.02); cBgOut = vec3(0.025, 0.015, 0.04);
                        rimCol = vec3(1.0, 0.92, 0.56); flareIn = vec3(1.0, 0.66, 0.12); flareOut = vec3(0.92, 0.34, 0.08);
                    }
                    vec3 bg = mix(cBgIn, cBgOut, smoothstep(0.25, 1.35, r));
                    vec2 sCell = floor(p * 26.0);
                    float sh = hash21(sCell);
                    if (sh > 0.935 && r > 0.32) {
                        float sd = length(fract(p * 26.0) - 0.5);
                        bg += vec3(0.86, 0.92, 1.0) * exp(-sd * 16.0) * (0.5 + 0.5 * sin(t * 4.5 + sh * 40.0));
                    }
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float moonR = 0.24 + bass * 0.025;
                    float coronaR = moonR + 0.045 + sp * 0.22 + 0.025 * sin(ang * 9.0 + t * 1.4);
                    float rim = exp(-abs(r - moonR) * 105.0) * (0.85 + beat * 0.25);
                    float outerArc = exp(-abs(r - coronaR) * 78.0) * (0.62 + sp * 0.38);
                    // Sweeping magnetic coronal loops
                    float loopR = moonR + 0.08 + 0.10 * abs(sin(ang * 3.0 - t * 0.55));
                    float loops = exp(-abs(r - loopR) * 58.0) * smoothstep(moonR, moonR + 0.04, r) * (0.45 + mid * 0.35);
                    float rays = pow(max(0.5 + 0.5 * sin(ang * 16.0 + t * 0.8 + sin(r * 9.0 - t)), 0.0001), 9.0) *
                        smoothstep(moonR, moonR + 0.05, r) * exp(-max(r - moonR, 0.0) * 4.2) * (0.46 + treb * 0.48);
                    // Diamond-ring eclipse glint
                    vec2 glintPos = vec2(cos(0.75 + t * 0.08), sin(0.75 + t * 0.08)) * (moonR + 0.01);
                    float glint = exp(-length(p - glintPos) * 24.0) * (0.65 + beat * 0.45);
                    float outsideMoon = smoothstep(moonR - 0.008, moonR + 0.006, r);
                    vec3 flareCol = mix(flareIn, flareOut, clamp((r - moonR) * 2.2, 0.0, 1.0));
                    return softClip((bg + rimCol * (rim + glint * 0.85) + flareCol * (outerArc + rays + loops)) * outsideMoon);
                }
            }

            // Crisp, title-faithful procedural scenes (9..17) with live audio-reactive backgrounds
            vec3 renderPresetB(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 9.5) {
                    // 9: LASER MATRIX — crisp, CONTINUOUS volumetric laser beams (no dots/breaks!) in dark club haze
                    float hazeY = clamp(uv.y, 0.0, 1.0);
                    vec3 clubBg = mix(
                        vec3(0.035, 0.025, 0.075) + vec3(0.025, 0.015, 0.045) * bass,
                        vec3(0.012, 0.010, 0.032),
                        hazeY
                    );
                    float driftHaze = fbmFog(vec2(p.x * 1.4 + t * 0.10, p.y * 2.0 - t * 0.08), t * 0.22);
                    clubBg += vec3(0.04, 0.06, 0.11) * driftHaze * (1.0 - hazeY) * (0.55 + mid * 0.35);
                    vec3 acc = clubBg;

                    // 6 crisp, continuous volumetric beams fanning smoothly from stage floor truss
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        float originX = (fi / 5.0 - 0.5) * 1.42;
                        vec2 orig = vec2(originX, -0.78);
                        float sweep = sin(t * (0.68 + fi * 0.11) + fi * 1.02) * 0.72;
                        vec2 dir = normalize(vec2(sin(sweep), cos(sweep)));
                        vec2 rel = p - orig;
                        float proj = dot(rel, dir);
                        float perp = length(rel - dir * max(proj, 0.0));
                        float sp = specAt(fi / 6.0);

                        // Smooth continuous fade only right at the emitter & very far edge — zero mid-beam breaks!
                        float span = smoothstep(-0.02, 0.06, proj);
                        float core = exp(-perp * (155.0 - sp * 28.0)) * span;
                        float innerGlow = exp(-perp * 44.0) * span * 0.42;
                        float volCone = exp(-perp * (8.5 + max(proj, 0.0) * 1.2)) * span * (0.14 + bass * 0.09);
                        float emitterFlare = exp(-length(rel) * 18.0) * (0.45 + beat * 0.25);

                        vec3 bCol = hsv2rgb(vec3(fract(fi * 0.165 + t * 0.035 + uVisParams.w * 0.35), 0.92, 0.92));
                        acc += bCol * (core * (0.72 + sp * 0.30) + innerGlow + volCone) + mix(bCol, vec3(0.95), 0.35) * emitterFlare;
                    }

                    // 2 crisp continuous overhead truss cross-beams
                    for (int k = 0; k < 2; k++) {
                        float fk = float(k);
                        vec2 oTop = vec2((fk == 0.0) ? -0.95 : 0.95, 0.82);
                        float aim = (fk == 0.0 ? -0.65 : 0.65) + sin(t * 0.55 + fk * 2.1) * 0.32;
                        vec2 dTop = normalize(vec2(sin(aim), -cos(aim)));
                        vec2 relT = p - oTop;
                        float projT = dot(relT, dTop);
                        float perpT = length(relT - dTop * max(projT, 0.0));
                        float spanT = smoothstep(-0.02, 0.06, projT);
                        vec3 tCol = (k == 0) ? vec3(0.10, 0.90, 1.0) : vec3(0.96, 0.18, 0.72);
                        acc += tCol * (exp(-perpT * 135.0) * 0.58 + exp(-perpT * 26.0) * 0.16) * spanT * (0.75 + beat * 0.25);
                    }
                    return softClip(acc);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — warm vintage emerald CRT glass + continuous XY Lissajous segments
                    vec3 crtBg = mix(vec3(0.015, 0.055, 0.032), vec3(0.005, 0.018, 0.012), clamp(r * 0.85, 0.0, 1.0));
                    vec3 acc = crtBg;

                    float gx = exp(-abs(fract(p.x * 3.0 + 0.5) - 0.5) * 90.0);
                    float gy = exp(-abs(fract(p.y * 3.0 + 0.5) - 0.5) * 90.0);
                    float axis = max(exp(-abs(p.x) * 120.0), exp(-abs(p.y) * 120.0));
                    acc += vec3(0.0, 0.20, 0.10) * max(gx, gy) * 0.42 + vec3(0.0, 0.34, 0.16) * axis * 0.52;

                    // Continuous line-segment XY Lissajous beam (no dotted gaps!)
                    float minDist = 10.0;
                    vec2 prevPt = vec2(waveLAt(0.0), waveRAt(0.0)) * (0.64 + bass * 0.12);
                    for (int i = 1; i <= 28; i++) {
                        float u = float(i) / 28.0;
                        vec2 curPt = vec2(waveLAt(u), waveRAt(u)) * (0.64 + bass * 0.12);
                        float d = sdSegment(p, prevPt, curPt);
                        if (d < minDist) minDist = d;
                        prevPt = curPt;
                    }
                    float beam = exp(-minDist * 110.0) * (0.85 + beat * 0.22);
                    float core = exp(-minDist * 230.0) * 0.42;

                    float ly = waveLAt(uv.x) * 0.18 + 0.52;
                    float ry = waveRAt(uv.x) * 0.18 - 0.52;
                    float traces = (exp(-abs(p.y - ly) * 130.0) + exp(-abs(p.y - ry) * 130.0)) * 0.38;
                    vec3 phosphor = mix(vec3(0.05, 0.94, 0.40), vec3(0.14, 0.90, 0.98), treb * 0.65);
                    acc += phosphor * (beam + traces) + vec3(0.68, 0.98, 0.80) * core;
                    return softClip(acc);
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — nocturnal cyberpunk city-haze backdrop + crisp digital rain streams
                    vec3 bg = mix(vec3(0.015, 0.048, 0.072), vec3(0.008, 0.016, 0.036), smoothstep(0.0, 0.95, uv.y));
                    // Distant misty skyline silhouette glow
                    float bldg = step(uv.y, 0.12 + 0.18 * hash21(vec2(floor(uv.x * 18.0), 4.2)));
                    bg = mix(bg, vec3(0.010, 0.024, 0.042), bldg * 0.85);

                    float cols = 42.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float h = fract(sin(colId * 91.7 + 13.3) * 43758.5453);
                    float sp = specAt(colId / cols);
                    float fall = fract(h + t * (0.22 + h * 0.30 + bass * 0.12));
                    float headY = 1.0 - fall;
                    float dy = uv.y - headY;
                    float colMask = smoothstep(0.32, 0.08, abs(colFrac - 0.5));
                    float head = exp(-abs(dy) * 95.0) * colMask;
                    float trail = smoothstep(0.24 + sp * 0.20, 0.0, dy) * step(0.0, dy) * colMask;
                    float glyph = step(0.38, fract(sin(floor(uv.y * 56.0) * 19.1 + colId * 7.3 + floor(t * 5.0)) * 4375.5));
                    vec3 rainCol = mix(vec3(0.0, 0.88, 0.34), vec3(0.05, 0.78, 0.95), sp);
                    return softClip(bg + vec3(0.68, 0.98, 0.78) * head * (0.76 + beat * 0.20) + rainCol * trail * (0.20 + glyph * 0.50) * (0.48 + sp * 0.52));
                } else if (pid < 12.5) {
                    // 12: COSMIC NEBULA — 5 tailored galactic worlds, spiral dust lanes, comet, quasar disk & black hole
                    float scape = uSceneFx.z;
                    vec3 nebBgOut = vec3(0.012, 0.008, 0.042);
                    vec3 nebBgIn = vec3(0.035, 0.018, 0.095);
                    vec3 ndA = vec3(0.14, 0.02, 0.34); vec3 ndB = vec3(0.02, 0.22, 0.40);
                    vec3 ngA = vec3(0.84, 0.14, 0.56); vec3 ngB = vec3(0.10, 0.82, 0.92);
                    vec3 dkA = vec3(0.98, 0.64, 0.16); vec3 dkB = vec3(0.92, 0.16, 0.60);
                    vec3 jetCol = vec3(0.20, 0.84, 0.96);
                    if (scape > 0.5 && scape < 1.5) {
                        // 1: CARINA GOLD
                        nebBgOut = vec3(0.028, 0.014, 0.008); nebBgIn = vec3(0.09, 0.045, 0.018);
                        ndA = vec3(0.32, 0.14, 0.03); ndB = vec3(0.12, 0.20, 0.34);
                        ngA = vec3(1.0, 0.68, 0.18); ngB = vec3(0.30, 0.80, 0.95);
                        dkA = vec3(1.0, 0.86, 0.36); dkB = vec3(0.92, 0.34, 0.08); jetCol = vec3(1.0, 0.78, 0.34);
                    } else if (scape >= 1.5 && scape < 2.5) {
                        // 2: HORSEHEAD CRIMSON
                        nebBgOut = vec3(0.035, 0.006, 0.014); nebBgIn = vec3(0.11, 0.018, 0.036);
                        ndA = vec3(0.34, 0.03, 0.08); ndB = vec3(0.18, 0.02, 0.18);
                        ngA = vec3(0.98, 0.16, 0.24); ngB = vec3(0.96, 0.46, 0.14);
                        dkA = vec3(1.0, 0.42, 0.18); dkB = vec3(0.86, 0.06, 0.22); jetCol = vec3(1.0, 0.34, 0.42);
                    } else if (scape >= 2.5 && scape < 3.5) {
                        // 3: EMERALD PULSAR
                        nebBgOut = vec3(0.006, 0.028, 0.028); nebBgIn = vec3(0.018, 0.085, 0.075);
                        ndA = vec3(0.02, 0.28, 0.22); ndB = vec3(0.04, 0.18, 0.36);
                        ngA = vec3(0.08, 0.94, 0.56); ngB = vec3(0.18, 0.86, 0.98);
                        dkA = vec3(0.42, 1.0, 0.74); dkB = vec3(0.06, 0.70, 0.92); jetCol = vec3(0.24, 0.98, 0.72);
                    } else if (scape >= 3.5) {
                        // 4: DEEP VOID ICE
                        nebBgOut = vec3(0.006, 0.012, 0.032); nebBgIn = vec3(0.018, 0.042, 0.105);
                        ndA = vec3(0.04, 0.14, 0.34); ndB = vec3(0.14, 0.26, 0.42);
                        ngA = vec3(0.46, 0.86, 1.0); ngB = vec3(0.76, 0.88, 1.0);
                        dkA = vec3(0.82, 0.96, 1.0); dkB = vec3(0.22, 0.54, 0.98); jetCol = vec3(0.70, 0.92, 1.0);
                    }
                    vec3 acc = mix(nebBgOut, nebBgIn, exp(-r * 1.15));

                    vec2 q = rot2d(p, t * 0.06) * 1.9;
                    float n1 = sin(q.x * 1.5 + t * 0.35 + sin(q.y * 1.7 - t * 0.28));
                    float n2 = cos(q.y * 1.8 - t * 0.30 + cos(q.x * 1.6 + t * 0.24));
                    float n3 = sin((q.x + q.y) * 2.4 + n1 * 1.4 - t * 0.42);
                    float cloud = clamp(0.5 + 0.5 * (n1 * 0.45 + n2 * 0.35 + n3 * 0.20), 0.0, 1.0);
                    float dustLane = smoothstep(0.28, 0.72, cloud);
                    float filament = exp(-abs(fract(cloud * 2.4 + mid * 0.30) - 0.5) * 16.0) * (0.42 + treb * 0.42);

                    vec3 nebDeep = mix(ndA, ndB, clamp(0.5 + 0.5 * n2, 0.0, 1.0));
                    vec3 nebGlow = mix(ngA, ngB, clamp(0.5 + 0.5 * n3, 0.0, 1.0));
                    acc += nebDeep * dustLane * (0.44 + mid * 0.28) + nebGlow * filament * 0.52;

                    // Diagonal shooting comet streak across deep space
                    float cometPhase = fract(t * 0.11);
                    vec2 cometPos = vec2(-1.4 + cometPhase * 2.8, 0.72 - cometPhase * 1.05);
                    vec2 cometDir = normalize(vec2(2.8, -1.05));
                    vec2 cRel = p - cometPos;
                    float cAlong = dot(cRel, cometDir);
                    float cPerp = length(cRel - cometDir * cAlong);
                    float cTail = smoothstep(-0.42, 0.0, cAlong) * smoothstep(0.02, -0.005, cAlong) * exp(-cPerp * 110.0);
                    float cHead = exp(-length(cRel) * 58.0);
                    acc += mix(jetCol, vec3(0.98, 0.96, 1.0), 0.55) * (cHead * 0.85 + cTail * 0.60);

                    vec2 dp = rot2d(p, 0.42 + sin(t * 0.18) * 0.14);
                    vec2 diskP = vec2(dp.x, dp.y * 3.1);
                    float diskR = length(diskP);
                    float diskAng = atan(diskP.y, diskP.x);
                    float sp = specAt(clamp((diskR - 0.14) * 1.15, 0.0, 1.0));
                    float swirlBands = 0.5 + 0.5 * sin(diskR * 28.0 - t * 2.2 + diskAng * 2.0);
                    float diskMask = smoothstep(0.15, 0.21, diskR) * smoothstep(0.95, 0.28, diskR);
                    float diskLine = exp(-abs(dp.y) * (24.0 - bass * 5.0)) * diskMask * (0.48 + sp * 0.52 + swirlBands * 0.26);
                    vec3 diskCol = mix(dkA, dkB, clamp((diskR - 0.18) * 1.4, 0.0, 1.0));
                    acc += diskCol * diskLine;

                    float jetCore = exp(-abs(dp.x) * (58.0 + abs(dp.y) * 28.0));
                    float jetLen = 0.45 + bass * 0.36 + beat * 0.22;
                    float jetMask = smoothstep(0.12, 0.20, abs(dp.y)) * smoothstep(jetLen + 0.25, 0.18, abs(dp.y));
                    acc += jetCol * jetCore * jetMask * (0.58 + beat * 0.38);

                    float shockR = fract(t * 0.15) * 1.25 + 0.16;
                    float shock = exp(-abs(r - shockR) * 85.0) * smoothstep(1.30, 0.35, shockR) * (0.36 + beat * 0.45);
                    acc += hsv2rgb(vec3(fract(0.54 + shockR * 0.35 + t * 0.04), 0.85, 0.86)) * shock;

                    for (int i = 0; i < 4; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 18.0 + fi * 4.0;
                        float shifted = angNorm * sectors + fi * 3.1;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = 0.24 + h * 1.05;
                        float starA = ((cellAng - fi * 3.1) + 0.5) / sectors * TAU - PI;
                        vec2 starPos = vec2(cos(starA), sin(starA)) * starR;
                        float d = length(p - starPos);
                        float twinkle = 0.65 + 0.35 * sin(t * (5.0 + h2 * 6.0) + h * 30.0) + treb * 0.25;
                        acc += hsv2rgb(vec3(fract(0.55 + h2 * 0.42), 0.35, 0.90)) * exp(-d / (0.0045 + h2 * 0.005)) * twinkle * 0.72;
                    }

                    float ehR = 0.13 + bass * 0.022;
                    float outsideHole = smoothstep(ehR - 0.007, ehR + 0.006, r);
                    float photonRing = exp(-abs(r - ehR) * 120.0) * (0.82 + beat * 0.28);
                    acc = acc * outsideHole + vec3(0.98, 0.78, 0.36) * photonRing;
                    return softClip(acc);
                } else if (pid < 13.5) {
                    // 13: ACID TRIP — deep royal-violet velvet base + 6-fold domain-warped liquid tie-dye (zero whiteout)
                    vec2 q = rot2d(p, t * 0.18 + bass * 0.30);
                    float qAng = atan(q.y, q.x);
                    float qRad = length(q);
                    float seg = TAU / 6.0;
                    float mAng = abs(mod(qAng + PI, seg) - seg * 0.5);
                    vec2 kp = vec2(cos(mAng), sin(mAng)) * qRad;

                    vec2 w1 = vec2(sin(kp.y * 4.5 + t * 1.1 + bass * 1.8), cos(kp.x * 4.5 - t * 0.9 + mid * 1.6));
                    vec2 w2 = vec2(sin((kp.x + w1.x * 0.55) * 6.0 - t * 1.5), cos((kp.y + w1.y * 0.55) * 6.0 + t * 1.3));
                    float field = sin((kp.x + w2.x * 0.45) * 7.5 + t * 1.6)
                                + cos((kp.y + w2.y * 0.45) * 7.5 - t * 1.4)
                                + sin(qRad * 9.0 - t * 2.6 - bass * 2.8);
                    float n = fbmFog(kp * 2.8 + w2 * 0.7, t * 0.9);
                    float bands = 0.5 + 0.5 * sin(field * 2.6 + n * 5.0 + t * 1.8);
                    float contour = pow(1.0 - abs(fract(field * 0.75 + n * 1.4) * 2.0 - 1.0), 4.0);

                    float sp = specAt(fract(qRad * 0.65 + n * 0.3));
                    float hue = fract(field * 0.18 + n * 0.55 + t * 0.085 + beat * 0.10);
                    vec3 col = mix(vec3(0.06, 0.015, 0.12), hsv2rgb(vec3(hue, 0.92, 0.24 + bands * 0.44 + sp * 0.20)), 0.88);
                    col += hsv2rgb(vec3(fract(hue + 0.38), 0.90, 0.88)) * contour * (0.38 + bass * 0.32 + beat * 0.24);
                    float eye = exp(-abs(qRad - (0.28 + bass * 0.10 + 0.045 * sin(qAng * 6.0 + t * 3.0))) * 26.0);
                    col += hsv2rgb(vec3(fract(t * 0.14 + 0.5), 0.86, 0.90)) * eye * (0.58 + beat * 0.30);
                    return softClip(col);
                } else if (pid < 14.5) {
                    // 14: OCEAN WAVES — 5 tailored ocean worlds + distant coastal headland, swelling waves & sparkling foam
                    float scape = uSceneFx.z;
                    float horizon = 0.18 + 0.02 * sin(t * 0.35);
                    vec3 oSkyLow = vec3(0.06, 0.24, 0.42);
                    vec3 oSkyHigh = vec3(0.01, 0.03, 0.12);
                    vec3 oOrbHalo = vec3(0.42, 0.72, 0.92);
                    vec3 oOrbCore = vec3(0.88, 0.94, 0.98);
                    vec3 oTroughA = vec3(0.015, 0.12, 0.26); vec3 oTroughB = vec3(0.006, 0.04, 0.11);
                    vec3 oCrestA = vec3(0.06, 0.44, 0.62); vec3 oCrestB = vec3(0.08, 0.62, 0.78);
                    vec3 oFoam = vec3(0.84, 0.94, 0.98);
                    if (scape > 0.5 && scape < 1.5) {
                        // 1: GOLDEN SUNSET
                        oSkyLow = vec3(0.68, 0.26, 0.18); oSkyHigh = vec3(0.10, 0.05, 0.20);
                        oOrbHalo = vec3(1.0, 0.56, 0.18); oOrbCore = vec3(1.0, 0.90, 0.58);
                        oTroughA = vec3(0.14, 0.08, 0.18); oTroughB = vec3(0.05, 0.03, 0.09);
                        oCrestA = vec3(0.56, 0.24, 0.24); oCrestB = vec3(0.88, 0.48, 0.22);
                        oFoam = vec3(1.0, 0.86, 0.66);
                    } else if (scape >= 1.5 && scape < 2.5) {
                        // 2: TROPICAL LAGOON
                        oSkyLow = vec3(0.14, 0.56, 0.76); oSkyHigh = vec3(0.04, 0.18, 0.46);
                        oOrbHalo = vec3(0.96, 0.86, 0.58); oOrbCore = vec3(1.0, 0.98, 0.86);
                        oTroughA = vec3(0.02, 0.26, 0.36); oTroughB = vec3(0.01, 0.12, 0.22);
                        oCrestA = vec3(0.05, 0.62, 0.68); oCrestB = vec3(0.14, 0.84, 0.82);
                        oFoam = vec3(0.90, 0.98, 0.98);
                    } else if (scape >= 2.5 && scape < 3.5) {
                        // 3: STORMY PACIFIC
                        oSkyLow = vec3(0.12, 0.17, 0.22); oSkyHigh = vec3(0.02, 0.03, 0.06);
                        oOrbHalo = vec3(0.42, 0.54, 0.64); oOrbCore = vec3(0.76, 0.84, 0.90);
                        oTroughA = vec3(0.02, 0.08, 0.12); oTroughB = vec3(0.01, 0.03, 0.06);
                        oCrestA = vec3(0.08, 0.24, 0.30); oCrestB = vec3(0.20, 0.38, 0.44);
                        oFoam = vec3(0.80, 0.88, 0.92);
                    } else if (scape >= 3.5) {
                        // 4: BIOLUMINESCENT
                        oSkyLow = vec3(0.02, 0.12, 0.24); oSkyHigh = vec3(0.008, 0.014, 0.06);
                        oOrbHalo = vec3(0.12, 0.84, 0.94); oOrbCore = vec3(0.76, 0.98, 1.0);
                        oTroughA = vec3(0.01, 0.06, 0.18); oTroughB = vec3(0.005, 0.02, 0.08);
                        oCrestA = vec3(0.04, 0.48, 0.68); oCrestB = vec3(0.08, 0.94, 0.86);
                        oFoam = vec3(0.32, 1.0, 0.94);
                    }

                    vec3 col = vec3(0.0);
                    if (p.y > horizon) {
                        float skyT = clamp((p.y - horizon) / 0.95, 0.0, 1.0);
                        col = mix(oSkyLow + oSkyLow * 0.22 * mid, oSkyHigh, pow(skyT, 0.72));

                        vec2 moonPos = vec2(0.18, horizon + 0.34);
                        float md = length(p - moonPos);
                        float moonDisc = smoothstep(0.135, 0.120, md);
                        float moonHalo = exp(-md * 5.0) * (0.45 + bass * 0.20);
                        col += oOrbHalo * moonHalo;
                        col = mix(col, oOrbCore, moonDisc);

                        float cl = fbmFog(vec2(p.x * 1.4 + t * 0.07, p.y * 3.0), t * 0.24);
                        col += mix(oSkyLow, oOrbHalo, 0.45) * smoothstep(0.48, 0.84, cl) * (1.0 - skyT) * 0.42;

                        vec2 sGrid = floor(p * 26.0);
                        float sh = hash21(sGrid);
                        if (sh > 0.93) {
                            float sd = length(fract(p * 26.0) - 0.5);
                            col += vec3(0.80, 0.92, 1.0) * exp(-sd * 15.0) * (0.55 + 0.45 * sin(t * 4.8 + sh * 40.0)) * skyT;
                        }
                        // Distant coastal island/headland silhouette on the horizon
                        float isleH = horizon + 0.11 * exp(-pow((p.x + 0.72) * 2.4, 2.0)) + 0.07 * exp(-pow((p.x - 0.88) * 3.2, 2.0));
                        float inIsle = smoothstep(isleH + 0.008, isleH - 0.006, p.y);
                        col = mix(col, oTroughB * 1.35, inIsle * 0.86);
                    } else {
                        float depth = clamp((horizon - p.y) / 1.18, 0.0, 1.0);
                        col = mix(oCrestA * 0.55, oTroughB, pow(depth, 0.75));
                        float shimmer = exp(-abs(p.x - 0.18 + sin(p.y * 28.0 - t * 3.2) * 0.06) * (7.2 + depth * 5.5));
                        float sparkle = pow(max(0.0, sin(p.x * 26.0 + t * 4.2 + p.y * 38.0)), 6.0);
                        col += oOrbHalo * shimmer * (0.32 + sparkle * 0.55 + treb * 0.20);
                        col = mix(col, oSkyLow * 0.75, exp(-depth * 18.0) * 0.55);
                    }

                    // 5 BIG dramatic audio-reactive swelling wave layers with troughs & whitecap foam
                    for (int i = 0; i < 5; i++) {
                        float fi = float(i);
                        float layerT = fi / 4.0;
                        float baseY = 0.08 - fi * 0.22;
                        float freq = 2.1 + fi * 0.52;
                        float spd = (1.15 + fi * 0.36) * (mod(fi, 2.0) < 0.5 ? 1.0 : -1.0);
                        float sp = specAt(clamp(abs(p.x) * 0.45 + fi * 0.12, 0.0, 1.0));
                        float amp = (0.09 + fi * 0.030) * (1.0 + bass * 0.55 + sp * 0.35);

                        float ph = p.x * freq + t * spd + fi * 2.15;
                        float swell = sin(ph) + 0.32 * sin(ph * 2.0 - 0.6) + 0.14 * cos(p.x * freq * 3.1 - t * spd * 1.3);
                        float waveY = baseY + swell * amp;

                        float below = smoothstep(waveY + 0.014, waveY - 0.014, p.y);
                        vec3 troughCol = mix(oTroughA, oTroughB, layerT);
                        vec3 crestTint = mix(oCrestA, oCrestB, (1.0 - layerT) * 0.5 + 0.35);
                        float faceGrad = clamp((p.y - (waveY - 0.30)) / 0.30, 0.0, 1.0);
                        vec3 waveCol = mix(troughCol, crestTint, pow(faceGrad, 1.6));

                        float moonSlope = exp(-abs(p.x - 0.18) * 3.8) * pow(faceGrad, 3.0);
                        waveCol += oOrbHalo * moonSlope * (0.34 + beat * 0.18);

                        float peakMask = smoothstep(0.15, 0.88, swell);
                        float foamNoise = 0.65 + 0.35 * noise2d(vec2(p.x * 12.0 - t * spd * 1.5, fi * 5.0));
                        float foamBand = exp(-abs(p.y - waveY) * (60.0 - fi * 7.0)) * peakMask * foamNoise;
                        float laceFoam = smoothstep(waveY - 0.08, waveY, p.y) * smoothstep(waveY + 0.01, waveY - 0.02, p.y) * peakMask * 0.40;

                        col = mix(col, waveCol, below * 0.96);
                        col += oFoam * (foamBand * (0.72 + beat * 0.24) + laceFoam);
                    }
                    return softClip(col);
                } else if (pid < 15.5) {
                    // 15: CLOUD ISLAND — 3D rotating anime floating island with sandy shore, peaks, lake, waterfalls & ocean sky
                    return ciRenderCloudIsland(p, t, bass, mid, treb, beat, uTilt3d);
                } else if (pid < 16.5) {
                    // 16: AURORA FJORD — 5 tailored arctic worlds + 3-layer fjord peaks, snow caps & mirror water
                    float scape = uSceneFx.z;
                    float waterLine = -0.26;
                    float isWater = step(p.y, waterLine);
                    vec2 spPos = p;
                    if (isWater > 0.5) {
                        float distW = max(waterLine - p.y, 0.005);
                        spPos.y = waterLine + distW;
                        spPos.x += sin(distW * 55.0 - t * 3.8) * (0.012 + bass * 0.016);
                    }

                    vec3 afSkyLow = vec3(0.025, 0.075, 0.145);
                    vec3 afSkyHigh = vec3(0.012, 0.018, 0.075);
                    vec3 afC1 = vec3(0.05, 0.92, 0.48);
                    vec3 afC2 = vec3(0.08, 0.74, 0.94);
                    vec3 afC3 = vec3(0.74, 0.18, 0.88);
                    if (scape > 0.5 && scape < 1.5) {
                        // 1: VIOLET STORM
                        afSkyLow = vec3(0.06, 0.03, 0.16); afSkyHigh = vec3(0.02, 0.01, 0.08);
                        afC1 = vec3(0.56, 0.18, 0.96); afC2 = vec3(0.96, 0.24, 0.78); afC3 = vec3(0.24, 0.78, 1.0);
                    } else if (scape >= 1.5 && scape < 2.5) {
                        // 2: CRIMSON CORONA
                        afSkyLow = vec3(0.10, 0.025, 0.06); afSkyHigh = vec3(0.025, 0.008, 0.04);
                        afC1 = vec3(0.98, 0.18, 0.30); afC2 = vec3(0.96, 0.44, 0.18); afC3 = vec3(0.68, 0.12, 0.78);
                    } else if (scape >= 2.5 && scape < 3.5) {
                        // 3: SOLAR GOLD
                        afSkyLow = vec3(0.09, 0.07, 0.04); afSkyHigh = vec3(0.02, 0.02, 0.06);
                        afC1 = vec3(0.98, 0.80, 0.22); afC2 = vec3(0.32, 0.94, 0.58); afC3 = vec3(0.96, 0.42, 0.18);
                    } else if (scape >= 3.5) {
                        // 4: GLACIAL CYAN
                        afSkyLow = vec3(0.02, 0.10, 0.18); afSkyHigh = vec3(0.008, 0.03, 0.09);
                        afC1 = vec3(0.18, 0.94, 1.0); afC2 = vec3(0.56, 0.92, 1.0); afC3 = vec3(0.18, 0.46, 0.98);
                    }

                    float skyT = clamp((spPos.y - waterLine) / 1.28, 0.0, 1.0);
                    vec3 col = mix(afSkyLow, afSkyHigh, pow(skyT, 0.72));

                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float flowX = spPos.x * (1.35 + fi * 0.42) + sin(t * (0.38 + fi * 0.11) + fi * 1.8) * 0.45;
                        float ribbonY = waterLine + 0.22 + fi * 0.13 + 0.14 * sin(flowX * 2.1 + t * 0.55) + 0.06 * cos(flowX * 4.3 - t * 0.42);
                        float heightAbove = spPos.y - ribbonY;

                        float verticalMask = smoothstep(-0.04, 0.06, heightAbove) * exp(-max(heightAbove, 0.0) * (2.7 - bass * 0.45));
                        float rayWave = sin(spPos.x * (14.0 + fi * 4.5) + sin(t * 0.7 + fi) * 3.0 + heightAbove * 2.2) * 0.5 + 0.5;
                        float curtainFold = pow(clamp(0.5 + 0.5 * sin(flowX * 3.2 + t * 0.65 + fi), 0.0, 1.0), 2.2);
                        float rays = (0.45 + 0.55 * pow(rayWave, 2.0)) * curtainFold;

                        float spEnergy = specAt(clamp((spPos.x + 1.2) * 0.42, 0.0, 1.0));
                        float hGrad = clamp(heightAbove * 2.0 + mid * 0.18, 0.0, 1.0);
                        vec3 aCol = mix(afC1, afC2, smoothstep(0.0, 0.48, hGrad));
                        aCol = mix(aCol, afC3, smoothstep(0.45, 0.95, hGrad));

                        col += aCol * rays * verticalMask * (0.50 + spEnergy * 0.42 + beat * 0.18);
                    }

                    // 3-layer fjord mountain ridges with distant snow-capped glacier peaks
                    float mtnFar = waterLine + 0.14 + abs(sin(spPos.x * 1.35 - 0.8)) * 0.28 + abs(cos(spPos.x * 3.1 + 0.4)) * 0.09;
                    float mtnBack = waterLine + 0.08 + abs(sin(spPos.x * 1.9 + 0.5)) * 0.23 + abs(cos(spPos.x * 4.2 - 0.3)) * 0.08;
                    float mtnFront = waterLine + 0.02 + abs(sin(spPos.x * 2.8 - 1.1)) * 0.15 + noise2d(vec2(spPos.x * 7.5, 1.5)) * 0.03;
                    float inFar = smoothstep(mtnFar + 0.012, mtnFar - 0.008, spPos.y);
                    float inBack = smoothstep(mtnBack + 0.012, mtnBack - 0.008, spPos.y);
                    float inFront = smoothstep(mtnFront + 0.010, mtnFront - 0.008, spPos.y);
                    float snowRim = exp(-abs(spPos.y - mtnFar) * 95.0) * smoothstep(waterLine + 0.24, waterLine + 0.38, mtnFar);
                    col = mix(col, vec3(0.035, 0.055, 0.10) + afC1 * 0.04, inFar);
                    col += mix(vec3(0.55, 0.72, 0.88), afC2, 0.35) * snowRim * 0.45;
                    col = mix(col, vec3(0.022, 0.038, 0.075), inBack);
                    col = mix(col, vec3(0.010, 0.018, 0.042), inFront);

                    if (isWater > 0.5) {
                        col *= vec3(0.64, 0.78, 0.90);
                        col += afC1 * exp(-abs(p.y - waterLine) * 85.0) * (0.42 + bass * 0.26);
                    } else {
                        vec2 sCell = floor(spPos * 28.0);
                        float h = hash21(sCell);
                        if (h > 0.935 && inFar < 0.2 && inBack < 0.2 && inFront < 0.2) {
                            float d = length(fract(spPos * 28.0) - 0.5);
                            col += vec3(0.86, 0.95, 1.0) * exp(-d * 15.0) * (0.55 + 0.45 * sin(t * 5.8 + h * 50.0) + treb * 0.28);
                        }
                    }
                    return softClip(col);
                } else {
                    // 17: FRACTAL LOTUS — deep royal-indigo twilight backdrop + golden pollen bokeh + sacred lotus petals
                    vec3 bg = mix(vec3(0.06, 0.018, 0.12), vec3(0.015, 0.012, 0.055), smoothstep(0.05, 1.25, r));
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        vec2 bp = vec2(sin(t * 0.24 + fi * 1.6) * 0.95, cos(t * 0.20 + fi * 2.3) * 0.65);
                        bg += vec3(0.28, 0.20, 0.06) * exp(-length(p - bp) * 9.0) * (0.4 + treb * 0.3);
                    }
                    vec3 col = bg;
                    float pulseR = 1.0 + bass * 0.12 + beat * 0.06;

                    for (int i = 0; i < 5; i++) {
                        float fi = float(i);
                        float petals = 6.0 + fi * 4.0;
                        float dir = mod(fi, 2.0) < 0.5 ? 1.0 : -1.0;
                        vec2 lp = rot2d(p, t * (0.14 + fi * 0.05) * dir + bass * 0.12 * dir);
                        float a = atan(lp.y, lp.x);
                        float rad = length(lp);

                        float sp = specAt(clamp(fi / 5.0 + abs(sin(a * petals * 0.5)) * 0.18, 0.0, 1.0));
                        float targetR = (0.17 + fi * 0.17) * pulseR * (0.82 + 0.22 * cos(a * petals) + sp * 0.15);
                        float petalGlow = exp(-abs(rad - targetR) * (44.0 - fi * 3.5));
                        float innerFill = smoothstep(targetR + 0.015, targetR - 0.06, rad) * 0.075;

                        float hue = fract(0.76 + fi * 0.14 + t * 0.05 + sin(a * petals * 0.5) * 0.06);
                        vec3 pCol = hsv2rgb(vec3(hue, 0.86, 0.90));
                        col += pCol * (petalGlow * (0.58 + beat * 0.28) + innerFill);
                    }

                    float core = exp(-r * 13.0) * (0.62 + bass * 0.30);
                    float ripple = exp(-abs(r - fract(t * 0.42) * 1.45) * 32.0) * (0.34 + beat * 0.36);
                    col += vec3(0.98, 0.82, 0.40) * core + hsv2rgb(vec3(fract(t * 0.12 + 0.52), 0.84, 0.88)) * ripple;
                    return softClip(col);
                }
            }

            // Tailored 5-world Theme-Scape grading for the 11 presets not natively branched in-scene
            vec3 applyThemeScape(vec3 col, float pid, float scape, float t, vec2 p) {
                if (scape < 0.5) return col;
                // Native 5-biome/world presets: 2(Starfield), 5(Synthwave), 8(Corona), 12(Nebula), 14(Ocean), 15(Island), 16(Aurora)
                if (abs(pid - 2.0) < 0.5 || abs(pid - 5.0) < 0.5 || abs(pid - 8.0) < 0.5 ||
                    abs(pid - 12.0) < 0.5 || abs(pid - 14.0) < 0.5 || abs(pid - 15.0) < 0.5 || abs(pid - 16.0) < 0.5) {
                    return col;
                }
                vec3 hsv = rgb2hsv(max(col, vec3(0.0)));
                float lum = dot(col, vec3(0.299, 0.587, 0.114));
                float r = length(p);
                float shift = 0.0;
                vec3 tint = vec3(1.0);
                if (scape < 1.5) {
                    // World 1: Cool electric / blue-cyan / amber-phosphor shift
                    shift = (abs(pid - 3.0) < 0.5) ? 0.54 : ((abs(pid - 10.0) < 0.5) ? -0.28 : 0.18);
                    tint = (abs(pid - 10.0) < 0.5) ? vec3(1.12, 0.88, 0.54) : vec3(0.86, 1.04, 1.18);
                } else if (scape < 2.5) {
                    // World 2: Crimson / emerald / molten contrast world
                    shift = (abs(pid - 3.0) < 0.5) ? 0.34 : ((abs(pid - 11.0) < 0.5) ? -0.36 : 0.44);
                    tint = (abs(pid - 11.0) < 0.5) ? vec3(1.22, 0.78, 0.82) : vec3(1.14, 0.90, 0.94);
                } else if (scape < 3.5) {
                    // World 3: Golden / violet / studio-ice world
                    shift = (abs(pid - 3.0) < 0.5) ? 0.72 : 0.66;
                    tint = vec3(1.10, 1.02, 0.84);
                } else {
                    // World 4: Quantum / high-contrast prism world
                    shift = 0.82 + 0.05 * sin(t * 0.4 + r * 2.0);
                    tint = vec3(0.98, 1.08, 1.12);
                }
                vec3 graded = hsv2rgb(vec3(fract(hsv.x + shift), clamp(hsv.y * 1.08, 0.0, 1.0), hsv.z)) * tint;
                return mix(graded, col * tint + graded * 0.25, smoothstep(0.90, 0.98, lum) * 0.25);
            }

            vec3 renderPreset(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                vec3 res;
                if (pid < 8.5) {
                    res = renderPresetA(pid, uv, p, aspect, t, a);
                } else {
                    res = renderPresetB(pid, uv, p, aspect, t, a);
                }
                return applyThemeScape(res, pid, uSceneFx.z, t, p);
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;
                vec2 uvWarp = vUv;

                if (uTilt3d.z > 0.5) {
                    float tx = uTilt3d.x;
                    float ty = uTilt3d.y;
                    float perspZ = clamp(1.0 + p.x * tx * 0.36 + p.y * ty * 0.36, 0.55, 1.75);
                    p = (p + vec2(tx * 0.38, ty * 0.34)) / perspZ;
                    uvWarp = clamp(vUv + vec2(tx, ty) * 0.014, vec2(0.002), vec2(0.998));
                }

                // Decode & strictly clamp per-preset beat reaction multipliers (prevents loud-drop whiteout)
                float beatAmp = clamp(uBeatFx.x, 0.0, 1.45);
                float bMask = uBeatFx.y;
                float bitBase = step(0.5, mod(floor(bMask + 0.01), 2.0));
                float bitColor = step(0.5, mod(floor(bMask * 0.5 + 0.01), 2.0));
                float bitMotion = step(0.5, mod(floor(bMask * 0.25 + 0.01), 2.0));
                float baseScale = mix(0.22, clamp(0.35 + 0.55 * beatAmp, 0.15, 1.15), bitBase);
                vec4 sceneAudio = vec4(
                    clamp(uAudio.x * baseScale, 0.0, 1.05),
                    clamp(uAudio.y * mix(0.35, 1.0, bitBase), 0.0, 1.0),
                    clamp(uAudio.z * mix(0.35, 1.0, bitBase), 0.0, 1.0),
                    clamp(uBeatFx.z, 0.0, 1.0)
                );
                float motBeat = clamp(uAudio.w * beatAmp * bitMotion, 0.0, 1.0);
                float motBass = clamp(uAudio.x * mix(0.20, clamp(0.35 + 0.55 * beatAmp, 0.15, 1.15), bitMotion), 0.0, 1.0);
                vec4 warpAudio = vec4(motBass, clamp(uAudio.y * mix(0.35, 1.0, bitMotion), 0.0, 1.0), clamp(uAudio.z * mix(0.35, 1.0, bitMotion), 0.0, 1.0), motBeat);

                // Per-visualization Effect Sizing (Shrink/Zoom) & Direction / Flow Pattern
                float effSize = clamp(uSceneFx.x, 0.45, 2.0);
                float dirMode = uSceneFx.y;
                float sceneTime = uTime;
                if (dirMode > 0.5 && dirMode < 1.5) {
                    // 1: REVERSE
                    sceneTime = -uTime;
                } else if (dirMode >= 3.5 && dirMode < 4.5) {
                    // 4: PING-PONG
                    sceneTime = sin(uTime * 0.45) * 3.8;
                }

                vec2 pRender = p / effSize;
                vec2 uvRender = clamp((vUv - 0.5) / effSize + 0.5, vec2(0.001), vec2(0.999));
                if (dirMode >= 1.5 && dirMode < 3.5) {
                    // 2: CLOCKWISE, 3: COUNTER-CW
                    float dirAng = (dirMode < 2.5 ? -1.0 : 1.0) * uTime * 0.34;
                    pRender = rot2d(pRender, dirAng);
                    vec2 uvC = rot2d(uvRender - 0.5, dirAng) + 0.5;
                    uvRender = clamp(uvC, vec2(0.001), vec2(0.999));
                } else if (dirMode >= 4.5) {
                    // 5: RADIAL OUT, 6: RADIAL IN
                    float pulse = fract(uTime * 0.16) * 0.18;
                    float radScale = (dirMode < 5.5) ? (1.08 - pulse) : (0.90 + pulse);
                    pRender *= radScale;
                    uvRender = clamp((uvRender - 0.5) * radScale + 0.5, vec2(0.001), vec2(0.999));
                }
                float swMode = uFxA.y;
                if (swMode > 1.5 && swMode < 2.5) {
                    float r = length(pRender);
                    float tw = (0.9 + motBass * 1.2) * exp(-r * 0.7) * sin(uTime * 0.8);
                    float cs = cos(tw), sn = sin(tw);
                    pRender = mat2(cs, -sn, sn, cs) * pRender;
                } else if (swMode >= 2.5 && swMode < 3.5) {
                    float r = max(length(pRender), 0.04);
                    float a = atan(pRender.y, pRender.x + 0.0001) / 3.14159;
                    pRender = vec2(a, fract(0.5 / r + uTime * 0.35) * 2.0 - 1.0);
                } else if (swMode >= 3.5 && swMode < 4.5) {
                    float r2 = dot(pRender, pRender);
                    pRender *= (1.0 + r2 * (0.35 + motBeat * 0.22));
                } else if (swMode >= 4.5 && swMode < 5.5) {
                    float d = length(pRender);
                    pRender += normalize(pRender + vec2(0.0001)) * sin(d * 16.0 - uTime * 5.0) * (0.04 + motBass * 0.05);
                } else if (swMode >= 5.5) {
                    float tiles = (swMode < 6.5) ? 2.0 : 3.0;
                    uvRender = abs(fract(vUv * tiles * 0.5) * 2.0 - 1.0);
                    pRender = (uvRender * 2.0 - 1.0) * vec2(aspect, 1.0);
                }
                pRender = applySymmetryCoord(pRender, uFxA.x);

                vec3 warp = vec3(uvWarp, 0.75);
                if (swMode > 0.5) {
                    vec3 wNew = warpForPreset(uPreset, uvWarp, pRender, sceneTime, warpAudio);
                    warp = wNew;
                    if (uBlend < 0.999) {
                        vec3 wOld = warpForPreset(uPrevPreset, vUv, pRender, sceneTime, warpAudio);
                        warp = mix(wOld, wNew, uBlend);
                    }
                    if (dirMode >= 1.5 && dirMode < 3.5) {
                        float wSpin = (dirMode < 2.5 ? -0.007 : 0.007);
                        warp.xy = rot2d(warp.xy - 0.5, wSpin) + 0.5;
                    } else if (dirMode >= 4.5) {
                        float wZoom = (dirMode < 5.5) ? 0.986 : 1.014;
                        warp.xy = (warp.xy - 0.5) * wZoom + 0.5;
                    }
                }

                vec2 fUv = clamp(warp.xy, vec2(0.001), vec2(0.999));
                float trMode = uFxA.z;
                float effectiveDecay = (trMode < 0.5) ? 0.0 : clamp(warp.z * uVisParams.y, 0.30, 0.86);
                if (trMode > 3.5) {
                    fUv = vec2(fract(vUv.x - 0.010 - motBass * 0.012), vUv.y);
                    effectiveDecay = 0.86;
                }
                vec3 prevC = texture2D(uPrevTex, fUv).rgb;
                vec3 decayed = prevC * effectiveDecay;

                vec3 artNew = renderPreset(uPreset, uvRender, pRender, aspect, sceneTime, sceneAudio);
                vec3 art = artNew;
                if (uBlend < 0.999) {
                    vec3 artOld = renderPreset(uPrevPreset, uvRender, pRender, aspect, sceneTime, sceneAudio);
                    art = mix(artOld, artNew, uBlend);
                }

                if (uFxA.w > 0.5) {
                    vec3 simCol = renderSimulationLayer(uFxA.w, pRender, sceneTime, sceneAudio, uTilt3d.xy);
                    art = max(art, simCol) + min(art, simCol) * 0.25;
                }

                art = applyColorMode(art, uVisParams.z, uVisParams.w * bitColor, clamp(uBeatFx.w, 0.0, 1.0), sceneAudio.z * mix(0.25, 1.0, bitColor));

                // Soft anti-whiteout feedback blend (mathematically bounded, preserves vivid trails)
                vec3 outCol = mix(art, max(decayed, art), 0.72) + min(decayed, art) * 0.08;
                outCol = softClip(outCol);
                gl_FragColor = vec4(outCol, 1.0);
            }
