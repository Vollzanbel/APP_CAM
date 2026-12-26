precision highp float;
precision highp int;

in vec2 vImageUv;
out vec4 fragColor;

// The picture on its canvas of few points.
uniform highp sampler2D uInputTexture;

// 0 = tape and few tones, 1 and 2 = strong compression, 3 = the canvas enlarged for the eye.
uniform int uStage;
uniform vec2 uSize; // points of the canvas

uniform float uBleed;
uniform float uJitter;
uniform float uWear;
uniform float uRinging;
uniform float uBlocks;
uniform float uDither;
uniform float uToned;
uniform int uToneCount;
uniform vec3 uTones[8];
uniform float uMoment; // another number for every picture of the tape

uniform float uEdge;
uniform float uScan;
uniform vec2 uOutPerPoint; // points of the finished picture for each point of the canvas

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 coord) {
    vec2 i = floor(coord);
    vec2 f = fract(coord);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), u.x), mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

// Brightness and two colour differences, the way video and photo files keep a picture.
vec3 toDifferences(vec3 c) {
    float y = dot(c, vec3(0.299, 0.587, 0.114));
    return vec3(y, (c.b - y) * 0.564, (c.r - y) * 0.713);
}

vec3 fromDifferences(vec3 d) {
    return vec3(d.x + 1.403 * d.z, d.x - 0.344 * d.y - 0.714 * d.z, d.x + 1.773 * d.y);
}

// ---- Tape

// How far a row starts beside its place, as a part of the width.
float rowShift(float row) {
    float slow = valueNoise(vec2(row * 0.021, uMoment * 0.31)) - 0.5;
    float fast = hash12(vec2(row, uMoment + 0.7)) - 0.5;
    float shift = uJitter * (slow * 0.0085 + fast * 0.0030);
    // The last rows are read while one head of the recorder takes over from the other.
    float torn = 1.0 - (uSize.y - row) / (uSize.y * 0.024);
    if (uWear > 0.0001 && torn > 0.0) {
        shift += uWear * torn * (0.05 + 0.05 * hash12(vec2(floor(row * 0.5), uMoment))) * (0.4 + 0.6 * valueNoise(vec2(uMoment * 0.17, 3.0)));
    }
    return shift;
}

vec3 readRow(float x, float y) {
    return toDifferences(texture(uInputTexture, vec2(clamp(x, 0.0, 1.0), clamp(y, 0.0, 1.0))).rgb);
}

vec3 tape() {
    vec2 cell = 1.0 / uSize;
    float row = floor(vImageUv.y * uSize.y);
    float x = vImageUv.x - rowShift(row);
    float y = vImageUv.y;

    // Brightness keeps about half of its points along a row.
    float spread = cell.x * (0.35 + 1.25 * uBleed);
    vec3 here = readRow(x, y);
    float luma = here.x * 0.40 + (readRow(x - spread, y).x + readRow(x + spread, y).x) * 0.22 + (readRow(x - spread * 2.0, y).x + readRow(x + spread * 2.0, y).x) * 0.08;
    luma = mix(here.x, luma, smoothstep(0.0, 0.25, uBleed));
    if (uRinging > 0.0001) {
        // The recorder sharpens along the row: a shadow in front of an edge and a paler copy behind it.
        float reach = max(cell.x * 2.2, 0.0032);
        float around = 0.5 * (readRow(x - reach, y).x + readRow(x + reach, y).x);
        float echo = readRow(x - reach * 2.4, y).x;
        luma += uRinging * ((luma - around) * 0.95 - (echo - luma) * 0.10);
    }

    // Colour keeps only a few points along a row and arrives late.
    vec2 colour = here.yz;
    if (uBleed > 0.0001) {
        float width = 0.040 * uBleed;
        vec2 sum = vec2(0.0);
        float weights = 0.0;
        for (int i = 0; i < 9; i++) {
            float t = float(i) / 8.0;
            float weight = 1.0 - 0.75 * abs(t - 0.45);
            float place = x + width * (0.30 - t);
            sum += 0.5 * (readRow(place, y).yz + readRow(place, y - cell.y).yz) * weight;
            weights += weight;
        }
        colour = sum / weights;
    }

    if (uWear > 0.0001) {
        float along = vImageUv.x * uSize.x;
        float streak = valueNoise(vec2(along * 0.11 + 91.0 * hash12(vec2(row, uMoment)), row + uMoment * 7.0)) - 0.5;
        float fine = hash12(vec2(along, row) + uMoment * 1.37) - 0.5;
        luma += uWear * (streak * 0.085 + fine * 0.055);
        colour += uWear * 0.085 * (vec2(
            valueNoise(vec2(along * 0.045 + uMoment * 3.0, row * 0.33)),
            valueNoise(vec2(along * 0.045 + uMoment * 5.0 + 40.0, row * 0.33))) - 0.5);
        // Where the tape has lost its layer, a short white dash is left.
        float chance = hash12(vec2(row, uMoment + 11.0));
        if (chance > 1.0 - 0.006 * uWear) {
            float start = hash12(vec2(row + 5.0, uMoment));
            float dash = vImageUv.x - start;
            if (dash > 0.0 && dash < 0.02 + 0.09 * hash12(vec2(row, uMoment + 23.0))) {
                luma = mix(luma, 0.95, 0.75 * (0.5 + 0.5 * hash12(vec2(along * 0.4, row))));
                colour *= 0.3;
            }
        }
    }
    return clamp(fromDifferences(vec3(luma, colour)), 0.0, 1.0);
}

// Few tones, with a pattern of points between two of them.
vec3 tones(vec3 c) {
    if (uToneCount < 2 || uToned <= 0.0001) {
        return c;
    }
    const int order[16] = int[16](0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5);
    ivec2 at = ivec2(gl_FragCoord.xy) % 4;
    float pattern = (float(order[at.y * 4 + at.x]) + 0.5) / 16.0 - 0.5;
    float place = dot(c, vec3(0.299, 0.587, 0.114)) * float(uToneCount - 1) + pattern * uDither;
    return mix(c, uTones[clamp(int(floor(place + 0.5)), 0, uToneCount - 1)], uToned);
}

// ---- Compression in blocks of 8 by 8, the way a JPEG file does it

const float WAVES = 7.0; // finer ones are lost at this strength anyway

float share(int wave) {
    return (wave == 0) ? 0.35355339 : 0.5;
}

// How coarsely a wave is kept, for brightness and for colour, in steps of a picture of 0 to 1.
vec2 coarseness(ivec2 wave) {
    float rank = float(wave.x + wave.y);
    float strength = 0.35 + 3.9 * uBlocks * uBlocks;
    vec2 steps = vec2(9.0 + 3.4 * pow(rank, 1.45), min(16.0 + 13.0 * rank, 99.0)) * strength;
    if (wave.x + wave.y == 0) {
        steps = max(steps, vec2(8.6));
    }
    return steps / 255.0;
}

vec3 pack() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    ivec2 corner = (at / 8) * 8;
    ivec2 wave = at - corner;
    if (float(wave.x + wave.y) > WAVES) {
        return vec3(128.0 / 255.0);
    }
    ivec2 last = ivec2(uSize) - 1;
    vec3 sum = vec3(0.0);
    for (int y = 0; y < 8; y++) {
        float down = cos((2.0 * float(y) + 1.0) * float(wave.y) * 0.19634954);
        for (int x = 0; x < 8; x++) {
            float across = cos((2.0 * float(x) + 1.0) * float(wave.x) * 0.19634954);
            vec3 point = toDifferences(texelFetch(uInputTexture, min(corner + ivec2(x, y), last), 0).rgb);
            sum += (point - vec3(0.5, 0.0, 0.0)) * down * across;
        }
    }
    sum *= share(wave.x) * share(wave.y);
    vec2 coarse = coarseness(wave);
    vec3 level = floor(sum / vec3(coarse.x, coarse.yy) + 0.5);
    return clamp((level + 128.0) / 255.0, 0.0, 1.0);
}

vec3 unpack() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    ivec2 corner = (at / 8) * 8;
    vec2 inside = 2.0 * vec2(at - corner) + 1.0;
    ivec2 last = ivec2(uSize) - 1;
    vec3 sum = vec3(0.0);
    for (int v = 0; v < 8; v++) {
        float down = cos(inside.y * float(v) * 0.19634954) * share(v);
        for (int u = 0; u < 8; u++) {
            if (float(u + v) > WAVES) {
                break;
            }
            ivec2 wave = ivec2(u, v);
            ivec2 place = corner + wave;
            if (place.x > last.x || place.y > last.y) {
                continue;
            }
            vec3 level = floor(texelFetch(uInputTexture, place, 0).rgb * 255.0 + 0.5) - 128.0;
            vec2 coarse = coarseness(wave);
            sum += level * vec3(coarse.x, coarse.yy) * down * cos(inside.x * float(u) * 0.19634954) * share(u);
        }
    }
    return clamp(fromDifferences(sum + vec3(0.5, 0.0, 0.0)), 0.0, 1.0);
}

// ---- For the eye

// Soft points: a smooth curve through the points around, read with four taps between them.
vec3 smoothPoints(vec2 place) {
    vec2 base = floor(place - 0.5) + 0.5;
    vec2 f = place - base;
    vec2 w0 = (1.0 - f) * (1.0 - f) * (1.0 - f) / 6.0;
    vec2 w1 = (4.0 - 6.0 * f * f + 3.0 * f * f * f) / 6.0;
    vec2 w3 = f * f * f / 6.0;
    vec2 w2 = 1.0 - w0 - w1 - w3;
    vec2 g0 = w0 + w1;
    vec2 g1 = w2 + w3;
    vec2 p0 = (base - 1.0 + w1 / g0) / uSize;
    vec2 p1 = (base + 1.0 + w3 / g1) / uSize;
    return (texture(uInputTexture, vec2(p0.x, p0.y)).rgb * g0.x + texture(uInputTexture, vec2(p1.x, p0.y)).rgb * g1.x) * g0.y
        + (texture(uInputTexture, vec2(p0.x, p1.y)).rgb * g0.x + texture(uInputTexture, vec2(p1.x, p1.y)).rgb * g1.x) * g1.y;
}

// Square points whose borders are just as wide as a point of the finished picture.
vec3 squarePoints(vec2 place) {
    vec2 base = floor(place) + 0.5;
    vec2 f = place - base;
    vec2 flat_ = 0.5 - 0.5 / max(uOutPerPoint, vec2(1.0));
    vec2 rest = max(abs(f) - flat_, 0.0) * max(uOutPerPoint, vec2(1.0));
    return texture(uInputTexture, (base + sign(f) * rest) / uSize).rgb;
}

vec3 enlarge() {
    vec2 place = vImageUv * uSize;
    vec3 c;
    if (min(uOutPerPoint.x, uOutPerPoint.y) < 0.95) {
        // The finished picture is the smaller one: every point of it covers several of the canvas.
        c = vec3(0.0);
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                c += texture(uInputTexture, vImageUv + (vec2(float(x), float(y)) - 1.0) / 3.0 / uOutPerPoint / uSize).rgb;
            }
        }
        c /= 9.0;
    } else {
        c = smoothPoints(place);
        if (uEdge > 0.0001) {
            c = mix(c, squarePoints(place), clamp(uEdge, 0.0, 1.0));
        }
    }
    if (uScan > 0.0001) {
        // Rows that are too close together to be told apart would only make a pattern of their own.
        float room = smoothstep(1.8, 3.6, uOutPerPoint.y);
        float wave = 0.5 + 0.5 * cos(6.2831853 * (place.y - 0.5));
        float bright = dot(c, vec3(0.299, 0.587, 0.114));
        c *= 1.0 - uScan * room * (0.62 - 0.30 * bright) * (1.0 - wave) + uScan * room * 0.20;
    }
    float noise = hash12(gl_FragCoord.xy + 29.0) - 0.5;
    return clamp(c + noise / 255.0, 0.0, 1.0);
}

void main() {
    vec3 c;
    if (uStage == 0) {
        c = tones(tape());
    } else if (uStage == 1) {
        c = pack();
    } else if (uStage == 2) {
        c = unpack();
    } else {
        c = enlarge();
    }
    fragColor = vec4(c, 1.0);
}
