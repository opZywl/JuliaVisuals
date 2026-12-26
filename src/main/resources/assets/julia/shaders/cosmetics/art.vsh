#version 120
varying vec3 vNormal;
varying vec3 vView;
varying vec3 vLocal;
varying vec4 vColor;
varying vec2 vUv;
void main() {
    vec4 eye = gl_ModelViewMatrix * gl_Vertex;
    vec3 upright = vec3(1.0, gl_ProjectionMatrix[1][1] < 0.0 ? -1.0 : 1.0, 1.0);
    vView = eye.xyz * upright;
    vLocal = gl_Vertex.xyz;
    vNormal = gl_NormalMatrix * gl_Normal * upright;
    vColor = gl_Color;
    vUv = gl_MultiTexCoord0.xy;
    gl_Position = gl_ProjectionMatrix * eye;
}
