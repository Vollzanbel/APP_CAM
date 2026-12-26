precision highp float;
precision highp int;

in vec2 vImageUv;
out vec4 fragColor;

// For the live camera ShaderLoader puts the sampler of the camera here instead; see there why this is not an #ifdef.
uniform sampler2D uInputTexture;

uniform mat4 uTexMatrix;

// 0 reads the lamps of the picture, 1 blurs along uStep, 2 lets the lamps shine.
uniform int uStage;
uniform vec2 uCell;
uniform vec2 uStep;

// The lamps once more, blurred so far that only large bright areas are left of them.
uniform highp sampler2D uWideMap;
uniform float uImageAspect;
uniform int uRays;
uniform int uTaps;
uniform float uRayStrength;
uniform float uRayLength;
uniform float uRayAngle;
uniform vec3 uRayColor;
uniform float uMist;

// All pictures between the stages hold square roots, or the end of a ray would break into steps.
vec3 lampOf(vec3 c) {
    float peak = max(c.r, max(c.g, c.b));
    return c * c * smoothstep(0.70, 0.97, peak);
}

vec3 readLamps() {
    vec3 sum = vec3(0.0);
    vec3 most = vec3(0.0);
    for (int y = 0; y < 4; y++) {
        for (int x = 0; x < 4; x++) {
            vec2 uv = vImageUv + ((vec2(float(x), float(y)) + 0.5) / 4.0 - 0.5) * uCell;
            vec3 lamp = lampOf(texture(uInputTexture, (uTexMatrix * vec4(uv, 0.0, 1.0)).xy).rgb);
            sum += lamp;
            most = max(most, lamp);
        }
    }
    // A lamp smaller than a cell must not get lost.
    return mix(sum / 16.0, most, 0.40);
}

vec3 blur() {
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = -8; i <= 8; i++) {
        float weight = exp(-float(i * i) / 24.5);
        vec3 c = texture(uInputTexture, vImageUv + uStep * float(i)).rgb;
        sum += c * c * weight;
        weights += weight;
    }
    return sum / weights;
}

// What is left of a lamp when the brightness around it is taken away: a white sky throws no rays. A small lit
// window counts for little and a street lamp for all it has, or a town at night would be nothing but rays.
vec3 pointAt(vec2 uv) {
    vec3 lamp = texture(uInputTexture, uv).rgb;
    vec3 around = texture(uWideMap, uv).rgb;
    vec3 point = max(lamp * lamp - around * around * 1.7, 0.0);
    return point * max(point.r, max(point.g, point.b));
}

// How much of the whole picture is lamps, 0 to 1.
float crowd() {
    float sum = 0.0;
    for (int y = 0; y < 4; y++) {
        for (int x = 0; x < 4; x++) {
            vec3 wide = texture(uWideMap, (vec2(float(x), float(y)) + 0.5) / 4.0).rgb;
            sum += max(wide.r * wide.r, max(wide.g * wide.g, wide.b * wide.b));
        }
    }
    return sum / 16.0;
}

vec3 shine() {
    vec2 size = (uImageAspect >= 1.0) ? vec2(uImageAspect, 1.0) : vec2(1.0, 1.0 / uImageAspect);
    vec3 light = vec3(0.0);
    if (uRays > 1) {
        for (int ray = 0; ray < uRays; ray++) {
            float angle = uRayAngle + 6.2831853 * float(ray) / float(uRays);
            vec2 way = vec2(cos(angle), sin(angle)) * uRayLength / size;
            for (int i = 0; i < uTaps; i++) {
                float t = (float(i) + 0.5) / float(uTaps);
                vec2 uv = vImageUv + way * t;
                if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) {
                    break;
                }
                // All rays meet at the lamp itself, which is bright enough without them.
                light += pointAt(uv) * exp(-3.6 * t) * (1.0 - t) * smoothstep(0.0, 0.12, t);
            }
        }
        // White rays keep the colour of their lamp, coloured ones have their own.
        float own = min(uRayColor.r, min(uRayColor.g, uRayColor.b));
        light = mix(vec3(dot(light, vec3(0.2126, 0.7152, 0.0722))), light, own) * uRayColor * uRayStrength * 0.80;
        // One lamp in the dark may shine as it likes; between a hundred signs nothing else would be left.
        light /= 1.0 + 8.0 * crowd();
        light /= 1.0 + 0.45 * max(light.r, max(light.g, light.b));
    }
    if (uMist > 0.0001) {
        vec3 wide = texture(uWideMap, vImageUv).rgb;
        light += wide * wide * uMist * 1.70;
    }
    return light;
}

void main() {
    vec3 light = (uStage == 0) ? readLamps() : ((uStage == 1) ? blur() : shine());
    fragColor = vec4(sqrt(clamp(light, 0.0, 1.0)), 1.0);
}
