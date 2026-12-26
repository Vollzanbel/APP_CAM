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

// A small, very soft copy of the picture, with its brightness in the last channel: contrast of shapes compares
// with it, and everything that melts away is taken from it.
uniform highp sampler2D uSoftMap;
uniform float uClarity;

// Stars and haze around lamps, drawn beforehand and kept as square roots. 0 = not used.
uniform highp sampler2D uGlowMap;
uniform float uGlow;
uniform float uMist;

// A picture of few points reads the whole area of each: its size, and the readings along one side of it.
uniform vec2 uPoint;
uniform int uPointSteps;

// Help lines for the photographer, only ever on the screen: 1 = zebra, 2 = peaking, 4 = false colour.
uniform int uAssist;
uniform float uZebraLevel;
uniform vec3 uAssistColor;

// Geometry (Stage 1)
uniform float uDistortionK1;
uniform float uReeded;
uniform vec3 uWeave; // how far the film lies beside its gate in short sides, and what is cut off for that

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
uniform float uSwirl;
uniform float uMiniature;
uniform float uPrism;
uniform float uCircle;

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

// A film on its way through a projector (Stage 4c)
uniform float uFlicker; // more or less light than usual
uniform float uDust;
uniform float uScratches;
uniform float uGate;
uniform float uReelStep; // another number for every picture of the film

// Overlay (Stage 5)
uniform float uLightLeakIntensity;
uniform float uLightLeakSeed;
uniform float uDateStampIntensity;
uniform vec3 uDateStampColor;
uniform ivec3 uDateParts; // two-digit year, month, day: small enough for any integer size
uniform int uStampStyle; // 0 = digits burnt in by a camera, 1 = letters of a video recorder
uniform highp ivec2 uStampLetters[26]; // two rows of 13 letters, each of 5 by 7 points: 4 rows and 3 rows of bits

// The moment of the picture, for grain and everything that moves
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

// Size of the picture in short sides.
vec2 shortSides() {
    float aspect = max(uImageAspect, 0.01);
    return (aspect >= 1.0) ? vec2(aspect, 1.0) : vec2(1.0, 1.0 / aspect);
}

vec3 readPicture(vec2 imgUv, vec2 area) {
    if (uPointSteps <= 1) {
        return texture(uInputTexture, mapImageUvToSource(imgUv)).rgb;
    }
    vec3 sum = vec3(0.0);
    float steps = float(uPointSteps);
    for (int y = 0; y < uPointSteps; y++) {
        for (int x = 0; x < uPointSteps; x++) {
            vec2 place = (vec2(float(x), float(y)) + 0.5) / steps - 0.5;
            sum += texture(uInputTexture, mapImageUvToSource(imgUv + place * area)).rgb;
        }
    }
    return sum / (steps * steps);
}

const float GROOVE = 0.052; // width of a groove in short sides

// Upright grooves in the glass: each of them shows a wider strip than it covers.
vec2 applyReeded(vec2 imgUv) {
    if (uReeded <= 0.0001) {
        return imgUv;
    }
    float width = shortSideStepToUv(GROOVE).x;
    float side = fract(imgUv.x / width) * 2.0 - 1.0;
    float bend = side * (0.6 + 0.4 * side * side);
    return vec2(clamp(imgUv.x + bend * width * 1.7 * uReeded, 0.0, 1.0), imgUv.y);
}

vec3 shadeReeded(vec3 c, vec2 imgUv) {
    if (uReeded <= 0.0001) {
        return c;
    }
    float side = fract(imgUv.x / shortSideStepToUv(GROOVE).x) * 2.0 - 1.0;
    float edge = side * side * side * side;
    return clamp(c * (1.0 - 0.30 * uReeded * edge * edge) + 0.035 * uReeded * (1.0 - abs(side + 0.35)), 0.0, 1.0);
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
    if (uPointSteps > 1) {
        // A soft lens only spreads each point a little further.
        return vec4(readPicture(imgUv, uPoint + shortSideStepToUv(clamp(uSoftness, 0.0, 1.0) * 0.0080)), 1.0);
    }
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
    float r = readPicture(clamp(imgUv + offset, 0.0, 1.0), uPoint).r;
    float b = readPicture(clamp(imgUv - offset, 0.0, 1.0), uPoint).b;
    return vec3(r, baseColor.g, b);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Lamps count for more than their surroundings, so they stay lamps when they are spread out.
float lampWeight(vec3 c) {
    float peak = max(c.r, max(c.g, c.b));
    return 1.0 + 9.0 * peak * peak * peak * peak * peak * peak;
}

// The background turns around the middle of the picture, more and more towards the edges.
vec3 applySwirl(vec3 c, vec2 imgUv) {
    if (uSwirl <= 0.0001) {
        return c;
    }
    vec2 size = shortSides();
    vec2 place = (imgUv - 0.5) * size;
    float far = length(place) / length(0.5 * size);
    float amount = uSwirl * smoothstep(0.30, 1.0, far);
    if (amount <= 0.004) {
        return c;
    }
    int taps = (uQualityLevel >= 2) ? 33 : ((uQualityLevel >= 0) ? 11 : 6);
    float turn = amount * 0.105;
    float start = hash12(gl_FragCoord.xy + 3.0);
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = 0; i < taps; i++) {
        float t = (float(i) + start) / float(taps) * 2.0 - 1.0;
        float angle = t * turn;
        // Short of a full circle the blur also reaches a little inwards and outwards.
        float reach = 1.0 + (hash12(gl_FragCoord.xy + float(i) * 7.0) - 0.5) * 0.045 * amount;
        vec2 turned = vec2(place.x * cos(angle) - place.y * sin(angle), place.x * sin(angle) + place.y * cos(angle)) * reach;
        vec3 tap = texture(uInputTexture, mapImageUvToSource(turned / size + 0.5)).rgb;
        float weight = lampWeight(tap) * (1.0 - 0.45 * t * t);
        sum += tap * weight;
        weights += weight;
    }
    vec3 turned = mix(sum / weights, texture(uSoftMap, imgUv).rgb, 0.18 * amount);
    return mix(c, turned, smoothstep(0.0, 0.22, amount));
}

// Only a band across the picture stays sharp, which makes streets and houses look like models.
vec3 applyMiniature(vec3 c, vec2 imgUv) {
    if (uMiniature <= 0.0001) {
        return c;
    }
    float away = abs(imgUv.y - 0.54);
    float amount = uMiniature * smoothstep(0.09, 0.46, away);
    if (amount <= 0.004) {
        return c;
    }
    int taps = (uQualityLevel >= 2) ? 48 : ((uQualityLevel >= 0) ? 14 : 7);
    vec2 radius = shortSideStepToUv(0.030 * amount);
    float rotation = hash12(gl_FragCoord.xy + 5.0) * 6.2831853;
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = 0; i < taps; i++) {
        float angle = rotation + float(i) * 2.3999632;
        vec2 tapUv = imgUv + vec2(cos(angle), sin(angle)) * radius * sqrt((float(i) + 0.5) / float(taps));
        vec3 tap = texture(uInputTexture, mapImageUvToSource(tapUv)).rgb;
        float weight = lampWeight(tap);
        sum += tap * weight;
        weights += weight;
    }
    vec3 spread = mix(sum / weights, texture(uSoftMap, imgUv).rgb, 0.45 * amount * amount);
    return mix(c, spread, smoothstep(0.0, 0.10, amount));
}

// A ground prism in front of the lens: the subject comes back at both sides, split into its colours.
vec3 applyPrism(vec3 c, vec2 imgUv) {
    if (uPrism <= 0.0001) {
        return c;
    }
    float side = (imgUv.x - 0.5) * shortSides().x;
    float edge = smoothstep(0.08, 0.34, abs(side)) * clamp(uPrism, 0.0, 1.0);
    if (edge <= 0.002) {
        return c;
    }
    float toMiddle = (side > 0.0) ? -1.0 : 1.0;
    vec2 shift = vec2(shortSideStepToUv(0.27).x * toMiddle, shortSideStepToUv(0.035).y);
    vec3 ghost = vec3(
        texture(uInputTexture, mapImageUvToSource(clamp(imgUv + shift * 0.92, 0.0, 1.0))).r,
        texture(uInputTexture, mapImageUvToSource(clamp(imgUv + shift, 0.0, 1.0))).g,
        texture(uInputTexture, mapImageUvToSource(clamp(imgUv + shift * 1.08, 0.0, 1.0))).b);
    return clamp(mix(c, ghost, 0.66 * edge) + ghost * ghost * 0.22 * edge, 0.0, 1.0);
}

// Haze takes away the hard contrasts, and everything bright shines into its surroundings.
vec3 applyGlowMap(vec3 c, vec2 imgUv) {
    if (uMist > 0.0001) {
        vec3 soft = texture(uSoftMap, imgUv).rgb;
        c = mix(c, max(soft, c * 0.50 + soft * 0.50), 0.62 * uMist);
    }
    if (uGlow > 0.0001) {
        vec3 light = texture(uGlowMap, imgUv).rgb;
        c = 1.0 - (1.0 - c) * (1.0 - clamp(light * light * uGlow, 0.0, 1.0));
    }
    return c;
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

// The lens draws a disc that is smaller than the picture.
float computeCircle(vec2 imgUv) {
    if (uCircle <= 0.0001) {
        return 1.0;
    }
    float radius = mix(0.84, 0.475, clamp(uCircle, 0.0, 1.0));
    float place = length((imgUv - 0.5) * shortSides());
    return 1.0 - smoothstep(radius - 0.014, radius + 0.003, place);
}

// In-camera sharpening: short-side-relative luma high-pass with coring (ignores faint sensor
// noise) and a halo limit. Returns the signed detail to add after the tone curve.
float computeSharpenDetail(vec2 imgUv) {
    float amount = clamp(uSharpen, 0.0, 1.0);
    if (amount <= 0.0001) {
        return 0.0;
    }
    const vec3 lumaWeights = vec3(0.2126, 0.7152, 0.0722);
    vec2 stepUv = max(shortSideStepToUv(0.0012), uPoint);
    vec3 center = readPicture(imgUv, uPoint);
    vec3 around;
    if (uQualityLevel >= 0) {
        around = 0.25 * (
            readPicture(imgUv + vec2(stepUv.x, 0.0), uPoint) +
            readPicture(imgUv - vec2(stepUv.x, 0.0), uPoint) +
            readPicture(imgUv + vec2(0.0, stepUv.y), uPoint) +
            readPicture(imgUv - vec2(0.0, stepUv.y), uPoint));
    } else {
        // Auto-downgraded preview tier (PREVIEW_LOW): opposing diagonal pair
        around = 0.5 * (
            readPicture(imgUv + stepUv * 0.70710678, uPoint) +
            readPicture(imgUv - stepUv * 0.70710678, uPoint));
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
    float detail = luma - texture(uSoftMap, imgUv).a;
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

// Dust and hairs that fly by, and scratches that stay for a while: dark on the film, light where they took it off.
vec3 applyFilmWear(vec3 c, vec2 imgUv) {
    if (uDust <= 0.0001 && uScratches <= 0.0001) {
        return c;
    }
    vec2 size = shortSides();
    vec2 pos = imgUv * size;
    if (uDust > 0.0001) {
        for (int i = 0; i < 11; i++) {
            vec2 id = vec2(float(i) * 7.13 + 1.7, uReelStep);
            if (hash12(id + 3.1) > uDust * 0.62) {
                continue;
            }
            vec2 place = pos - vec2(hash12(id), hash12(id + 19.7)) * size;
            float kind = hash12(id + 41.3);
            float mark;
            if (i < 2 && kind < 0.45) {
                // A hair is a piece of a circle.
                float radius = 0.022 + 0.075 * hash12(id + 57.9);
                float turn = kind * 40.0;
                vec2 spot = place + vec2(cos(turn), sin(turn)) * radius;
                float along = dot(normalize(spot), vec2(cos(turn), sin(turn)));
                mark = (1.0 - smoothstep(0.0009, 0.0021, abs(length(spot) - radius))) * smoothstep(0.35, 0.60, along);
            } else {
                float chance = hash12(id + 57.9);
                float radius = 0.0011 + 0.0052 * chance * chance * chance;
                float angle = atan(place.y, place.x);
                float edge = radius * (1.0 + 0.34 * sin(angle * 3.0 + kind * 40.0) + 0.18 * sin(angle * 5.0 + kind * 90.0));
                mark = 1.0 - smoothstep(edge * 0.65, edge * 1.20, length(place));
            }
            float shade = (hash12(id + 77.1) > 0.66) ? 0.95 : 0.035;
            c = mix(c, vec3(shade), mark * 0.86);
        }
    }
    if (uScratches > 0.0001) {
        for (int i = 0; i < 5; i++) {
            float life = floor(uReelStep / (13.0 + 9.0 * float(i)));
            vec2 id = vec2(float(i) * 11.3 + 5.0, life);
            if (hash12(id) > uScratches * 0.55) {
                continue;
            }
            float place = hash12(id + 8.8) * size.x + (hash12(vec2(uReelStep, float(i) + 0.5)) - 0.5) * 0.0022;
            float width = 0.0008 + 0.0011 * hash12(id + 23.0);
            float line = 1.0 - smoothstep(width * 0.4, width, abs(pos.x - place));
            float broken = smoothstep(0.30, 0.62, hash12(vec2(floor(pos.y * 9.0 + 40.0 * hash12(id + 2.0)), id.x + life)));
            vec3 shade = (i == 0) ? vec3(0.05) : vec3(0.93, 0.95, 0.88);
            c = mix(c, shade, line * (0.22 + 0.40 * broken));
        }
    }
    return c;
}

// The opening of a projector: black around the picture, with corners that are not quite sharp.
float computeGate(vec2 imgUv) {
    if (uGate <= 0.0001) {
        return 1.0;
    }
    vec2 size = shortSides();
    vec2 reach = 0.5 * size - 0.013 - uGate;
    vec2 beyond = abs((imgUv - 0.5) * size) - reach;
    float place = length(max(beyond, 0.0)) + min(max(beyond.x, beyond.y), 0.0) - uGate;
    float rough = (hash12(floor(imgUv * size * 210.0)) - 0.5) * 0.0016;
    return 1.0 - smoothstep(-0.0030, 0.0016, place + rough);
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

// 1 where the letters of a recorder have a point. [place] is counted in points from the first letter.
float letterInk(vec2 place) {
    ivec2 at = ivec2(floor(place));
    if (at.x < 0 || at.y < 0 || at.x >= 78 || at.y >= 17) {
        return 0.0;
    }
    int row = (at.y >= 10) ? 1 : 0;
    ivec2 inside = ivec2(at.x % 6, at.y - row * 10);
    if (inside.x > 4 || inside.y > 6) {
        return 0.0;
    }
    ivec2 bits = uStampLetters[row * 13 + at.x / 6];
    int part = (inside.y < 4) ? bits.x : bits.y;
    int line = (inside.y < 4) ? 3 - inside.y : 6 - inside.y;
    return float((part >> (line * 5 + 4 - inside.x)) & 1);
}

// Time and date as a video recorder writes them into its picture: white points with a dark rim.
vec3 applyRecorderStamp(vec3 c, vec2 imgUv, float strength) {
    const float unit = 0.00625;
    vec2 size = shortSides();
    vec2 place = (imgUv * size - vec2(0.062, size.y - 0.062 - 17.0 * unit)) / unit;
    if (place.x < -1.0 || place.y < -1.0 || place.x > 79.0 || place.y > 18.0) {
        return c;
    }
    float ink = letterInk(place);
    float rim = max(max(letterInk(place + vec2(0.7, 0.0)), letterInk(place - vec2(0.7, 0.0))),
        max(letterInk(place + vec2(0.0, 0.7)), letterInk(place - vec2(0.0, 0.7))));
    c = mix(c, c * 0.25, rim * strength * 0.8);
    return mix(c, uDateStampColor, ink * strength);
}

vec3 applyDateStamp(vec3 baseColor, vec2 imgUv) {
    float strength = clamp(uDateStampIntensity, 0.0, 1.0);
    if (strength <= 0.0001) {
        return baseColor;
    }
    if (uStampStyle == 1) {
        return applyRecorderStamp(baseColor, imgUv, strength);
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
    // Stage 1: Geometry (normalized upright image coordinates, film in its gate, grooved glass, lens distortion)
    vec2 gateUv = (vImageUv - 0.5) * (1.0 - uWeave.z) + 0.5 + shortSideStepToUv(1.0) * uWeave.xy;
    vec2 imgUv = applyLensDistortion(applyReeded(gateUv));

    // Stage 2: Optics (softness -> chromatic aberration -> tricks -> bloom/halation -> flare -> haze -> vignette)
    vec4 sampleColor = sampleWithSoftness(imgUv);
    vec3 color = applyChromaticAberration(sampleColor.rgb, imgUv);
    color = applySwirl(color, imgUv);
    color = applyMiniature(color, imgUv);
    color = applyPrism(color, imgUv);
    color = applyBloomAndHalation(color, imgUv);
    color = applyLensFlare(color, imgUv);
    color = applyGlowMap(color, imgUv);
    color = shadeReeded(color, gateUv);
    color = applyClarity(color, imgUv);
    float vignette = computeVignetteFactor(vImageUv) * computeCircle(vImageUv) * (1.0 + uFlicker);
    color = clamp(color * vignette, 0.0, 1.0);

    // Stage 3 & 4: Sensor/Camera + Film color grade & fade, then in-camera sharpening
    color = (uGradeCubeSize >= 2.0) ? applyGradeCube(color) : applyColorGrade(color);
    color = clamp(color + vec3(computeSharpenDetail(imgUv) * vignette), 0.0, 1.0);

    // Stage 4b: Film grain & sensor noise (short-side relative, video-ready seed)
    color = applyFilmGrain(color, vImageUv);

    // Stage 5: Overlay (optional light leak, marks and gate of a film, date stamp)
    color = applyLightLeak(color, vImageUv);
    color = applyFilmWear(color, gateUv);
    color = color * computeGate(vImageUv);
    color = applyDateStamp(color, vImageUv);

    // Never part of a saved picture
    if (uAssist != 0) {
        color = applyAssist(color, sampleColor.rgb, imgUv);
    }

    fragColor = vec4(color, sampleColor.a);
}
