precision highp float;

in vec2 vImageUv;
out vec4 fragColor;

// For the live camera ShaderLoader puts the sampler of the camera here instead; see there why this is not an #ifdef.
uniform sampler2D uInputTexture;

uniform mat4 uTexMatrix;

// What the same piece of film has seen before, and how much of an even mix that is. 0 only copies the picture.
uniform sampler2D uEarlier;
uniform float uShare;
// ExposureMix: 0 all count the same, 1 their light adds up, 2 the lighter one shows, 3 the darker one shows.
uniform int uMix;

vec3 lightOf(vec3 code) {
    return mix(code / 12.92, pow((code + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), code));
}

vec3 codeOf(vec3 light) {
    return mix(light * 12.92, 1.055 * pow(light, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), light));
}

void main() {
    vec3 now = texture(uInputTexture, (uTexMatrix * vec4(vImageUv, 0.0, 1.0)).xy).rgb;
    if (uShare > 0.0) {
        vec3 earlier = texture(uEarlier, vImageUv).rgb;
        if (uMix == 0) {
            now = codeOf(mix(lightOf(now), lightOf(earlier), uShare));
        } else if (uMix == 1) {
            // Film that has seen much light already hardly takes any more, so nothing burns out with a hard edge.
            now = codeOf(1.0 - (1.0 - lightOf(now)) * (1.0 - lightOf(earlier)));
        } else {
            now = uMix == 2 ? max(now, earlier) : min(now, earlier);
        }
    }
    fragColor = vec4(now, 1.0);
}
