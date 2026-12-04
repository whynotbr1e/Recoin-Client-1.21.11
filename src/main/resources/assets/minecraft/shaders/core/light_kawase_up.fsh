#version 150

in vec2 texCoord;
in vec2 texelSize;
in float offset;
out vec4 fragColor;

uniform sampler2D Sampler0;

void main() {
    vec2 off = texelSize * offset;
    vec3 sum = texture(Sampler0, texCoord + off).rgb;
    sum += texture(Sampler0, texCoord - off).rgb;
    sum += texture(Sampler0, texCoord + vec2(off.x, -off.y)).rgb;
    sum += texture(Sampler0, texCoord + vec2(-off.x, off.y)).rgb;
    sum += texture(Sampler0, texCoord + vec2(0.0, off.y * 3.0)).rgb;
    sum += texture(Sampler0, texCoord + vec2(0.0, -off.y * 3.0)).rgb;
    sum += texture(Sampler0, texCoord + vec2(-off.x * 3.0, 0.0)).rgb;
    sum += texture(Sampler0, texCoord + vec2(off.x * 3.0, 0.0)).rgb;
    fragColor = vec4(sum / 8.0, 1.0);
}
