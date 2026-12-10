#version 150

in vec2 texCoord;
in vec2 texelSize;
in float offset;
out vec4 fragColor;

uniform sampler2D Sampler0;

void main() {
    vec2 hp = texelSize * 0.5 * offset;

    vec4 sum = texture(Sampler0, texCoord + vec2(-hp.x * 2.0, 0.0));
    sum += texture(Sampler0, texCoord + vec2(-hp.x,  hp.y)) * 2.0;
    sum += texture(Sampler0, texCoord + vec2( 0.0,   hp.y * 2.0));
    sum += texture(Sampler0, texCoord + vec2( hp.x,  hp.y)) * 2.0;
    sum += texture(Sampler0, texCoord + vec2( hp.x * 2.0, 0.0));
    sum += texture(Sampler0, texCoord + vec2( hp.x, -hp.y)) * 2.0;
    sum += texture(Sampler0, texCoord + vec2( 0.0,  -hp.y * 2.0));
    sum += texture(Sampler0, texCoord + vec2(-hp.x, -hp.y)) * 2.0;

    fragColor = vec4((sum * 0.0833).rgb, 1.0);
}
