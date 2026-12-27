#version 120
uniform vec3 uOrigin;
varying vec3 vAt;
varying vec3 vNormal;
varying vec3 vShare;

void main() {
    vAt = gl_Vertex.xyz - uOrigin;
    vNormal = gl_Normal;
    vShare = vec3(gl_MultiTexCoord0.xy, gl_Color.r);
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
