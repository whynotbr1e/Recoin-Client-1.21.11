#version 150

in vec2 texCoord;
in vec2 texelSize;
in float offset;
out vec4 fragColor;

uniform sampler2D Sampler0;

void main() {
    vec2 halfpixel = texelSize * offset;
    vec3 sum = texture(Sampler0, texCoord).rgb * 4.0;
    sum += texture(Sampler0, texCoord - halfpixel).rgb;
    sum += texture(Sampler0, texCoord + halfpixel).rgb;
    sum += texture(Sampler0, texCoord + vec2(halfpixel.x, -halfpixel.y)).rgb;
    sum += texture(Sampler0, texCoord + vec2(-halfpixel.x, halfpixel.y)).rgb;
    fragColor = vec4(sum / 8.0, 1.0);
}
