#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec2 OutSize;
uniform float Step;
uniform float Gain;
uniform float Mix;
uniform vec3 Tint;
out vec4 OutColor;
void main() {
vec2 uv=gl_FragCoord.xy/OutSize;
float texel=1.0/OutSize.x;
vec3 sum=vec3(0.0);
float total=0.0;
for (int i=-12;i <=12;++i) {
float w=exp(-abs(float(i))*0.21);
sum +=texture(Sampler0,uv + vec2(float(i)*Step*texel,0.0)).rgb*w;
total +=w;
}
OutColor=vec4(sum/total*Gain*Tint + texture(Sampler1,uv).rgb*Mix,1.0);
}