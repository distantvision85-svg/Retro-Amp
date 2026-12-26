            precision mediump float;
            varying vec3 vMeta; // x=hue, y=alpha, z=twinkle
            uniform float uColorMode;
            uniform float uBeatHue;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat

            vec3 hsv2rgbPt(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            void main() {
                vec2 d = gl_PointCoord - vec2(0.5);
                float r = length(d) * 2.0;
                if (r > 1.0) discard;

                // Soft glowing plasma orb + hot core + subtle treble star-cross sparkle
                float aura = pow(1.0 - r, 2.1);
                float core = exp(-r * r * 9.5);
                float crossSpark = (exp(-abs(d.x) * 18.0) + exp(-abs(d.y) * 18.0)) * (1.0 - r) * 0.25 * uAudio.z;
                float intensity = (aura * 0.65 + core * 0.95 + crossSpark) * vMeta.z;

                vec3 col;
                if (uColorMode < 0.5) {
                    col = hsv2rgbPt(vec3(fract(vMeta.x + uBeatHue * 0.45), 0.78, 1.0));
                } else if (uColorMode < 1.5) {
                    col = hsv2rgbPt(vec3(fract(vMeta.x + uBeatHue * 1.35 + uAudio.w * 0.14), 0.85, 1.0));
                } else if (uColorMode < 2.5) {
                    col = mix(vec3(0.08, 0.92, 1.0), vec3(1.0, 0.18, 0.82), fract(vMeta.x * 2.0));
                } else if (uColorMode < 3.5) {
                    col = mix(vec3(1.0, 0.32, 0.04), vec3(1.0, 0.92, 0.35), fract(vMeta.x * 2.0));
                } else if (uColorMode < 4.5) {
                    col = mix(vec3(0.05, 0.92, 0.36), vec3(0.62, 1.0, 0.80), fract(vMeta.x * 2.0));
                } else if (uColorMode < 5.5) {
                    col = mix(vec3(0.10, 0.92, 0.84), vec3(1.0, 0.35, 0.74), fract(vMeta.x * 2.0));
                } else if (uColorMode < 6.5) {
                    col = mix(vec3(0.12, 0.54, 1.0), vec3(0.82, 0.97, 1.0), fract(vMeta.x * 2.0));
                } else if (uColorMode < 7.5) {
                    col = mix(vec3(0.95, 0.48, 0.04), vec3(1.0, 0.88, 0.45), fract(vMeta.x * 2.0));
                } else if (uColorMode < 8.5) {
                    col = mix(vec3(0.95, 0.14, 0.50), vec3(1.0, 0.94, 0.28), fract(vMeta.x * 2.0));
                } else {
                    col = vec3(0.88, 0.91, 0.96);
                }

                // Subtle bright center highlight (clamped to prevent additive whiteout)
                col = mix(col, vec3(1.0), core * 0.32);
                vec3 pOut = clamp(col * clamp(intensity, 0.0, 0.92), 0.0, 0.85);
                gl_FragColor = vec4(pOut, clamp(vMeta.y * (1.0 - r * r) * 0.82, 0.0, 1.0));
            }
