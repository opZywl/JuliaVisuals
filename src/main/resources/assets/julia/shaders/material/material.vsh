#version 120
varying vec3 vNormal;
varying vec3 vView;
varying vec4 vColor;
varying float vGlint;
void main() {
    vec4 p = gl_ModelViewMatrix * gl_Vertex;
    vec3 upright = vec3(1.0, gl_ProjectionMatrix[1][1] < 0.0 ? -1.0 : 1.0, 1.0);
    vView = p.xyz * upright;
    vNormal = gl_NormalMatrix * gl_Normal * upright;
    vColor = gl_Color;
    vGlint = gl_MultiTexCoord0.s;
    gl_Position = gl_ProjectionMatrix * p;
}
