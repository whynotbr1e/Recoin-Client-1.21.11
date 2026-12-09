vec3 handFill(int baseMode, vec2 texCoord, vec2 resolution, float time, vec3 base, vec4 color1, vec4 color2) {
    vec4 data = vec4(resolution, time, float(baseMode));
    vec3 effect = mix(color1.rgb, color2.rgb, 0.5 + 0.5 * sin((texCoord.x + texCoord.y + time * 0.25) * 6.28318));
    if (baseMode == 1) {
        effect = mix(color1.rgb, color2.rgb, texCoord.y + sin(time + texCoord.x * 8.0) * 0.15);
    } else if (baseMode == 2) {
        effect = rainbow(texCoord.x * 0.7 + texCoord.y * 0.35 + time * 0.08);
    } else if (baseMode == 3) {
        float n = noise(texCoord * data.xy * 0.012 + vec2(time * 0.35, -time * 0.2));
        effect = mix(base, color1.rgb, smoothstep(0.25, 1.0, n) * 0.95);
    } else if (baseMode == 4) {
        float stripes = step(0.5, fract((texCoord.x + texCoord.y * 0.75 + time * 0.15) * 18.0));
        effect = mix(color1.rgb, color2.rgb, stripes);
    } else if (baseMode == 5) {
        float flakes = step(0.985, noise(texCoord * data.xy * 0.25 + time));
        effect = mix(base * 0.72 + color1.rgb * 0.25, color1.rgb, flakes);
    } else if (baseMode == 7) {
        vec2 drift = vec2(time * 0.18, -time * 0.12);
        float coarse = noise(texCoord * data.xy * 0.022 + drift);
        float detail = noise(texCoord * data.xy * 0.048 - drift * 0.7);
        float camo = smoothstep(0.34, 0.68, coarse * 0.72 + detail * 0.28);
        effect = mix(vec3(0.12, 0.26, 0.12), vec3(0.34, 0.42, 0.22), camo);
    } else if (baseMode == 10) {
        float warp = noise(texCoord * vec2(8.0, 6.0) + vec2(time * 0.16, -time * 0.11));
        float bands = 0.5 + 0.5 * sin((texCoord.x - texCoord.y) * 14.0 + warp * 5.5 + time * 0.85);
        effect = mix(color1.rgb, color2.rgb, smoothstep(0.16, 0.84, bands));
        effect *= 0.82 + 0.28 * noise(texCoord * data.xy * 0.018 - time * 0.07);
    } else if (baseMode == 12) {
        vec2 p = (texCoord - 0.5) * vec2(data.x / max(data.y, 1.0), 1.0) * 2.5;
        float t = time * 0.4;
        vec2 q = vec2(noise(p + vec2(0.0, 0.0) + t * 0.3), noise(p + vec2(1.0, 1.0) - t * 0.25));
        vec2 r = vec2(noise(p + q * 1.5 + vec2(1.7, 1.2) + t * 0.2), noise(p + q * 1.5 + vec2(8.3, 2.8) - t * 0.3));
        float f = noise(p + r + t * 0.15);
        vec3 col1 = color1.rgb * 1.25;
        vec3 col2 = color2.rgb * 0.85;
        vec3 col = mix(col1, col2, clamp(f * 1.4, 0.0, 1.0));
        col = mix(col, color1.rgb * 1.4, clamp(length(q) * 0.7, 0.0, 1.0));
        effect = clamp((f * f * 0.8 + 0.6 * f + 0.3) * col, 0.0, 1.0);
    } else if (baseMode == 17) {
        vec2 position = texCoord + vec2(sin(time * 0.17), cos(time * 0.13)) * 0.06;
        float p = 0.0;
        p += sin(position.x * cos(time / 15.0) * 80.0) + cos(position.y * cos(time / 15.0) * 10.0);
        p += sin(position.y * sin(time / 10.0) * 40.0) + cos(position.x * sin(time / 25.0) * 40.0);
        p += sin(position.x * sin(time / 5.0) * 10.0) + sin(position.y * sin(time / 35.0) * 80.0);
        p *= sin(time / 10.0) * 0.5;
        vec3 plasma = vec3(p, p * 0.5, sin(p + time / 3.0) * 0.75);
        effect = clamp(plasma + color1.rgb * 0.6, 0.0, 1.0);
    } else if (baseMode == 18) {
        vec2 p = (texCoord - 0.5) * vec2(data.x / max(data.y, 1.0), 1.0) * 0.82;
        p *= 2.5;
        float d = dot(p, p);
        float accum = 0.0;
        float scale = 16.0;
        mat2 rotate = mat2(cos(15.0 + sin(d * 0.1 + time * 0.1) * 2.0),
                           -sin(15.0 + sin(d * 0.1 + time * 0.1) * 2.0),
                           sin(15.0 + sin(d * 0.1 + time * 0.1) * 2.0),
                           cos(15.0 + sin(d * 0.1 + time * 0.1) * 2.0));
        vec2 n = vec2(0.0);
        for (int i = 0; i < 6; i++) {
            p = rotate * p * 1.05;
            n = rotate * n;
            vec2 q = p * scale + vec2(time * 2.5 + sin(time + float(i)) * 0.0018
                   + 3.0 * float(i) - 1.25 * n);
            accum += dot(cos(q) / scale, vec2(0.15));
            n -= sin(q);
            scale *= 1.5;
        }
        vec3 plasma = vec3(2.5, 1.9, 3.5) * (accum + 0.182) + 9.0 * accum + accum;
        effect = clamp(plasma * color1.rgb, 0.0, 1.0);
    } else if (baseMode == 20) {
        vec2 aspectScale = vec2(data.x / max(data.y, 1.0), 1.0);
        vec2 p = (texCoord - vec2(0.62, 0.22)) * aspectScale * 3.4;
        float radius = length(p);
        float angle = atan(p.y, p.x) + time * 0.12;
        float arms = sin(angle * 2.0 - log(radius + 0.05) * 5.5 + time * 0.45);
        float dust = handAuraFbm3(p * 2.1 + vec2(time * 0.05, -time * 0.04));
        float spiral = smoothstep(0.1, 1.0, arms + (dust - 0.5) * 0.8) * exp(-radius * 0.5);
        vec3 col = mix(color2.rgb * 0.16, color2.rgb * 0.7, dust * 0.7);
        col += color1.rgb * spiral * (0.65 + dust * 0.9);
        col += mix(color1.rgb, vec3(1.0, 0.94, 0.86), 0.6) * exp(-radius * 3.6) * 0.5;
        effect = clamp(col, 0.0, 1.0);
    } else if (baseMode == 21) {
        vec2 p = texCoord * vec2(data.x / max(data.y, 1.0), 1.0) * 9.0;
        vec2 warp = vec2(handAuraFbm3(p * 0.4 + vec2(time * 0.1, 0.0)), handAuraFbm3(p * 0.4 + vec2(5.2, -time * 0.12)));
        vec3 cells = handCells(p + vec2(0.0, -time * 0.35) + (warp - 0.5) * 1.6, time * 0.6);
        float crack = 1.0 - smoothstep(0.0, 0.12, cells.y);
        float heat = handAuraFbm3(p * 0.7 + vec2(time * 0.2, -time * 0.45));
        float pulse = 0.75 + 0.25 * sin(time * 2.2 + heat * 6.0 + cells.z * 6.2831853);
        vec3 crust = mix(vec3(0.05, 0.02, 0.02), color2.rgb * 0.32, smoothstep(0.15, 0.8, cells.x));
        vec3 molten = mix(color2.rgb, color1.rgb, heat);
        molten = mix(molten, vec3(1.0, 0.93, 0.62), crack * crack * 0.6);
        float flow = clamp(crack * pulse + smoothstep(0.55, 0.9, heat) * 0.35, 0.0, 1.0);
        effect = clamp(mix(crust, molten * (1.1 + pulse * 0.5), flow), 0.0, 1.0);
    } else if (baseMode == 23) {
        vec2 p = texCoord * vec2(data.x / max(data.y, 1.0), 1.0) * 6.0;
        float flow = time * 0.9;
        vec2 warp = vec2(handAuraNoise21(p * 1.3 + flow * 0.35), handAuraNoise21(p * 1.3 - flow * 0.27 + 7.3)) - 0.5;
        float boltA = handRidge(p * vec2(1.0, 2.2) + warp * 0.9 + vec2(flow * 0.22, flow * 0.5));
        float boltB = handRidge(p * vec2(3.1, 1.9) - warp * 1.2 - vec2(flow * 0.38, flow * 0.14));
        float arcs = pow(boltA, 14.0) + pow(boltB, 18.0) * 0.75;
        float storm = handAuraFbm3(p * 0.8 + vec2(time * 0.3, -time * 0.2));
        float pulse = 0.08 + 0.08 * sin(time * 1.6);
        vec3 col = mix(color2.rgb * 0.2, color2.rgb * 0.55, storm);
        col += color1.rgb * arcs * 1.9 + vec3(0.9, 0.95, 1.0) * pow(arcs, 2.0) * 0.7;
        col += color1.rgb * pulse;
        effect = clamp(col, 0.0, 1.0);
    } else if (baseMode == 25) {
        vec2 grid = texCoord * data.xy / vec2(7.0, 9.0);
        vec2 cell = floor(grid);
        float columnSeed = handAuraHash21(vec2(cell.x, 7.7));
        float headY = 1.0 - fract(time * (0.18 + columnSeed * 0.32) + columnSeed * 3.1);
        float trailDistance = fract(texCoord.y - headY);
        float trail = exp(-trailDistance * 3.2);
        float head = smoothstep(0.035, 0.0, trailDistance);
        vec2 local = fract(grid);
        float glyph = step(0.4, handAuraHash21(floor(local * vec2(3.0, 5.0)) + cell * 7.13 + floor(time * 6.0 + columnSeed * 9.0)));
        glyph *= step(0.12, local.x) * step(local.x, 0.88) * step(0.08, local.y) * step(local.y, 0.92);
        vec3 col = color2.rgb * 0.12;
        col += color1.rgb * glyph * trail * 1.3;
        col += mix(color1.rgb, vec3(1.0), 0.7) * glyph * head * 1.5;
        effect = clamp(col, 0.0, 1.0);
    }

    return effect;
}
