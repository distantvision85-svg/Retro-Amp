            attribute vec2 aPos;
            attribute float aSize;
            attribute vec3 aMeta; // x=hue, y=alpha, z=twinkle
            varying vec3 vMeta;
            void main() {
                vMeta = aMeta;
                gl_Position = vec4(aPos, 0.0, 1.0);
                gl_PointSize = aSize;
            }
