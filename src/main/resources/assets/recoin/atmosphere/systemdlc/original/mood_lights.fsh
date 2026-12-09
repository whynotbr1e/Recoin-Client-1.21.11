#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform mat4 InvViewProj;
uniform vec3 CamPos;
uniform vec2 OutSize;
uniform vec2 SourceTexel;
uniform float Threshold;
uniform float Focus;
uniform int ReversedDepth;
float ndcDepth(float depth) { return ReversedDepth !=0?depth:depth*2.0 - 1.0;}
bool depthIsFar(float depth) { return ReversedDepth==1?depth <=0.000001:depth >=0.999999;}
out vec4 OutColor;
float luminance(vec3 c) { return dot(c,vec3(0.2126,0.7152,0.0722));}
vec3 worldPosFromDepth(vec2 uv,float depth) {
vec4 clipSpace=vec4(uv*2.0 - 1.0,ndcDepth(depth),1.0);
vec4 relative=InvViewProj*clipSpace;
float invW=abs(relative.w) > 0.000001?1.0/relative.w:1.0;
return CamPos + relative.xyz*invW;
}
vec3 brighter(vec3 a,vec3 b) { return luminance(a) > luminance(b)?a:b;}
void main() {
vec2 uv=gl_FragCoord.xy/OutSize;
vec3 c=texture(Sampler0,uv + SourceTexel*vec2(-1.0,-1.0)).rgb;
c=brighter(c,texture(Sampler0,uv + SourceTexel*vec2(1.0,-1.0)).rgb);
c=brighter(c,texture(Sampler0,uv + SourceTexel*vec2(-1.0,1.0)).rgb);
c=brighter(c,texture(Sampler0,uv + SourceTexel*vec2(1.0,1.0)).rgb);
float depth=texture(Sampler1,uv).r;
if (depthIsFar(depth)) {
OutColor=vec4(0.0);
return;
}
float lum=luminance(c);
float mx=max(c.r,max(c.g,c.b));
float mn=min(c.r,min(c.g,c.b));
float sat=(mx - mn)/max(mx,0.001);
float weight=smoothstep(Threshold,Threshold + 0.18,lum)*(0.35 + 0.65*sat);
vec3 pos=worldPosFromDepth(uv,depth);
if (pos.y > 190.0) {
OutColor=vec4(0.0);
return;
}
float dist=length(pos - CamPos);
float coc=clamp((dist - Focus)/max(dist,0.001),0.0,1.0);
weight*=0.25 + 0.75*coc;
OutColor=vec4(c*weight,coc);
}