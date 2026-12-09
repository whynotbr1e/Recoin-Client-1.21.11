#version 150
layout(std140) uniform Uniforms {
    mat4 sys_InvViewProj;
    vec4 sys_CamPos;
    vec4 sys_Resolution;
    vec4 sys_Time;
    vec4 sys_SunDir;
    vec4 sys_SunScreen;
    vec4 sys_FogDensity;
    vec4 sys_FogMinHeight;
    vec4 sys_FogMaxHeight;
    vec4 sys_ViewDistance;
    vec4 sys_PalZenith;
    vec4 sys_PalHorizonWarm;
    vec4 sys_PalHorizonCool;
    vec4 sys_PalFogWarm;
    vec4 sys_PalFogCool;
    vec4 sys_PalRay;
    vec4 sys_GodRays;
    vec4 sys_Softness;
    vec4 sys_ReversedDepth;
    vec4 sys_PixelWorld;
    vec4 sys_GroundY;
    vec4 sys_Amount;
    vec4 sys_Speed;
    vec4 sys_Haze;
    vec4 sys_Grade;
    vec4 sys_Lights;
    vec4 sys_Vignette;
    vec4 sys_Rays;
    vec4 sys_Shimmer;
    vec4 sys_SkyMix;
    vec4 sys_Chroma;
    vec4 sys_Relight;
    vec4 sys_Occlusion;
    vec4 sys_SnowCover;
    vec4 sys_Ground;
    vec4 sys_MoodDetail[8];
    vec4 sys_Beams[45];
    vec4 sys_Lamps[32];
    vec4 sys_LampCount;
    vec4 sys_LampReach;
    vec4 sys_HasMap;
    vec4 sys_MapOrigin;
    vec4 sys_SkyTop;
    vec4 sys_SkyHorizon;
    vec4 sys_SkySun;
    vec4 sys_HazeColor;
    vec4 sys_ParticleColor;
    vec4 sys_ShadowTint;
    vec4 sys_LightTint;
    vec4 sys_LightDir;
    vec4 sys_LightGain;
    vec4 sys_GradeParams;
    vec4 sys_OutSize;
    vec4 sys_MaxRadius;
    vec4 sys_Gain;
    vec4 sys_SourceTexel;
    vec4 sys_Threshold;
    vec4 sys_Focus;
    vec4 sys_Step;
    vec4 sys_Mix;
    vec4 sys_Tint;
    vec4 sys_Kind;
    vec4 sys_FallDetail[8];
    mat4 sys_ViewProj;
    vec4 sys_GridOrigin;
    vec4 sys_BoxOrigin;
    vec4 sys_BoxSize;
    vec4 sys_PropDetail[8];
    vec4 sys_Props[96];
    vec4 sys_PropVerts;
    vec4 sys_ColumnBaseY;
};
#define InvViewProj sys_InvViewProj
#define CamPos sys_CamPos.xyz
#define OutSize sys_OutSize.xy
#define SourceTexel sys_SourceTexel.xy
#define Threshold sys_Threshold.x
#define Focus sys_Focus.x
#define ReversedDepth int(sys_ReversedDepth.x)
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;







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