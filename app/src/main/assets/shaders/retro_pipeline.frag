precision highp float;
// Fragment shaders default to 16-bit integers on some phones.
precision highp int;

in vec2 vImageUv;
out vec4 fragColor;

// For the live camera ShaderLoader puts the sampler of the camera here instead; see there why this is not an #ifdef.
uniform sampler2D uInputTexture;

uniform mat4 uTexMatrix;
uniform float uImageAspect;

// Colours worked on by hand: a table with every colour of the look already in it. 0 steps = not used.
uniform highp sampler3D uGradeCube;
uniform float uGradeCubeSize;

// Contrast of shapes: a small, very soft brightness map of the picture to compare with.
uniform highp sampler2D uSoftMap;
uniform float uClarity;

// Help lines for the photographer, only ever on the screen: 1 = zebra, 2 = peaking, 4 = false colour.
uniform int uAssist;
uniform float uZebraLevel;
uniform vec3 uAssistColor;

// Geometry (Stage 1)
uniform float uDistortionK1;

// Optics (Stage 2)
uniform float uSoftness;
uniform float uChromaticAberration;
uniform float uBloomIntensity;
uniform float uBloomThreshold;
uniform float uBloomRadius;
uniform float uHalationIntensity;
uniform float uFlare;
uniform vec3 uHalationColor;
uniform float uVignetteStrength;
uniform float uVignetteRadius;

// Color grade, tone & in-camera sharpening (Stages 3 & 4)
uniform float uSharpen;
uniform float uTemp;
uniform float uTint;
uniform float uContrast;
uniform float uSaturation;
uniform float uHighlightRolloff;
uniform float uShadowLift;
uniform float uBlackLift;
uniform vec3 uHighlightTint;
uniform vec3 uShadowTint;
uniform float uTintStrength;

// Film grain & sensor noise (Stage 4b)
uniform float uGrainAmount;
uniform float uGrainChroma;
uniform float uGrainSize;
uniform float uGrainRoughness;

// Overlay (Stage 5)
uniform float uLightLeakIntensity;
uniform float uLightLeakSeed;
uniform float uDateStampIntensity;
uniform vec3 uDateStampColor;
uniform ivec3 uDateParts; // two-digit year, month, day: small enough for any integer size

// Video-ready frame context uniforms (bound by EffectUniforms; used by grain/time-based stages in M4+)
uniform float uTimeSec;
uniform int uFrameIndex;
uniform float uGrainSeed;
uniform int uQualityLevel; // -1 = preview_low (auto-downgraded), 0 = preview, 1 = video, 2 = photo

vec2 mapImageUvToSource(vec2 imgUv) {
    return (uTexMatrix * vec4(imgUv, 0.0, 1.0)).xy;
}

vec2 shortSideStepToUv(float radiusShortSide) {
    float aspect = max(uImageAspect, 0.01);
    return (aspect >= 1.0)
        ? vec2(radiusShortSide / aspect, radiusShortSide)
        : vec2(radiusShortSide, radiusShortSide * aspect);
}

vec2 applyLensDistortion(vec2 imgUv) {
    float k1 = clamp(uDistortionK1, -0.5, 0.5);
    if (abs(k1) <= 0.0001) {
        return imgUv;
    }
    float aspect = max(uImageAspect, 0.01);
    vec2 aspectScale = (aspect >= 1.0)
        ? vec2(aspect, 1.0)
        : vec2(1.0, 1.0 / aspect);
    vec2 centered = imgUv - vec2(0.5);
    vec2 metric = centered * aspectScale;
    float maxR2 = dot(vec2(0.5) * aspectScale, vec2(0.5) * aspectScale);
    float normR2 = dot(metric, metric) / max(maxR2, 0.0001);

    float factor = (k1 < 0.0)
        ? ((1.0 + (-k1) * 0.65 * normR2) / (1.0 + (-k1) * 0.65))
        : (1.0 - k1 * 0.45 * normR2);
    return clamp(vec2(0.5) + centered * factor, 0.0, 1.0);
}

vec4 sampleWithSoftness(vec2 imgUv) {
    vec4 center = texture(uInputTexture, mapImageUvToSource(imgUv));
    if (uSoftness <= 0.0001) {
        return center;
    }
    float s = clamp(uSoftness, 0.0, 1.0);
    vec2 stepUv = shortSideStepToUv(s * 0.0045);

    vec3 blurred;
    if (uQualityLevel >= 2) {
        // Photo quality tier: 9-tap two-ring Gaussian kernel (weights sum to 1.0)
        vec2 innerStep = stepUv * 0.65;
        vec2 outerStep = stepUv * 1.15;
        vec3 axial =
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(innerStep.x, 0.0))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - vec2(innerStep.x, 0.0))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(0.0, innerStep.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - vec2(0.0, innerStep.y))).rgb;
        vec3 diag =
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(outerStep.x, outerStep.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-outerStep.x, outerStep.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(outerStep.x, -outerStep.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-outerStep.x, -outerStep.y))).rgb;
        blurred = center.rgb * 0.24 + axial * 0.12 + diag * 0.07;
    } else if (uQualityLevel >= 0) {
        // Preview / video quality tier: fast 5-tap diagonal Gaussian kernel (weights sum to 1.0)
        vec3 diag =
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(stepUv.x, stepUv.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-stepUv.x, stepUv.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(stepUv.x, -stepUv.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-stepUv.x, -stepUv.y))).rgb;
        blurred = center.rgb * 0.36 + diag * 0.16;
    } else {
        // Auto-downgraded preview tier (PREVIEW_LOW): 3-tap opposing diagonal blur (weights sum to 1.0)
        vec3 diagPair =
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(stepUv.x, stepUv.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - vec2(stepUv.x, stepUv.y))).rgb;
        blurred = center.rgb * 0.50 + diagPair * 0.25;
    }
    return vec4(mix(center.rgb, blurred, s * 0.78), center.a);
}

vec2 computeChromaticAberrationOffset(vec2 imgUv) {
    float amount = clamp(uChromaticAberration, 0.0, 1.0);
    if (amount <= 0.0001) {
        return vec2(0.0);
    }
    vec2 centered = imgUv - vec2(0.5);
    float r2 = dot(centered, centered);
    float maxShift = amount * 0.008;
    vec2 aspectScale = shortSideStepToUv(1.0);
    return centered * (0.4 + 1.6 * r2) * maxShift * aspectScale * 2.0;
}

vec3 applyChromaticAberration(vec3 baseColor, vec2 imgUv) {
    if (uChromaticAberration <= 0.0001) {
        return baseColor;
    }
    vec2 offset = computeChromaticAberrationOffset(imgUv);
    float r = texture(uInputTexture, mapImageUvToSource(clamp(imgUv + offset, 0.0, 1.0))).r;
    float b = texture(uInputTexture, mapImageUvToSource(clamp(imgUv - offset, 0.0, 1.0))).b;
    return vec3(r, baseColor.g, b);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 extractHighlight(vec3 c, float threshold) {
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float knee = 0.12;
    float weight = smoothstep(threshold - knee, threshold + knee, luma);
    float excess = max(luma - threshold * 0.85, 0.0);
    return c * (weight * excess);
}

vec3 sampleHighlightRing(vec2 imgUv, vec2 stepUv, float threshold) {
    vec2 diag = stepUv * 0.70710678;
    vec3 sum =
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(stepUv.x, 0.0))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv - vec2(stepUv.x, 0.0))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(0.0, stepUv.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv - vec2(0.0, stepUv.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(diag.x, diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-diag.x, diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(diag.x, -diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-diag.x, -diag.y))).rgb, threshold);
    return sum * 0.125;
}

vec3 sampleHighlightRingFast(vec2 imgUv, vec2 stepUv, float threshold) {
    vec2 diag = stepUv * 0.70710678;
    vec3 sum =
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(diag.x, diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-diag.x, diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(diag.x, -diag.y))).rgb, threshold) +
        extractHighlight(texture(uInputTexture, mapImageUvToSource(imgUv + vec2(-diag.x, -diag.y))).rgb, threshold);
    return sum * 0.25;
}

// Photo quality tier: golden-angle disc with a soft falloff. The per-pixel rotation keeps small lamps
// from showing up as separate copies, which a fixed ring of samples does at full photo resolution.
vec3 sampleHighlightDisc(vec2 imgUv, vec2 radiusUv, float threshold, int taps) {
    float rotation = hash12(gl_FragCoord.xy) * 6.2831853;
    vec3 sum = vec3(0.0);
    float weightSum = 0.0;
    for (int i = 0; i < taps; i++) {
        float t = (float(i) + 0.5) / float(taps);
        float angle = rotation + float(i) * 2.3999632;
        float weight = exp(-2.0 * t);
        vec2 tapUv = imgUv + vec2(cos(angle), sin(angle)) * radiusUv * sqrt(t);
        sum += extractHighlight(texture(uInputTexture, mapImageUvToSource(tapUv)).rgb, threshold) * weight;
        weightSum += weight;
    }
    return sum / weightSum;
}

vec3 applyBloomAndHalation(vec3 baseColor, vec2 imgUv) {
    float bloomAmt = clamp(uBloomIntensity, 0.0, 1.0);
    float halationAmt = clamp(uHalationIntensity, 0.0, 1.0);
    if (bloomAmt <= 0.0001 && halationAmt <= 0.0001) {
        return baseColor;
    }

    float threshold = clamp(uBloomThreshold, 0.1, 0.99);
    float effRadius = max(uBloomRadius, 0.006);
    vec2 stepUv = shortSideStepToUv(effRadius);

    vec3 glow;
    if (uQualityLevel >= 2) {
        // Photo quality tier: 48-tap disc glow
        glow = sampleHighlightDisc(imgUv, stepUv * 1.6, threshold, 48);
    } else if (uQualityLevel >= 0) {
        // Preview / video quality tier: fast 8-tap single-ring highlight glow
        glow = sampleHighlightRing(imgUv, stepUv, threshold);
    } else {
        // Auto-downgraded preview tier (PREVIEW_LOW): 4-tap diagonal highlight ring
        glow = sampleHighlightRingFast(imgUv, stepUv, threshold);
    }

    vec3 bloomAdd = glow * bloomAmt * 1.15;
    float glowLuma = dot(glow, vec3(0.2126, 0.7152, 0.0722));
    vec3 halationAdd = uHalationColor * glowLuma * halationAmt * 1.35;
    vec3 combinedGlow = bloomAdd + halationAdd;
    return clamp(baseColor + combinedGlow * (1.0 - baseColor * 0.35), 0.0, 1.0);
}

// Screen-space lens ghosts: strong highlights reflect through the optical center (0.5, 0.5).
// Only light sources above the flare threshold contribute, so ordinary scenes stay untouched.
vec3 applyLensFlare(vec3 baseColor, vec2 imgUv) {
    float amount = clamp(uFlare, 0.0, 1.0);
    if (amount <= 0.0001) {
        return baseColor;
    }
    float threshold = clamp(max(uBloomThreshold, 0.80) + 0.06, 0.1, 0.95);
    vec2 toCenter = vec2(0.5) - imgUv;
    vec2 nearUv = clamp(vec2(0.5) + toCenter * 1.0, 0.0, 1.0);
    vec2 farUv = clamp(vec2(0.5) + toCenter * 2.2, 0.0, 1.0);
    vec2 nearStep = shortSideStepToUv(0.012);
    vec2 farStep = shortSideStepToUv(0.022);

    // Fade ghosts toward the edge of the lookup so clamped borders never smear into streaks.
    vec2 farRaw = abs(toCenter * 2.2);
    float farFade = 1.0 - smoothstep(0.38, 0.5, max(farRaw.x, farRaw.y));

    vec3 nearGhost;
    vec3 farGhost = vec3(0.0);
    if (uQualityLevel >= 2) {
        nearGhost = sampleHighlightDisc(nearUv, nearStep * 1.6, threshold, 24);
        farGhost = sampleHighlightDisc(farUv, farStep * 1.6, threshold, 24);
    } else if (uQualityLevel >= 0) {
        nearGhost = sampleHighlightRingFast(nearUv, nearStep, threshold);
        farGhost = sampleHighlightRingFast(farUv, farStep, threshold);
    } else {
        // Auto-downgraded preview tier (PREVIEW_LOW): keep only the dominant ghost
        nearGhost = sampleHighlightRingFast(nearUv, nearStep, threshold);
    }

    vec3 flareAdd = nearGhost * vec3(1.0, 0.82, 0.58) + farGhost * vec3(0.55, 0.78, 1.0) * (0.7 * farFade);
    return clamp(baseColor + flareAdd * amount * 1.6 * (1.0 - baseColor * 0.5), 0.0, 1.0);
}

float computeVignetteFactor(vec2 imgUv) {
    if (uVignetteStrength <= 0.0001) {
        return 1.0;
    }
    float aspect = max(uImageAspect, 0.01);
    vec2 aspectScale = (aspect >= 1.0)
        ? vec2(aspect, 1.0)
        : vec2(1.0, 1.0 / aspect);
    vec2 centered = (imgUv - vec2(0.5)) * aspectScale;
    float cornerDist = length(vec2(0.5) * aspectScale);
    float normDist = length(centered) / max(cornerDist, 0.0001);

    float inner = clamp(uVignetteRadius * 0.55, 0.05, 0.95);
    float outer = max(inner + 0.35, uVignetteRadius);
    float falloff = smoothstep(inner, outer, normDist);
    return 1.0 - clamp(uVignetteStrength, 0.0, 1.0) * falloff * 0.85;
}

// In-camera sharpening: short-side-relative luma high-pass with coring (ignores faint sensor
// noise) and a halo limit. Returns the signed detail to add after the tone curve.
float computeSharpenDetail(vec2 imgUv) {
    float amount = clamp(uSharpen, 0.0, 1.0);
    if (amount <= 0.0001) {
        return 0.0;
    }
    const vec3 lumaWeights = vec3(0.2126, 0.7152, 0.0722);
    vec2 stepUv = shortSideStepToUv(0.0012);
    vec3 center = texture(uInputTexture, mapImageUvToSource(imgUv)).rgb;
    vec3 around;
    if (uQualityLevel >= 0) {
        around = 0.25 * (
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(stepUv.x, 0.0))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - vec2(stepUv.x, 0.0))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv + vec2(0.0, stepUv.y))).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - vec2(0.0, stepUv.y))).rgb);
    } else {
        // Auto-downgraded preview tier (PREVIEW_LOW): opposing diagonal pair
        around = 0.5 * (
            texture(uInputTexture, mapImageUvToSource(imgUv + stepUv * 0.70710678)).rgb +
            texture(uInputTexture, mapImageUvToSource(imgUv - stepUv * 0.70710678)).rgb);
    }
    float detail = dot(center - around, lumaWeights);
    float coring = smoothstep(0.004, 0.020, abs(detail));
    return clamp(detail * coring * amount * 1.6, -0.12, 0.12);
}

// Contrast around mid-gray. Above 1.0 the highlights bend into a soft shoulder that still ends at pure
// white, so bright clouds and skin keep their gradation instead of being clipped.
vec3 applyContrast(vec3 c) {
    const float knee = 0.25;
    vec3 x = (c - 0.5) * uContrast;
    float peak = 0.5 * uContrast;
    if (peak > 0.5) {
        float slope = (peak - knee) / (0.5 - knee);
        vec3 t = clamp((x - knee) / (peak - knee), 0.0, 1.0);
        vec3 shoulder = knee + (0.5 - knee) * slope * t / (1.0 + (slope - 1.0) * t);
        x = mix(x, shoulder, step(knee, x));
    }
    return clamp(x + 0.5, 0.0, 1.0);
}

vec3 applyColorGrade(vec3 c) {
    // 1. White balance gain
    vec3 wbGain = max(vec3(
        1.0 + uTemp * 0.25 + uTint * 0.10,
        1.0 - uTint * 0.15,
        1.0 - uTemp * 0.25 + uTint * 0.10
    ), vec3(0.1));
    c = clamp(c * wbGain, 0.0, 1.0);

    // 2. Shadow lift
    vec3 inv = 1.0 - c;
    c = clamp(c + uShadowLift * inv * inv, 0.0, 1.0);

    // 3. Smooth highlight rolloff above 0.5
    vec3 over = max(c - 0.5, 0.0);
    c = clamp(c - uHighlightRolloff * 0.18 * over * over * 4.0, 0.0, 1.0);

    // 4. Contrast around mid-gray 0.5 with a soft highlight shoulder
    c = applyContrast(c);

    // 5. Saturation (Rec.709 luma)
    float satLuma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = clamp(mix(vec3(satLuma), c, uSaturation), 0.0, 1.0);

    // 6. Film split-tone tint
    if (uTintStrength > 0.0001) {
        float toneLuma = dot(c, vec3(0.2126, 0.7152, 0.0722));
        vec3 targetTint = mix(uShadowTint, uHighlightTint, toneLuma);
        c = clamp(mix(c, targetTint, uTintStrength), 0.0, 1.0);
    }

    // 7. Film black lift / fade
    c = clamp(c * (1.0 - uBlackLift) + uBlackLift, 0.0, 1.0);
    return c;
}

// The table covers the whole colour path of applyColorGrade. The tiny noise hides the steps that a strong
// change of brightness would otherwise show in a clear sky.
vec3 applyGradeCube(vec3 c) {
    vec3 place = clamp(c, 0.0, 1.0) * ((uGradeCubeSize - 1.0) / uGradeCubeSize) + 0.5 / uGradeCubeSize;
    float noise = hash12(gl_FragCoord.xy + 17.0) - 0.5;
    return clamp(texture(uGradeCube, place).rgb + noise / 255.0, 0.0, 1.0);
}

// Makes shapes stand out from their surroundings, or melts them together below zero. Middle tones take
// the most of it, and a limit keeps bright edges from getting a halo.
vec3 applyClarity(vec3 c, vec2 imgUv) {
    if (abs(uClarity) <= 0.0001) {
        return c;
    }
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float detail = luma - texture(uSoftMap, imgUv).r;
    detail = detail / (1.0 + 2.5 * abs(detail));
    float centered = 2.0 * luma - 1.0;
    float change = uClarity * 0.85 * detail * (1.0 - centered * centered * centered * centered);
    vec3 scaled = c * (max(luma + change, 0.0) / max(luma, 0.02));
    return clamp(mix(c + change, scaled, 0.6), 0.0, 1.0);
}

float valueNoise(vec2 coord, float seedOffset) {
    vec2 i = floor(coord);
    vec2 f = fract(coord);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i + vec2(seedOffset, seedOffset * 0.37));
    float b = hash12(i + vec2(1.0 + seedOffset, seedOffset * 0.37));
    float c = hash12(i + vec2(seedOffset, 1.0 + seedOffset * 0.37));
    float d = hash12(i + vec2(1.0 + seedOffset, 1.0 + seedOffset * 0.37));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

vec2 rotateGrain(vec2 p, vec2 cosSin) {
    return vec2(p.x * cosSin.x - p.y * cosSin.y, p.x * cosSin.y + p.y * cosSin.x);
}

vec3 applyFilmGrain(vec3 c, vec2 imgUv) {
    if (uGrainAmount <= 0.0001) {
        return c;
    }
    float aspect = max(uImageAspect, 0.01);
    vec2 shortSidePos = (aspect >= 1.0)
        ? vec2(imgUv.x * aspect, imgUv.y)
        : vec2(imgUv.x, imgUv.y / aspect);
    float cellSize = max(uGrainSize, 0.0005);
    vec2 grainCoord = shortSidePos / cellSize;

    vec3 grainVec;
    if (uQualityLevel < 0) {
        // Auto-downgraded preview tier (PREVIEW_LOW): fast cell hash preserves grain size & mood with >80% fewer hash ops
        vec2 cell = floor(grainCoord);
        float lumaFast = hash12(cell + vec2(uGrainSeed, uGrainSeed * 0.37)) * 2.0 - 1.0;
        grainVec = vec3(lumaFast);
        if (uGrainChroma > 0.0001) {
            float cr = hash12(cell + vec2(31.7 + uGrainSeed, 11.3)) * 2.0 - 1.0;
            float cb = hash12(cell + vec2(59.3 + uGrainSeed, 23.5)) * 2.0 - 1.0;
            float cg = -0.5 * (cr + cb);
            grainVec = mix(grainVec, vec3(cr, cg, cb), clamp(uGrainChroma, 0.0, 1.0) * 0.65);
        }
    } else {
        if (uQualityLevel >= 2) {
            // Photo quality tier: turn the lattice so grain never lines up with the pixel rows
            grainCoord = rotateGrain(grainCoord, vec2(0.7986, 0.6018));
        }
        float lumaNoise = valueNoise(grainCoord, uGrainSeed) * 2.0 - 1.0;
        if (uQualityLevel >= 2) {
            // Two finer octaves at other angles; dividing by the weight length keeps preview strength
            float rough = clamp(uGrainRoughness, 0.0, 1.0);
            float midWeight = 0.45 + 0.50 * rough;
            float fineWeight = 0.25 + 0.50 * rough;
            vec2 midCoord = rotateGrain(grainCoord, vec2(0.8829, 0.4695)) * 2.07 + vec2(17.3, 9.1);
            vec2 fineCoord = rotateGrain(grainCoord, vec2(0.5446, 0.8387)) * 4.13 + vec2(5.9, 41.7);
            float midNoise = valueNoise(midCoord, uGrainSeed * 1.31) * 2.0 - 1.0;
            float fineNoise = valueNoise(fineCoord, uGrainSeed * 1.73) * 2.0 - 1.0;
            lumaNoise = (lumaNoise + midNoise * midWeight + fineNoise * fineWeight)
                / sqrt(1.0 + midWeight * midWeight + fineWeight * fineWeight);
        }

        grainVec = vec3(lumaNoise);
        if (uGrainChroma > 0.0001) {
            float cr = valueNoise(grainCoord + vec2(31.7, 11.3), uGrainSeed + 7.0) * 2.0 - 1.0;
            float cg = valueNoise(grainCoord + vec2(13.1, 47.9), uGrainSeed + 19.0) * 2.0 - 1.0;
            float cb = valueNoise(grainCoord + vec2(59.3, 23.5), uGrainSeed + 37.0) * 2.0 - 1.0;
            grainVec = mix(grainVec, vec3(cr, cg, cb), clamp(uGrainChroma, 0.0, 1.0) * 0.65);
        }
    }

    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float centeredLuma = 2.0 * luma - 1.0;
    float midtoneWeight = 1.0 - 0.55 * centeredLuma * centeredLuma;
    float strength = clamp(uGrainAmount, 0.0, 1.0) * 0.22 * midtoneWeight;
    return clamp(c + grainVec * strength, 0.0, 1.0);
}

vec3 applyLightLeak(vec3 baseColor, vec2 imgUv) {
    float strength = clamp(uLightLeakIntensity, 0.0, 1.0);
    if (strength <= 0.0001) {
        return baseColor;
    }
    float seed = fract(abs(uLightLeakSeed));
    float edgeU = (seed < 0.5) ? (seed * 0.40) : (1.0 - (seed - 0.5) * 0.40);
    float centerV = 0.25 + fract(seed * 2.37) * 0.55;
    float wave = sin((imgUv.y - centerV) * 5.0 + seed * 6.2831853) * 0.035;

    float dx = (imgUv.x - edgeU) + wave;
    float dy = (imgUv.y - centerV) * 0.55;
    float primaryBand = exp(-(dx * dx * 18.0 + dy * dy * 4.5));

    float dx2 = imgUv.x - edgeU;
    float dy2 = imgUv.y - (1.0 - centerV);
    float secondaryFlare = exp(-(dx2 * dx2 * 6.0 + dy2 * dy2 * 8.0)) * 0.45;

    float mask = clamp(primaryBand + secondaryFlare, 0.0, 1.0);
    vec3 coreColor = vec3(1.0, 0.46, 0.14);
    vec3 edgeColor = vec3(0.88, 0.18, 0.12);
    vec3 leakColor = mix(edgeColor, coreColor, clamp(primaryBand, 0.0, 1.0));
    vec3 leakRgb = leakColor * (mask * strength * 0.85);
    return clamp(vec3(1.0) - (vec3(1.0) - baseColor) * (vec3(1.0) - leakRgb), 0.0, 1.0);
}

int sevenSegMask(int d) {
    if (d == 0) return 63;
    if (d == 1) return 6;
    if (d == 2) return 91;
    if (d == 3) return 79;
    if (d == 4) return 102;
    if (d == 5) return 109;
    if (d == 6) return 125;
    if (d == 7) return 7;
    if (d == 8) return 127;
    if (d == 9) return 111;
    return 0;
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.000001), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdSevenSegDigit(vec2 p, int digit) {
    int mask = sevenSegMask(digit);
    float d = 100000.0;
    if ((mask & 1) != 0) d = min(d, sdSegment(p, vec2(0.24, 0.12), vec2(0.76, 0.12)));
    if ((mask & 2) != 0) d = min(d, sdSegment(p, vec2(0.78, 0.16), vec2(0.78, 0.46)));
    if ((mask & 4) != 0) d = min(d, sdSegment(p, vec2(0.78, 0.54), vec2(0.78, 0.84)));
    if ((mask & 8) != 0) d = min(d, sdSegment(p, vec2(0.24, 0.88), vec2(0.76, 0.88)));
    if ((mask & 16) != 0) d = min(d, sdSegment(p, vec2(0.22, 0.54), vec2(0.22, 0.84)));
    if ((mask & 32) != 0) d = min(d, sdSegment(p, vec2(0.22, 0.16), vec2(0.22, 0.46)));
    if ((mask & 64) != 0) d = min(d, sdSegment(p, vec2(0.25, 0.50), vec2(0.75, 0.50)));
    return d;
}

vec3 applyDateStamp(vec3 baseColor, vec2 imgUv) {
    float strength = clamp(uDateStampIntensity, 0.0, 1.0);
    if (strength <= 0.0001) {
        return baseColor;
    }

    float aspect = max(uImageAspect, 0.01);
    float widthShort = (aspect >= 1.0) ? aspect : 1.0;
    float heightShort = (aspect >= 1.0) ? 1.0 : (1.0 / aspect);

    vec2 pos = vec2(imgUv.x * widthShort, imgUv.y * heightShort);
    float boxH = 0.036;
    float slotW = boxH * 0.62;
    float boxW = slotW * 9.0;
    float margin = 0.045;

    vec2 origin = vec2(widthShort - margin - boxW, heightShort - margin - boxH);
    vec2 local = pos - origin;
    float pad = boxH * 0.35;
    if (local.x < -pad || local.x > boxW + pad || local.y < -pad || local.y > boxH + pad) {
        return baseColor;
    }

    int slotIndex = clamp(int(floor(local.x / slotW)), 0, 8);
    vec2 cell = vec2((local.x - float(slotIndex) * slotW) / slotW, local.y / boxH);

    ivec3 parts = clamp(uDateParts, ivec3(0), ivec3(99));
    float dist = 100000.0;
    if (slotIndex == 0) {
        dist = sdSegment(cell, vec2(0.62, 0.12), vec2(0.52, 0.34));
    } else if (slotIndex == 1) {
        dist = sdSevenSegDigit(cell, parts.x / 10);
    } else if (slotIndex == 2) {
        dist = sdSevenSegDigit(cell, parts.x % 10);
    } else if (slotIndex == 3 || slotIndex == 6) {
        dist = length(cell - vec2(0.50, 0.86)) - 0.07;
    } else if (slotIndex == 4) {
        dist = sdSevenSegDigit(cell, parts.y / 10);
    } else if (slotIndex == 5) {
        dist = sdSevenSegDigit(cell, parts.y % 10);
    } else if (slotIndex == 7) {
        dist = sdSevenSegDigit(cell, parts.z / 10);
    } else {
        dist = sdSevenSegDigit(cell, parts.z % 10);
    }

    float thickness = 0.068;
    float core = clamp(1.0 - smoothstep(thickness * 0.65, thickness * 1.25, dist), 0.0, 1.0);
    float glow = clamp(exp(-max(dist, 0.0) * 7.5) * 0.85, 0.0, 1.0);

    vec3 darkened = baseColor * (1.0 - glow * 0.25 * strength);
    vec3 coreBoost = min(uDateStampColor * vec3(1.15, 1.12, 1.05), vec3(1.0));
    vec3 withGlow = darkened + uDateStampColor * (glow * 0.55 * strength);
    return clamp(mix(withGlow, coreBoost, core * strength), 0.0, 1.0);
}

float lumaAt(vec2 imgUv) {
    return dot(texture(uInputTexture, mapImageUvToSource(imgUv)).rgb, vec3(0.2126, 0.7152, 0.0722));
}

// Brightness in zones, as on a film monitor: violet and blue = lost in the dark, green = middle grey,
// pink = one stop above (light skin), yellow and red = close to and at clipping.
vec3 falseColour(float luma) {
    if (luma < 0.03) return vec3(0.42, 0.16, 0.58);
    if (luma < 0.10) return vec3(0.12, 0.30, 0.72);
    if (luma > 0.985) return vec3(0.86, 0.10, 0.08);
    if (luma > 0.92) return vec3(0.96, 0.80, 0.16);
    if (abs(luma - 0.46) < 0.035) return vec3(0.24, 0.66, 0.30);
    if (abs(luma - 0.63) < 0.030) return vec3(0.94, 0.56, 0.62);
    return vec3(luma);
}

vec3 applyAssist(vec3 c, vec3 source, vec2 imgUv) {
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    if ((uAssist & 4) != 0) {
        c = falseColour(luma);
    }
    if ((uAssist & 1) != 0) {
        float bright = max(luma, dot(source, vec3(0.2126, 0.7152, 0.0722)));
        if (bright >= uZebraLevel) {
            float stripe = step(0.5, fract((gl_FragCoord.x + gl_FragCoord.y) / 18.0));
            c = mix(c, vec3(stripe), 0.72);
        }
    }
    if ((uAssist & 2) != 0) {
        // Fine detail only exists where the picture is sharp: compare a narrow with a wide neighbourhood.
        vec2 near = shortSideStepToUv(0.0011);
        vec2 wide = near * 3.0;
        float middle = lumaAt(imgUv);
        float fine = abs(lumaAt(imgUv + vec2(near.x, 0.0)) + lumaAt(imgUv - vec2(near.x, 0.0)) - 2.0 * middle)
            + abs(lumaAt(imgUv + vec2(0.0, near.y)) + lumaAt(imgUv - vec2(0.0, near.y)) - 2.0 * middle);
        float coarse = abs(lumaAt(imgUv + vec2(wide.x, 0.0)) - lumaAt(imgUv - vec2(wide.x, 0.0)))
            + abs(lumaAt(imgUv + vec2(0.0, wide.y)) - lumaAt(imgUv - vec2(0.0, wide.y)));
        float edge = fine / (0.05 + 0.30 * middle + 0.35 * coarse);
        c = mix(c, uAssistColor, smoothstep(0.65, 1.0, edge));
    }
    return c;
}

void main() {
    // Stage 1: Geometry (normalized upright image coordinates + lens distortion)
    vec2 imgUv = applyLensDistortion(vImageUv);

    // Stage 2: Optics (softness -> chromatic aberration -> bloom/halation -> flare -> vignette)
    vec4 sampleColor = sampleWithSoftness(imgUv);
    vec3 color = applyChromaticAberration(sampleColor.rgb, imgUv);
    color = applyBloomAndHalation(color, imgUv);
    color = applyLensFlare(color, imgUv);
    color = applyClarity(color, imgUv);
    float vignette = computeVignetteFactor(vImageUv);
    color = color * vignette;

    // Stage 3 & 4: Sensor/Camera + Film color grade & fade, then in-camera sharpening
    color = (uGradeCubeSize >= 2.0) ? applyGradeCube(color) : applyColorGrade(color);
    color = clamp(color + vec3(computeSharpenDetail(imgUv) * vignette), 0.0, 1.0);

    // Stage 4b: Film grain & sensor noise (short-side relative, video-ready seed)
    color = applyFilmGrain(color, vImageUv);

    // Stage 5: Overlay (optional light leak + original procedural digital date stamp)
    color = applyLightLeak(color, vImageUv);
    color = applyDateStamp(color, vImageUv);

    // Never part of a saved picture
    if (uAssist != 0) {
        color = applyAssist(color, sampleColor.rgb, imgUv);
    }

    fragColor = vec4(color, sampleColor.a);
}
