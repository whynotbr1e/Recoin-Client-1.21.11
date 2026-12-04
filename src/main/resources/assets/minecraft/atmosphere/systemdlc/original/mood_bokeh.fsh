#version 150
uniform sampler2D Sampler0;
uniform vec2 OutSize;
uniform float MaxRadius;
uniform float Gain;
out vec4 OutColor;
void main() {
vec2 uv=gl_FragCoord.xy/OutSize;
vec2 texel=1.0/OutSize;
vec3 sum=vec3(0.0);
for (int y=-6;y <=6;++y) {
for (int x=-6;x <=6;++x) {
vec2 offset=vec2(float(x),float(y));
float r=length(offset);
vec4 s=texture(Sampler0,uv + offset*texel);
float radius=0.7 + s.a*MaxRadius;
float inside=1.0 - smoothstep(radius - 0.7,radius + 0.5,r);
float rim=1.0 + 0.6*smoothstep(radius*0.5,radius,r);
float area=3.14159*(radius + 0.25)*(radius + 0.25);
sum +=s.rgb*(inside*rim/area);
}
}
OutColor=vec4(sum*Gain,1.0);
}