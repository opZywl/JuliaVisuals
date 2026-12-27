void breaking() {
    if (uState.y <= 0.001 || uState.z < 0.5) return;
    vec3 c = warm(uColA, 0.35);
    if (uState.z > 2.5) {
        vec3 fire = mix(vec3(1.0, 0.42, 0.10), vec3(1.0, 0.93, 0.72), uState.y);
        shine(fire, halo(edge, 0.12 + 0.55 * uState.y) * uState.y * 1.25);
        over(fire, uState.y * uState.y * 0.30 * inner);
        over(fire, stroke(edge, uLine.x * (1.0 + uState.y)) * uState.y);
        return;
    }
    float level;
    float at;
    if (uState.z > 1.5 && abs(nor.y) < 0.5) {
        level = uState.y * uSize.y;
        at = vAt.y;
    } else {
        level = uState.y * min(s.x, s.y) * 0.5;
        at = edge;
    }
    float wide = 0.035;
    over(c, smoothstep(level + 0.004, level - 0.004, at) * 0.30 * inner);
    float rim = (at - level) / wide;
    shine(c, exp(-rim * rim) * 0.75 * inner * smoothstep(0.0, 0.05, uState.y));
}

void main() {
    place();
    style();
    breaking();
    shine(warm(uColA, 0.5), uState.w * (halo(edge, 0.30) * 0.9 + 0.10 * inside * front));
    float grain = (hash2(gl_FragCoord.xy) - 0.5) / 255.0;
    gl_FragColor = vec4(ink.rgb + grain * step(0.002, ink.r + ink.g + ink.b), ink.a) * uLine.w;
}
