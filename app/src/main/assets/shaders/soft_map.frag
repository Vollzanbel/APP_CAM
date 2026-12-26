precision highp float;

in vec2 vImageUv;
out vec4 fragColor;

// For the live camera ShaderLoader puts the sampler of the camera here instead; see there why this is not an #ifdef.
uniform sampler2D uInputTexture;

uniform mat4 uTexMatrix;
// Size of one pixel of the map; reading spreads over it so nothing small is missed.
uniform vec2 uCell;
// 0 = read the picture, otherwise the direction to blur along.
uniform vec2 uBlurStep;

void main() {
    // The brightness travels along in the last channel.
    vec4 sum = vec4(0.0);
    if (uBlurStep == vec2(0.0)) {
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                vec2 uv = vImageUv + (vec2(float(x), float(y)) / 6.0 - 5.0 / 12.0) * uCell;
                sum.rgb += texture(uInputTexture, (uTexMatrix * vec4(uv, 0.0, 1.0)).xy).rgb;
            }
        }
        sum /= 36.0;
        sum.a = dot(sum.rgb, vec3(0.2126, 0.7152, 0.0722));
    } else {
        float weights = 0.0;
        for (int i = -8; i <= 8; i++) {
            float weight = exp(-float(i * i) / 24.5);
            sum += texture(uInputTexture, vImageUv + uBlurStep * float(i)) * weight;
            weights += weight;
        }
        sum /= weights;
    }
    fragColor = sum;
}
