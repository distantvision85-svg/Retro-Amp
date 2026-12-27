            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            varying vec2 vUv;
            uniform sampler2D uSceneTex;
            uniform sampler2D uAudioTex;
            uniform vec2 uRes;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat
            uniform float uPreset;
            uniform float uTime;
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale
            uniform vec4 uFx1;       // x=colorTransform, y=motionFx, z=spectrumOverlay, w=waveformOverlay
            uniform vec4 uFx2;       // x=energyOverlay, y=patternOverlay, z=glowMode, w=prismLens
            uniform vec4 uFx3;       // x=retroDisplay, y=filmFraming, z=beatAmp, w=beatMask(0..63)
            uniform vec4 uSceneFx;   // x=effectSize, y=effectDirection, z=themeScape(0..4), w=brightnessScale
            uniform vec4 uNeonFx;    // x=neonIntensity, y=neonEdgeMode, z=neonFlicker, w=saturationScale
            uniform vec4 uFrameFx;   // x=animatedFrameMode(0..6), y=perfQuality, z=beatAmp, w=reserved

            float visLuma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            float fxHash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            vec3 fxHsv2Rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            void main() {
                vec2 px = 1.0 / max(uRes, vec2(1.0));
                float beatAmp = uFx3.z;
                float bMask = uFx3.w;
                float bitColor = step(0.5, mod(floor(bMask * 0.5 + 0.01), 2.0));
                float bitMotion = step(0.5, mod(floor(bMask * 0.25 + 0.01), 2.0));
                float bitEnergy = step(0.5, mod(floor(bMask * 0.125 + 0.01), 2.0));
                float bitOverlay = step(0.5, mod(floor(bMask * 0.0625 + 0.01), 2.0));
                float rawBeat = uAudio.w;
                float beat = rawBeat * beatAmp * bitEnergy;
                float motBeat = rawBeat * beatAmp * bitMotion;
                float colBeat = rawBeat * beatAmp * bitColor;
                float ovBeat = rawBeat * beatAmp * bitOverlay;
                vec2 sampleUv = vUv;
                float wingShade = 1.0;
                float sheenAdd = 0.0;
                vec2 tiltDisp = vec2(0.0);

                // Same 3D Concave Cylindrical wrap + 2.5D depth parallax as 3D Video Theater
                if (uTilt3d.z > 0.5) {
                    vec2 ndc = vUv * 2.0 - 1.0;
                    float curve = clamp(uTilt3d.w, 0.4, 1.7);
                    float halfFovX = mix(0.32, 0.78, (curve - 0.4) / 1.3);
                    float rayYaw = atan(ndc.x * tan(halfFovX), 1.0);
                    float normYaw = rayYaw / halfFovX;
                    float cylCos = cos(rayYaw);

                    float vPinch = mix(1.0, cylCos, 0.50 * min(curve, 1.5));
                    vec2 baseUv = vec2(
                        0.5 + normYaw * 0.47 - uTilt3d.x * 0.045 * min(curve, 1.4),
                        0.5 + ndc.y * 0.47 * vPinch - uTilt3d.y * 0.045 * min(curve, 1.4)
                    );
                    baseUv = clamp(baseUv, vec2(0.004), vec2(0.996));

                    // Smooth 5-tap 2.5D luminance relief parallax
                    vec2 dOff = vec2(0.012, 0.012);
                    float d0 = visLuma(texture2D(uSceneTex, baseUv).rgb);
                    float d1 = visLuma(texture2D(uSceneTex, clamp(baseUv + vec2(dOff.x, 0.0), 0.002, 0.998)).rgb);
                    float d2 = visLuma(texture2D(uSceneTex, clamp(baseUv - vec2(dOff.x, 0.0), 0.002, 0.998)).rgb);
                    float d3 = visLuma(texture2D(uSceneTex, clamp(baseUv + vec2(0.0, dOff.y), 0.002, 0.998)).rgb);
                    float d4 = visLuma(texture2D(uSceneTex, clamp(baseUv - vec2(0.0, dOff.y), 0.002, 0.998)).rgb);
                    float relief = ((d0 * 2.0 + d1 + d2 + d3 + d4) / 6.0) - 0.35;

                    float pAmt = 0.018 * curve;
                    sampleUv = clamp(baseUv + vec2(uTilt3d.x * relief * pAmt, uTilt3d.y * relief * pAmt * 0.75), vec2(0.002), vec2(0.998));

                    float edgeMask = ndc.x * ndc.x;
                    float disp = 0.0022 * curve * edgeMask * (0.4 + 0.6 * abs(uTilt3d.x));
                    tiltDisp = vec2(disp, 0.0) + vec2(uTilt3d.x, uTilt3d.y) * 0.003;
                    wingShade = 1.0 - (1.0 - cylCos) * 0.28 * min(curve, 1.5);
                    float sheenPos = ndc.x + uTilt3d.x * 0.55;
                    sheenAdd = exp(-sheenPos * sheenPos * 3.8) * 0.03 * min(curve, 1.4) * (0.35 + 0.65 * abs(uTilt3d.x));
                }

                // Motion FX: Beat Zoom / Slow Spin / Zoom+Spin
                float motMode = uFx1.y;
                if (motMode > 0.5 && motMode < 3.5) {
                    vec2 mc = sampleUv - 0.5;
                    if (motMode < 1.5 || motMode > 2.5) {
                        float zm = 1.0 - (uAudio.x * 0.045 * bitMotion + motBeat * 0.075);
                        mc *= zm;
                    }
                    if (motMode >= 1.5) {
                        float ang = uTime * 0.22 + motBeat * 0.06;
                        float cs = cos(ang), sn = sin(ang);
                        mc = mat2(cs, -sn, sn, cs) * mc;
                    }
                    sampleUv = clamp(mc + 0.5, vec2(0.002), vec2(0.998));
                }

                // Retro Display pre-sample UV effects: VHS Glitch (4) & Pixelate 8-Bit (5)
                float retMode = uFx3.x;
                if (retMode > 3.5 && retMode < 4.5) {
                    float lineRand = fxHash(vec2(floor(sampleUv.y * 64.0), floor(uTime * 16.0)));
                    float tear = step(0.86 - motBeat * 0.14, lineRand) * (lineRand - 0.5) * 0.055;
                    sampleUv.x = fract(sampleUv.x + tear);
                } else if (retMode >= 4.5 && retMode < 5.5) {
                    vec2 pixGrid = vec2(84.0, 84.0 * (uRes.y / max(uRes.x, 1.0)));
                    sampleUv = (floor(sampleUv * pixGrid) + 0.5) / pixGrid;
                }

                // Prism & Lens UV warps: Shatter Prism (2), Gravity Lens (3), Rain on Glass (4)
                float prMode = uFx2.w;
                float shardEdge = 0.0;
                float dropSpec = 0.0;
                if (prMode > 1.5 && prMode < 2.5) {
                    // 2: SHATTER PRISM — crystalline Voronoi shards
                    vec2 sg = sampleUv * 7.0;
                    vec2 id = floor(sg);
                    vec2 f = fract(sg);
                    float md = 8.0;
                    vec2 bestOff = vec2(0.0);
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            vec2 nb = vec2(float(dx), float(dy));
                            vec2 pt = nb + vec2(fxHash(id + nb), fxHash(id + nb + 19.3)) * 0.8 + 0.1;
                            float d = length(pt - f);
                            if (d < md) { md = d; bestOff = pt - f; }
                        }
                    }
                    sampleUv = clamp(sampleUv + bestOff * (0.018 + beat * 0.025), vec2(0.002), vec2(0.998));
                    shardEdge = smoothstep(0.42, 0.55, md) * (0.25 + beat * 0.45);
                } else if (prMode >= 2.5 && prMode < 3.5) {
                    // 3: GRAVITY LENS — Einstein ring distortion
                    vec2 lCenter = vec2(0.5 + uTilt3d.x * 0.18, 0.5 + uTilt3d.y * 0.18);
                    vec2 lv = sampleUv - lCenter;
                    float ld = max(length(lv), 0.035);
                    float einstein = (0.012 + uAudio.x * 0.016) / (ld + 0.06);
                    vec2 lDir = lv / max(length(lv), 0.0001);
                    sampleUv = clamp(sampleUv - lDir * einstein, vec2(0.002), vec2(0.998));
                    shardEdge = exp(-abs(ld - 0.16 - beat * 0.04) * 42.0) * 0.55;
                } else if (prMode >= 3.5) {
                    // 4: RAIN ON GLASS — sliding refractive droplets
                    vec2 rg = sampleUv * vec2(12.0, 7.0);
                    rg.y += uTime * 0.75 + uTilt3d.y * 1.5;
                    rg.x += uTilt3d.x * 1.2;
                    vec2 rid = floor(rg);
                    vec2 rf = fract(rg) - 0.5;
                    float seed = fxHash(rid);
                    vec2 dropPos = vec2((seed - 0.5) * 0.55, sin(uTime * 1.4 + seed * 6.28) * 0.25);
                    float dd = length(rf - dropPos);
                    float mask = smoothstep(0.24, 0.06, dd);
                    sampleUv = clamp(sampleUv + (rf - dropPos) * mask * 0.12, vec2(0.002), vec2(0.998));
                    dropSpec = smoothstep(0.10, 0.03, length(rf - dropPos - vec2(-0.06, 0.06))) * 0.55;
                }

                // Energy Overlay (1): Beat-driven radial shockwave ripple
                vec2 cOff = sampleUv - 0.5;
                float cDist = length(cOff);
                float enMode = uFx2.x;
                if (enMode > 0.5 && enMode < 1.5) {
                    float waveRing = exp(-abs(cDist - fract(uTime * 0.65) * 0.85) * 26.0) * beat * 0.0045;
                    sampleUv = clamp(sampleUv + normalize(cOff + vec2(0.0001)) * waveRing, vec2(0.001), vec2(0.999));
                }

                // Chromatic RGB Split (when prismLens == 1 or Shatter Prism / VHS)
                vec2 dir = vec2(0.0);
                if (prMode > 0.5 && prMode < 1.5) {
                    dir = cOff * (0.0015 + beat * 0.0055) + tiltDisp;
                } else if (prMode >= 1.5 && prMode < 2.5) {
                    dir = cOff * 0.004 + vec2(0.003, 0.0);
                } else if (retMode > 3.5 && retMode < 4.5) {
                    dir = vec2(0.005 + beat * 0.006, 0.0);
                } else {
                    dir = tiltDisp;
                }
                float r = texture2D(uSceneTex, clamp(sampleUv + dir, 0.0, 1.0)).r;
                float g = texture2D(uSceneTex, sampleUv).g;
                float b = texture2D(uSceneTex, clamp(sampleUv - dir, 0.0, 1.0)).b;
                vec3 base = vec3(r, g, b);

                // Double Vision (motionFx == 4)
                if (motMode > 3.5) {
                    vec2 dv = vec2(0.022 + beat * 0.018, 0.008 * sin(uTime * 2.0));
                    vec3 ghost = texture2D(uSceneTex, clamp(sampleUv + dv, 0.0, 1.0)).rgb;
                    base = mix(base, max(base, ghost), 0.55);
                }

                // Glow & Light Pass (uFx2.z): 0=OFF, 1=SOFT BLOOM, 2=HEAVY BLOOM, 3=GOD RAYS, 4=ZOOM BLUR
                float glMode = uFx2.z;
                vec3 col = base;
                if (glMode > 0.5 && glMode < 2.5) {
                    float spread = (glMode < 1.5) ? 2.2 : 4.2;
                    vec2 off = px * spread;
                    vec3 bloom = (
                        texture2D(uSceneTex, clamp(sampleUv + vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv - vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv + vec2(0.0, off.y), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv - vec2(0.0, off.y), 0.0, 1.0)).rgb
                    ) * 0.25;
                    float thr = (glMode < 1.5) ? 0.58 : 0.42;
                    float gain = (glMode < 1.5) ? (0.20 + clamp(beat, 0.0, 1.0) * 0.10) : (0.38 + clamp(beat, 0.0, 1.0) * 0.16);
                    col = base + max(bloom - thr, 0.0) * gain;
                } else if (glMode >= 2.5 && glMode < 3.5) {
                    // 3: GOD RAYS — 6-tap radial light shafts
                    vec3 rays = vec3(0.0);
                    vec2 rayUv = sampleUv;
                    vec2 stepV = (sampleUv - 0.5) * 0.085;
                    float wSum = 0.0;
                    for (int i = 0; i < 6; i++) {
                        rayUv -= stepV;
                        float wt = 1.0 - float(i) * 0.14;
                        rays += max(texture2D(uSceneTex, clamp(rayUv, 0.0, 1.0)).rgb - 0.30, 0.0) * wt;
                        wSum += wt;
                    }
                    col = base + (rays / max(wSum, 1.0)) * (0.65 + beat * 0.40);
                } else if (glMode >= 3.5) {
                    // 4: ZOOM BLUR — 5-tap radial speed blur
                    vec3 acc = base;
                    vec2 stepV = (sampleUv - 0.5) * (0.03 + uAudio.x * 0.04);
                    for (int i = 1; i <= 4; i++) {
                        acc += texture2D(uSceneTex, clamp(sampleUv - stepV * float(i), 0.0, 1.0)).rgb;
                    }
                    col = acc * 0.20;
                }

                col = col * wingShade + vec3(sheenAdd * 0.85, sheenAdd * 0.92, sheenAdd);
                col += vec3(shardEdge * 0.7, shardEdge * 0.85, shardEdge) + vec3(dropSpec);

                // Audio-Reactive Overlays: Spectrum (uFx1.z)
                float spMode = uFx1.z;
                if (spMode > 0.5) {
                    vec3 spCol = fxHsv2Rgb(vec3(fract(vUv.x * 0.75 + uTime * 0.06 + uVisParams.w), 0.9, 1.0));
                    float ovScale = mix(0.45, clamp(0.60 + 0.40 * beatAmp, 0.35, 1.65), bitOverlay);
                    if (spMode < 1.5) {
                        // 1: BOTTOM BARS
                        float bx = floor(vUv.x * 32.0) / 32.0;
                        float amp = texture2D(uAudioTex, vec2(bx, 0.5)).r * 0.42 * ovScale;
                        float barGap = step(0.18, fract(vUv.x * 32.0));
                        float mask = step(vUv.y, amp) * barGap;
                        col = max(col, spCol * mask * 0.92);
                    } else if (spMode < 2.5) {
                        // 2: MIRROR BARS
                        float bx = floor(vUv.x * 32.0) / 32.0;
                        float amp = texture2D(uAudioTex, vec2(bx, 0.5)).r * 0.28;
                        float barGap = step(0.18, fract(vUv.x * 32.0));
                        float mask = step(abs(vUv.y - 0.5), amp) * barGap;
                        col = max(col, spCol * mask * 0.88);
                    } else if (spMode < 3.5) {
                        // 3: EQ RING
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        float ang = fract(atan(q.y, q.x + 0.0001) / 6.2831853 + 0.5);
                        float amp = texture2D(uAudioTex, vec2(ang, 0.5)).r * 0.22;
                        float ring = exp(-abs(length(q) - (0.26 + amp)) * 55.0);
                        col += fxHsv2Rgb(vec3(fract(ang + uTime * 0.1), 0.92, 1.0)) * ring * 0.95;
                    } else {
                        // 4: SUNBURST RAYS
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        float ang = fract(atan(q.y, q.x + 0.0001) / 6.2831853 + 0.5);
                        float seg = floor(ang * 36.0) / 36.0;
                        float amp = texture2D(uAudioTex, vec2(seg, 0.5)).r * 0.48;
                        float spoke = smoothstep(0.35, 0.08, abs(fract(ang * 36.0) - 0.5));
                        float ray = step(length(q), 0.12 + amp) * step(0.10, length(q)) * spoke;
                        col += fxHsv2Rgb(vec3(fract(seg + uTime * 0.08), 0.92, 1.0)) * ray * 0.85;
                    }
                }

                // Waveform / Scope Overlay (uFx1.w): 1=MONO, 2=STEREO L/R, 3=LISSAJOUS XY
                float wfMode = uFx1.w;
                if (wfMode > 0.5) {
                    if (wfMode < 1.5) {
                        float wm = (texture2D(uAudioTex, vec2(vUv.x, 0.5)).a - 0.5) * 0.55;
                        float glow = exp(-abs(vUv.y - 0.5 - wm) * 70.0);
                        col += vec3(0.25, 1.0, 0.55) * glow * (0.85 + ovBeat * 0.40);
                    } else if (wfMode < 2.5) {
                        vec4 au = texture2D(uAudioTex, vec2(vUv.x, 0.5));
                        float wl = (au.g - 0.5) * 0.42;
                        float wr = (au.b - 0.5) * 0.42;
                        float gl = exp(-abs(vUv.y - 0.62 - wl) * 75.0);
                        float gr = exp(-abs(vUv.y - 0.38 - wr) * 75.0);
                        col += vec3(0.15, 0.95, 1.0) * gl * 0.90 + vec3(1.0, 0.25, 0.82) * gr * 0.90;
                    } else {
                        // 3: LISSAJOUS XY phase constellation
                        float acc = 0.0;
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        for (int i = 0; i < 16; i++) {
                            vec4 au = texture2D(uAudioTex, vec2(float(i) / 16.0, 0.5));
                            vec2 pt = vec2(au.g - 0.5, au.b - 0.5) * 0.75;
                            acc += exp(-length(q - pt) * 48.0);
                        }
                        col += vec3(0.30, 1.0, 0.68) * min(acc, 1.6) * 0.72;
                    }
                }

                // Energy & Beams Overlay (uFx2.x): 2=LASER BEAMS, 3=LIGHTNING ARCS, 4=BEAT STROBE
                if (enMode > 1.5 && enMode < 2.5) {
                    vec2 q = vUv - vec2(0.5, 0.0);
                    float a = atan(q.y, q.x + 0.0001);
                    float beam = 0.0;
                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float target = 0.65 + fi * 0.52 + sin(uTime * (1.2 + fi * 0.35) + uAudio.x * 2.0) * 0.38;
                        beam += exp(-abs(a - target) * (44.0 - beat * 14.0));
                    }
                    col += fxHsv2Rgb(vec3(fract(uTime * 0.12 + uVisParams.w), 0.95, 1.0)) * beam * (0.45 + beat * 0.45);
                } else if (enMode >= 2.5 && enMode < 3.5) {
                    float boltY = 0.5 + (sin(vUv.x * 22.0 + uTime * 14.0) * 0.08 + sin(vUv.x * 58.0 - uTime * 23.0) * 0.04) * (0.4 + uAudio.z * 1.4);
                    float arc = exp(-abs(vUv.y - boltY) * (58.0 - beat * 18.0));
                    col += vec3(0.55, 0.82, 1.0) * arc * (0.65 + uAudio.z * 0.55);
                } else if (enMode >= 3.5) {
                    float sb = clamp(beat, 0.0, 1.0);
                    col += vec3(sb * sb * 0.14);
                }

                // Pattern Overlay (uFx2.y): 1=TOPO CONTOURS, 2=CAUSTICS, 3=STAINED GLASS, 4=MOIRE, 5=LED DOT GRID
                float patMode = uFx2.y;
                if (patMode > 0.5) {
                    if (patMode < 1.5) {
                        float lum = visLuma(col);
                        float contour = exp(-abs(fract(lum * 8.0 + uTime * 0.15) - 0.5) * 28.0);
                        col = mix(col * 0.45, col + vec3(0.2, 0.95, 0.85) * contour, 0.78);
                    } else if (patMode < 2.5) {
                        vec2 q = vUv * 7.5;
                        float c1 = sin(q.x + sin(q.y + uTime * 1.3) * 1.6);
                        float c2 = cos(q.y + cos(q.x - uTime * 1.1) * 1.6);
                        float web = pow(max(1.0 - abs(c1 + c2) * 0.5, 0.0001), 5.0);
                        col += vec3(0.28, 0.85, 1.0) * web * (0.35 + uAudio.z * 0.45);
                    } else if (patMode < 3.5) {
                        vec2 g = vUv * 9.0;
                        vec2 id = floor(g);
                        vec2 f = fract(g);
                        float md1 = 8.0, md2 = 8.0;
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                vec2 nb = vec2(float(dx), float(dy));
                                vec2 pt = nb + vec2(fxHash(id + nb), fxHash(id + nb + 7.1)) * 0.8 + 0.1;
                                float d = length(pt - f);
                                if (d < md1) { md2 = md1; md1 = d; } else if (d < md2) { md2 = d; }
                            }
                        }
                        float lead = smoothstep(0.04, 0.09, md2 - md1);
                        col *= (0.20 + 0.85 * lead);
                    } else if (patMode < 4.5) {
                        vec2 q = (vUv - 0.5) * 26.0;
                        float a1 = uTime * 0.25, a2 = -uTime * 0.21 + uAudio.x * 0.4;
                        vec2 r1 = mat2(cos(a1), -sin(a1), sin(a1), cos(a1)) * q;
                        vec2 r2 = mat2(cos(a2), -sin(a2), sin(a2), cos(a2)) * q;
                        float m = (sin(r1.x) * sin(r1.y) + sin(r2.x) * sin(r2.y)) * 0.5;
                        col += vec3(0.18, 0.72, 1.0) * smoothstep(0.55, 0.95, abs(m)) * 0.38;
                    } else {
                        vec2 led = fract(vUv * vec2(48.0, 48.0 * (uRes.y / max(uRes.x, 1.0)))) - 0.5;
                        float dotMask = smoothstep(0.44, 0.18, length(led));
                        col *= (0.28 + 0.88 * dotMask);
                    }
                }

                // Color Transform (uFx1.x): 1=HUE DRIFT, 2=FREQ RGB, 3=SOLARIZE, 4=BEAT INVERT, 5=POSTERIZE 6, 6=HOLO FOIL
                float ctMode = uFx1.x;
                if (ctMode > 0.5) {
                    if (ctMode < 1.5) {
                        vec3 shifted = fxHsv2Rgb(vec3(fract(visLuma(col) + uTime * 0.18), 0.85, max(col.r, max(col.g, col.b))));
                        col = mix(col, shifted, 0.55);
                    } else if (ctMode < 2.5) {
                        col *= vec3(0.75 + uAudio.x * 0.75, 0.75 + uAudio.y * 0.75, 0.75 + uAudio.z * 0.75);
                    } else if (ctMode < 3.5) {
                        col = abs(col * 2.0 - 1.0);
                    } else if (ctMode < 4.5) {
                        if (colBeat > 0.48) col = 1.0 - col;
                    } else if (ctMode < 5.5) {
                        col = floor(col * 6.0 + 0.5) / 6.0;
                    } else {
                        float angle = vUv.x * 1.4 + vUv.y * 0.9 + uTilt3d.x * 1.8 + uTilt3d.y * 1.2 + uTime * 0.15;
                        vec3 holo = fxHsv2Rgb(vec3(fract(angle), 0.75, 1.0));
                        col = mix(col, col * holo * 1.35 + holo * 0.08, 0.52);
                    }
                }

                // Retro Display Post Pass (uFx3.x): 0=PRESET AUTO, 1=OFF, 2=CRT, 3=PHOSPHOR, 4=VHS, 5=PIXEL, 6=ASCII, 7=HALFTONE, 8=NEON EDGES
                if (retMode < 0.5) {
                    if (abs(uPreset - 5.0) < 0.5 || abs(uPreset - 10.0) < 0.5 || abs(uPreset - 11.0) < 0.5) {
                        col *= (0.93 + 0.07 * sin(vUv.y * uRes.y * 1.4));
                    }
                } else if (retMode > 1.5 && retMode < 2.5) {
                    col *= (0.82 + 0.18 * sin(vUv.y * uRes.y * 1.6));
                } else if (retMode >= 2.5 && retMode < 3.5) {
                    float scan = 0.85 + 0.15 * sin(vUv.y * uRes.y * 1.6);
                    float triad = mod(floor(vUv.x * uRes.x), 3.0);
                    vec3 grille = (triad < 0.5) ? vec3(1.15, 0.82, 0.82) : ((triad < 1.5) ? vec3(0.82, 1.15, 0.82) : vec3(0.82, 0.82, 1.15));
                    col *= scan * grille;
                } else if (retMode >= 5.5 && retMode < 6.5) {
                    // 6: ASCII GLYPHS — crisp procedural density glyphs
                    vec2 cells = vec2(44.0, 44.0 * (uRes.y / max(uRes.x, 1.0)));
                    vec2 cellUv = (floor(vUv * cells) + 0.5) / cells;
                    vec3 cSamp = texture2D(uSceneTex, cellUv).rgb;
                    float lum = visLuma(cSamp);
                    vec2 lf = abs(fract(vUv * cells) - 0.5);
                    float glyph = (lum < 0.18) ? 0.0 :
                        ((lum < 0.36) ? step(max(lf.x, lf.y), 0.14) :
                        ((lum < 0.56) ? max(step(lf.x, 0.12) * step(lf.y, 0.36), step(lf.y, 0.12) * step(lf.x, 0.36)) :
                        ((lum < 0.78) ? step(abs(max(lf.x, lf.y) - 0.28), 0.10) : step(max(lf.x, lf.y), 0.38))));
                    col = mix(cSamp * 0.12, max(cSamp, vec3(0.1, 0.95, 0.35) * lum) * 1.25, glyph);
                } else if (retMode >= 6.5 && retMode < 7.5) {
                    // 7: HALFTONE DOTS
                    vec2 hc = vec2(52.0, 52.0 * (uRes.y / max(uRes.x, 1.0)));
                    vec2 hf = fract(vUv * hc) - 0.5;
                    float lum = visLuma(col);
                    float dotM = smoothstep(lum * 0.52 + 0.06, lum * 0.52 - 0.04, length(hf));
                    col *= (0.18 + 0.95 * dotM);
                } else if (retMode >= 7.5) {
                    // 8: NEON EDGES — Sobel outline
                    vec3 cL = texture2D(uSceneTex, clamp(sampleUv - vec2(px.x * 2.0, 0.0), 0.0, 1.0)).rgb;
                    vec3 cR = texture2D(uSceneTex, clamp(sampleUv + vec2(px.x * 2.0, 0.0), 0.0, 1.0)).rgb;
                    vec3 cD = texture2D(uSceneTex, clamp(sampleUv - vec2(0.0, px.y * 2.0), 0.0, 1.0)).rgb;
                    vec3 cU = texture2D(uSceneTex, clamp(sampleUv + vec2(0.0, px.y * 2.0), 0.0, 1.0)).rgb;
                    float edge = length(cR - cL) + length(cU - cD);
                    col = col * 0.18 + normalize(col + vec3(0.05)) * edge * 2.1;
                }

                // Film & Framing (uFx3.y): 0=OFF, 1=VIGNETTE, 2=FILM GRAIN, 3=VIGNETTE+GRAIN
                float fmMode = uFx3.y;
                if (fmMode > 0.5 && fmMode < 1.5 || fmMode > 2.5) {
                    float vig = 1.0 - dot(vUv - 0.5, vUv - 0.5) * 0.36;
                    col *= clamp(vig, 0.70, 1.0);
                }
                if (fmMode >= 1.5) {
                    float grain = (fxHash(vUv * uRes + fract(uTime) * 100.0) - 0.5) * 0.09;
                    col += vec3(grain);
                }

                // === DEDICATED NEON ENGINE (Saturation, Tube Glow, Neon Outlines, Flicker) ===
                float satScale = clamp(uNeonFx.w, 0.40, 1.85);
                if (abs(satScale - 1.0) > 0.02) {
                    float lSat = visLuma(col);
                    col = max(mix(vec3(lSat), col, satScale), vec3(0.0));
                }

                float neonBoost = clamp(uNeonFx.x, 0.0, 1.50);
                if (neonBoost > 0.02) {
                    float nLum = visLuma(col);
                    float midGlow = smoothstep(0.14, 0.72, nLum);
                    vec3 satCol = max(col - vec3(nLum * 0.35), vec3(0.0));
                    col += (satCol * 0.95 + col * 0.38) * midGlow * neonBoost * (0.85 + beat * 0.30);
                }

                float neonEdge = uNeonFx.y;
                if (neonEdge > 0.5) {
                    vec3 nL = texture2D(uSceneTex, clamp(sampleUv - vec2(px.x * 1.8, 0.0), 0.0, 1.0)).rgb;
                    vec3 nR = texture2D(uSceneTex, clamp(sampleUv + vec2(px.x * 1.8, 0.0), 0.0, 1.0)).rgb;
                    vec3 nD = texture2D(uSceneTex, clamp(sampleUv - vec2(0.0, px.y * 1.8), 0.0, 1.0)).rgb;
                    vec3 nU = texture2D(uSceneTex, clamp(sampleUv + vec2(0.0, px.y * 1.8), 0.0, 1.0)).rgb;
                    float nEdge = length(nR - nL) + length(nU - nD);
                    vec3 edgeTint = mix(normalize(col + vec3(0.08)), fxHsv2Rgb(vec3(fract(uVisParams.w + vUv.x * 0.35 + uTime * 0.06), 0.92, 1.0)), 0.45);
                    if (neonEdge < 1.5) {
                        // 1: SUBTLE RIM
                        col += edgeTint * nEdge * (0.65 + beat * 0.25);
                    } else if (neonEdge < 2.5) {
                        // 2: ELECTRIC OUTLINE
                        col = col * 0.72 + edgeTint * nEdge * (1.45 + beat * 0.40);
                    } else {
                        // 3: HYPER CYBER
                        col = col * 0.30 + edgeTint * nEdge * (2.25 + beat * 0.55);
                    }
                }

                float neonFlick = clamp(uNeonFx.z, 0.0, 1.0);
                if (neonFlick > 0.02) {
                    float buzz = 0.88 + 0.12 * sin(uTime * 52.0 + sin(uTime * 19.0) * 3.0);
                    float dropPulse = step(0.06, fract(sin(floor(uTime * 16.0) * 91.7) * 43758.5453));
                    float flickMul = mix(1.0, buzz * mix(0.68, 1.08, dropPulse), neonFlick * (0.65 + uAudio.z * 0.35));
                    col *= flickMul;
                }

                // Anti-whiteout exposure control + smooth Reinhard soft shoulder tone-mapping
                col = max(col, vec3(0.0));
                float expGain = clamp(uVisParams.x, 0.40, 1.85) * 0.98;
                col *= expGain;
                col = col / (vec3(1.0) + col * 0.85);
                col = clamp(col, 0.0, 1.0);
                col = pow(max(col, vec3(0.0001)), vec3(1.06));

                // === 6 BEAT-REACTIVE ANIMATED FRAMES (Native Resolution Crisp Perimeter) ===
                float frameMode = uFrameFx.x;
                if (frameMode > 0.5) {
                    vec2 edgeDist = min(vUv, 1.0 - vUv);
                    float minE = min(edgeDist.x, edgeDist.y);
                    float aspectF = uRes.x / max(uRes.y, 1.0);
                    vec2 edgeAspect = vec2(edgeDist.x * aspectF, edgeDist.y);
                    float borderD = min(edgeAspect.x, edgeAspect.y);
                    float perimAng = atan(vUv.y - 0.5, vUv.x - 0.5);

                    if (frameMode < 1.5) {
                        // 1: NEON PULSE FRAME
                        float outerLine = exp(-abs(borderD - 0.016) * 240.0);
                        float innerLine = exp(-abs(borderD - (0.036 + uAudio.x * 0.008)) * 210.0);
                        float glow = exp(-borderD * 34.0) * (0.28 + beat * 0.36);
                        vec3 fCol = fxHsv2Rgb(vec3(fract(uVisParams.w + perimAng * 0.159 + uTime * 0.08), 0.92, 1.0));
                        col += fCol * (outerLine * (0.95 + beat * 0.35) + innerLine * 0.65 + glow);
                    } else if (frameMode < 2.5) {
                        // 2: CYBER HUD CORNERS
                        vec2 corner = max(abs(vUv - 0.5) - vec2(0.36, 0.34), vec2(0.0));
                        float inCorner = step(0.001, corner.x) * step(0.001, corner.y);
                        float bracket = exp(-abs(borderD - 0.022) * 280.0) * inCorner;
                        float tickX = step(0.76, fract(vUv.x * 24.0 + uTime * 0.5)) * exp(-abs(edgeDist.y - 0.018) * 260.0);
                        float scanBar = exp(-abs(vUv.x - fract(uTime * 0.25)) * 28.0) * exp(-borderD * 65.0);
                        vec3 hudCol = mix(vec3(0.06, 0.94, 0.88), vec3(1.0, 0.78, 0.18), beat * 0.7);
                        col += hudCol * (bracket * (1.0 + beat * 0.4) + tickX * 0.45 + scanBar * 0.65);
                    } else if (frameMode < 3.5) {
                        // 3: EQ BORDER (Live 64-band spectrum wrapping top & bottom edges)
                        float eqSpec = texture2D(uAudioTex, vec2(abs(vUv.x * 2.0 - 1.0), 0.5)).r;
                        float barH = 0.014 + eqSpec * (0.065 + ovBeat * 0.025);
                        float segMask = step(0.18, fract(vUv.x * 48.0));
                        float inBar = smoothstep(barH + 0.004, barH - 0.004, edgeDist.y) * segMask;
                        vec3 eqCol = fxHsv2Rgb(vec3(fract(0.52 - eqSpec * 0.42 + uTime * 0.03), 0.92, 1.0));
                        col = mix(col, max(col, eqCol * 1.15), inBar * 0.88);
                        col += eqCol * exp(-abs(edgeDist.y - barH) * 180.0) * 0.45;
                    } else if (frameMode < 4.5) {
                        // 4: PLASMA RING
                        float wave = 0.024 + 0.010 * sin(perimAng * 8.0 + uTime * 3.4) + 0.006 * cos(perimAng * 14.0 - uTime * 2.5);
                        float ribbon = exp(-abs(borderD - wave) * 140.0);
                        float halo = exp(-borderD * 28.0) * 0.24;
                        vec3 pCol = fxHsv2Rgb(vec3(fract(perimAng * 0.318 + uTime * 0.14 + uAudio.y * 0.2), 0.95, 1.0));
                        col += pCol * (ribbon * (0.95 + beat * 0.35) + halo);
                    } else if (frameMode < 5.5) {
                        // 5: CRT BEZEL (Curved glass tube mask + corner specular sheen)
                        vec2 q = abs(vUv - 0.5) * 2.0;
                        float rSq = pow(q.x, 4.0) + pow(q.y, 4.0);
                        float bezelMask = smoothstep(0.96, 0.86, rSq);
                        float rimGlow = exp(-abs(rSq - 0.87) * 26.0) * (0.35 + uAudio.x * 0.25);
                        col = col * bezelMask + vec3(0.28, 0.52, 0.64) * rimGlow;
                    } else {
                        // 6: PRISM SHIMMER
                        float shBand = exp(-abs(borderD - 0.020) * 180.0) + exp(-borderD * 38.0) * 0.32;
                        float pHue = fract(vUv.x * 0.8 + vUv.y * 0.6 + uTime * 0.16 + uTilt3d.x * 0.45);
                        vec3 prCol = fxHsv2Rgb(vec3(pHue, 0.88, 1.0));
                        col += prCol * shBand * (0.85 + uAudio.z * 0.35 + beat * 0.25);
                    }
                    col = clamp(col, 0.0, 1.0);
                }

                gl_FragColor = vec4(col, 1.0);
            }
