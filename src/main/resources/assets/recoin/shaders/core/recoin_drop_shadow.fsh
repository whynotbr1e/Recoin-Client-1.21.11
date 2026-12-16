#version 150

in vec2 vLocalPx;
in vec2 vSize;
in vec2 vSourceSize;
in vec2 vShadowParams;
in vec4 vRadii;
in vec4 vColor;
in vec4 vExtra;
out vec4 fragColor;

float erfApprox(float x) {
    float t = 1.0 / (1.0 + 0.3275911 * abs(x));
    float y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x);
    return sign(x) * y;
}

float cornerRadius(vec2 p, vec4 radii) {
    float right = step(0.0, p.x);
    float bottom = step(0.0, p.y);
    float top = mix(radii.x, radii.y, right);
    float bottomRadius = mix(radii.w, radii.z, right);
    return mix(top, bottomRadius, bottom);
}

float sdRoundBox(vec2 p, vec2 halfSize, vec4 radii) {
    vec4 safeRadii = max(radii, vec4(0.0));
    float minHalf = min(halfSize.x, halfSize.y);
    float minR = min(min(safeRadii.x, safeRadii.y), min(safeRadii.z, safeRadii.w));
    if (minR >= minHalf - 0.5) {
        vec2 offset = max(halfSize - vec2(minHalf), vec2(0.0));
        return length(max(abs(p) - offset, vec2(0.0))) - minHalf;
    }
    vec4 clampedRadii = min(safeRadii, vec4(minHalf));
    float radius = cornerRadius(p, clampedRadii);
    vec2 inset = max(halfSize - vec2(radius), vec2(0.0));
    vec2 q = abs(p) - inset;
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    vec2 resolvedInner = vec2(
        vSourceSize.x > 0.0 ? vSourceSize.x : vSize.x,
        vSourceSize.y > 0.0 ? vSourceSize.y : vSize.y
    );
    vec2 innerHalf = max(resolvedInner * 0.5, vec2(0.0));
    vec2 pad = 0.5 * (vSize - resolvedInner);
    vec2 center = pad + innerHalf;
    vec2 local = vLocalPx - center;

    if (vExtra.x > 2.5) {
        // Composite Dimasik Ocean's nested rounded rectangles in one pass.
        // Each layer increases both its half-size and radius by one design pixel.
        float pixel = max(vShadowParams.y, 0.0001);
        float layers = vShadowParams.x / pixel;
        float radius = 2.0 * cornerRadius(local, vRadii);
        vec2 q = (abs(local) - innerHalf + radius) / pixel + 1.0;
        float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius / pixel;
        if (d <= 0.5) {
            float inside = vExtra.y * vColor.a;
            if (inside <= 0.001) discard;
            fragColor = vec4(vColor.rgb * inside, inside);
            return;
        }
        float remaining = 1.0;
        for (int i = int(min(layers, vExtra.z)); i > 0; --i) {
            float distanceToLayer = d - float(i);
            if (distanceToLayer >= 1.0) break;
            float falloff = 1.0 - float(i) / layers;
            float opacity = floor(175.0 * 0.12 * falloff * falloff) / 255.0;
            remaining *= 1.0 - opacity * (1.0 - smoothstep(-0.5, 1.0, distanceToLayer));
        }
        float alpha = (1.0 - remaining) * vColor.a;
        if (alpha <= 0.001) discard;
        fragColor = vec4(vColor.rgb * alpha, alpha);
        return;
    }
    if (vExtra.x > 1.5) {
        float s = max(vShadowParams.x, 1e-3) * 1.41421356;
        float d = sdRoundBox(local, innerHalf, max(vRadii, vec4(0.0)));
        float roundAlpha = vColor.a * 0.5 * (1.0 - erfApprox(d / s));
        if (roundAlpha <= 0.001) discard;
        fragColor = vec4(vColor.rgb * roundAlpha, roundAlpha);
        return;
    }
    if (vExtra.x > 0.5) {
        float s = max(vShadowParams.x, 1e-3) * 1.41421356;
        float ax = 0.5 * (erfApprox((local.x + innerHalf.x) / s) - erfApprox((local.x - innerHalf.x) / s));
        float ay = 0.5 * (erfApprox((local.y + innerHalf.y) / s) - erfApprox((local.y - innerHalf.y) / s));
        float t = clamp((local.x + innerHalf.x) / max(resolvedInner.x, 1e-3), 0.0, 1.0);
        float glowAlpha = vColor.a * ax * ay * mix(vExtra.y, vExtra.z, t);
        if (glowAlpha <= 0.001) discard;
        fragColor = vec4(vColor.rgb * glowAlpha, glowAlpha);
        return;
    }

    float distInner = sdRoundBox(local, innerHalf, max(vRadii, vec4(0.0)));
    float aaInner = max(fwidth(distInner), 1e-4);
    float innerMask = clamp((distInner + aaInner) / aaInner, 0.0, 1.0);
    if (innerMask <= 0.0) discard;

    float blur = max(vShadowParams.x, 1e-3);
    float spread = max(vShadowParams.y, 0.0);
    float distFromSpread = max(distInner - spread, 0.0);
    float norm = distFromSpread / blur;
    float gaussian = exp(-0.5 * norm * norm);

    float limit = blur * 3.0;
    float outerMask = 1.0;
    if (limit > 0.0) {
        float aaOuter = max(fwidth(distFromSpread), 1e-4);
        outerMask = 1.0 - smoothstep(limit - aaOuter, limit + aaOuter, distFromSpread);
    }

    float alpha = vColor.a * gaussian * innerMask * outerMask;
    if (alpha <= 0.001) discard;
    fragColor = vec4(vColor.rgb * alpha, alpha);
}
