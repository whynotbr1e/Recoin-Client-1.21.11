#version 150
uniform sampler2D Sampler3;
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
#define Resolution sys_Resolution.xy
#define Time sys_Time.x
#define PixelWorld sys_PixelWorld.x
#define SunDir sys_SunDir.xyz
#define SunScreen sys_SunScreen.xyz
#define ViewDistance sys_ViewDistance.x
#define GroundY sys_GroundY.x
#define Amount sys_Amount.x
#define Speed sys_Speed.x
#define Haze sys_Haze.x
#define Grade sys_Grade.x
#define Lights sys_Lights.x
#define Vignette sys_Vignette.x
#define Rays sys_Rays.x
#define Shimmer sys_Shimmer.x
#define SkyMix sys_SkyMix.x
#define Chroma sys_Chroma.x
#define Relight sys_Relight.x
#define Occlusion sys_Occlusion.x
#define SnowCover sys_SnowCover.x
#define Ground sys_Ground.x
#define MoodDetail sys_MoodDetail
#define Beams sys_Beams
#define Lamps sys_Lamps
#define LampCount int(sys_LampCount.x)
#define LampReach sys_LampReach.x
#define HasMap int(sys_HasMap.x)
#define MapOrigin sys_MapOrigin.xyz
#define SkyTop sys_SkyTop.xyz
#define SkyHorizon sys_SkyHorizon.xyz
#define SkySun sys_SkySun.xyz
#define HazeColor sys_HazeColor.xyz
#define ParticleColor sys_ParticleColor.xyz
#define ShadowTint sys_ShadowTint.xyz
#define LightTint sys_LightTint.xyz
#define LightDir sys_LightDir.xyz
#define LightGain sys_LightGain.xyz
#define GradeParams sys_GradeParams.xyzw
#define ReversedDepth int(sys_ReversedDepth.x)

vec4 systemColumnFetch(sampler2D image, ivec2 p, int lod) {
    vec4 v = floor(texelFetch(image, p, lod) * 255.0 + 0.5);
    float top = (v.r + mod(v.g, 32.0) * 256.0) / 16.0 + sys_ColumnBaseY.x;
    float ground = (v.b + mod(v.a, 32.0) * 256.0) / 16.0 + sys_ColumnBaseY.x;
    return vec4(top, ground, floor(v.g / 32.0), step(128.0, v.a));
}
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;









const int Kind=1;
































float ndcDepth(float depth) { return ReversedDepth !=0?depth:depth*2.0 - 1.0;}
bool depthIsFar(float depth) { return ReversedDepth==1?depth <=0.000001:depth >=0.999999;}
float farDepth() { return ReversedDepth==1?0.000001:ReversedDepth==2?0.99999:0.999999;}
float nearDepth() { return ReversedDepth==1?1.0:0.0;}
out vec4 OutColor;
const int PARTICLE_CELLS=30;
const vec2 POISSON[8]=vec2[8](
vec2(-0.326,-0.406),vec2(-0.840,-0.074),vec2(-0.696,0.457),vec2(-0.203,0.621),
vec2(0.962,-0.195),vec2(0.473,-0.480),vec2(0.519,0.767),vec2(0.185,-0.893)
);
float saturate(float v) { return clamp(v,0.0,1.0);}
vec3 saturate3(vec3 v) { return clamp(v,vec3(0.0),vec3(1.0));}
float luminance(vec3 c) { return dot(c,vec3(0.2126,0.7152,0.0722));}
float hash12(vec2 p) {
vec3 p3=fract(vec3(p.xyx)*0.1031);
p3 +=dot(p3,p3.yzx + vec3(33.33));
return fract((p3.x + p3.y)*p3.z);
}
float hash13(vec3 p3) {
p3=fract(p3*0.1031);
p3 +=dot(p3,p3.zyx + 31.32);
return fract((p3.x + p3.y)*p3.z);
}
vec3 hash33(vec3 p3) {
p3=fract(p3*vec3(0.1031,0.1030,0.0973));
p3 +=dot(p3,p3.yxz + 33.33);
return fract((p3.xxy + p3.yxx)*p3.zyx);
}
vec4 permute4(vec4 x) {
return mod(((x*34.0) + 1.0)*x,289.0);
}
vec4 taylorInvSqrt4(vec4 r) {
return 1.79284291400159 - 0.85373472095314*r;
}
float snoise(vec3 v) {
const vec2 C=vec2(1.0/6.0,1.0/3.0);
const vec4 D=vec4(0.0,0.5,1.0,2.0);
vec3 i=floor(v + dot(v,C.yyy));
vec3 x0=v - i + dot(i,C.xxx);
vec3 g=step(x0.yzx,x0.xyz);
vec3 l=1.0 - g;
vec3 i1=min(g.xyz,l.zxy);
vec3 i2=max(g.xyz,l.zxy);
vec3 x1=x0 - i1 + C.xxx;
vec3 x2=x0 - i2 + 2.0*C.xxx;
vec3 x3=x0 - 1.0 + 3.0*C.xxx;
i=mod(i,289.0);
vec4 p=permute4(permute4(permute4(
i.z + vec4(0.0,i1.z,i2.z,1.0))
+ i.y + vec4(0.0,i1.y,i2.y,1.0))
+ i.x + vec4(0.0,i1.x,i2.x,1.0));
float n_=1.0/7.0;
vec3 ns=n_*D.wyz - D.xzx;
vec4 j=p - 49.0*floor(p*ns.z*ns.z);
vec4 x_=floor(j*ns.z);
vec4 y_=floor(j - 7.0*x_);
vec4 x=x_*ns.x + ns.yyyy;
vec4 y=y_*ns.x + ns.yyyy;
vec4 h=1.0 - abs(x) - abs(y);
vec4 b0=vec4(x.xy,y.xy);
vec4 b1=vec4(x.zw,y.zw);
vec4 s0=floor(b0)*2.0 + 1.0;
vec4 s1=floor(b1)*2.0 + 1.0;
vec4 sh=-step(h,vec4(0.0));
vec4 a0=b0.xzyw + s0.xzyw*sh.xxyy;
vec4 a1=b1.xzyw + s1.xzyw*sh.zzww;
vec3 p0=vec3(a0.xy,h.x);
vec3 p1=vec3(a0.zw,h.y);
vec3 p2=vec3(a1.xy,h.z);
vec3 p3=vec3(a1.zw,h.w);
vec4 norm=taylorInvSqrt4(vec4(dot(p0,p0),dot(p1,p1),dot(p2,p2),dot(p3,p3)));
p0*=norm.x;
p1*=norm.y;
p2*=norm.z;
p3*=norm.w;
vec4 m=max(0.6 - vec4(dot(x0,x0),dot(x1,x1),dot(x2,x2),dot(x3,x3)),0.0);
m=m*m;
return 42.0*dot(m*m,vec4(dot(p0,x0),dot(p1,x1),dot(p2,x2),dot(p3,x3)));
}
float vnoise(vec2 p) {
vec2 i=floor(p);
vec2 f=p - i;
f=f*f*(3.0 - 2.0*f);
float a=hash12(i);
float b=hash12(i + vec2(1.0,0.0));
float c=hash12(i + vec2(0.0,1.0));
float d=hash12(i + vec2(1.0,1.0));
return mix(mix(a,b,f.x),mix(c,d,f.x),f.y)*2.0 - 1.0;
}
vec3 worldPosFromDepth(vec2 uv,float depth) {
vec4 clipSpace=vec4(uv*2.0 - 1.0,ndcDepth(depth),1.0);
vec4 relative=InvViewProj*clipSpace;
float invW=abs(relative.w) > 0.000001?1.0/relative.w:1.0;
return CamPos + relative.xyz*invW;
}
vec3 worldAt(vec2 uv) {
float depth=textureLod(Sampler1,uv,0.0).r;
return worldPosFromDepth(uv,depthIsFar(depth)?farDepth():depth);
}
float sceneDistance(vec2 uv) {
float depth=textureLod(Sampler1,uv,0.0).r;
if (depthIsFar(depth)) return 4000.0;
return length(worldPosFromDepth(uv,depth) - CamPos);
}
vec3 surfaceNormal(vec2 uv,vec3 pos) {
vec2 texel=1.0/max(Resolution,vec2(1.0));
bool hasRight=uv.x + texel.x < 1.0;
bool hasLeft=uv.x - texel.x > 0.0;
bool hasUp=uv.y + texel.y < 1.0;
bool hasDown=uv.y - texel.y > 0.0;
vec3 right=hasRight?worldAt(uv + vec2(texel.x,0.0)) - pos:vec3(0.0);
vec3 left=hasLeft?pos - worldAt(uv - vec2(texel.x,0.0)):vec3(0.0);
vec3 up=hasUp?worldAt(uv + vec2(0.0,texel.y)) - pos:vec3(0.0);
vec3 down=hasDown?pos - worldAt(uv - vec2(0.0,texel.y)):vec3(0.0);
vec3 dx=!hasLeft || (hasRight && dot(right,right) < dot(left,left))?right:left;
vec3 dy=!hasDown || (hasUp && dot(up,up) < dot(down,down))?up:down;
vec3 n=cross(dx,dy);
float len=length(n);
if (len <=0.0001*length(dx)*length(dy)) return vec3(0.0,1.0,0.0);
n/=len;
return dot(n,pos - CamPos) > 0.0?-n:n;
}
float ambientOcclusion(vec2 uv,vec3 pos,vec3 normal,float dist) {
float radiusPx=clamp(0.55/(dist*PixelWorld),3.0,26.0);
float angle=hash12(gl_FragCoord.xy + vec2(3.1,7.7))*6.2831853;
float ca=cos(angle);
float sa=sin(angle);
mat2 basis=mat2(ca,sa,-sa,ca);
vec2 px=vec2(radiusPx)/max(Resolution,vec2(1.0));
float occluded=0.0;
for (int i=0;i < 8;i++) {
vec2 s=clamp(uv + basis*POISSON[i]*px,vec2(0.001),vec2(0.999));
vec3 toTap=worldAt(s) - pos;
float reach=length(toTap);
float rise=dot(toTap,normal)/max(reach,0.0001);
occluded +=saturate((rise - 0.15)/0.5)*(1.0 - smoothstep(0.7,1.6,reach));
}
return occluded/8.0;
}
vec3 vnoiseD(vec2 p) {
vec2 i=floor(p);
vec2 f=p - i;
vec2 u=f*f*(3.0 - 2.0*f);
vec2 du=6.0*f*(1.0 - f);
float a=hash12(i);
float b=hash12(i + vec2(1.0,0.0));
float c=hash12(i + vec2(0.0,1.0));
float d=hash12(i + vec2(1.0,1.0));
float k=a - b - c + d;
float v=a + (b - a)*u.x + (c - a)*u.y + k*u.x*u.y;
return vec3(v*2.0 - 1.0,vec2(b - a + k*u.y,c - a + k*u.x)*du*2.0);
}
vec3 driftNoise(vec2 xz) {
vec2 p=xz*2.2;
vec3 a=vnoiseD(p);
vec3 b=vnoiseD(p*2.3 + 7.1);
return vec3(a.x*0.65 + b.x*0.35,(a.yz*0.65 + b.yz*0.45)*2.2);
}
float heightIntegral(vec3 ro,vec3 rd,float dist,float base,float thickness) {
float k=2.0/max(thickness,1.0);
float rdy=abs(rd.y) < 0.00002?(rd.y < 0.0?-0.00002:0.00002):rd.y;
float start=exp(-clamp(k*max(ro.y - base,0.0),0.0,60.0));
float travel=1.0 - exp(clamp(-k*rdy*dist,-60.0,60.0));
return clamp(start*travel/(k*rdy),0.0,dist);
}
float henyeyGreenstein(float mu,float g) {
float g2=g*g;
return (1.0 - g2)/pow(max(1.0 + g2 - 2.0*g*mu,0.0001),1.5);
}
float godRaysMask(vec2 uv,vec2 sunUv,float jitter) {
vec2 stepUv=(sunUv - uv)/16.0;
vec2 pos=uv + stepUv*jitter;
float sum=0.0;
float weight=1.0;
float total=0.0;
for (int i=0;i < 16;i++) {
vec2 s=clamp(pos,vec2(0.001),vec2(0.999));
sum +=(depthIsFar(textureLod(Sampler1,s,0.0).r)?1.0:0.0)*weight;
total +=weight;
weight*=0.925;
pos +=stepUv;
}
return sum/max(total,0.0001);
}
vec3 sampleSceneSoft(vec2 uv,float radiusPx) {
vec3 center=textureLod(Sampler0,uv,0.0).rgb;
if (radiusPx < 0.5) return center;
vec2 px=vec2(radiusPx)/max(Resolution,vec2(1.0));
vec3 acc=center*0.2;
for (int i=0;i < 8;i++) {
vec2 s=clamp(uv + POISSON[i]*px,vec2(0.001),vec2(0.999));
acc +=textureLod(Sampler0,s,0.0).rgb*0.1;
}
return acc;
}
const vec3 MOON_DIR=vec3(0.0181,0.3873,0.9218);
const float FUJI_AZ=2.3;
const float FUJI_DIST=6000.0;
const float FUJI_R=3000.0;
const float FUJI_H=1000.0;
const float FUJI_BASE=-60.0;
float fujiHeight(vec2 p,out float groove) {
float r=length(p)/FUJI_R;
float h=FUJI_H*pow(max(1.0 - r,0.0),1.9);
h=min(h,FUJI_H*0.93) - FUJI_H*0.025*(1.0 - smoothstep(0.0,0.035,r));
float ang=atan(p.y,p.x);
float wave=vnoise(vec2(ang*4.0,r*6.0))*2.5;
groove=(1.0 - smoothstep(0.0,0.45,abs(sin(ang*23.0 + wave))))
*smoothstep(0.03,0.2,r)*(1.0 - smoothstep(0.5,0.9,r));
h -=FUJI_H*0.035*groove;
h +=FUJI_H*0.07*(vnoise(p/520.0)*0.6 + vnoise(p/190.0)*0.4)
*smoothstep(0.3,0.8,r)*(1.0 - smoothstep(0.8,1.0,r));
return h + FUJI_BASE;
}
vec4 fuji(vec3 rd) {
float s=length(rd.xz);
if (s < 0.001 || rd.y > 0.2 || rd.y < -0.03) return vec4(0.0);
vec2 d2=rd.xz/s;
vec2 centre=vec2(cos(FUJI_AZ),sin(FUJI_AZ))*FUJI_DIST;
float b=dot(centre,d2);
float disc=b*b - (dot(centre,centre) - FUJI_R*FUJI_R);
if (disc <=0.0) return vec4(0.0);
float u=max(b - sqrt(disc),0.0);
float uEnd=b + sqrt(disc);
float rise=rd.y/s;
float envPrev=u;
for (int i=0;i < 64;++i) {
float r=length(d2*u - centre)/FUJI_R;
float bound=u*rise - (FUJI_H*min(pow(max(1.0 - r,0.0),1.9),0.93) + 70.0 + FUJI_BASE);
if (bound < 1.5*u*PixelWorld) break;
envPrev=u;
u +=max(bound*0.45,4.0 + u*0.002);
if (u > uEnd) return vec4(0.0);
}
u=envPrev;
float groove;
float best=1.0e9;
float bestU=u;
float prevU=u;
float prevGap=1.0e9;
bool hit=false;
for (int i=0;i < 64;++i) {
float gap=u*rise - fujiHeight(d2*u - centre,groove);
if (gap < 0.0) {
hit=true;
u=prevGap < 1.0e8?prevU + (u - prevU)*prevGap/max(prevGap - gap,0.0001):u;
break;
}
float pixels=gap/max(u*PixelWorld,0.0001);
if (pixels < best) {
best=pixels;
bestU=u;
}
prevU=u;
prevGap=gap;
u +=max(gap*0.45,4.0 + u*0.002);
if (u > uEnd) break;
}
float alpha=hit?1.0:1.0 - smoothstep(0.0,1.5,best);
if (alpha <=0.0) return vec4(0.0);
if (!hit) u=bestU;
vec2 p=d2*u - centre;
float h=fujiHeight(p,groove);
float unused;
const float e=8.0;
float hx=fujiHeight(p + vec2(e,0.0),unused);
float hz=fujiHeight(p + vec2(0.0,e),unused);
vec3 n=normalize(vec3(h - hx,e,h - hz));
float relH=saturate((h - FUJI_BASE)/FUJI_H);
float line=0.56 + 0.06*vnoise(p/160.0) - groove*0.12;
float snow=smoothstep(line,line + 0.05,relH)*smoothstep(0.35,0.65,n.y);
vec3 albedo=mix(vec3(0.17,0.15,0.21),vec3(0.88,0.88,0.96),snow);
float lit=max(dot(n,MOON_DIR),0.0);
vec3 light=vec3(0.75,0.78,0.95)*lit*0.9 + SkyTop*1.2
+ vec3(0.30,0.18,0.26)*(0.6 - 0.4*n.y);
vec3 col=albedo*light;
return vec4(mix(col,SkyHorizon*0.85,0.2 + 0.4*(1.0 - relH)),alpha);
}
const float PAGODA_AZ=2.75;
float nearHills(vec2 d) {
return 0.002 + 0.026*smoothstep(0.2,0.85,0.5 + 0.5*(vnoise(d*7.0 + 41.0)*0.7 + vnoise(d*19.0 + 7.0)*0.3));
}
vec3 sakuraHorizon(vec3 rd,vec3 grad) {
float s=length(rd.xz);
float e=rd.y/max(s,0.001);
if (e > 0.08 || e < -0.02) return grad;
vec2 d=rd.xz/max(s,0.001);
float pix=1.5*PixelWorld;
float far=0.008 + 0.034*pow(0.5 + 0.5*(vnoise(d*5.0 + 3.0)*0.7 + vnoise(d*13.0 + 11.0)*0.3),1.6);
vec3 farCol=mix(SkyHorizon*0.78,vec3(0.22,0.16,0.30),0.35);
grad=mix(grad,farCol,smoothstep(-pix,pix,far - e));
float near=nearHills(d) + 0.0015*(0.5 + 0.5*vnoise(d*160.0));
vec3 nearCol=mix(SkyHorizon*0.5,vec3(0.07,0.05,0.10),0.62);
grad=mix(grad,nearCol,smoothstep(-pix,pix,near - e));
vec2 toward=vec2(cos(PAGODA_AZ),sin(PAGODA_AZ));
const float H=0.05;
float qx=(toward.x*d.y - toward.y*d.x)/H;
if (dot(d,toward) <=0.0 || abs(qx) >=0.3) return grad;
vec2 q=vec2(qx,(e - nearHills(toward) + 0.002)/H);
if (q.y > -0.08 && q.y < 1.05) {
float x=abs(q.x);
float body=(x < 0.17 && q.y < 0.0)?1.0:0.0;
float window=0.0;
for (int i=0;i < 5;++i) {
float fi=float(i);
float y0=fi*0.155;
float wb=0.115*(1.0 - 0.09*fi);
float wr=0.235*(1.0 - 0.1*fi);
float ry=q.y - y0;
if (ry >=0.0 && ry < 0.155) {
if (x < wb && ry < 0.1) {
body=1.0;
float lit=step(0.45,fract(fi*0.618 + 0.3));
window=max(window,lit*step(x,0.03)*step(0.025,ry)*step(ry,0.075));
}
float t=x/wr;
float under=0.1 - 0.035*t*t*t*t + 0.008;
float over=0.155 - 0.05*t;
if (t < 1.0 && ry > under - 0.012*(1.0 - t) && ry < over) body=1.0;
}
}
if (q.y > 0.775 && q.y < 1.0) {
float ring=0.016 + 0.012*step(0.5,fract((q.y - 0.8)*45.0))*step(q.y,0.95);
if (x < ring) body=1.0;
}
vec3 tower=mix(vec3(0.05,0.035,0.06),SkyHorizon*0.5,0.35);
tower=mix(tower,vec3(1.0,0.62,0.30)*(0.8 + 0.2*sin(Time*2.3 + q.y*30.0)),window);
grad=mix(grad,tower,body);
}
return grad;
}
vec3 nightStars(vec3 rd,vec3 grad);
vec3 sakuraSky(vec3 rd,vec3 grad,float up) {
grad +=vec3(1.0,0.42,0.62)*pow(1.0 - up,8.0)*0.14*smoothstep(-0.15,0.0,rd.y);
float stars=MoodDetail[0].z;
if (stars > 0.0) grad=mix(grad,nightStars(rd,grad),stars);
float clouds=MoodDetail[0].y;
float moonDot=dot(rd,MOON_DIR);
if (moonDot > 0.99) {
vec3 moonRight=normalize(cross(MOON_DIR,vec3(0.0,1.0,0.0)));
vec3 moonUp=cross(moonRight,MOON_DIR);
vec2 face=vec2(dot(rd,moonRight),dot(rd,moonUp))/0.032;
float r=length(face);
float apart=max(2.0*(1.0 - moonDot),0.0);
float ang=sqrt(apart);
float red=(ang - 0.05)/0.012,green=(ang - 0.085)/0.014;
vec3 corona=vec3(0.70,0.80,1.0)*exp(-ang/0.018)*0.16
+ vec3(1.0,0.55,0.45)*exp(-red*red)*0.08
+ vec3(0.55,0.95,0.70)*exp(-green*green)*0.04;
grad +=corona*(0.4 + 1.6*clouds);
grad +=vec3(1.0,0.82,0.90)*exp(-apart*260.0)*0.22;
if (r < 1.0) {
float disc=1.0 - smoothstep(0.93,1.0,r);
float maria=vnoise(face*2.5 + 3.0)*0.5 + vnoise(face*6.0 + 9.0)*0.25;
grad=mix(grad,vec3(1.0,0.95,0.90)*(0.86 + 0.14*maria),disc);
}
}
if (MoodDetail[0].w > 0.5) {
vec4 volcano=fuji(rd);
grad=mix(grad,volcano.rgb,volcano.a);
}
if (MoodDetail[1].w > 0.5) grad=sakuraHorizon(rd,grad);
if (rd.y > 0.02 && clouds > 0.0) {
vec2 p=rd.xz/(rd.y + 0.25)*0.7 + vec2(Time*0.008,Time*0.003);
float wisp=smoothstep(0.25,0.85,snoise(vec3(p,1.7)))*smoothstep(0.02,0.2,rd.y);
float rim=wisp*(1.0 - wisp)*4.0*pow(saturate(moonDot),60.0);
grad=mix(grad,mix(SkyTop,vec3(0.95,0.62,0.78),0.55),wisp*clouds);
grad +=vec3(0.85,0.88,1.0)*rim*0.5*min(clouds*2.5,1.0);
}
return grad;
}
vec3 nightStars(vec3 rd,vec3 grad) {
if (rd.y <=0.0) return grad;
vec3 sp=rd*220.0;
vec3 starCell=floor(sp);
float star=hash13(starCell);
if (star > 0.9975) {
vec3 at=starCell + 0.5 + (hash33(starCell) - 0.5)*0.6;
float twinkle=0.6 + 0.4*sin(Time*(1.5 + star*40.0) + star*90.0);
grad +=vec3(1.0,0.92,0.96)*(1.0 - smoothstep(0.0,0.35,length(sp - at)))
*twinkle*smoothstep(0.08,0.3,rd.y)*0.9;
}
return grad;
}
vec3 snowSky(vec3 rd,vec3 grad) {
if (rd.y <=0.0) return grad;
vec2 p=rd.xz/(rd.y + 0.18)*1.1 + vec2(Time*0.02,Time*0.007);
float c=snoise(vec3(p,Time*0.03))*0.6 + snoise(vec3(p*2.6,5.0 - Time*0.04))*0.4;
float cloud=smoothstep(-0.35,0.55,c)*smoothstep(0.0,0.12,rd.y);
return mix(grad,grad*vec3(0.80,0.82,0.86),cloud*0.55);
}
const vec2 HALLOW_WIND=vec2(0.8336,0.5524);
float hallowHashUnit(uint h) {
h ^=h >> 16u;
h*=0x7FEB352Du;
h ^=h >> 15u;
h*=0x846CA68Bu;
h ^=h >> 16u;
return float(h >> 8u)*(1.0/16777216.0);
}
float hallowCell(vec3 c,uint salt) {
uvec3 u=uvec3(ivec3(c) + 65536);
return hallowHashUnit((u.x*0x8DA6B343u) ^ (u.y*0xD8163841u) ^ (u.z*0xCB1AB31Fu) ^ (salt*0x9E3779B9u));
}
vec3 hallowCell3(vec3 c,uint salt) {
return vec3(hallowCell(c,salt),hallowCell(c,salt + 1u),hallowCell(c,salt + 2u));
}
float hallowPhase(float mu,float g) {
float g2=g*g;
return (1.0 - g2)/pow(max(1.0 + g2 - 2.0*g*mu,0.0001),1.5);
}
float hallowNoise(vec2 p) {
vec2 i=floor(p);
vec2 f=p - i;
f=f*f*(3.0 - 2.0*f);
uvec2 c=uvec2(ivec2(i) + 65536);
uint x0=c.x*0x8DA6B343u;
uint x1=x0 + 0x8DA6B343u;
uint y0=c.y*0xD8163841u;
uint y1=y0 + 0xD8163841u;
float a=hallowHashUnit(x0 ^ y0);
float b=hallowHashUnit(x1 ^ y0);
float c0=hallowHashUnit(x0 ^ y1);
float d=hallowHashUnit(x1 ^ y1);
return mix(mix(a,b,f.x),mix(c0,d,f.x),f.y)*2.0 - 1.0;
}
const vec4 HALLOW_MARE[10]=vec4[10](
vec4(-0.27,0.47,0.30,0.25),
vec4(-0.68,0.10,0.21,0.46),
vec4(0.26,0.44,0.19,0.19),
vec4(0.43,0.12,0.25,0.20),
vec4(0.80,0.30,0.08,0.14),
vec4(0.70,-0.18,0.13,0.22),
vec4(-0.24,-0.37,0.21,0.15),
vec4(-0.55,-0.40,0.10,0.10),
vec4(-0.04,0.22,0.24,0.10),
vec4(0.00,0.80,0.45,0.07)
);
const float HALLOW_MARE_TONE[10]=float[10](0.72,0.77,0.70,0.69,0.66,0.75,0.80,0.77,0.82,0.84);
const vec2 HALLOW_TYCHO=vec2(-0.12,-0.70);
const vec2 HALLOW_COPERNICUS=vec2(-0.33,0.17);
const vec2 HALLOW_KEPLER=vec2(-0.61,0.14);
vec3 hallowMoonColor() {
vec3 c=SkySun/max(luminance(SkySun),0.001)*0.92;
return c*mix(vec3(1.0,0.74,0.48),vec3(1.0),smoothstep(0.0,0.35,normalize(SunDir).y));
}
float hallowFlash(out float bearing) {
float x=MoodDetail[2].x;
bearing=0.0;
if (x < 0.0) return 0.0;
float k=floor(x);
bearing=hallowCell(vec3(k,0.0,0.0),7u)*6.2831853 - 3.14159265;
return min(fract(x)/0.999,1.0);
}
float hallowFlashNear(vec3 rd,float bearing) {
float apart=atan(rd.z,rd.x) - bearing;
apart=mod(apart + 3.14159265,6.2831853) - 3.14159265;
return exp(-apart*apart*6.0);
}
vec4 hallowMoonDisc(vec3 rd,bool fine) {
float radius=MoodDetail[1].x;
if (radius <=0.0) return vec4(0.0);
vec3 m=normalize(SunDir);
if (dot(rd,m) < cos(radius*1.3)) return vec4(0.0);
vec3 right=normalize(cross(m,vec3(0.0,1.0,0.0)));
vec3 up=cross(right,m);
vec2 face=vec2(dot(rd,right),dot(rd,up))/radius;
float r=length(face);
float px=PixelWorld/radius;
float cover=1.0 - smoothstep(1.0 - px,1.0 + px,r);
if (cover <=0.0) return vec4(0.0);
float pixels=1.0/max(px,0.0001);
float ragged=fine?smoothstep(25.0,40.0,pixels):0.0;
float sea=1.0e3;
float tone=0.0;
for (int i=0;i < 10;++i) {
vec4 mare=HALLOW_MARE[i];
float sd=(length((face - mare.xy)/mare.zw) - 1.0)*min(mare.z,mare.w);
sd +=0.045*hallowNoise(face*4.5 + float(i)*7.3);
if (ragged > 0.0) sd +=ragged*0.025*hallowNoise(face*12.0 + float(i)*3.7);
float h=saturate(0.5 + 0.5*(sea - sd)/0.15);
sea=mix(sea,sd,h) - 0.15*h*(1.0 - h);
tone=mix(tone,0.55 + (HALLOW_MARE_TONE[i] - 0.66)*(0.10/0.18),h);
}
float albedo=mix(1.0,tone,1.0 - smoothstep(-0.08,0.06 + px,sea));
albedo*=0.93 + 0.07*hallowNoise(face*4.0 + 17.0);
vec2 toTycho=face - HALLOW_TYCHO;
float tycho=length(toTycho);
albedo +=0.32*exp(-tycho*tycho/0.0016);
vec2 toCopernicus=face - HALLOW_COPERNICUS;
albedo +=0.20*exp(-dot(toCopernicus,toCopernicus)/0.0012);
vec2 toKepler=face - HALLOW_KEPLER;
albedo +=0.14*exp(-dot(toKepler,toKepler)/0.0008);
float rays=fine?smoothstep(30.0,60.0,pixels):0.0;
if (rays > 0.0) {
float a=atan(toTycho.y,toTycho.x);
albedo +=rays*0.10*pow(abs(cos(8.0*a + 0.6)),40.0)*exp(-tycho/0.55)
*smoothstep(0.06,0.15,tycho);
}
float limb=0.9 + 0.1*sqrt(max(1.0 - r*r,0.0));
return vec4(hallowMoonColor()*min(albedo,1.2)*limb,cover);
}
vec3 hallowHalo(float ang,vec3 moonCol,float cloud) {
float halo=MoodDetail[1].y;
if (halo <=0.0 || MoodDetail[1].x <=0.0) return vec3(0.0);
float aureole=(exp(-ang/0.025)*0.25 + exp(-ang/0.12)*0.06)*(1.0 - 0.5*cloud);
float x=(ang - 0.384)/0.010;
vec3 ring=mix(vec3(1.0,0.70,0.52),vec3(0.86,0.92,1.0),smoothstep(-1.2,1.2,x))*exp(-x*x)*0.035;
return (moonCol*aureole + ring*luminance(moonCol))*halo;
}
vec2 hallowCloudUv(vec3 rd) {
return (rd.xz/(rd.y + 0.12)*0.9 + HALLOW_WIND*(Time*0.008*Speed))*2.4;
}
float hallowClouds(vec2 p,int octaves,bool warp,float contrast) {
float lo=mix(0.75,-0.2,MoodDetail[1].w);
float hi=lo + 0.28;
if (warp) p +=vec2(hallowNoise(p*0.35 + 3.1),hallowNoise(p*0.35 + 7.7))*0.9;
float total=octaves <=2?0.81:(octaves==3?1.0022:1.1214);
float scale=0.5*contrast/total;
float rest=total;
float n=0.0;
float amp=0.5;
for (int i=0;i < 4;++i) {
if (i >=octaves) break;
n +=hallowNoise(p)*amp;
rest -=amp;
if (0.5 + (n + rest)*scale <=lo) return 0.0;
if (0.5 + (n - rest)*scale >=hi) return 1.0;
p=mat2(0.8,0.6,-0.6,0.8)*p*2.07 + vec2(1.7,9.2);
amp*=0.62;
}
return smoothstep(lo,hi,0.5 + n*scale);
}
vec3 hallowStars(vec3 rd,float ang) {
float share=MoodDetail[1].z;
if (share <=0.0 || rd.y <=0.0) return vec3(0.0);
float seen=smoothstep(0.08,0.45,ang)*smoothstep(0.0,0.18,rd.y);
vec3 col=vec3(0.0);
vec3 sp=rd*220.0;
vec3 cell=floor(sp);
float star=hallowCell(cell,31u);
float rare=0.0045*share + 0.012*share*share;
if (star > 1.0 - rare && seen > 0.0) {
vec3 h=hallowCell3(cell,32u);
vec3 at=cell + 0.5 + (h - 0.5)*0.6;
float u=(star - (1.0 - rare))/rare;
float bright=0.12 + 0.9*pow(u,5.0);
vec3 tint=mix(vec3(1.0,0.80,0.62),vec3(0.80,0.87,1.0),h.x);
float twinkle=1.0 - mix(0.2,0.6,1.0 - rd.y)*(0.5 + 0.5*sin(Time*(6.0 + 12.0*h.y) + h.z*60.0));
float size=max(0.35,0.9*220.0*PixelWorld);
float core=1.0 - smoothstep(0.0,size,length(sp - at));
col=tint*(bright*twinkle*core*seen*0.35/size);
}
vec3 planet=normalize(vec3(0.30,0.45,-0.84));
float off=max(1.0 - dot(rd,planet),0.0);
col +=vec3(1.0,0.92,0.80)*0.9*exp(-off/(PixelWorld*PixelWorld*0.9))*min(share*4.0,1.0);
return col;
}
vec3 hallowMeteor(vec3 rd) {
float often=MoodDetail[2].w;
if (often <=0.0 || rd.y < 0.15) return vec3(0.0);
float epoch=floor(Time/23.0);
if (hallowCell(vec3(epoch,0.0,0.0),41u) >=often) return vec3(0.0);
vec3 h=hallowCell3(vec3(epoch,0.0,0.0),42u);
float t=(Time - epoch*23.0 - h.x*22.0)/0.7;
if (t < 0.0 || t > 1.0) return vec3(0.0);
float az=h.y*6.2831853;
float el=0.55 + 0.5*h.z;
vec3 start=vec3(cos(az)*cos(el),sin(el),sin(az)*cos(el));
vec3 down=normalize(vec3(0.0,-1.0,0.0) + start*start.y);
float turn=(hallowCell(vec3(epoch,0.0,0.0),45u) - 0.5)*2.0;
vec3 dir=normalize(down*cos(turn) + cross(start,down)*sin(turn));
vec3 head=normalize(start + dir*(0.28*t));
if (dot(rd,head) < 0.99) return vec3(0.0);
dir=normalize(dir - head*dot(dir,head));
vec3 rel=rd - head*dot(rd,head);
float along=dot(rel,dir);
float across=length(rel - dir*along);
float tail=0.015 + 0.11*sin(3.14159265*t);
float width=max(0.0007,PixelWorld*0.7);
float line=exp(-across*across/(width*width))
*(along < 0.0?sqrt(1.0 - saturate(-along/tail)):exp(-along*along/(width*width)));
return vec3(0.85,0.92,1.0)*(line*sin(3.14159265*t)*2.0);
}
float hallowSegment(vec2 p,vec2 a,vec2 b) {
vec2 pa=p - a;
vec2 ba=b - a;
float h=clamp(dot(pa,ba)/max(dot(ba,ba),1.0e-10),0.0,1.0);
return length(pa - ba*h);
}
vec4 hallowHorizon(vec3 rd,vec3 grad) {
float share=MoodDetail[2].y;
if (share <=0.0 || rd.y < -0.03 || rd.y > 0.036) return vec4(0.0);
float az=atan(rd.z,rd.x);
float y=rd.y;
float pw=PixelWorld;
float tall=sqrt(share);
float ridge=(0.003 + 0.008*(hallowNoise(vec2(az*3.0,7.7))*0.7 + hallowNoise(vec2(az*11.0,2.2))*0.3 + 0.4))*tall;
float hill=(0.007 + 0.009*hallowNoise(vec2(az*5.0,1.3)) + 0.004*hallowNoise(vec2(az*17.0,5.1)))*tall;
float far=1.0 - smoothstep(ridge - pw,ridge + pw,y);
float near=1.0 - smoothstep(hill - pw,hill + pw,y);
if (y < hill + 0.02 && y > hill - 0.004) {
const float cellW=0.012;
float cell=floor(az/cellW);
float d=1.0;
float crown=0.0;
for (int k=-1;k <=1;++k) {
float id=cell + float(k);
vec3 h=hallowCell3(vec3(id,0.0,0.0),51u);
if (h.x >=0.55*share) continue;
float size=0.008 + 0.008*h.z;
vec2 p=vec2(az - (id + 0.2 + 0.6*h.y)*cellW,y - hill + 0.002);
vec2 top=vec2((h.y - 0.5)*0.15*size,size);
float tree=hallowSegment(p,vec2(0.0),top) - mix(0.0005,0.00025,saturate(p.y/size));
for (int b=0;b < 4;++b) {
float fb=float(b);
vec2 from=top*(0.38 + 0.15*fb);
float side=mod(fb + floor(h.z*2.0),2.0) < 0.5?-1.0:1.0;
float reach=size*(0.48 - 0.07*fb)*(0.8 + 0.4*fract(h.z*7.0 + fb*0.37));
tree=min(tree,hallowSegment(p,from,from + vec2(side*0.7,0.75)*reach) - 0.00022);
}
d=min(d,tree);
vec2 q=(p - top*0.78)/vec2(size*0.42,size*0.32);
crown=max(crown,(1.0 - smoothstep(0.4,1.0,length(q)))*0.4);
}
near=max(near,max(1.0 - smoothstep(-0.5*pw,0.5*pw,d),crown));
}
vec3 dark=mix(vec3(0.008,0.010,0.016),SkyHorizon,0.2);
vec3 col=mix(mix(dark,grad,0.5),dark,near);
float cover=max(far,near);
col=mix(col,grad,1.0 - smoothstep(-0.03,0.004,y));
return vec4(col,cover);
}
vec3 halloweenSky(vec3 rd,vec3 grad) {
vec3 m=normalize(SunDir);
float mu=dot(rd,m);
float ang=acos(clamp(mu,-1.0,1.0));
vec3 moonCol=hallowMoonColor();
float quality=MoodDetail[6].w;
float bearing;
float flash=hallowFlash(bearing);
float flashNear=flash > 0.0?flash*hallowFlashNear(rd,bearing):0.0;
grad +=vec3(0.75,0.8,1.0)*(0.06*flashNear*(1.0 - smoothstep(0.0,0.3,abs(rd.y))));
float cloud=0.0;
if (rd.y > 0.0 && MoodDetail[1].w > 0.0) {
cloud=hallowClouds(hallowCloudUv(rd),2 + int(quality + 0.5),quality > 0.5,smoothstep(0.0,0.1,rd.y))
*smoothstep(0.0,0.05,rd.y);
}
vec3 sky=grad + hallowStars(rd,ang) + hallowMeteor(rd);
vec4 disc=hallowMoonDisc(rd,true);
sky=mix(sky,disc.rgb,disc.a);
sky +=hallowHalo(ang,moonCol,cloud);
if (cloud > 0.0) {
float through=exp(-4.0*cloud);
vec3 body=mix(vec3(0.085,0.093,0.118),vec3(0.06,0.066,0.085),smoothstep(0.5,1.0,cloud));
body +=moonCol*((mu > 0.5?hallowPhase(mu,0.65):0.6)*0.004*(1.0 - 0.6*cloud));
body +=vec3(0.75,0.8,1.0)*(0.9*flashNear*cloud*(1.0 - smoothstep(0.05,0.45,rd.y)));
float edge=4.0*cloud*(1.0 - cloud);
vec3 lining=mu > 0.9?moonCol*(edge*(pow(mu,400.0)*1.1 + pow(mu,40.0)*0.12)):vec3(0.0);
if (ang < 0.06) {
float veil=edge*(1.0 - smoothstep(0.03,0.06,ang));
vec3 rings=0.5 + 0.5*cos(ang/0.012*6.2831853 - vec3(0.0,0.8,1.6));
lining +=moonCol*rings*(veil*0.12*exp(-ang/0.03));
}
sky=sky*through + body*(1.0 - through) + lining;
}
vec4 horizon=hallowHorizon(rd,grad);
return mix(sky,horizon.rgb,horizon.a);
}
vec3 halloweenSkyCheap(vec3 rd) {
vec3 m=normalize(SunDir);
float mu=dot(rd,m);
float up=saturate(rd.y);
float sunOn=saturate(luminance(SkySun)*4.0);
vec3 grad=mix(SkyHorizon,SkyTop,pow(up,0.5));
grad=mix(grad,SkySun,sunOn*pow(saturate(mu*0.5 + 0.5),5.0)*pow(1.0 - up,3.0)*0.5);
grad +=hallowHalo(acos(clamp(mu,-1.0,1.0)),hallowMoonColor(),0.0);
vec4 disc=hallowMoonDisc(rd,false);
return mix(grad,disc.rgb,disc.a);
}
const vec3 STORM_FLASH=vec3(0.80,0.85,1.0);
const vec2 STORM_WIND=vec2(0.8,0.6);
float stormGlow(vec3 rd) {
float bearing=MoodDetail[1].x;
float top=MoodDetail[1].y;
vec3 at=vec3(cos(bearing)*cos(top),sin(top),sin(bearing)*cos(top));
return exp(-2.0*(1.0 - dot(rd,at))/mix(0.12,0.7,MoodDetail[1].z));
}
float stormAir(vec3 rd) {
float light=MoodDetail[1].w;
return light > 0.0?light*(0.12 + 0.38*stormGlow(rd)):0.0;
}
vec2 stormDeckUv(vec3 rd) {
return rd.xz/(rd.y + 0.1)*1.3 + STORM_WIND*(Time*(0.02 + 0.04*MoodDetail[2].z)*Speed);
}
float stormDeck(vec2 p,float detail) {
p +=vec2(vnoise(p*0.4 + 3.1),vnoise(p*0.4 + 7.7))*0.75;
float n=vnoise(p)*0.5;
p=mat2(0.8,0.6,-0.6,0.8)*p*2.03 + 11.0;
n +=vnoise(p)*0.26;
if (detail > 0.0) {
p=mat2(0.8,0.6,-0.6,0.8)*p*2.03 + 23.0;
n +=vnoise(p)*0.14*detail;
p=mat2(0.8,0.6,-0.6,0.8)*p*2.03 + 5.0;
n +=vnoise(p)*0.07*detail;
}
return n;
}
vec3 stormCurtains(vec3 rd,vec3 sky,float lit) {
if (rd.y > 0.18 || rd.y < -0.05) return sky;
float flat2=length(rd.xz);
vec2 around=rd.xz/max(flat2,0.0001);
float rain=MoodDetail[2].y;
float veil=smoothstep(0.15,0.6,vnoise(around*1.7 + vec2(Time*0.003,0.0))*0.6
+ vnoise(around*5.0 + 4.0)*0.4 + 0.3*rain);
if (veil <=0.0) return sky;
float e=rd.y/max(flat2,0.0001);
float lean=(around.x*STORM_WIND.y - around.y*STORM_WIND.x)*MoodDetail[2].z*1.5*e;
vec2 combed=vec2(around.x*cos(lean) - around.y*sin(lean),around.x*sin(lean) + around.y*cos(lean));
float comb=0.55 + 0.45*snoise(vec3(combed*40.0,e*5.0 + Time*0.6));
float hang=(1.0 - smoothstep(0.05,0.18,e))*smoothstep(-0.05,0.0,e);
return mix(sky,SkyTop*0.65 + STORM_FLASH*(lit*0.6),veil*comb*hang*(0.3 + 0.35*rain));
}
vec3 stormSky(vec3 rd,vec3 grad) {
float flash=MoodDetail[0].x;
float lit=flash > 0.0?flash*(stormGlow(rd) + 0.3*MoodDetail[3].x*MoodDetail[1].z):0.0;
if (rd.y > -0.02) {
float n=stormDeck(stormDeckUv(rd),smoothstep(0.04,0.2,rd.y));
float body=smoothstep(-0.5,0.45,n);
vec3 deck=mix(SkyHorizon*0.8,SkyTop*0.55,body) + STORM_FLASH*(lit*(0.3 + 0.9*body));
if (rd.y > 0.015) {
vec2 p=rd.xz/(rd.y + 0.04)*2.0 + STORM_WIND*(Time*(0.06 + 0.12*MoodDetail[2].z)*Speed);
vec2 q=vec2(dot(p,STORM_WIND)*0.55,dot(p,vec2(-STORM_WIND.y,STORM_WIND.x))*1.3);
float torn=vnoise(q)*0.55 + vnoise(q*2.3 + 9.0)*0.3 + vnoise(q*5.1 + 2.0)*0.15;
float rag=smoothstep(0.05,0.5,torn)*smoothstep(0.015,0.1,rd.y)*(1.0 - smoothstep(0.3,0.7,rd.y));
deck=mix(deck,SkyTop*0.42 + STORM_FLASH*(lit*0.3),rag*0.6);
}
float low=1.0 - smoothstep(0.0,0.2,rd.y);
grad=mix(deck,grad + STORM_FLASH*(lit*0.5),low*low);
}
return stormCurtains(rd,grad,lit);
}
vec3 stormSkyCheap(vec3 rd) {
vec3 grad=mix(SkyHorizon,SkyTop*0.75,pow(saturate(rd.y),0.5));
float flash=MoodDetail[0].x;
return flash > 0.0?grad + STORM_FLASH*(flash*stormGlow(rd)*0.6):grad;
}
float stormDraw(float key,float n) {
return hash12(vec2(key*3.17 + n*0.731,n*1.37 + key*0.017 + 0.5));
}
vec2 stormBoltLine(float s,float key,float salt) {
float u=clamp(s,0.0,1.0)*8.0;
float i=min(floor(u),7.0);
float walk=0.0;
for (int j=0;j < 8;++j) {
if (float(j) >=i) break;
walk +=stormDraw(key,salt + float(j)) - 0.5;
}
float run=stormDraw(key,salt + i) - 0.5;
float lean=(stormDraw(key,salt + 9.0) - 0.5)*0.4;
float v=clamp(s,0.0,1.0)*29.0;
float k=min(floor(v),28.0);
float a=stormDraw(key,salt + 20.0 + k) - 0.5;
float b=stormDraw(key,salt + 21.0 + k) - 0.5;
float kink=smoothstep(0.0,0.05,s)*0.03;
return vec2((walk + run*(u - i))*0.18 + lean*s + mix(a,b,v - k)*kink,
run*1.44 + lean + (b - a)*kink*29.0);
}
vec3 stormBolt(vec3 color,vec3 rd,float shown) {
float light=MoodDetail[0].z;
if (light <=0.0 || shown <=0.0) return color;
float top=MoodDetail[1].y;
float height=top + 0.02;
float el=asin(clamp(rd.y,-1.0,1.0));
float s=(top - el)/height;
if (s < 0.0 || s > 1.0) return color;
float az=atan(rd.z,rd.x);
float x=(mod(az - MoodDetail[1].x + 3.14159265,6.2831853) - 3.14159265)*cos(el)/height;
float px=PixelWorld/height;
if (abs(x) > 0.8 + 24.0*px) return color;
float key=MoodDetail[0].y;
float drawn=1.0 - smoothstep(MoodDetail[0].w - 0.02,MoodDetail[0].w,s);
float width=max(mix(0.002,0.005,MoodDetail[1].z),0.7*px);
float glowWidth=5.0*px;
vec2 line=stormBoltLine(s,key,0.0);
float d=abs(x - line.x)/sqrt(1.0 + line.y*line.y);
float emerge=smoothstep(0.0,0.07,s)*drawn;
float core=exp(-d*d/(width*width))*emerge;
float glow=exp(-d/glowWidth)*emerge;
for (int b=0;b < 3;++b) {
float fb=float(b);
if (stormDraw(key,40.0 + fb) > 0.75) continue;
float from=0.1 + 0.5*stormDraw(key,44.0 + fb);
float span=(0.25 + 0.45*stormDraw(key,48.0 + fb))*(1.0 - from);
float t=(s - from)/span;
if (t <=0.0 || t >=1.0) continue;
float spread=(0.25 + 0.5*stormDraw(key,52.0 + fb))*(stormDraw(key,56.0 + fb) < 0.5?-1.0:1.0);
vec2 own=stormBoltLine(t,key,100.0 + fb*40.0);
float slope=spread + own.y;
float bd=abs(x - stormBoltLine(from,key,0.0).x - spread*(s - from) - own.x*span)
/sqrt(1.0 + slope*slope);
float fade=(1.0 - t)*(1.0 - t)*drawn;
core +=exp(-bd*bd/(width*width*0.36))*fade*0.7;
glow +=exp(-bd/(glowWidth*0.7))*fade*0.5;
}
vec3 bolt=vec3(1.0,0.96,1.0)*(core*2.4) + vec3(0.5,0.56,1.0)*(glow*0.45);
return 1.0 - (1.0 - saturate3(color))*exp(-bolt*(light*shown));
}
vec3 moodSky(vec3 rd,float mu) {
float up=saturate(rd.y);
float sunOn=saturate(luminance(SkySun)*4.0);
vec3 grad=mix(SkyHorizon,SkyTop,pow(up,0.5));
if (sunOn > 0.0) {
float band=pow(1.0 - up,3.0);
float sunNear=pow(saturate(mu*0.5 + 0.5),5.0);
grad=mix(grad,SkySun,sunOn*sunNear*band*0.5);
grad +=SkySun*henyeyGreenstein(mu,0.75)*0.012*sunOn;
float angSq=max(2.0*(1.0 - mu),0.0);
grad +=SkySun*exp(-angSq*3500.0)*1.3*sunOn;
}
grad=mix(grad,SkyHorizon*0.55,saturate(-rd.y)*0.85);
if (Kind==1) return snowSky(rd,grad);
if (Kind==3) return sakuraSky(rd,grad,up);
if (Kind==5) return nightStars(rd,grad);
if (Kind==6) return halloweenSky(rd,grad);
if (Kind==7) return stormSky(rd,grad);
return grad;
}
vec3 particles(vec3 ro,vec3 rd,float sceneDist,vec3 sun,float lit,float shaft) {
float cell,reach,radius,density,alpha,jitter;
vec3 wind;
if (Kind==5) {
cell=1.5;reach=24.0;radius=0.035;jitter=0.3;
density=0.06;alpha=1.5;wind=vec3(0.04,0.0,0.03);
} else {
cell=0.36;reach=9.0;radius=0.008;jitter=0.6;
density=0.3;alpha=0.5;wind=vec3(0.06,0.03,0.04);
}
density*=Amount*1.6;
vec3 gust=vec3(sin(Time*0.31)*1.6 + sin(Time*0.83)*0.5,sin(Time*0.47)*0.3,
cos(Time*0.27)*1.2)*0.15;
vec3 shift=wind*Time*Speed + gust*Speed;
vec3 gustDir=vec3(0.0);
float streak=0.0;
if (Kind==0) {
const float w=0.2618;
const float peak=1.8;
gustDir=normalize(vec3(0.83,0.0,0.55));
float s=sin(Time*w);
float blow=s*s*s*s;
float travel=0.375*Time - sin(2.0*w*Time)/(4.0*w) + sin(4.0*w*Time)/(32.0*w);
shift +=gustDir*(peak*travel*Speed);
gustDir -=rd*dot(gustDir,rd);
float across3=length(gustDir);
gustDir/=max(across3,0.001);
streak=peak*blow*Speed*0.01*across3;
}
float forward=pow(saturate(dot(rd,sun)),6.0);
float limit=min(reach,sceneDist + cell);
vec3 origin=(ro - shift)/cell;
vec3 c=floor(origin);
vec3 safeRd=vec3(abs(rd.x) < 0.00001?0.00001:rd.x,abs(rd.y) < 0.00001?0.00001:rd.y,
abs(rd.z) < 0.00001?0.00001:rd.z);
vec3 stepDir=sign(safeRd);
vec3 tDelta=abs(cell/safeRd);
vec3 tMax=((c + max(stepDir,vec3(0.0))) - origin)*cell/safeRd;
vec3 sum=vec3(0.0);
float t=0.0;
for (int i=0;i < PARTICLE_CELLS;++i) {
if (t > limit) break;
float h=hash13(c);
if (h < density) {
vec3 h3=hash33(c + 7.0);
vec3 center=(c + 0.5 + (h3 - 0.5)*jitter)*cell + shift;
if (Kind==5) {
center +=vec3(sin(Time*0.35 + h*7.0),sin(Time*0.5 + h*3.0)*0.5,
cos(Time*0.3 + h*5.0))*(0.2*cell);
} else {
center +=vec3(sin(Time*0.7 + h*6.3),cos(Time*0.5 + h*4.1),
sin(Time*0.6 + h*9.7))*(0.12*cell);
}
float low=Kind==5?(1.0 - smoothstep(GroundY + 3.0,GroundY + 6.0,center.y))
*smoothstep(GroundY - 2.0,GroundY,center.y)
:1.0;
float along=dot(center - ro,rd);
vec3 offset=ro + rd*along - center;
float d=length(offset);
float size=radius*(Kind==0?0.5 + h3.x:1.0);
float r=max(size,1.3*along*PixelWorld);
float bound=Kind==5?6.0*r:r + streak;
if (low > 0.001 && along > 0.05 && along < sceneDist + 0.2 && d < bound) {
float pixels=r/max(along*PixelWorld,0.000001);
if (Kind==0 && streak > 0.0005) {
float run=clamp(dot(offset,gustDir),-streak,streak);
d=length(offset - gustDir*run);
}
float body;
if (Kind==5) {
body=exp(-(d*d)/(r*r))*1.2 + exp(-(d*d)/(r*r*9.0))*0.25;
} else {
float inner=mix(0.35,0.05,smoothstep(4.0,22.0,pixels));
body=1.0 - smoothstep(r*inner,r,d);
body*=mix(1.0,0.5,smoothstep(6.0,26.0,pixels));
if (Kind==0) body*=r/(r + streak*0.7);
}
float fade=1.0 - smoothstep(reach*0.3,reach,along)*0.85;
fade*=smoothstep(0.7,1.6,along)*(1.0 - smoothstep(28.0,50.0,pixels));
float occluded=1.0 - smoothstep(sceneDist - 0.4,sceneDist + 0.1,along);
vec3 shade=ParticleColor;
float bright;
if (Kind==5) {
float pulse=smoothstep(0.2,0.9,sin(Time*(0.7 + 0.6*h3.x) + h*40.0));
shade=mix(ParticleColor,vec3(1.0,0.95,0.45),h3.y*0.5);
bright=pulse*(0.8 + 0.5*h3.z);
} else {
float glint=0.65 + 0.35*sin(Time*(2.0 + 3.0*h3.x) + h*30.0);
bright=lit*glint*(1.0 + 3.0*forward)*shaft;
}
sum +=shade*(body*bright*alpha*fade*occluded*low);
}
}
if (tMax.x < tMax.y && tMax.x < tMax.z) {
t=tMax.x;tMax.x +=tDelta.x;c.x +=stepDir.x;
} else if (tMax.y < tMax.z) {
t=tMax.y;tMax.y +=tDelta.y;c.y +=stepDir.y;
} else {
t=tMax.z;tMax.z +=tDelta.z;c.z +=stepDir.z;
}
}
return sum;
}
vec3 hotaru(vec3 ro,vec3 rd,float sceneDist) {
const float cell=3.0;
const float reach=24.0;
float density=0.24*Amount*1.6;
vec3 gust=vec3(sin(Time*0.31)*1.6 + sin(Time*0.83)*0.5,sin(Time*0.47)*0.3,
cos(Time*0.27)*1.2)*0.15;
vec3 shift=vec3(0.04,0.0,0.03)*Time*Speed + gust*Speed;
float rdy=abs(rd.y) < 0.00001?0.00001:rd.y;
float t0=(GroundY - 2.5 - ro.y)/rdy;
float t1=(GroundY + 6.5 - ro.y)/rdy;
float tIn=max(min(t0,t1),0.0);
float limit=min(min(reach,sceneDist + cell),max(t0,t1));
if (tIn >=limit) return vec3(0.0);
vec3 start=ro + rd*tIn;
vec3 origin=(start - shift)/cell;
vec3 c=floor(origin);
vec3 safeRd=vec3(abs(rd.x) < 0.00001?0.00001:rd.x,rdy,abs(rd.z) < 0.00001?0.00001:rd.z);
vec3 stepDir=sign(safeRd);
vec3 tDelta=abs(cell/safeRd);
vec3 tMax=tIn + ((c + max(stepDir,vec3(0.0))) - origin)*cell/safeRd;
vec3 sum=vec3(0.0);
float t=tIn;
for (int i=0;i < PARTICLE_CELLS;++i) {
if (t > limit) break;
float h=hash13(c);
if (h < density) {
vec3 h3=hash33(c + 7.0);
vec3 center=(c + 0.5 + (h3 - 0.5)*0.3)*cell + shift
+ vec3(sin(Time*0.35 + h*7.0),sin(Time*0.5 + h*3.0)*0.5,
cos(Time*0.3 + h*5.0))*(0.1*cell);
float low=(1.0 - smoothstep(GroundY + 3.0,GroundY + 6.0,center.y))
*smoothstep(GroundY - 2.0,GroundY,center.y);
float along=dot(center - ro,rd);
float d=length(ro + rd*along - center);
float r=max(0.035,1.3*along*PixelWorld);
if (low > 0.001 && along > 0.05 && along < sceneDist + 0.2 && d < 6.0*r) {
float pixels=r/max(along*PixelWorld,0.000001);
float body=exp(-(d*d)/(r*r))*1.2 + exp(-(d*d)/(r*r*9.0))*0.25;
float fade=(1.0 - smoothstep(reach*0.3,reach,along)*0.85)
*smoothstep(0.7,1.6,along)*(1.0 - smoothstep(28.0,50.0,pixels));
float occluded=1.0 - smoothstep(sceneDist - 0.4,sceneDist + 0.1,along);
float pulse=smoothstep(0.2,0.9,sin(Time*(0.7 + 0.6*h3.x) + h*40.0));
vec3 shade=mix(vec3(0.75,1.0,0.45),vec3(1.0,0.95,0.45),h3.y*0.5);
sum +=shade*(body*pulse*(0.8 + 0.5*h3.z)*1.5*fade*occluded*low);
}
}
if (tMax.x < tMax.y && tMax.x < tMax.z) {
t=tMax.x;tMax.x +=tDelta.x;c.x +=stepDir.x;
} else if (tMax.y < tMax.z) {
t=tMax.y;tMax.y +=tDelta.y;c.y +=stepDir.y;
} else {
t=tMax.z;tMax.z +=tDelta.z;c.z +=stepDir.z;
}
}
return sum;
}
float lensSpecks(vec2 p,float fill) {
vec2 id=floor(p);
vec3 h=hash33(vec3(id,5.0));
if (h.x > fill) return 0.0;
float r=0.12 + 0.24*hash12(id + 11.0);
vec2 at=0.5 + (h.yz - 0.5)*(1.0 - 2.0*r);
float d=length(p - id - at)/r;
return smoothstep(1.0,0.75,d)*(0.45 + 0.55*smoothstep(0.45,0.9,d));
}
const float GHOST_AT[4]=float[4](0.55,0.2,-0.3,-0.7);
const float GHOST_R[4]=float[4](0.045,0.08,0.035,0.11);
const float GHOST_GAIN[4]=float[4](0.35,0.15,0.28,0.12);
const vec3 GHOST_TINT[4]=vec3[4](
vec3(1.0,0.8,0.55),vec3(0.7,0.95,0.75),vec3(1.0,0.7,0.8),vec3(0.65,0.8,1.0)
);
const vec2 SUN_TAPS[5]=vec2[5](
vec2(0.0),vec2(0.02,0.02),vec2(-0.02,0.02),vec2(0.02,-0.02),vec2(-0.02,-0.02)
);
vec3 sampleScene(vec2 uv,float softPx) {
vec3 c=sampleSceneSoft(uv,softPx);
if (Chroma <=0.0) return c;
vec2 offset=uv - 0.5;
vec2 pull=offset*(0.012*Chroma*dot(offset,offset));
return vec3(textureLod(Sampler0,uv + pull,0.0).r,c.g,textureLod(Sampler0,uv - pull,0.0).b);
}
vec3 gradeColor(vec3 c) {
c*=GradeParams.x;
float l=luminance(c);
c=mix(vec3(l),c,GradeParams.z);
c=max((c - 0.5)*GradeParams.y + 0.5,0.0);
l=luminance(c);
vec3 tint=mix(ShadowTint,LightTint,smoothstep(0.08,0.85,l));
c*=tint/max(luminance(tint),0.05);
c +=ShadowTint*GradeParams.w*(1.0 - smoothstep(0.0,0.5,l));
return c;
}
float greenness(vec3 c) {
float mx=max(c.r,max(c.g,c.b));
float sat=(mx - min(c.r,min(c.g,c.b)))/max(mx,0.001);
return smoothstep(0.015,0.06,c.g - max(c.r,c.b))*smoothstep(0.2,0.35,sat);
}
float vanillaFaceShade(vec3 n) {
return n.y > 0.5?1.0:(n.y < -0.5?0.5:(abs(n.z) > abs(n.x)?0.8:0.6));
}
float canopyLeaf(float green,vec2 uv,vec3 hit,vec3 normal,float dist,float near) {
float side=smoothstep(0.88,0.96,max(abs(normal.x),abs(normal.z)));
if (side > 0.0) {
float px=1.0/max(dist*PixelWorld,0.00001)/max(Resolution.y,1.0);
vec3 b1=textureLod(Sampler0,clamp(uv - vec2(0.0,0.3*px),vec2(0.001),vec2(0.999)),0.0).rgb;
vec3 b2=textureLod(Sampler0,clamp(uv - vec2(0.0,0.45*px),vec2(0.001),vec2(0.999)),0.0).rgb;
side*=max(smoothstep(0.015,0.06,b1.g - max(b1.r,b1.b)),
smoothstep(0.015,0.06,b2.g - max(b2.r,b2.b)));
}
float under=1.0 - smoothstep(-0.7,-0.4,normal.y);
float top=smoothstep(0.7,0.9,normal.y)*smoothstep(GroundY + 3.0,GroundY + 6.0,hit.y)*0.6;
return green*max(max(side,under),top)*near;
}
const vec3 BLOSSOM=vec3(0.965,0.765,0.835);
vec3 blossomTint() { return 1.0 + MoodDetail[1].xyz;}
float hueGreen(vec3 c) {
float peak=max(c.r,max(c.g,c.b));
vec3 hue=c/max(peak,0.03);
return smoothstep(0.05,0.18,hue.g - max(hue.r,hue.b))
*smoothstep(0.2,0.35,1.0 - min(c.r,min(c.g,c.b))/max(peak,0.001))
*smoothstep(0.004,0.016,peak);
}
float pinkness(vec3 c) {
float top=max(c.r,0.001);
return smoothstep(0.12,0.22,(c.r - c.g)/top)*smoothstep(0.03,0.09,(c.b - c.g)/top)
*step(c.b,c.r)*smoothstep(0.004,0.016,c.r);
}
float blossomLeaf(vec3 c,vec2 uv,vec3 hit,vec3 normal,float dist,float near,out float pink) {
float green=hueGreen(c);
pink=pinkness(c);
float leafy=max(green,pink);
if (leafy <=0.0) return 0.0;
float side=smoothstep(0.88,0.96,max(abs(normal.x),abs(normal.z)));
if (side > 0.0 && green > pink && fract(hit.y) > 0.62) {
float px=1.0/max(dist*PixelWorld,0.00001)/max(Resolution.y,1.0);
vec3 b1=textureLod(Sampler0,clamp(uv - vec2(0.0,0.3*px),vec2(0.001),vec2(0.999)),0.0).rgb;
vec3 b2=textureLod(Sampler0,clamp(uv - vec2(0.0,0.45*px),vec2(0.001),vec2(0.999)),0.0).rgb;
side*=max(hueGreen(b1),hueGreen(b2));
}
float under=1.0 - smoothstep(-0.7,-0.4,normal.y);
float top=smoothstep(0.7,0.9,normal.y)*smoothstep(GroundY + 3.0,GroundY + 6.0,hit.y);
return leafy*max(max(side,under),top)*near;
}
vec4 blossomFlower(vec2 p,float cells,float fill,float px,float seed,vec3 petal,
vec3 normal,vec3 rd,bool plain) {
vec2 q=p*cells;
vec2 id=floor(q);
vec3 h=hash33(vec3(id,seed));
if (h.x >=fill) return vec4(0.0);
vec3 g=hash33(vec3(id + 17.0,seed));
float radius=0.3 + 0.19*g.x;
vec2 o=q - (id + 0.5 + (g.yz - 0.5)*(1.0 - 2.0*radius));
float d=length(o);
float edge=px*cells;
if (d >=radius + edge) return vec4(0.0);
float ang=atan(o.y,o.x);
float apart=abs(fract(ang*0.7957747 + h.z) - 0.5)*2.0;
float rim=radius*(0.56 + 0.44*sqrt(max(1.0 - apart*apart,0.0))
- 0.13*(1.0 - smoothstep(0.0,0.16,apart)));
float cover=1.0 - smoothstep(-edge,edge,d - rim);
float t=d/radius;
vec3 tip=mix(petal,vec3(1.0,0.97,0.98),h.y < 0.45?0.45:0.15);
vec3 base=petal*vec3(0.97,0.74,0.86);
if (h.y > 0.92) {
tip=petal*vec3(0.98,0.66,0.80);
base=petal*vec3(0.86,0.42,0.60);
}
vec3 col=mix(base,tip,smoothstep(0.15,0.9,t));
if (plain) return vec4(col,cover);
float heart=1.0 - smoothstep(0.035,0.07,edge/radius);
if (heart > 0.0 && t < 0.4) {
col=mix(col,petal*vec3(0.72,0.26,0.40),(1.0 - smoothstep(0.1,0.19,t))*heart);
float stamens=smoothstep(0.17,0.24,t)*(1.0 - smoothstep(0.3,0.38,t))
*smoothstep(0.1,0.7,sin(ang*11.0 + h.z*40.0));
col=mix(col,vec3(0.97,0.84,0.46),stamens*heart*0.85);
}
vec3 tilt=normalize(normal + (vec3(g.x,h.z,g.y) - 0.5)*0.9);
float glint=pow(saturate(dot(reflect(rd,tilt),MOON_DIR)),10.0)
*(0.7 + 0.3*sin(Time*1.3 + h.z*40.0));
return vec4(col + vec3(0.80,0.84,1.0)*glint*0.35,cover);
}
vec3 sakuraFoliage(vec3 c,vec2 uv,vec3 hit,vec3 hitDx,vec3 hitDy,vec3 normal,vec3 rd,float dist,
float near) {
float bloom=MoodDetail[0].x;
float leaf;
float pink=0.0;
if (bloom <=0.0) {
float green=greenness(c);
if (green <=0.0) return c;
leaf=canopyLeaf(green,uv,hit,normal,dist,near);
} else {
leaf=blossomLeaf(c,uv,hit,normal,dist,near,pink);
if (leaf <=0.0) return c;
}
float l=luminance(c);
vec3 tint=blossomTint();
vec3 tone=mix(vec3(0.80,0.36,0.55),vec3(1.0,0.80,0.90),smoothstep(0.05,0.45,l))*tint;
tone*=l*1.3/max(luminance(tone),0.05);
if (bloom <=0.0) return mix(c,tone,leaf*0.9);
float px=dist*PixelWorld/max(abs(dot(normal,rd)),0.25);
float detail=1.0 - smoothstep(0.016,0.04,px);
vec3 an=abs(normal);
bool onTop=an.y > max(an.x,an.z);
vec2 p=onTop?hit.xz:(an.x > an.z?hit.zy:hit.xy);
float around=l*1.2;
if (detail > 0.0) {
vec2 dx=onTop?hitDx.xz:(an.x > an.z?hitDx.zy:hitDx.xy);
vec2 dy=onTop?hitDy.xz:(an.x > an.z?hitDy.zy:hitDy.xy);
float det=dx.x*dy.y - dx.y*dy.x;
if (abs(det) > 1.0e-12) {
vec2 mid=floor(p) + 0.5 - p;
vec2 off1=mid + vec2(0.19);
vec2 off2=mid - vec2(0.19);
vec2 px1=vec2(off1.x*dy.y - off1.y*dy.x,dx.x*off1.y - dx.y*off1.x)/det;
vec2 px2=vec2(off2.x*dy.y - off2.y*dy.x,dx.x*off2.y - dx.y*off2.x)/det;
vec2 res=max(Resolution,vec2(1.0));
vec3 s1=textureLod(Sampler0,clamp(uv + clamp(px1,-256.0,256.0)/res,vec2(0.001),vec2(0.999)),0.0).rgb;
vec3 s2=textureLod(Sampler0,clamp(uv + clamp(px2,-256.0,256.0)/res,vec2(0.001),vec2(0.999)),0.0).rgb;
float brightest=max(max(hueGreen(s1),pinkness(s1)) > 0.5?luminance(s1):0.0,
max(hueGreen(s2),pinkness(s2)) > 0.5?luminance(s2):0.0);
if (brightest >=l*0.7 && brightest <=l*2.4 + 0.01) around=mix(around,brightest,detail);
}
}
around=max(around,0.001);
float lit=clamp(max(around/mix(0.36,0.66,pink),0.16 + 0.24*saturate(dot(normal,MOON_DIR))),
0.0,1.3);
float clump=0.5 + 0.5*vnoise(p*1.8 + floor(hit.y - normal.y*0.5)*7.3);
float fillA=saturate(bloom*(0.5 + 0.8*clump));
float fillB=saturate(bloom*(0.3 + 0.8*clump));
float fillC=saturate(bloom*(0.6 + 0.9*clump));
vec3 petal=BLOSSOM*tint;
float twig=1.0 - smoothstep(0.45,0.85,l/around);
vec3 shade=petal*vec3(0.78,0.68,0.82)*0.6*lit;
vec3 inner=mix(mix(tone,shade,saturate(bloom*2.0)),vec3(0.16,0.10,0.12)*lit,twig*0.55);
float cover=1.0 - (1.0 - fillA*0.62)*(1.0 - fillB*0.58)*(1.0 - fillC*0.5);
vec3 flower=petal*vec3(0.98,0.9,0.94)*lit;
vec3 col=mix(inner,flower*0.82,cover);
float bloomed=cover;
if (detail > 0.0) {
vec4 a=blossomFlower(p + 0.31,7.0,fillA,px,9.0,petal,normal,rd,false);
vec4 b=vec4(0.0);
float deep=1.0 - smoothstep(0.009,0.015,px);
vec4 c3=vec4(petal*vec3(0.98,0.84,0.92),fillC*0.5*(1.0 - deep));
if (a.a < 0.99) b=blossomFlower(mat2(0.94,-0.34,0.34,0.94)*p,11.0,fillB,px,3.0,petal,normal,rd,false);
if (a.a < 0.99 && b.a < 0.99 && deep > 0.0) {
vec4 fine=blossomFlower(mat2(0.8,0.6,-0.6,0.8)*p + 0.57,16.0,fillC,px,5.0,petal,normal,rd,true);
c3=vec4(mix(c3.rgb,fine.rgb,deep),mix(c3.a,fine.a,deep));
}
vec3 near3=mix(inner,c3.rgb*lit*0.7,c3.a);
near3=mix(near3,b.rgb*lit*0.86,b.a);
near3=mix(near3,a.rgb*lit,a.a);
col=mix(col,near3,detail);
bloomed=mix(cover,1.0 - (1.0 - a.a)*(1.0 - b.a)*(1.0 - c3.a),detail);
}
float behind=pow(saturate(dot(rd,MOON_DIR)),4.0)*saturate(0.35 - dot(normal,MOON_DIR));
col +=petal*vec3(0.85,0.80,1.0)*behind*bloomed*0.3;
return mix(c,col,leaf);
}
vec3 screenBlend(vec3 base,vec3 light) {
return 1.0 - (1.0 - saturate3(base))*(1.0 - saturate3(light));
}
float hazeThickness() {
if (Kind==5 || Kind==6) return 10.0;
if (Kind==3) return 16.0;
return 26.0;
}
float hallowRampG(float s) { return s <=0.0?0.0:(s >=1.0?s - 0.5:0.5*s*s);}
float hallowFogRamp(float roY,float rdY,float t,float top,float w) {
float a=(top - roY)/w + 0.5;
float b=-rdY/w;
if (abs(b) < 1.0e-4) return clamp(a,0.0,1.0)*t;
return (hallowRampG(a + b*t) - hallowRampG(a))/b;
}
float hallowFogPatch(vec2 xz) {
vec2 q=xz - HALLOW_WIND*(Time*0.3*Speed);
vec2 slow=xz - HALLOW_WIND*(Time*0.15*Speed);
vec2 warp=vec2(0.75,-0.55)*sin(dot(slow,vec2(0.021,0.017)) + 1.3*sin(dot(slow,vec2(-0.013,0.025)) + 0.7));
float n=hallowNoise(q*0.07 + warp);
n=MoodDetail[6].w > 1.5?n*0.65 + hallowNoise(q*0.19 + warp*0.5)*0.35:n*0.85;
return saturate(0.5 + 0.5*n*1.3);
}
vec4 halloweenMist(vec3 ro,vec3 rd,float dist,vec3 hazeTint) {
float amount=MoodDetail[3].x;
if (amount <=0.0) return vec4(hazeTint,0.0);
float height=MoodDetail[3].y;
float floorY=MoodDetail[3].z;
float tendrils=MoodDetail[3].w;
float topMax=floorY + 2.0*height;
float t=min(dist,160.0);
if (ro.y > topMax && rd.y >=-0.002) return vec4(hazeTint,0.0);
float enter=ro.y > topMax?(topMax - ro.y)/rd.y:0.0;
if (enter >=t) return vec4(hazeTint,0.0);
float leave=rd.y > 0.0?min((topMax - ro.y)/rd.y,t):t;
float n=0.5;
if (tendrils > 0.0) {
n=hallowFogPatch((ro + rd*leave).xz);
if (MoodDetail[6].w > 1.5) n=0.5*(n + hallowFogPatch((ro + rd*enter).xz));
}
float top=floorY + height*mix(1.0,0.3 + 1.4*n,tendrils);
float thick=amount*mix(1.0,0.25 + 1.5*n,tendrils);
float depth=hallowFogRamp(ro.y,rd.y,t,top,0.6*height);
float indoor=MoodDetail[4].w*(1.0 - smoothstep(4.0,10.0,dist));
float alpha=(1.0 - exp(-0.25*thick*depth))*(1.0 - indoor);
if (alpha <=0.0) return vec4(hazeTint,0.0);
float mu=dot(rd,normalize(SunDir));
float level=MoodDetail[5].w > 0.0?MoodDetail[5].w:0.3;
float lit=level*(2.0 + 2.0*min(MoodDetail[0].x,1.5));
vec3 tint=HazeColor*(lit*(0.9 + 0.2*saturate(rd.y))) + SkySun*(hallowPhase(mu,0.6)*0.05);
float above=smoothstep(top - 0.5,top + 0.5,ro.y)*tendrils;
tint*=mix(1.0,mix(0.8,1.15,n),above);
float bearing;
float flash=hallowFlash(bearing);
if (flash > 0.0) tint +=vec3(0.75,0.8,1.0)*(flash*0.25*hallowFlashNear(rd,bearing));
return vec4(tint,alpha);
}
float sakuraMist(vec3 ro,vec3 rd,float dist) {
float thick=MoodDetail[2].w;
if (thick <=0.0) return 0.0;
float integ=heightIntegral(ro,rd,min(dist,160.0),GroundY - 1.2,3.0);
vec3 probe=ro + rd*clamp(dist*0.5,2.0,40.0);
float banks=0.5 + 0.5*vnoise(probe.xz*0.09 + vec2(Time*0.025,Time*0.01));
return 1.0 - exp(-0.05*thick*banks*integ);
}
float waterAt(vec3 hit,vec3 normal,vec3 scene,float dist) {
if (SnowCover > 0.0 && normal.y > 0.9) {
float still=(1.0 - smoothstep(0.003,0.006,abs(fract(hit.y) - 0.88789)))
*(1.0 - smoothstep(40.0,56.0,dist));
float blue=smoothstep(0.06,0.16,scene.b - max(scene.r,scene.g*0.92));
return max(still,blue);
}
return 0.0;
}
vec4 lyingPetal(vec2 p,float cells,float fill,float px,vec3 tint) {
vec2 q=p*cells;
vec2 id=floor(q);
vec3 h=hash33(vec3(id,31.0));
if (h.x >=fill) return vec4(0.0);
vec3 g=hash33(vec3(id,57.0));
float len=0.3 + 0.12*g.x;
vec2 o=q - (id + 0.5 + (g.yz - 0.5)*(1.0 - 2.0*len));
float a=h.y*6.2831853;
o=mat2(cos(a),sin(a),-sin(a),cos(a))*o/len;
float edge=px*cells/len;
float t=o.y*0.5 + 0.5;
float t2=t*t;
float span=0.85*pow(max(t,0.0),0.6)*sqrt(max(1.0 - t2*t2,0.0));
float notch=1.0 - 0.09*(1.0 - min(abs(o.x)/0.17,1.0));
float cover=(1.0 - smoothstep(-edge,edge,abs(o.x) - span))
*(1.0 - smoothstep(-edge,edge,(t - notch)*2.0))
*step(0.0,t);
vec3 col=mix(BLOSSOM*vec3(0.98,0.76,0.87),mix(BLOSSOM,vec3(1.0,0.95,0.97),0.4),h.z)*tint;
col*=0.86 + 0.16*(1.0 - min(abs(o.x)/max(span,0.01),1.0));
if (g.x > 0.9) col=mix(col,vec3(0.72,0.54,0.44),0.3 + 0.45*smoothstep(0.3,0.85,length(o)));
return vec4(col,cover);
}
void sakuraSurface(inout vec3 scene,inout float sceneLum,vec2 uv,vec3 hit,vec3 hitDx,
vec3 hitDy,vec3 normal,vec3 rd,vec3 sun,float dist,float near,float water) {
scene=sakuraFoliage(scene,uv,hit,hitDx,hitDy,normal,rd,dist,near);
if (water <=0.0) return;
float mirror=MoodDetail[2].z;
if (mirror > 0.0) {
vec2 rip=vec2(vnoise(hit.xz*1.3 + vec2(Time*0.3,0.0)),
vnoise(hit.xz*1.3 + vec2(5.0,-Time*0.25)))*0.05;
vec3 surface=normalize(vec3(rip.x,1.0,rip.y));
vec3 refl=reflect(rd,surface);
refl.y=abs(refl.y);
float fresnel=0.04 + 0.96*pow(1.0 - saturate(dot(-rd,surface)),5.0);
vec3 evening=moodSky(refl,dot(refl,sun))*0.9;
float path=MoodDetail[2].y;
if (path > 0.0) {
float off=2.0*(1.0 - dot(refl,MOON_DIR));
float along=exp(-off/0.03);
if (along > 0.003) {
vec2 g=hit.xz*14.0 + vec2(Time*0.6,Time*0.2);
vec2 cell=floor(g);
float pick=hash12(cell);
vec2 off=(g - cell - 0.3 - 0.4*vec2(hash12(cell + 5.3),hash12(cell + 9.1)))*vec2(0.6,1.4);
float glint=step(0.8,pick)*pow(0.5 + 0.5*sin(Time*(3.0 + pick*6.0) + pick*50.0),8.0)
*(1.0 - smoothstep(0.08,0.28,length(off)));
evening +=vec3(0.95,0.93,1.0)*along*(0.3 + 3.5*glint)*path;
}
}
scene=mix(scene,evening,saturate(fresnel + 0.15)*water*mirror);
sceneLum=luminance(scene);
}
float afloat=MoodDetail[2].x*Ground;
if (afloat > 0.0 && dist < 48.0) {
float eddy=vnoise(hit.xz*0.15 + 3.0)*0.8;
vec2 at=hit.xz + vec2(-0.5,0.85)*eddy + vec2(Time*0.04,Time*0.025);
float raft=smoothstep(0.1,0.7,vnoise(vec2(at.x*0.12 + at.y*0.07,at.y*0.45 - at.x*0.2)));
float fill=saturate((0.07 + 0.9*raft)*afloat);
float px=dist*PixelWorld/max(abs(rd.y),0.15);
float detail=1.0 - smoothstep(0.012,0.03,px);
vec3 tint=blossomTint();
float light=max(sceneLum*1.6,0.1);
vec3 average=BLOSSOM*vec3(0.98,0.84,0.91)*tint*light;
vec3 under=mix(scene,average*0.85,saturate(raft*raft*0.7*afloat));
vec3 laid=mix(under,average,fill*0.34);
if (detail > 0.0) {
vec4 petal=lyingPetal(at,9.0,fill,px,tint);
laid=mix(laid,mix(under,petal.rgb*light,petal.a),detail);
}
scene=mix(scene,laid,0.88*water*(1.0 - smoothstep(32.0,48.0,dist)));
sceneLum=luminance(scene);
}
}
vec4 mapAt(vec3 at) {
if (HasMap==0) return vec4(0.0);
ivec2 c=ivec2(floor(at.xz - CamPos.xz - MapOrigin.xz));
if (c.x < 0 || c.y < 0 || c.x >=64 || c.y >=64) return vec4(0.0);
return systemColumnFetch(Sampler2,c,0);
}
float openSky(vec3 at,float y) {
vec4 column=mapAt(at);
if (column.a < 0.5 || y > column.r - 0.6) return 1.0;
bool canopy=abs(column.b - 3.0) < 0.5 && y > column.g - 0.6;
return canopy?0.35:0.0;
}
const vec2 SNOW_WIND=vec2(0.8944272,0.4472136);
const vec3 SNOW_LIGHT=vec3(0.4506,0.8211,0.3505);
float snowGlint=0.0;
float snowMapFade(vec3 at) {
if (HasMap==0) return 0.0;
vec2 c=at.xz - CamPos.xz - MapOrigin.xz;
return smoothstep(1.0,6.0,min(min(c.x,c.y),min(64.0 - c.x,64.0 - c.y)));
}
float snowOpen(vec3 at,float y) {
float fade=snowMapFade(at);
if (fade <=0.0) return 1.0;
float open=openSky(at,y);
float share=open >=1.0?1.0:mix(MoodDetail[0].y,1.0,open > 0.0?0.62:0.0);
return mix(1.0,share,fade);
}
float snowPatches(float share,float noise) {
return saturate((share*1.3 - noise)/0.3);
}
float snowThaw(vec2 xz,float drift) {
float thaw=vnoise(xz*0.12)*0.5 + 0.5 + 0.15*drift;
return smoothstep(1.0 - 1.2*Ground,1.15 - 1.2*Ground,thaw);
}
float snowWallAt(ivec2 c,float y) {
if (c.x < 0 || c.y < 0 || c.x >=64 || c.y >=64) return 0.0;
vec4 column=systemColumnFetch(Sampler2,c,0);
return column.a > 0.5 && column.g > y + 0.5?1.0:0.0;
}
float snowWallSpan(ivec2 c,ivec2 axis,float at,float y) {
float f=fract(at) - 0.5;
ivec2 lo=f < 0.0?c - axis:c;
float a=snowWallAt(lo - axis,y);
float b=snowWallAt(lo,y);
float d=snowWallAt(lo + axis,y);
float e=snowWallAt(lo + axis*2,y);
float taper=mix(smoothstep(0.0,0.5,0.5 - abs(f)),1.0,f < 0.0?b:d);
return mix((a + b + d)/3.0,(b + d + e)/3.0,f < 0.0?f + 1.0:f)*taper;
}
vec3 snowWallUpwind(vec3 at,float y,float reach) {
vec2 o=at.xz - CamPos.xz - MapOrigin.xz;
ivec2 c=ivec2(floor(o));
vec2 delta=1.0/SNOW_WIND;
vec2 side=(o - vec2(c))*delta;
float t=reach + 1.0;
float high=0.0;
bool acrossX=false;
for (int i=0;i < 6;++i) {
acrossX=side.x < side.y;
if (acrossX) {
t=side.x;
side.x +=delta.x;
c.x -=1;
} else {
t=side.y;
side.y +=delta.y;
c.y -=1;
}
if (t > reach || c.x < 0 || c.y < 0 || c.x >=64 || c.y >=64) {
t=reach + 1.0;
break;
}
vec4 column=systemColumnFetch(Sampler2,c,0);
if (column.a > 0.5 && column.g > y + 0.5) {
high=column.g - y;
break;
}
}
if (high <=0.0) return vec3(reach + 1.0,0.0,0.0);
vec2 met=o - SNOW_WIND*t;
float width=acrossX?snowWallSpan(c,ivec2(0,1),met.y,y):snowWallSpan(c,ivec2(1,0),met.x,y);
return vec3(t,high,width);
}
vec2 snowDriftAt(float away,float wall,float width) {
float k=MoodDetail[0].w*2.0*(0.4 + 0.6*width);
float high=min(wall,1.0);
float deep=high*0.55*k;
float run=min(1.2 + 1.8*high*k,4.5);
float x=saturate(away/run);
return vec2(deep*(1.0 - x)*(1.0 - x),-2.0*deep/run*(1.0 - x));
}
void snowIce(inout vec3 scene,vec3 hit,vec3 rd,float dist,float water,float level) {
float k=MoodDetail[2].x;
if (k <=0.0) return;
vec3 snowWhite=mix(vec3(0.22,0.25,0.33),vec3(0.93,0.95,1.0),level);
float frozen=1.0;
if (k < 0.999) {
float sheet=vnoise(hit.xz*0.09)*0.5 + 0.5 + 0.12*vnoise(hit.xz*0.6);
frozen=smoothstep(1.0 - 1.15*k,1.12 - 1.15*k,sheet);
if (frozen <=0.0) return;
}
vec3 ice=mix(scene*vec3(0.5,0.72,0.9),vec3(0.6,0.74,0.84)*mix(0.22,1.0,level),0.72);
vec3 refl=reflect(rd,vec3(0.0,1.0,0.0));
vec3 sky=mix(SkyHorizon,SkyTop,sqrt(saturate(refl.y)))*mix(0.3,1.0,level);
float fresnel=0.03 + 0.97*pow(1.0 - saturate(-rd.y),5.0);
ice=mix(ice,sky,fresnel*0.75);
if (dist < 40.0) {
vec2 p=hit.xz*0.45;
p +=vec2(vnoise(p*1.7),vnoise(p*1.7 + 3.1))*0.3;
vec2 n=floor(p);
vec2 f=p - n;
float d1=8.0;
float d2=8.0;
for (int j=-1;j <=1;++j) {
for (int i=-1;i <=1;++i) {
vec2 cell=vec2(float(i),float(j));
vec2 at=cell + vec2(hash12(n + cell),hash12(n + cell + 17.3)) - f;
float d=dot(at,at);
if (d < d1) {
d2=d1;
d1=d;
} else if (d < d2) {
d2=d;
}
}
}
float edge=sqrt(d2) - sqrt(d1);
float width=max(0.02,1.2*dist*PixelWorld*0.45);
float crack=(1.0 - smoothstep(0.0,width,edge))*smoothstep(0.15,0.45,vnoise(p*0.6 + 4.0))
*(1.0 - smoothstep(24.0,40.0,dist));
ice=mix(ice,snowWhite*0.9,crack*0.5);
}
float powder=vnoise(hit.xz*0.35)*0.6 + vnoise(hit.xz*1.4 + 5.0)*0.4;
ice=mix(ice,snowWhite,smoothstep(0.1,0.55,powder)*0.9);
scene=mix(scene,ice,frozen*water);
}
float snowOnLeaves(vec3 hit,vec3 normal,float dist) {
float k=MoodDetail[1].w;
if (k <=0.0 || dist > 34.0 || abs(normal.y) > 0.5) return 0.0;
vec4 column=mapAt(hit - normal*0.05);
if (column.a < 0.5 || abs(column.b - 3.0) > 0.5 || hit.y < column.g + 0.3 || hit.y > column.r + 0.01)
return 0.0;
vec2 face=vec2(abs(normal.x) > abs(normal.z)?hit.z:hit.x,hit.y);
if (dist < 16.0) face=(floor(face*16.0) + 0.5)/16.0;
float n=vnoise(face*4.0)*0.6 + vnoise(face*9.0 + 3.7)*0.4;
float upper=smoothstep(0.2,0.85,fract(face.y));
float want=k*upper*(0.55 + 0.45*smoothstep(column.g,column.r,hit.y));
return smoothstep(1.0 - want,1.06 - want,n*0.5 + 0.5)*(1.0 - smoothstep(24.0,34.0,dist))
*snowMapFade(hit);
}
float snowClouds(vec3 hit) {
float k=MoodDetail[2].z;
if (k <=0.0) return 1.0;
vec2 p=hit.xz/48.0 - SNOW_WIND*(Time*Speed*0.05*max(1.0 + MoodDetail[2].w,0.3));
return 1.0 + k*(0.06 - 0.2*smoothstep(-0.35,0.55,vnoise(p)));
}
void snowSettle(inout vec3 scene,inout float sceneLum,vec2 uv,vec3 hit,vec3 normal,vec3 rd,
float dist,float near,float water,float occluded) {
float deep=max(Ground - 1.0,0.0);
float level=smoothstep(0.02,0.5,sceneLum);
bool mapped=HasMap !=0 && dist < 34.0;
float upFace=smoothstep(0.55,0.85,normal.y)*(1.0 - water);
float sideFace=1.0 - smoothstep(0.2,0.5,abs(normal.y));
float below=1.0 - fract(hit.y);
if (below > 0.985) below=0.0;
if (below < 0.03 && normal.y > 0.0 && normal.y < 0.85 && water <=0.0) sideFace=1.0;
float lipScale=(1.0 + deep)*(1.0 + MoodDetail[1].x);
bool draped=sideFace > 0.0 && below < 0.19*lipScale;
if (water > 0.0) snowIce(scene,hit,rd,dist,water,level);
if (sideFace > 0.0) {
float sideLevel=max(smoothstep(0.02,0.5,sceneLum*2.4),smoothstep(0.1,0.8,luminance(HazeColor)));
vec3 sideWhite=mix(vec3(0.22,0.25,0.33),vec3(0.93,0.95,1.0),sideLevel);
float thaw=Ground < 1.0?snowThaw(hit.xz,driftNoise(hit.xz).x):1.0;
vec3 face=abs(normal.x) > abs(normal.z)?vec3(sign(normal.x),0.0,0.0)
:vec3(0.0,0.0,sign(normal.z));
if (draped) {
float edgeY=hit.y + below;
float openLip=snowOpen(hit + face*0.5,edgeY);
float thick=(0.13 + 0.06*vnoise(hit.xz*3.0 + hit.y*0.5))*lipScale;
float lip=sideFace*(1.0 - smoothstep(thick*0.75,thick,below))*thaw*openLip;
if (lip > 0.001) {
vec2 upUv=uv + vec2(0.0,(below*1.3 + 0.08)/max(dist*PixelWorld,0.00001)/max(Resolution.y,1.0));
vec3 aboveEdge=worldAt(clamp(upUv,vec2(0.001),vec2(0.999)));
if (aboveEdge.y > edgeY + 0.03 && distance(aboveEdge.xz,hit.xz) < 0.2) lip=0.0;
float crest=1.0 - below/max(thick,0.001);
vec3 lipSnow=sideWhite*mix(vec3(0.62,0.70,0.9),vec3(1.05),smoothstep(0.0,0.7,crest));
scene=mix(scene,lipSnow,lip*SnowCover);
}
}
float lee=dot(face.xz,SNOW_WIND);
if (mapped && lee > 0.0 && MoodDetail[0].w > 0.0) {
vec4 front=mapAt(hit + face*0.5);
vec4 wall=mapAt(hit - face*0.5);
float rise=hit.y - front.g;
if (front.a > 0.5 && wall.a > 0.5 && rise > -0.1 && rise < 1.8) {
float along=dot(hit.xz,vec2(-face.z,face.x));
vec2 onMap=hit.xz - CamPos.xz - MapOrigin.xz;
ivec2 wallCell=ivec2(floor(onMap - face.xz*0.5));
float width=face.x !=0.0?snowWallSpan(wallCell,ivec2(0,1),onMap.y,front.g)
:snowWallSpan(wallCell,ivec2(1,0),onMap.x,front.g);
float crest=snowDriftAt(0.0,wall.g - front.g,width).x*smoothstep(0.05,0.5,lee)
*(0.8 + 0.25*vnoise(vec2(along*0.9,2.7)) + 0.06*vnoise(vec2(along*4.0,5.1)));
float banked=(1.0 - smoothstep(crest - 0.05,crest,rise))*step(0.03,crest)
*snowMapFade(hit)*(1.0 - smoothstep(24.0,34.0,dist));
vec3 bank=sideWhite*mix(vec3(0.86,0.9,0.98),vec3(1.0),
smoothstep(0.0,1.0,rise/max(crest,0.01)));
scene=mix(scene,bank,banked*SnowCover*thaw);
}
}
if (mapped) {
float caught=snowOnLeaves(hit,face,dist);
if (caught > 0.0) {
vec3 clump=sideWhite*(0.8 + 0.2*smoothstep(0.2,0.9,fract(hit.y)));
scene=mix(scene,clump,caught*SnowCover*thaw);
}
}
}
if (upFace > 0.0) {
vec3 snowWhite=mix(vec3(0.22,0.25,0.33),vec3(0.93,0.95,1.0),level);
float cold=saturate(occluded*1.4)*MoodDetail[0].z;
vec3 drift=dist < 80.0?driftNoise(hit.xz)*(1.0 - smoothstep(50.0,80.0,dist)):vec3(0.0);
float thaw=Ground < 1.0?snowThaw(hit.xz,drift.x):1.0;
float openUp=snowOpen(hit,hit.y);
vec2 bank=vec2(0.0);
if (mapped && MoodDetail[0].w > 0.0 && dist < 24.0) {
vec3 wall=snowWallUpwind(hit,hit.y,4.5);
if (wall.y > 0.0) bank=snowDriftAt(wall.x,wall.y,wall.z)*(1.0 - smoothstep(16.0,24.0,dist));
}
float filled=saturate(bank.x*4.0);
cold*=1.0 - filled;
vec2 slope=drift.yz*0.315 + SNOW_WIND*bank.y;
float grainy=MoodDetail[1].y;
if (grainy > 0.0 && dist < 32.0) {
float phase=dot(hit.xz,SNOW_WIND)*14.0 + drift.x*3.0;
slope +=SNOW_WIND*(cos(phase)*0.3*grainy*saturate(0.4 + 0.8*drift.x)
*(1.0 - smoothstep(16.0,32.0,dist)));
}
float driftLight=0.9;
if (dist < 50.0) {
vec3 shape=normalize(vec3(-slope.x,1.0,-slope.y));
float lit=0.45 + 0.55*max(dot(shape,SNOW_LIGHT),0.0);
driftLight=mix(lit,0.9,smoothstep(18.0,50.0,dist)*(1.0 - filled));
}
vec3 snow=snowWhite*mix(vec3(0.72,0.80,0.97),vec3(1.0),driftLight)
*(0.86 + 0.12*driftLight);
snow*=1.0 + Relight*0.1*near;
if (grainy > 0.0 && dist < 20.0) {
float grain=hash12(floor(hit.xz*16.0) + floor(hit.y)*3.1) - 0.5;
snow*=1.0 + grain*0.05*grainy*(1.0 - smoothstep(8.0,20.0,dist));
}
snow*=mix(vec3(1.0),ShadowTint*(0.6/max(luminance(ShadowTint),0.05)),cold);
float sparkle=1.0 + MoodDetail[1].z;
float glint=0.0;
if (sparkle > 0.0 && dist < 40.0) {
vec2 g=hit.xz*14.0;
vec3 h3=hash33(vec3(floor(g),floor(hit.y)) + 0.37);
if (h3.x > 0.7) {
vec3 facet=normalize(vec3((h3.y - 0.5)*1.4,0.9,(h3.z - 0.5)*1.4));
float mirror=pow(saturate(dot(reflect(rd,facet),SNOW_LIGHT)),24.0);
vec2 spot=fract(g) - 0.25 - 0.5*fract(h3.yz*7.3);
float size=max(0.2,1.2*dist*PixelWorld*14.0);
float point=1.0 - smoothstep(size*0.45,size,length(spot));
glint=mirror*point*sparkle*level*(1.0 - smoothstep(14.0,40.0,dist));
}
}
float patchy=saturate(drift.x*0.35 + 0.5 + (hash12(floor(hit.xz*8.0)) - 0.5)*0.3);
float lay=mix(0.94 + 0.06*drift.x,1.0,saturate(deep + filled));
float cover=upFace*lay*SnowCover*thaw*snowPatches(openUp,patchy);
scene=mix(scene,snow,cover);
snowGlint=glint*cover;
}
scene*=snowClouds(hit);
sceneLum=luminance(scene);
}
vec3 snowSceneSoft(vec2 uv,float radiusPx) {
vec3 center=textureLod(Sampler0,uv,0.0).rgb;
if (radiusPx < 0.5) return center;
vec2 px=vec2(radiusPx*0.6)/max(Resolution,vec2(1.0));
vec3 acc=center*0.2;
acc +=textureLod(Sampler0,clamp(uv + px,vec2(0.001),vec2(0.999)),0.0).rgb*0.2;
acc +=textureLod(Sampler0,clamp(uv - px,vec2(0.001),vec2(0.999)),0.0).rgb*0.2;
acc +=textureLod(Sampler0,clamp(uv + vec2(px.x,-px.y),vec2(0.001),vec2(0.999)),0.0).rgb*0.2;
acc +=textureLod(Sampler0,clamp(uv + vec2(-px.x,px.y),vec2(0.001),vec2(0.999)),0.0).rgb*0.2;
return acc;
}
const float SNOW_SHELL[3]=float[3](14.0,21.0,31.0);
const float SNOW_SHELL_CELL[3]=float[3](0.9,1.2,1.6);
vec3 snowCurtain(vec3 color,vec3 ro,vec3 rd,float dist,float sigma,float thickness) {
float amount=MoodDetail[2].y;
float across=length(rd.xz);
if (amount <=0.0 || across < 0.05) return color;
float wind=1.0 + MoodDetail[2].w;
vec3 shift=vec3(0.4*wind,-1.3,0.2*wind)*(Time*Speed);
float lit=max(min(luminance(HazeColor)*1.1,1.0),0.15 + 0.85*luminance(color));
for (int i=0;i < 3;++i) {
float t=SNOW_SHELL[i]/across;
if (t > dist || t > 120.0) break;
float cell=SNOW_SHELL_CELL[i];
vec3 c=floor((ro + rd*t - shift)/cell);
if (hash13(c + float(i)*31.0) >=0.45*amount) continue;
vec3 h3=hash33(c + 5.0);
vec3 centre=(c + 0.5 + (h3 - 0.5)*0.7)*cell + shift;
float along=dot(centre - ro,rd);
if (along >=dist) continue;
float r=max(0.03,1.3*along*PixelWorld);
float body=1.0 - smoothstep(r*0.35,r,length(ro + rd*along - centre));
if (body <=0.0) continue;
float air=exp(-sigma*heightIntegral(ro,rd,along,GroundY - 2.0,thickness));
color=mix(color,ParticleColor*lit,body*air*(0.55 + 0.35*h3.x));
}
return color;
}
vec3 snowAir(vec3 color,vec3 ro,vec3 rd,float dist,float sigma,float thickness,float fog) {
color=mix(color,vec3(0.99),saturate(snowGlint)*(1.0 - fog));
return snowCurtain(color,ro,rd,dist,sigma,thickness);
}
float groundSpecks(vec3 hit,vec3 normal,float dist,float water,float fine,float share,
out float face,out float tint) {
tint=0.0;
face=smoothstep(0.75,0.92,normal.y)*(1.0 - water)
*(1.0 - smoothstep(fine*1.25,fine*2.1,dist));
if (face <=0.0) return 0.0;
vec2 speck=floor(hit.xz*fine);
float pick=hash12(speck + floor(hit.y)*17.0);
float heap=smoothstep(-0.2,0.6,vnoise(hit.xz*0.18));
tint=hash12(speck + 3.1);
return step(1.0 - (0.03 + 0.09*heap)*share,pick)*face;
}
void sakuraSettle(inout vec3 scene,inout float sceneLum,vec3 hit,vec3 normal,vec3 rd,
float dist,float water,float occluded) {
float face=smoothstep(0.75,0.92,normal.y)*(1.0 - water)
*(1.0 - smoothstep(ViewDistance*0.45,ViewDistance*0.8,dist));
if (face <=0.0) return;
float heap=smoothstep(-0.2,0.6,vnoise(hit.xz*0.18));
float fill=saturate(Ground*(0.14 + 0.32*heap + 0.9*occluded));
vec3 tint=blossomTint();
float light=max(sceneLum*1.5,0.08);
float cover=fill*0.34;
vec3 average=BLOSSOM*vec3(0.98,0.84,0.91)*tint*light;
float px=dist*PixelWorld/max(abs(rd.y),0.2);
float detail=1.0 - smoothstep(0.012,0.03,px);
vec3 laid=mix(scene,average,cover);
if (detail > 0.0) {
vec4 petal=lyingPetal(hit.xz + floor(hit.y - 0.5)*0.37,12.0,fill,px,tint);
laid=mix(laid,mix(scene,petal.rgb*light,petal.a),detail);
}
float carpet=saturate(Ground - 1.0)*0.35*(0.4 + 0.6*heap);
laid=mix(laid,average,carpet);
scene=mix(scene,laid,face*min(SnowCover*1.3,1.0));
sceneLum=luminance(scene);
}
vec3 autumnTone(float pick) {
if (pick < 0.20) return vec3(0.78,0.16,0.07);
if (pick < 0.46) return vec3(0.90,0.42,0.08);
if (pick < 0.74) return vec3(0.95,0.70,0.15);
if (pick < 0.88) return vec3(0.70,0.68,0.18);
return vec3(0.50,0.30,0.12);
}
vec2 autumnTree(vec2 xz) {
vec2 p=xz/4.5;
vec2 base=floor(p - 0.5);
vec2 best=base;
float bestD=1.0e9;
for (int j=0;j < 2;++j) {
for (int i=0;i < 2;++i) {
vec2 c=mod(base + vec2(float(i),float(j)),256.0);
vec2 d=p - (base + vec2(float(i),float(j)) + 0.2 + 0.6*hash33(vec3(c,0.37)).xy);
float dd=dot(d,d);
if (dd < bestD) { bestD=dd;best=c;}
}
}
return best;
}
float autumnGround(vec4 column) {
return abs(column.b - 3.0) < 0.5?column.g:column.r;
}
float autumnLeafiness(vec3 c,vec3 hit,vec3 normal) {
vec4 column=mapAt(hit - normal*0.01);
if (column.a > 0.5) return abs(column.b - 3.0) < 0.5 && hit.y > column.g + 0.3?1.0:0.0;
if (normal.y < -0.4) return 1.0;
float mx=max(c.r,max(c.g,c.b));
float sat=(mx - min(c.r,min(c.g,c.b)))/max(mx,0.001);
return smoothstep(0.64,0.71,sat);
}
vec3 autumnCanopy(vec3 c,vec3 hit,vec3 normal,vec3 block,float pick,float dist) {
vec3 byBlock=mix(vec3(0.86,0.32,0.06),vec3(0.96,0.66,0.12),pick);
byBlock=mix(byBlock,vec3(0.72,0.14,0.06),step(0.78,pick));
vec3 tone=byBlock;
vec2 tree=vec2(0.0);
if (MoodDetail[0].x > 0.0 || MoodDetail[0].z > 0.0) {
tree=autumnTree(block.xz + 0.5);
vec3 byTree=autumnTone(hash12(tree + 0.71))*(0.92 + 0.16*pick);
byTree=mix(byTree,vec3(0.66,0.64,0.20),(1.0 - smoothstep(-0.7,-0.4,normal.y))*0.4);
tone=mix(byBlock,byTree,MoodDetail[0].x);
}
float fine=1.0 - smoothstep(8.0,24.0,dist);
vec3 texel=floor(hit*16.0 - normal*0.01);
if (fine > 0.0) tone*=1.0 + (hash13(texel + 0.5) - 0.5)*fine*vec3(0.30,0.10,-0.25);
if (MoodDetail[0].z > 0.0 && hash12(tree + 5.3) < MoodDetail[0].z) {
vec3 dry=mix(tone,vec3(0.52,0.30,0.13),0.6);
float kept=0.56*(1.0 - MoodDetail[0].z);
float leafy=mix(kept,1.0 - step(kept,hash13(texel + 3.7)),fine);
tone=mix(vec3(0.30,0.25,0.21),dry,leafy);
}
return tone*(luminance(c)*1.45/mix(max(luminance(tone),0.05),0.42,0.6));
}
vec4 autumnLawn(vec3 c,vec3 hit,vec3 normal,float pick,float dist) {
float dry=MoodDetail[1].y;
if (dry <=0.0) return vec4(c,0.0);
float patchy=smoothstep(-0.45,0.45,vnoise(hit.xz*0.07) + (pick - 0.5)*0.3);
float amount=dry*(0.45 + 1.4*patchy);
float fine=1.0 - smoothstep(6.0,20.0,dist);
if (fine > 0.0) amount +=(hash13(floor(hit*16.0 - normal*0.01) + 9.1) - 0.5)*0.7*fine*dry;
vec3 straw=mix(vec3(0.80,0.68,0.24),vec3(0.85,0.78,0.48),smoothstep(0.55,0.95,patchy));
straw=mix(straw,vec3(0.55,0.42,0.20),smoothstep(0.75,0.97,pick)*0.6);
straw*=luminance(c)*1.2/max(luminance(straw),0.05);
return vec4(straw,saturate(amount));
}
vec2 autumnPuddle(vec2 xz,float lawn) {
float n=vnoise(xz*0.31 + 3.7)*0.7 + vnoise(xz*1.07 + 9.1)*0.3;
float edge=0.6 - 0.55*MoodDetail[1].z + 0.3*lawn;
return vec2(smoothstep(edge,edge + 0.03,n),smoothstep(edge - 0.05,edge,n));
}
vec4 overLayer(vec4 under,vec4 over) {
float a=over.a + under.a*(1.0 - over.a);
return vec4((over.rgb*over.a + under.rgb*under.a*(1.0 - over.a))/max(a,0.0001),a);
}
vec4 autumnRidge(vec3 rd) {
if (MoodDetail[2].z < 0.5 || rd.y > 0.05) return vec4(0.0);
vec2 d=normalize(rd.xz);
float aa=PixelWorld;
float far=0.017 + 0.010*vnoise(d*3.0 + 1.0) + 0.005*vnoise(d*11.0 + 4.0);
float near=0.007 + 0.005*vnoise(d*7.0 + 8.0) + 0.0022*vnoise(d*230.0 + 2.0)
+ 0.0011*vnoise(d*620.0 + 6.0);
float inFar=1.0 - smoothstep(far - aa,far + aa,rd.y);
float inNear=1.0 - smoothstep(near - aa,near + aa,rd.y);
if (inFar <=0.0) return vec4(0.0);
vec3 hills=mix(SkyHorizon,vec3(0.46,0.50,0.62),0.45);
float m=vnoise(d*60.0 + 3.3)*0.5 + 0.5;
vec3 forest=mix(vec3(0.42,0.17,0.07),vec3(0.60,0.42,0.13),m);
forest*=0.8 + 0.3*saturate(dot(d,normalize(SunDir.xz + vec2(0.0001,0.0))));
forest=mix(forest,SkyHorizon,0.2);
return vec4(mix(hills,forest,inNear),max(inFar,inNear));
}
vec4 autumnCirrus(vec3 rd,float mu) {
float amount=MoodDetail[2].x;
if (amount <=0.0 || rd.y <=0.0) return vec4(0.0);
vec2 p=rd.xz/(rd.y + 0.12);
vec2 q=vec2(p.x*0.8 + p.y*0.45,p.y*0.22 - p.x*0.12)*1.4 + vec2(Time*0.010,Time*0.003);
float n=vnoise(q)*0.65 + vnoise(vec2(q.x*6.0,q.y*1.6) + 5.3)*0.35;
float t=mix(0.55,-0.15,amount);
float c=smoothstep(t,t + 0.5,n)*smoothstep(0.03,0.25,rd.y);
if (c <=0.0) return vec4(0.0);
float sunOn=saturate(luminance(SkySun)*4.0);
float toSun=pow(saturate(mu*0.5 + 0.5),6.0)*sunOn;
vec3 col=mix(vec3(0.94,0.93,0.95),vec3(1.0,0.86,0.62),toSun);
col +=SkySun*(c*(1.0 - c)*4.0*henyeyGreenstein(mu,0.8)*0.03*sunOn);
return vec4(col,c*0.75);
}
float segmentDistance(vec2 p,vec2 a,vec2 b) {
vec2 ab=b - a;
float t=saturate(dot(p - a,ab)/max(dot(ab,ab),1.0e-10));
return length(p - a - ab*t);
}
vec4 autumnBirds(vec3 rd) {
float often=MoodDetail[2].y;
if (often <=0.0 || rd.y < 0.05) return vec4(0.0);
float period=mix(150.0,45.0,often);
float cycle=floor(Time/period);
float u=(Time - cycle*period)/40.0;
if (u >=1.0 || hash12(vec2(cycle,3.7)) > 0.4 + 0.6*often) return vec4(0.0);
vec3 h=hash33(vec3(cycle,1.3,7.1));
float way=h.x < 0.5?-1.0:1.0;
float az=h.y*6.2831853 + way*1.4*(u - 0.5);
float el=0.25 + 0.35*h.z;
vec3 flock=vec3(cos(el)*cos(az),sin(el),cos(el)*sin(az));
float facing=dot(rd,flock);
if (facing < 0.99) return vec4(0.0);
vec3 ahead=vec3(-sin(az),0.0,cos(az))*way;
vec3 skyUp=normalize(vec3(0.0,1.0,0.0) - flock*flock.y);
vec2 lp=vec2(dot(rd,ahead),dot(rd,skyUp))/facing;
float span=0.011 + 0.004*h.x;
float level=sin(el),upright=cos(el);
const float AWAY=1.2;
vec2 heading=vec2(cos(AWAY),-sin(AWAY)*level);
vec2 wing=vec2(-sin(AWAY),-cos(AWAY)*level);
float aa=PixelWorld;
int count=9 + int(h.y*6.0);
float cover=0.0;
for (int i=0;i < 15;++i) {
if (i >=count) break;
float k=float((i + 1)/2);
float side=(i - 2*(i/2))==0?1.0:-1.0;
vec2 at=(-heading*1.25 + wing*side*0.9)*(k*span);
at +=vec2(sin(Time*0.7 + float(i)*1.9),cos(Time*0.5 + float(i)*2.3))*span*0.15;
vec2 b=lp - at;
if (dot(b,b) > span*span) continue;
float beat=sin(Time*6.5 + float(i)*0.9 + h.z*20.0);
vec2 raise=vec2(0.0,beat*upright*span);
vec2 elbow=wing*(0.22*span);
vec2 tip=wing*(0.5*span);
float d=min(segmentDistance(b,heading*(-0.30*span),heading*(0.26*span)),
min(min(segmentDistance(b,vec2(0.0),elbow + raise*0.12),
segmentDistance(b,elbow + raise*0.12,tip + raise*0.3)),
min(segmentDistance(b,vec2(0.0),-elbow + raise*0.12),
segmentDistance(b,-elbow + raise*0.12,-tip + raise*0.3))));
float w=max(0.05*span,0.6*aa);
cover=max(cover,(1.0 - smoothstep(w - 0.5*aa,w + 0.5*aa,d))*min(1.0,0.05*span/w + 0.35));
}
return vec4(mix(vec3(0.10,0.09,0.09),SkyHorizon,0.25),cover*0.9);
}
vec4 autumnSkyOver(vec3 rd,float mu) {
vec4 over=autumnRidge(rd);
vec4 cirrus=autumnCirrus(rd,mu);
if (cirrus.a > 0.0) over=overLayer(over,cirrus);
vec4 birds=autumnBirds(rd);
if (birds.a > 0.0) over=overLayer(over,birds);
return over;
}
vec3 autumnDew(vec3 hit,vec3 rd,vec3 sun,float dist) {
vec2 cell=floor(hit.xz*20.0);
if (hash12(cell + 0.5) < 1.0 - 0.15*MoodDetail[1].w) return vec3(0.0);
vec2 at=cell + 0.3 + 0.4*vec2(hash12(cell + 1.3),hash12(cell + 2.9));
float size=max(0.1,dist*PixelWorld*20.0);
float drop=1.0 - smoothstep(size*0.5,size,length(hit.xz*20.0 - at));
vec3 facet=normalize(vec3(hash12(cell + 4.1) - 0.5,0.5,hash12(cell + 6.7) - 0.5));
float glint=pow(saturate(dot(reflect(rd,facet),sun)),24.0);
return SkySun*((glint*8.0 + 0.12)*drop*(0.01/(size*size)));
}
vec3 autumnMirror(vec3 hit,vec3 refl,vec3 sky) {
mat4 viewProj=mat4(MoodDetail[4],MoodDetail[5],MoodDetail[6],MoodDetail[7]);
float t=0.25;
for (int i=0;i < 9;++i) {
vec3 p=hit + refl*t;
vec4 clip=viewProj*vec4(p - CamPos,1.0);
if (clip.w <=0.0) break;
vec2 at=clip.xy/clip.w*0.5 + 0.5;
if (at.x < 0.0 || at.y < 0.0 || at.x > 1.0 || at.y > 1.0) break;
float depth=textureLod(Sampler1,at,0.0).r;
if (!depthIsFar(depth)) {
vec3 there=worldPosFromDepth(at,depth);
float scene=length(there - CamPos);
float ray=length(p - CamPos);
if (scene < ray - 0.05 && scene > ray - 0.6 - 0.35*t && there.y > hit.y + 0.05) {
vec2 edge=min(at,1.0 - at);
return mix(sky,textureLod(Sampler0,at,0.0).rgb,smoothstep(0.0,0.06,min(edge.x,edge.y)));
}
}
t*=1.55;
}
return sky;
}
void autumnSurface(inout vec3 scene,inout float sceneLum,vec3 hit,vec3 normal,vec3 rd,
vec3 sun,float dist,float water) {
vec3 c=scene;
vec3 block=floor(hit - normal*0.01);
float pick=hash13(block);
float green=greenness(c);
float leaf=0.0;
float lawn=0.0;
if (green > 0.0) {
leaf=green*autumnLeafiness(c,hit,normal);
if (leaf > 0.0) {
float evergreen=MoodDetail[0].y*smoothstep(0.7,0.9,c.b/max(c.r,0.001));
float turned=leaf*0.9*(1.0 - evergreen);
vec3 canopy=autumnCanopy(c,hit,normal,block,pick,dist);
float against=pow(saturate(dot(rd,sun)),3.0)*saturate(0.3 - dot(normal,sun));
scene=mix(scene,canopy,turned) + canopy*SkySun*(0.9*against*turned);
}
lawn=green*(1.0 - leaf);
vec4 straw=autumnLawn(c,hit,normal,pick,dist);
scene=mix(scene,straw.rgb,lawn*straw.a);
}
float level=smoothstep(0.95,0.99,normal.y)*(1.0 - water)*step(leaf,0.5);
if (MoodDetail[1].z > 0.0 && level > 0.0 && dist < 64.0) {
vec2 pud=autumnPuddle(hit.xz,lawn)*level*step(0.3,openSky(hit,hit.y))
*(1.0 - smoothstep(48.0,64.0,dist));
if (pud.y > 0.0) {
scene*=1.0 - 0.2*pud.y;
if (pud.x > 0.0) {
vec2 rip=vec2(sin(dot(hit.xz,vec2(5.3,2.1)) + Time*1.9),
sin(dot(hit.xz,vec2(-1.7,6.1)) - Time*1.6))*0.025;
vec3 surface=normalize(vec3(rip.x,1.0,rip.y));
vec3 refl=reflect(rd,surface);
refl.y=abs(refl.y);
float rmu=dot(refl,sun);
vec3 sky=moodSky(refl,rmu) + SkySun*pow(saturate(rmu),900.0)*6.0;
sky=autumnMirror(hit,refl,sky);
float fresnel=0.03 + 0.97*pow(1.0 - saturate(dot(-rd,surface)),5.0);
vec3 under=mix(scene*0.4,vec3(0.20,0.15,0.10)*luminance(scene)*2.0,0.6);
scene=mix(scene,mix(under,sky,saturate(fresnel*1.4 + 0.25)),pud.x);
}
}
}
if (MoodDetail[1].w > 0.0 && lawn > 0.3 && normal.y > 0.9 && dist < 26.0)
scene +=autumnDew(hit,rd,sun,dist)*lawn*smoothstep(0.05,0.3,luminance(c))
*(1.0 - smoothstep(18.0,26.0,dist));
sceneLum=luminance(scene);
}
float autumnWall(vec3 hit) {
vec2 f=fract(hit.xz);
float y=hit.y + 0.5;
vec4 n=mapAt(hit + vec3(1.0,0.0,0.0));
float wall=n.a > 0.5 && autumnGround(n) > y?1.0 - smoothstep(0.0,0.6,1.0 - f.x):0.0;
n=mapAt(hit - vec3(1.0,0.0,0.0));
wall +=n.a > 0.5 && autumnGround(n) > y?1.0 - smoothstep(0.0,0.6,f.x):0.0;
n=mapAt(hit + vec3(0.0,0.0,1.0));
wall +=n.a > 0.5 && autumnGround(n) > y?1.0 - smoothstep(0.0,0.6,1.0 - f.y):0.0;
n=mapAt(hit - vec3(0.0,0.0,1.0));
wall +=n.a > 0.5 && autumnGround(n) > y?1.0 - smoothstep(0.0,0.6,f.y):0.0;
return min(wall,1.5);
}
float autumnLeafTopped(vec2 xz) {
vec4 column=mapAt(vec3(xz.x,0.0,xz.y));
return column.a > 0.5 && abs(column.b - 3.0) < 0.5?1.0:0.0;
}
float autumnUnderTrees(vec3 hit) {
vec2 p=hit.xz*0.5 - 0.5;
vec2 i=floor(p);
vec2 f=smoothstep(0.0,1.0,p - i);
vec2 at=i*2.0 + 1.0;
return mix(mix(autumnLeafTopped(at),autumnLeafTopped(at + vec2(2.0,0.0)),f.x),
mix(autumnLeafTopped(at + vec2(0.0,2.0)),autumnLeafTopped(at + vec2(2.0)),f.x),f.y);
}
float autumnLitterShape(vec2 o,float kind) {
if (kind < 0.4) {
vec2 p=o - vec2(0.0,-0.1);
float r2=dot(p,p);
float r=sqrt(r2);
float y2=p.y*p.y,x2=p.x*p.x;
float c5=p.y*(y2*y2 - 10.0*y2*x2 + 5.0*x2*x2)/max(r2*r2*r,1.0e-6);
float lobe=pow(saturate(0.5 + 0.5*c5),0.3);
return r - (0.45 + 0.47*lobe)*(0.80 + 0.2*p.y/max(r,0.0001))*0.95;
}
float w=(kind < 0.75?0.55:0.36)*(1.0 - o.y*o.y);
return max(abs(o.x) - w,abs(o.y) - 1.0);
}
vec4 autumnLitter(vec2 q,float cover,float aa,float seed) {
vec2 base=floor(q - 0.5);
vec4 found=vec4(0.0,0.0,1.0,0.0);
float top=-1.0;
for (int j=0;j < 2;++j) {
for (int i=0;i < 2;++i) {
vec2 c=base + vec2(float(i),float(j));
vec3 h=hash33(vec3(c,seed));
if (h.x >=cover) continue;
vec3 k=fract(h*vec3(7.31,13.7,5.3) + h.yzx);
float size=0.40 + 0.18*h.z;
vec2 d=q - (c + 0.25 + 0.5*vec2(h.z,k.z));
float reach=size*1.3 + aa;
if (dot(d,d) > reach*reach) continue;
vec2 turn=normalize(k.xy - 0.5 + 0.001);
vec2 o=vec2(turn.x*d.x - turn.y*d.y,turn.y*d.x + turn.x*d.y)/size;
float kind=fract(h.x*13.7 + h.z);
float sd=autumnLitterShape(o,kind);
float a=1.0 - smoothstep(-aa/size,aa/size,sd);
found.w=max(found.w,(1.0 - smoothstep(0.0,0.3,sd))*(1.0 - a));
float z=fract(h.y*3.17 + h.z*5.3);
if (a > 0.0 && z > top) {
top=z;
float rib=1.0 - smoothstep(0.03,0.09 + aa/size,abs(o.x));
found.xyz=vec3(max(found.x,a),fract(h.z*11.3 + h.y),(0.82 + 0.36*z)*(1.0 - 0.22*rib));
}
}
}
return found;
}
vec4 autumnLitterUnder(vec2 q,float cover,float aa) {
vec2 c=floor(q);
vec3 h=hash33(vec3(c,1.7));
if (h.x >=cover) return vec4(0.0,0.0,1.0,0.0);
vec3 k=fract(h*vec3(7.31,13.7,5.3) + h.yzx);
float size=0.33 + 0.04*h.z;
vec2 d=q - (c + 0.5 + (vec2(h.z,k.z) - 0.5)*0.24);
if (dot(d,d) > (size + aa)*(size + aa)) return vec4(0.0,0.0,1.0,0.0);
vec2 turn=normalize(k.xy - 0.5 + 0.001);
vec2 o=vec2(turn.x*d.x - turn.y*d.y,turn.y*d.x + turn.x*d.y)/size;
float a=1.0 - smoothstep(-aa/size,aa/size,autumnLitterShape(o,fract(h.x*13.7 + h.z)));
return vec4(a,fract(h.z*11.3 + h.y),0.82 + 0.36*k.y,0.0);
}
void autumnSettle(inout vec3 scene,inout float sceneLum,vec3 hit,vec3 normal,float dist,
float water) {
float up=smoothstep(0.75,0.92,normal.y);
if (up <=0.0) return;
vec4 column=mapAt(hit - normal*0.01);
bool known=column.a > 0.5;
if (known && abs(column.b - 3.0) < 0.5 && hit.y > column.g + 0.3) return;
bool afloat=water > 0.5;
float detail=1.0 - smoothstep(15.0,22.0,dist);
float heap=smoothstep(-0.2,0.6,vnoise(hit.xz*0.18));
float trees=known && dist < 30.0?autumnUnderTrees(hit)*(1.0 - smoothstep(22.0,30.0,dist)):0.0;
float piles=known && detail > 0.0 && MoodDetail[1].x > 0.0?MoodDetail[1].x*autumnWall(hit):0.0;
float base=0.18*Ground*(0.4 + 1.2*heap);
float under=afloat?0.0:min(base*(2.2 + 4.0*piles) + 0.9*trees*Ground,0.97);
float over=min((base*(0.8 + 2.0*piles) + 0.4*trees*Ground)*(afloat?0.5:1.0),0.9);
float light=afloat?max(sceneLum*1.5,0.3):max(sceneLum*1.5,0.08);
float opacity=up*saturate(SnowCover*1.5);
float meanUnder=under*0.3,meanOver=over*0.32;
float meanCover=meanOver + meanUnder*(1.0 - meanOver);
vec3 meanColor=mix(vec3(0.45,0.29,0.13),vec3(0.86,0.48,0.12),meanOver/max(meanCover,0.0001))*light;
vec3 far=mix(scene,meanColor,meanCover*opacity);
if (detail > 0.0) {
vec3 rd=normalize(hit - CamPos);
float aa=dist*PixelWorld/max(-dot(rd,normal),0.2);
vec2 drift=afloat?vec2(Time*0.04,Time*0.025):vec2(0.0);
vec3 near=mix(scene,vec3(0.45,0.29,0.13)*light,meanUnder*0.6*opacity);
if (under > 0.0) {
vec4 low=autumnLitterUnder((hit.xz + drift)*3.4,under,aa*3.4);
if (low.x > 0.0) {
vec3 old=mix(vec3(0.36,0.22,0.11),vec3(0.55,0.36,0.16),low.y);
old=mix(old,vec3(0.25,0.16,0.09),step(0.85,low.y));
near=mix(near,old*low.z*light,low.x*opacity);
}
}
vec4 high=autumnLitter((hit.xz + drift)*2.6 + vec2(0.37,0.61),over,aa*2.6,5.9);
near*=1.0 - 0.35*high.w*opacity;
if (high.x > 0.0) {
vec3 treeTone=autumnTone(hash12(autumnTree(floor(hit.xz) + 0.5) + 0.71));
vec3 fresh=mix(autumnTone(high.y),treeTone,0.5)*(0.85 + 0.3*fract(high.y*7.7));
if (afloat) fresh*=vec3(0.8,0.72,0.7);
near=mix(near,fresh*high.z*light,high.x*opacity);
}
scene=mix(far,near,detail);
} else {
scene=far;
}
sceneLum=luminance(scene);
}
vec3 autumnMist(vec3 color,vec3 ro,vec3 rd,float dist,float mu) {
float amount=MoodDetail[2].w;
if (amount <=0.0) return color;
float integ=heightIntegral(ro,rd,min(dist,220.0),GroundY - 1.0,4.0);
vec3 probe=ro + rd*clamp(dist*0.5,2.0,48.0);
float banks=0.45 + 0.55*smoothstep(-0.5,0.6,vnoise(probe.xz*0.05 + vec2(Time*0.02,Time*0.008)));
float cover=1.0 - exp(-0.035*amount*banks*integ);
float sunOn=saturate(luminance(SkySun)*4.0);
vec3 mist=mix(HazeColor,SkySun,saturate(0.15 + 0.05*henyeyGreenstein(mu,0.6)*sunOn));
return mix(color,mist,cover);
}
const vec3 HALLOW_RUST=vec3(0.48,0.24,0.09);
const vec3 HALLOW_OCHRE=vec3(0.55,0.42,0.17);
const vec3 HALLOW_UMBER=vec3(0.30,0.20,0.10);
const vec3 HALLOW_SOOT=vec3(0.12,0.09,0.07);
float hallowGreen(vec3 c) {
float mx=max(c.r,max(c.g,c.b));
float sat=(mx - min(c.r,min(c.g,c.b)))/max(mx,0.001);
return smoothstep(0.08,0.25,(c.g - max(c.r,c.b))/max(c.g,0.01))*smoothstep(0.2,0.35,sat);
}
vec3 halloweenFoliage(vec3 c,vec2 uv,vec3 hit,vec3 normal,float dist,float l,out float leaf) {
leaf=0.0;
float wither=MoodDetail[0].w;
float green=wither > 0.0?hallowGreen(c):0.0;
if (green <=0.0) return c;
float patches=hallowNoise(hit.xz*0.07 + hit.y*0.1 + 13.1)*0.5 + 0.5;
float turn=green*(1.0 - smoothstep(wither - 0.15,wither + 0.1,patches));
vec4 column=mapAt(hit);
if (column.a > 0.5) {
leaf=abs(column.b - 3.0) < 0.5 && hit.y > column.g + 0.5?1.0:0.0;
} else {
float side=turn > 0.0?smoothstep(0.88,0.96,max(abs(normal.x),abs(normal.z))):0.0;
float far=smoothstep(24.0,48.0,dist);
if (side > 0.0 && far < 1.0) {
float px=1.0/max(dist*PixelWorld,0.00001)/max(Resolution.y,1.0);
vec3 b1=textureLod(Sampler0,clamp(uv - vec2(0.0,0.3*px),vec2(0.001),vec2(0.999)),0.0).rgb;
vec3 b2=textureLod(Sampler0,clamp(uv - vec2(0.0,0.45*px),vec2(0.001),vec2(0.999)),0.0).rgb;
side*=max(max(hallowGreen(b1),hallowGreen(b2)),far)
*max(smoothstep(GroundY + 1.5,GroundY + 2.5,hit.y),far);
}
float under=1.0 - smoothstep(-0.7,-0.4,normal.y);
float top=smoothstep(0.7,0.9,normal.y)*smoothstep(GroundY + 3.0,GroundY + 6.0,hit.y);
leaf=max(max(side,under),top);
}
if (turn <=0.0) return c;
vec3 turned=vec3(0.47,0.42,0.25)*(0.8 + 0.35*patches);
turned*=l*1.3/max(luminance(turned),0.05);
if (leaf > 0.0) {
vec3 cell=hit - normal*0.01;
float t=saturate(hallowNoise(hit.xz*0.11 + hit.y*0.05)*0.8 + 0.5);
vec3 tone=mix(HALLOW_RUST,HALLOW_OCHRE,smoothstep(0.3,0.5,t));
tone=mix(tone,HALLOW_UMBER,smoothstep(0.55,0.75,t));
tone*=0.92 + 0.16*hallowCell(floor(cell),61u);
tone*=l*(normal.y > 0.5?2.2:1.5)/max(luminance(tone),0.05);
float bare=wither*0.3;
float gap=mix(step(hallowCell(floor(cell*4.0),62u),bare),bare,smoothstep(10.0,16.0,dist));
tone*=1.0 - 0.5*gap;
vec3 fir=mix(vec3(l),c,0.7)*0.85;
turned=mix(turned,mix(tone,fir,smoothstep(0.65,0.85,c.b/max(c.r,0.001))),leaf);
}
return mix(c,turned,turn);
}
float hallowGlint(vec3 rd,vec3 hit,float along,float across) {
vec3 m=normalize(SunDir);
if (dot(vec3(rd.x,-rd.y,rd.z),m) < 1.0 - 3.0*along) return 0.0;
vec3 h=normalize(m - rd);
vec2 bearing=normalize(m.xz + vec2(0.00001,0.0));
float ha=dot(h.xz,bearing);
float hc=h.x*bearing.y - h.z*bearing.x;
float d=exp(-(ha*ha/(along*along) + hc*hc/(across*across)));
if (d < 0.002) return 0.0;
float sparkle=pow(saturate(hallowNoise(hit.xz*7.0 + Time*vec2(1.3,0.7))*0.5 + 0.5),4.0);
return d*(0.4 + 1.2*sparkle);
}
vec4 hallowLeaves(vec2 xz,float share,float pixel,out float contact) {
contact=1.0;
vec4 found=vec4(0.0);
vec2 first=floor(xz*3.0 - 0.5);
for (int j=0;j < 2;++j) {
for (int i=0;i < 2;++i) {
vec2 id=first + vec2(float(i),float(j));
if (hallowCell(vec3(id,0.0),71u) >=share) continue;
for (int k=0;k < 2;++k) {
vec3 h=hallowCell3(vec3(id,float(k)),72u);
if (k==1 && h.z > 0.55) break;
vec2 centre=(id + 0.5 + (h.xy - 0.5)*0.5)/3.0;
float a=h.z*31.4159 + float(k)*2.1;
vec2 dir=vec2(cos(a),sin(a));
float len=0.06 + 0.07*fract(h.x*13.7);
vec2 rel=xz - centre;
float along=dot(rel,dir)/len;
float across=rel.x*dir.y - rel.y*dir.x;
float form=fract(h.y*9.1);
float halfW=len*(0.32 + 0.3*form)*max(1.0 - along*along,0.0)*(1.0 - 0.3*along);
if (fract(h.x*5.3) < 0.33) halfW*=1.0 + 0.22*sin(along*9.0 + h.z*6.0);
float edge=abs(along) < 1.0?abs(across) - halfW:1.0;
if (edge > 0.025) continue;
contact=min(contact,mix(0.82,1.0,smoothstep(0.0,0.025,edge)));
float cover=1.0 - smoothstep(-pixel,pixel,edge);
if (cover <=0.0) continue;
float pick=fract(h.y*17.3 + h.z*3.1);
vec3 col=pick < 0.35?HALLOW_UMBER:(pick < 0.7?HALLOW_RUST:(pick < 0.9?HALLOW_SOOT:HALLOW_OCHRE));
col*=(0.85 + 0.3*fract(h.x*29.1))*(0.8 + 0.35*saturate(0.5 + 0.5*across/max(halfW,0.001)));
col*=1.0 - 0.35*(1.0 - smoothstep(0.004,0.006 + pixel,abs(across)))*step(abs(along),0.9);
found=vec4(mix(found.rgb,col,cover),max(found.a,cover));
}
}
}
return found;
}
void halloweenSurface(inout vec3 scene,inout float sceneLum,out vec3 base,out vec2 wet,out float crown,
vec2 uv,vec3 hit,vec3 normal,vec3 rd,float dist,float near,float water) {
base=scene;
wet=vec2(0.0);
crown=0.0;
if (SnowCover <=0.0) return;
float mx=max(scene.r,max(scene.g,scene.b));
float sat=(mx - min(scene.r,min(scene.g,scene.b)))/max(mx,0.001);
float warm=step(scene.b,scene.g)*step(scene.g,scene.r);
float floorLum=mix(0.30,0.12,smoothstep(0.80,0.92,sat));
float selfLit=max(smoothstep(0.75,0.95,sceneLum),
warm*smoothstep(0.45,0.80,sat)*smoothstep(floorLum,floorLum + 0.22,sceneLum));
float level=MoodDetail[5].w > 0.0?MoodDetail[5].w:0.3;
vec3 albedo=scene/max(level*vanillaFaceShade(normal),0.03);
bool snowy=luminance(albedo) > 0.6 && sat < 0.15;
float origGreen=hallowGreen(scene);
float leaf;
vec3 withered=halloweenFoliage(scene,uv,hit,normal,dist,sceneLum,leaf);
scene=mix(withered,scene,selfLit);
crown=leaf;
float up=smoothstep(0.7,0.9,normal.y);
float onPlane=abs(fract(hit.y + 0.5) - 0.5);
float tolerance=0.004 + dist*0.0004;
bool plane=onPlane < tolerance;
bool pathTop=abs(fract(hit.y) - 0.9375) < tolerance;
float skyOver=HasMap !=0?openSky(hit,hit.y):1.0 - MoodDetail[4].w*(1.0 - smoothstep(4.0,10.0,dist));
float indoor=skyOver;
float roofless=HasMap !=0?step(0.1,skyOver):skyOver;
vec3 moonCol=hallowMoonColor();
bool moonOn=MoodDetail[1].x > 0.0;
float lake=water;
if (lake <=0.0 && normal.y > 0.97 && dist > 40.0)
lake=smoothstep(0.25,0.4,(scene.b - max(scene.r,0.92*scene.g))/max(scene.b,0.01));
float damp=MoodDetail[4].x*up*(1.0 - smoothstep(40.0,48.0,dist))*indoor
*(1.0 - lake)*(1.0 - leaf)*(1.0 - smoothstep(0.0,0.25,selfLit))*(snowy?0.0:1.0);
if (damp > 0.0) {
float l=luminance(scene);
scene=mix(vec3(l),scene,1.0 + 0.15*damp)*(1.0 - 0.28*damp);
if (dist < 64.0) {
float glance=pow(1.0 - saturate(-rd.y),5.0);
scene +=(SkyHorizon*0.25*glance + (moonOn?moonCol*0.05*hallowGlint(rd,hit,0.3,0.2):vec3(0.0)))
*damp;
}
}
float puddle=0.0;
if (damp > 0.0 && MoodDetail[4].z > 0.0 && normal.y > 0.97 && dist < 40.0 && (plane || pathTop)
&& origGreen < 0.3) {
float n=hallowNoise(hit.xz*0.35)*0.65 + hallowNoise(hit.xz*0.9)*0.35;
float edge=0.7 - MoodDetail[4].z*0.6;
puddle=smoothstep(edge,edge + 0.06,n)*(1.0 - smoothstep(32.0,40.0,dist))*indoor;
if (puddle > 0.0) {
vec2 rip=vec2(hallowNoise(hit.xz*2.1 + vec2(Time*0.3,0.0)),hallowNoise(hit.xz*2.1 + vec2(5.0,-Time*0.25)))*0.015;
vec3 surface=normalize(vec3(rip.x,1.0,rip.y));
vec3 refl=reflect(rd,surface);
refl.y=abs(refl.y);
float fresnel=0.04 + 0.96*pow(1.0 - saturate(dot(-rd,surface)),5.0);
float rim=4.0*puddle*(1.0 - puddle);
vec3 pool=scene*0.45*(1.0 - 0.4*rim);
pool=mix(pool,halloweenSkyCheap(refl),saturate(fresnel + 0.3));
if (moonOn) pool +=moonCol*(0.8*hallowGlint(rd,hit,0.12,0.06));
scene=mix(scene,pool,puddle);
}
}
if (lake > 0.0 && MoodDetail[4].y > 0.0) {
vec2 rip=vec2(hallowNoise(hit.xz*1.3 + vec2(Time*0.3,0.0)),hallowNoise(hit.xz*1.3 + vec2(5.0,-Time*0.25)))*0.05;
vec3 surface=normalize(vec3(rip.x,1.0,rip.y));
vec3 refl=reflect(rd,surface);
refl.y=abs(refl.y);
float fresnel=0.04 + 0.96*pow(1.0 - saturate(dot(-rd,surface)),5.0);
float mirror=lake*MoodDetail[4].y;
scene=mix(scene,halloweenSkyCheap(refl)*0.9,saturate(fresnel + 0.15)*mirror);
if (moonOn) scene +=moonCol*(0.8*hallowGlint(rd,hit,0.18,0.05)*mirror);
}
float litter=Ground*up*(1.0 - lake)*(1.0 - leaf)*(1.0 - smoothstep(0.0,0.25,selfLit))*roofless
*(snowy?0.0:1.0)*(1.0 - smoothstep(36.0,48.0,dist));
if (litter > 0.0 && (plane || pathTop)) {
float heap=smoothstep(-0.3,0.5,hallowNoise(hit.xz*0.18));
float share=saturate(Ground*(0.08 + 0.85*heap*heap));
float detail=MoodDetail[6].w > 1.5?14.0:(MoodDetail[6].w > 0.5?10.0:0.0);
float shapes=1.0 - smoothstep(detail - 3.0,detail,dist);
float light=luminance(scene)/0.24;
vec3 average=vec3(0.33,0.20,0.09)*light;
float expected=share*0.16;
vec3 tinted=mix(scene,average,expected*0.9)*(1.0 - 0.08*expected);
if (shapes > 0.0) {
float contact;
float pixel=dist*PixelWorld/max(-rd.y,0.3);
vec4 leaves=hallowLeaves(hit.xz,share,pixel,contact);
vec3 lying=mix(scene*contact,leaves.rgb*light,leaves.a);
scene=mix(tinted,lying,shapes);
} else {
scene=tinted;
}
}
base=scene;
wet=vec2(damp,puddle);
float wrapLit=saturate((dot(normal,LightDir) + 0.15)/1.15);
float cloudShade=1.0;
if (MoodDetail[5].x > 0.0 && MoodDetail[1].w > 0.0 && moonOn && MoodDetail[6].w > 0.5) {
vec2 at=hallowCloudUv(normalize(SunDir)) + (hit.xz - CamPos.xz)*(0.9*2.4/250.0);
cloudShade=1.0 - 0.6*MoodDetail[5].x*hallowClouds(at,2,false,1.0);
}
vec3 key=1.0 + MoodDetail[0].x*near*(LightGain*wrapLit*cloudShade - 0.32*(1.0 - wrapLit));
float shade=MoodDetail[6].w > 0.5?MoodDetail[0].z*near*(1.0 - selfLit):0.0;
float ao=shade > 0.0?ambientOcclusion(uv,hit,normal,dist):0.0;
vec3 cold=mix(vec3(1.0),ShadowTint/max(luminance(ShadowTint),0.05)*0.4,
saturate(shade*pow(max(ao,0.0),0.6)*1.6));
scene*=mix(key*cold,vec3(1.0),selfLit);
float bearing;
float flash=hallowFlash(bearing);
if (flash > 0.0) {
vec3 toFlash=normalize(vec3(cos(bearing),0.35,sin(bearing)));
scene +=min(albedo,vec3(1.0))*vec3(0.8,0.85,1.0)
*(flash*0.1*max(dot(normal,toFlash),0.0)*indoor);
}
sceneLum=luminance(scene);
}
vec3 halloweenNight(vec3 scene,float crown) {
float l=luminance(scene);
float s=MoodDetail[0].y*(1.0 - smoothstep(0.015,0.16,l))*(1.0 - 0.6*crown);
return mix(scene,l*vec3(0.78,0.90,1.18),s*0.75);
}
float halloweenLampFog(vec3 lampAt) {
float amount=MoodDetail[3].x;
if (amount <=0.0) return 1.0;
float height=MoodDetail[3].y;
float y=CamPos.y + lampAt.y;
float density=amount*saturate((MoodDetail[3].z + height - y)/(0.6*height) + 0.5)
*(1.0 - 0.9*MoodDetail[4].w);
return 1.0 + 2.0*density;
}
uint lampBits(int i) {
return uint(round(Lamps[2*i + 1].w*16777216.0));
}
vec3 lampAlbedo(vec3 c) {
float peak=max(c.r,max(c.g,c.b));
return c*min(2.5,0.8/max(peak,0.001)) + 0.015;
}
vec3 lampLight(vec3 at,vec3 normal) {
vec3 sum=vec3(0.0);
for (int i=0;i < 16;++i) {
if (i >=LampCount) break;
vec4 lamp=Lamps[2*i];
vec3 toLamp=lamp.xyz - at;
float d2=dot(toLamp,toLamp);
float r2=lamp.w*lamp.w;
if (d2 >=r2) continue;
float facing=saturate((dot(normal,toLamp)*inversesqrt(max(d2,0.0001)) + 0.2)/1.2);
float x=d2/r2;
float window=(1.0 - x*x)*(1.0 - x*x);
sum +=Lamps[2*i + 1].rgb*(facing*window/(d2 + 0.5));
}
return sum;
}
uint lanternMix(uint x) {
x ^=x >> 16u;
x*=0x7FEB352Du;
x ^=x >> 15u;
x*=0x846CA68Bu;
x ^=x >> 16u;
return x;
}
float lanternRand(uint r,uint k) {
return float(lanternMix(r*0x9E3779B9u + k*0x632BE5ABu) >> 8u)*(1.0/16777216.0);
}
float lanternBox(vec2 p,vec2 b) {
vec2 d=abs(p) - b;
return length(max(d,0.0)) + min(max(d.x,d.y),0.0);
}
float lanternTriangle(vec2 p,vec2 p0,vec2 p1,vec2 p2) {
vec2 e0=p1 - p0;
vec2 e1=p2 - p1;
vec2 e2=p0 - p2;
vec2 v0=p - p0;
vec2 v1=p - p1;
vec2 v2=p - p2;
vec2 pq0=v0 - e0*clamp(dot(v0,e0)/dot(e0,e0),0.0,1.0);
vec2 pq1=v1 - e1*clamp(dot(v1,e1)/dot(e1,e1),0.0,1.0);
vec2 pq2=v2 - e2*clamp(dot(v2,e2)/dot(e2,e2),0.0,1.0);
float s=sign(e0.x*e2.y - e0.y*e2.x);
vec2 d=min(min(vec2(dot(pq0,pq0),s*(v0.x*e0.y - v0.y*e0.x)),
vec2(dot(pq1,pq1),s*(v1.x*e1.y - v1.y*e1.x))),
vec2(dot(pq2,pq2),s*(v2.x*e2.y - v2.y*e2.x)));
return -sqrt(d.x)*sign(d.y);
}
vec4 faceJitter(uint r) {
return vec4(0.9 + 0.2*lanternRand(r,1u),(lanternRand(r,2u) - 0.5)*0.06,
(lanternRand(r,3u) - 0.5)*0.06,(lanternRand(r,4u) - 0.5)*0.16);
}
float halloweenFaceShape(vec2 q,int face) {
vec2 m=vec2(abs(q.x),q.y);
bool upper=q.y > 0.0;
float nose=abs(q.y) < 0.14?lanternTriangle(q,vec2(-0.065,-0.06),vec2(0.065,-0.06),vec2(0.0,0.055)):1.0;
if (face==0) {
if (upper) return min(lanternTriangle(m,vec2(0.22,0.10),vec2(0.54,0.10),vec2(0.38,0.34)),nose);
float mouth=max(max(length(q - vec2(0.0,0.12)) - 0.56,0.60 - length(q - vec2(0.0,0.30))),
max(q.y + 0.12,-0.50 - q.y));
float teeth=min(lanternBox(vec2(m.x - 0.17,q.y + 0.30),vec2(0.045,0.055)),
lanternBox(vec2(q.x,q.y + 0.42),vec2(0.045,0.05)));
return min(nose,max(mouth,-teeth));
}
if (face==1) {
if (upper) {
vec2 e=m - vec2(0.38,0.18);
e=vec2(0.9394*e.x + 0.3429*e.y,-0.3429*e.x + 0.9394*e.y);
return min(lanternTriangle(e,vec2(-0.17,0.06),vec2(0.17,0.06),vec2(0.03,-0.12)),nose);
}
float bend=0.22*q.x*q.x;
float top=-0.17 + bend - 0.065*abs(fract(q.x/0.14) - 0.5)*2.0;
float bottom=-0.41 + bend + 0.065*abs(fract(q.x/0.14 + 0.5) - 0.5)*2.0;
return min(nose,max(max(q.y - top,bottom - q.y)*0.75,m.x - 0.44));
}
if (face==2) {
float small=abs(q.y) < 0.12?lanternTriangle(q,vec2(-0.05,-0.05),vec2(0.05,-0.05),vec2(0.0,0.03)):1.0;
if (upper) return min(length(m - vec2(0.36,0.20)) - 0.12,small);
return min(small,(length((q - vec2(0.0,-0.30))/vec2(0.13,0.17)) - 1.0)*0.13);
}
if (face==3) {
if (upper) return min(max(length(m - vec2(0.36,0.13)) - 0.15,0.155 - length(m - vec2(0.36,0.05))),nose);
float mouth=max(max(length(q - vec2(0.0,0.25)) - 0.72,0.74 - length(q - vec2(0.0,0.42))),
max(q.y + 0.10,-0.56 - q.y));
float teeth=min(lanternBox(vec2(m.x - 0.12,q.y + 0.335),vec2(0.04,0.045)),
lanternBox(vec2(m.x - 0.30,q.y + 0.39),vec2(0.04,0.045)));
return min(nose,max(mouth,-teeth));
}
if (face==4) {
float slit=abs(q.y) < 0.12?lanternTriangle(q,vec2(-0.04,0.03),vec2(0.04,0.03),vec2(0.0,-0.06)):1.0;
if (upper) {
vec2 e=m - vec2(0.36,0.18);
e=vec2(0.9553*e.x + 0.2955*e.y,-0.2955*e.x + 0.9553*e.y);
return min(max(length(e - vec2(0.0,-0.2)) - 0.235,length(e - vec2(0.0,0.2)) - 0.235),slit);
}
float mid=-0.32 + 0.6*q.x*q.x;
float mouth=max(abs(q.y - mid) - 0.045,m.x - 0.48);
float fang=lanternTriangle(vec2(m.x,q.y - (mid + 0.045)),vec2(0.105,0.01),vec2(0.195,0.01),
vec2(0.15,-0.075));
return min(slit,max(mouth,-fang));
}
vec2 e=m - vec2(0.34,0.16);
e=vec2(0.9394*e.x - 0.3429*e.y,0.3429*e.x + 0.9394*e.y);
return min(min((length(e/vec2(0.10,0.15)) - 1.0)*0.10,nose),
(length((q - vec2(0.0,-0.30))/vec2(0.12,0.24)) - 1.0)*0.12);
}
float halloweenFace(vec2 q,int face,uint r) {
if (abs(q.x) > 0.62 || abs(q.y) > 0.6) return 1.0;
vec4 j=faceJitter(r);
vec2 d=q - j.yz;
float ca=cos(j.w);
float sa=sin(j.w);
q=vec2(ca*d.x + sa*d.y,-sa*d.x + ca*d.y)/j.x;
float knife=0.012*sin(q.x*41.0 + lanternRand(r,10u)*9.0)*sin(q.y*37.0);
return (halloweenFaceShape(q,face) + knife)*j.x;
}
float halloweenLampMask(int i,vec3 fromLamp) {
uint bits=lampBits(i);
uint code=bits >> 20u;
if (code >=12u) return code==14u?0.35:1.0;
if (MoodDetail[5].y <=0.0) return 0.5;
float yaw=float((bits >> 12u) & 255u)*(6.2831853/256.0);
float s=0.5 + 0.1*float((bits >> 8u) & 15u);
bool tall=code >=6u;
int face=int(code) - (tall?6:0);
float cy=cos(yaw);
float sy=sin(yaw);
vec3 d=normalize(vec3(cy*fromLamp.x - sy*fromLamp.z,fromLamp.y,sy*fromLamp.x + cy*fromLamp.z));
float a=0.275;
float b=(tall?1.05:0.80)*a;
float flame=(0.08 + 0.13*s)/s - 0.9*b - 0.002;
vec3 o=vec3(0.0,flame*a/b,0.0);
vec3 e=vec3(d.x,d.y*a/b,d.z);
float qa=dot(e,e);
float qb=dot(o,e);
float t=(-qb + sqrt(max(qb*qb - qa*(dot(o,o) - a*a),0.0)))/qa;
float y=flame + d.y*t;
float leak=0.05 + 0.07*smoothstep(0.75,0.95,y/b);
float theta=atan(d.x,d.z);
if (abs(theta) > 1.2) return leak;
return mix(leak,1.0,smoothstep(0.035,-0.035,halloweenFace(vec2(theta,y/a),face,bits & 255u)));
}
float lampRank(int i,int n,float d) {
int wisps=int(MoodDetail[6].x + 0.5);
if (i < wisps) return 1.0;
n +=wisps;
if (i >=n) return 0.0;
return n < LampCount?saturate(length(Lamps[2*n].xyz) - d):1.0;
}
vec3 halloweenLampLight(vec3 scene,vec3 base,vec2 wet,vec3 at,vec3 normal,vec3 rd,float dist) {
float level=max(MoodDetail[5].w,0.03);
float shade=normal.y > 0.5?1.0:(normal.y < -0.5?0.5:(abs(normal.z) > abs(normal.x)?0.8:0.6));
vec3 albedo=base/(level*shade);
float own=max(albedo.r,max(albedo.g,albedo.b));
albedo=clamp(albedo,0.0,1.2)*smoothstep(1.8,1.1,own);
float indoor=1.0 - MoodDetail[4].w*(1.0 - smoothstep(4.0,10.0,dist));
bool glints=wet.x > 0.0 && normal.y > 0.9;
vec3 diffuse=vec3(0.0);
vec3 spec=vec3(0.0);
for (int i=0;i < 16;++i) {
if (i >=LampCount) break;
vec4 lamp=Lamps[2*i];
vec3 toLamp=lamp.xyz - at;
float d2=dot(toLamp,toLamp);
float r2=lamp.w*lamp.w;
if (d2 >=r2) continue;
vec3 colour=Lamps[2*i + 1].rgb;
float peak=max(colour.r,max(colour.g,colour.b));
float x=d2/r2;
float window=(1.0 - x*x)*(1.0 - x*x);
float atten=window/(d2 + 0.5) - 0.02/max(peak,0.02);
if (atten <=0.0) continue;
vec3 l=toLamp*inversesqrt(max(d2,0.0001));
float facing=saturate((dot(normal,l) + 0.05)/1.05);
if (facing <=0.0) continue;
float strength=atten*peak*facing;
float pattern=smoothstep(0.02,0.05,strength);
if (MoodDetail[6].w < 0.5) pattern*=lampRank(i,4,length(lamp.xyz));
float mask=pattern > 0.0?mix(0.1,halloweenLampMask(i,-toLamp),pattern):0.1;
diffuse +=colour*(facing*atten*mask);
float glint=glints?lampRank(i,8,length(lamp.xyz)):0.0;
if (glint > 0.0) {
vec3 h=normalize(l - rd);
float nh=saturate(dot(normal,h));
float rough=mix(0.35,0.08,saturate(wet.y));
float a2=rough*rough*rough*rough;
float k=nh*nh*(a2 - 1.0) + 1.0;
float ggx=min(a2/(3.14159265*k*k),60.0);
spec +=colour*(ggx*atten*mask*wet.x*0.6*glint*saturate(dot(normal,l)));
}
}
return scene + (albedo*diffuse + spec)*indoor;
}
float beamErf(float x,float ex2) {
float t=1.0/(1.0 + 0.3275911*abs(x));
float y=((((1.061405429*t - 1.453152027)*t + 1.421413741)*t - 0.284496736)*t + 0.254829592)*t;
return sign(x)*(1.0 - y*ex2);
}
const float BEAM_LENGTH=3.5;
const float BEAM_KNEE=0.6;
float lanternBeam(vec4 axis,vec4 across,vec4 up,vec4 eye,float reach,vec3 rd,float t0,float t1) {
float start=axis.w;
float b=dot(rd,axis.xyz);
float e=eye.z;
if (abs(b) > 1.0e-4) {
float ta=(0.8*start - e)/b;
float tb=(reach - e)/b;
t0=max(t0,min(ta,tb));
t1=min(t1,max(ta,tb));
}
if (t1 <=t0) return 0.0;
float sa=e + b*t0;
float sb=e + b*t1;
if (min(sa,sb) < 0.5*start) return 0.0;
float ua=1.0/sa;
float ub=1.0/sb;
vec2 iw=1.0/vec2(across.w,up.w);
vec2 c=eye.xy;
vec2 p=vec2(dot(rd,across.xyz),dot(rd,up.xyz));
vec2 qa=(c + p*t0)*(ua*iw);
vec2 d=(c + p*t1)*(ub*iw) - qa;
float dd=dot(d,d);
vec2 qc=qa + d*clamp(-dot(qa,d)/max(dd,1.0e-12),0.0,1.0);
if (dot(qc,qc) > 12.25) return 0.0;
float m=(t1 - t0)*ua*ub;
float g;
float u;
if (dd < 0.0009) {
vec2 q=qa + 0.5*d;
g=m*exp(-dot(q,q));
u=0.5*(ua + ub);
} else {
float inv=inversesqrt(dd);
float xa=dot(qa,d)*inv;
float xb=xa + dd*inv;
float perp=(qa.x*d.y - qa.y*d.x)*inv;
float ea=exp(-xa*xa);
float eb=exp(-xb*xb);
float area=beamErf(xb,eb) - beamErf(xa,ea);
g=m*inv*exp(-perp*perp)*0.8862269*area;
float xm=clamp((ea - eb)/(1.7724539*max(area,1.0e-30)),xa,xb);
u=mix(ua,ub,(xm - xa)*inv);
}
float s=1.0/u;
float amp=smoothstep(start*0.8,start*1.4,s)*smoothstep(reach,reach*0.7,s);
float hg=1.1225 + 0.7*b;
hg=0.8775/(hg*sqrt(hg));
return g*amp/(1.0 + u*u)*hg*eye.w;
}
vec3 lanternShafts(int k,vec3 rd,float dist,float bright) {
int at=15*k;
vec3 flame=Beams[at].xyz;
float near=dot(flame,rd);
vec3 miss=rd*near - flame;
float miss2=dot(miss,miss);
if (miss2 > 12.25) return vec3(0.0);
float reach=sqrt(12.25 - miss2);
float t0=max(near - reach,0.0);
float t1=min(near + reach,dist);
if (t1 <=t0) return vec3(0.0);
vec3 side=Beams[at + 11].xyz;
vec3 front=vec3(-side.z,0.0,side.x);
float facing=dot(front,rd);
if (max(facing*t0,facing*t1) < dot(front,flame) - 0.1) return vec3(0.0);
float beams=0.0;
for (int j=0;j < 3;++j) {
int beam=at + 2 + 4*j;
beams +=lanternBeam(Beams[beam],Beams[beam + 1],Beams[beam + 2],Beams[beam + 3],Beams[at + 14][j],rd,
t0,t1);
}
return Beams[at + 1].rgb*(bright*smoothstep(12.25,6.25,miss2)*beams);
}
vec3 halloweenShafts(vec3 color,vec3 rd,float dist) {
if (Beams[0].w + Beams[15].w + Beams[30].w <=0.0) return color;
vec3 sum=vec3(0.0);
for (int k=0;k < 3;++k) {
float bright=Beams[15*k].w;
if (bright > 0.0) sum +=lanternShafts(k,rd,dist,bright);
}
vec3 light=sum*(1.0 - MoodDetail[4].w*(1.0 - smoothstep(4.0,10.0,dist)));
return color + light/(1.0 + luminance(light)/BEAM_KNEE);
}
const float LAMP_HALO=10.0;
vec3 lampGlow(vec3 rd,float dist,float sigma,float thickness) {
float k=2.0/max(thickness,1.0);
vec3 sum=vec3(0.0);
for (int i=0;i < 16;++i) {
if (i >=LampCount) break;
vec4 lamp=Lamps[2*i];
float along=dot(lamp.xyz,rd);
float h2=max(dot(lamp.xyz,lamp.xyz) - along*along,0.0);
float r2=lamp.w*lamp.w;
if (h2 >=r2) continue;
float chord=sqrt(r2 - h2);
float enter=max(along - chord,0.0) - along;
float leave=min(along + chord,dist) - along;
if (leave <=enter) continue;
float soft=sqrt(h2 + 0.12);
float seen=(atan(leave/soft) - atan(enter/soft))/soft;
float air=exp(-clamp(k*max(CamPos.y + lamp.y - (GroundY - 2.0),0.0),0.0,60.0));
if (Kind==6) {
uint code=lampBits(i) >> 20u;
air*=halloweenLampFog(lamp.xyz)*(code < 12u || code==14u?0.3:1.0);
}
float edge=1.0 - h2/r2;
sum +=Lamps[2*i + 1].rgb*(seen*air*edge*edge);
}
return sum*sigma*LAMP_HALO;
}
float snowFrostCover(vec2 corner,float knob,out float crystal) {
crystal=0.0;
float reach=saturate(knob*2.2)*(0.9 + 0.1*sin(Time*0.21));
float creep=max(knob - 0.45,0.0)*0.6;
float edge=smoothstep(0.42 - creep,1.05 - creep,length(corner))*reach;
float rise=edge*1.4 - 0.25;
if (rise + 0.5*reach <=0.35) return 0.0;
float coarse=snoise(vec3(corner*14.0,3.7));
if (rise + (coarse*0.25 + 0.25)*reach <=0.35) return 0.0;
crystal=coarse*0.5 + snoise(vec3(corner*38.0,9.1))*0.5;
return smoothstep(0.35,0.9,saturate(rise + crystal*0.5*reach));
}
vec3 snowFrost(vec3 color,vec2 corner) {
if (SnowCover <=0.0) return color;
float crystal;
float frost=snowFrostCover(corner,MoodDetail[0].x,crystal);
if (frost <=0.0) return color;
float air=luminance(HazeColor);
vec3 frosted=mix(color,HazeColor*1.07,0.65) + vec3(crystal*0.092*air);
return mix(color,frosted,frost*0.9);
}
vec3 dustGlare(vec3 color,vec2 corner,vec2 uv,float aspect,float mu,float sunOnScreen) {
float seen=0.0;
for (int i=0;i < 5;++i) {
vec2 s=clamp(SunScreen.xy + SUN_TAPS[i],vec2(0.001),vec2(0.999));
seen +=depthIsFar(textureLod(Sampler1,s,0.0).r)?0.2:0.0;
}
float glare=sunOnScreen*seen*saturate(Vignette*2.2);
if (glare > 0.001) {
vec2 sunC=(SunScreen.xy - 0.5)*vec2(aspect,1.0);
vec3 flare=vec3(0.0);
for (int i=0;i < 4;++i) {
float dg=length(corner - sunC*GHOST_AT[i])/GHOST_R[i];
float disc=smoothstep(1.0,0.7,dg)*(0.6 + 0.4*smoothstep(0.5,0.95,dg));
flare +=SkySun*GHOST_TINT[i]*(disc*GHOST_GAIN[i]);
}
float nearSun=pow(saturate(mu*0.5 + 0.5),24.0);
vec2 glass=uv*vec2(aspect,1.0);
float specks=lensSpecks(glass*22.0,0.3) + lensSpecks(glass*57.0 + 3.7,0.2)*0.6;
flare +=SkySun*(specks*nearSun*0.6);
color=mix(color,color*0.85 + SkySun*0.15,glare*0.25);
color +=flare*glare;
}
return color;
}
vec3 halloweenWispCores(vec3 color,vec3 ro,vec3 rd,float dist,vec2 uv) {
float wisps=MoodDetail[6].x;
if (wisps < 0.5) return color;
float swell=1.0 + 2.0*MoodDetail[3].x;
float reach2=4.0*swell*swell;
for (int i=0;i < 4;++i) {
if (float(i) >=wisps || i >=LampCount) break;
vec3 at=Lamps[2*i].xyz;
float t0=dot(at,rd);
if (t0 <=0.05 || dot(at,at) - t0*t0 > reach2) continue;
float seen=smoothstep(t0 - 0.3,t0,dist);
if (seen <=0.0) continue;
vec3 off=rd*t0 - at;
off.y*=0.75;
float h2=dot(off,off);
float rc=max(0.08,1.5*t0*PixelWorld);
float heart=exp(-h2/(rc*rc));
float aura=exp(-h2/0.1)*0.45;
float glow=exp(-h2/(1.5*swell*swell))*0.1;
float sum=heart*2.2 + aura + glow;
if (sum < 0.002) continue;
vec3 tint=Lamps[2*i + 1].rgb*1.8;
vec3 hot=mix(tint,vec3(max(luminance(tint),0.0)*1.6),heart*0.75);
color=screenBlend(color,saturate3(hot*(sum*seen)));
}
return color;
}
vec3 halloweenSpectre(vec3 color,vec3 ro,vec3 rd,float dist,vec2 uv) {
float alpha=MoodDetail[7].w;
if (alpha <=0.0) return color;
vec3 base=MoodDetail[7].xyz;
float height=max(MoodDetail[6].z,0.5);
float a=dot(rd.xz,rd.xz);
if (a < 1.0e-6) return color;
float tc=dot(rd.xz,base.xz)/a;
float off2=max(dot(base.xz,base.xz) - tc*tc*a,0.0);
if (tc <=0.0 || off2 > 0.16 || tc > dist + 0.4) return color;
float y=(rd.y*tc - base.y)/height;
if (y < 0.0 || y > 1.02) return color;
vec4 middle=InvViewProj*vec4(0.0,0.0,ndcDepth(nearDepth()),1.0);
vec3 forward=normalize(middle.xyz/middle.w);
alpha*=1.0 - smoothstep(0.906,0.990,dot(forward,normalize(base + vec3(0.0,0.55*height,0.0))));
if (alpha <=0.001) return color;
float seed=MoodDetail[6].y*61.0;
vec3 at=ro + rd*tc;
float stir=snoise(vec3(at.xz*1.7,at.y*1.1 - Time*0.45 + seed));
float width=mix(0.27,0.16,smoothstep(0.08,0.5,y)) + 0.09*smoothstep(0.5,0.7,y)
- 0.17*smoothstep(0.72,0.8,y);
width*=1.0 + 0.22*stir;
float body=2.0*sqrt(max(width*width - off2,0.0))*step(y,0.8);
vec3 toHead=base + vec3(0.0,0.88*height,0.0);
float along=dot(toHead,rd);
float headR=0.115*(1.0 + 0.1*stir);
float head=2.0*sqrt(max(headR*headR - (dot(toHead,toHead) - along*along),0.0));
float through=(body + head)/sqrt(a);
float shown=(1.0 - exp(-2.2*through*(0.75 + 0.25*stir)))*smoothstep(0.0,0.35,y)
*smoothstep(tc - 0.3,tc + 0.1,dist);
vec3 fog=gradeColor(HazeColor*1.1 + SkySun*0.2);
return mix(color,fog,shown*alpha*0.6);
}
vec3 stormRings(vec2 xz,float rain) {
vec3 rings=vec3(0.0);
for (int layer=0;layer < 2;++layer) {
vec2 q=xz*1.8 + float(layer)*0.5;
vec2 id=floor(q);
vec3 h=hash33(vec3(id,13.0 + float(layer)*5.0));
if (h.z > 0.35 + 0.65*rain) continue;
float life=fract(Time*1.1 + h.x);
vec2 rel=q - id - 0.3 - 0.4*vec2(h.y,fract(h.x*7.0));
float r=length(rel);
float x=(r - 0.3*life)/0.04;
float crest=exp(-x*x)*(1.0 - life)*(1.0 - life);
rings +=vec3(rel/max(r,0.0001)*(x*crest),crest);
}
return rings;
}
void stormSurface(inout vec3 scene,inout float sceneLum,vec3 hit,vec3 normal,vec3 rd,float dist,float water) {
vec3 albedo=min(scene/max(MoodDetail[2].w*vanillaFaceShade(normal),0.05),vec3(1.0));
float open=HasMap !=0?openSky(hit,hit.y):1.0;
float up=smoothstep(0.7,0.9,normal.y);
float wet=MoodDetail[2].x*open*mix(0.35,1.0,up)*(1.0 - water)*(1.0 - smoothstep(48.0,64.0,dist));
if (wet > 0.0) {
float l=luminance(scene);
scene=mix(vec3(l),scene,1.0 + 0.2*wet)*(1.0 - 0.3*wet);
float glance=pow(1.0 - saturate(dot(-rd,normal)),4.0);
scene +=stormSkyCheap(reflect(rd,normal))*(0.25*glance*wet*up);
}
float puddle=0.0;
if (wet > 0.0 && normal.y > 0.97 && dist < 40.0 && abs(fract(hit.y + 0.5) - 0.5) < 0.004 + dist*0.0004
&& greenness(scene) < 0.3) {
float n=vnoise(hit.xz*0.35)*0.65 + vnoise(hit.xz*0.9 + 3.0)*0.35;
float edge=0.62 - 0.5*MoodDetail[2].x;
puddle=smoothstep(edge,edge + 0.06,n)*(1.0 - smoothstep(32.0,40.0,dist))*open;
}
float pool=max(puddle,water*open);
if (pool > 0.0) {
vec3 rings=dist < 18.0 && MoodDetail[2].y > 0.0
?stormRings(hit.xz,MoodDetail[2].y)*(1.0 - smoothstep(10.0,18.0,dist))
:vec3(0.0);
vec3 surface=normalize(vec3(rings.x*0.3,1.0,rings.y*0.3));
vec3 refl=reflect(rd,surface);
refl.y=abs(refl.y);
float fresnel=0.04 + 0.96*pow(1.0 - saturate(dot(-rd,surface)),5.0);
vec3 mirror=mix(scene*0.5,stormSkyCheap(refl),saturate(fresnel + 0.2)) + SkyHorizon*(0.3*rings.z);
scene=mix(scene,mirror,pool*(1.0 - 0.2*water));
}
float light=MoodDetail[1].w;
if (light > 0.0) {
float bearing=MoodDetail[1].x;
vec3 toward=normalize(vec3(cos(bearing)*0.6,0.8,sin(bearing)*0.6));
float facing=0.45 + 0.55*max(dot(normal,toward),0.0);
scene +=albedo*STORM_FLASH*(light*facing*mix(0.2,1.0,open));
}
sceneLum=luminance(scene);
}
void main() {
vec2 uv=gl_FragCoord.xy/max(Resolution,vec2(1.0));
float aspect=Resolution.x/max(Resolution.y,1.0);
float depth=textureLod(Sampler1,uv,0.0).r;
bool isSky=depthIsFar(depth);
vec3 ro=CamPos;
vec4 nearRel=InvViewProj*vec4(uv*2.0 - 1.0,ndcDepth(nearDepth()),1.0);
vec3 rd=normalize(nearRel.xyz/nearRel.w + vec3(0.0,0.0000001,0.0));
vec3 hit=isSky?ro + rd*4000.0:worldPosFromDepth(uv,depth);
float skyMask=isSky?1.0:0.0;
float dist=isSky?4000.0:length(hit - ro);
float up=saturate(rd.y);
vec3 hitDx=dFdx(hit);
vec3 hitDy=dFdy(hit);
vec3 sun=normalize(SunDir);
float mu=dot(rd,sun);
float sunOn=saturate(luminance(SkySun)*4.0);
float thickness=hazeThickness();
float integ=heightIntegral(ro,rd,min(dist,400.0),GroundY - 2.0,thickness);
float sigma=Haze*0.012;
float fogAmount=saturate(1.0 - exp(-sigma*integ));
fogAmount*=mix(1.0,1.0 - 0.85*pow(up,0.6),skyMask);
float farHaze=smoothstep(ViewDistance*0.55,ViewDistance*0.98,dist)*(1.0 - skyMask);
vec2 sampleUv=uv;
if (Shimmer > 0.0 && !isSky) {
float low=1.0 - smoothstep(-0.08,0.35,rd.y);
float farness=smoothstep(3.0,28.0,dist);
float n=snoise(vec3(uv.x*16.0*aspect,uv.y*16.0 - Time*Speed*0.8,Time*0.3));
vec2 shifted=uv + vec2(n*0.3,n)*(0.007*Shimmer*low*farness);
if (sceneDistance(shifted) > dist*0.7) sampleUv=shifted;
}
float softPx=3.5*saturate(fogAmount*1.4)*(1.0 - skyMask);
vec3 scene;
if (Kind==1) scene=snowSceneSoft(sampleUv,softPx);
else scene=sampleScene(sampleUv,softPx);
float sceneLum=luminance(scene);
float near=1.0 - smoothstep(ViewDistance*0.5,ViewDistance*0.9,dist);
bool farIdle=near <=0.0 && (Kind==0 || Kind==5) && LampCount==0;
if (!isSky && !farIdle && (Relight > 0.0 || Occlusion > 0.0 || SnowCover > 0.0 || LampCount > 0)) {
vec3 normal=surfaceNormal(uv,hit);
float water=waterAt(hit,normal,scene,dist);
vec3 hallowBase=vec3(0.0);
vec2 hallowWet=vec2(0.0);
float hallowCrown=0.0;
if (Kind==3) sakuraSurface(scene,sceneLum,uv,hit,hitDx,hitDy,normal,rd,sun,dist,near,water);
else if (Kind==4) autumnSurface(scene,sceneLum,hit,normal,rd,sun,dist,water);
else if (Kind==6) halloweenSurface(scene,sceneLum,hallowBase,hallowWet,hallowCrown,uv,hit,normal,rd,dist,near,water);
else if (Kind==7) stormSurface(scene,sceneLum,hit,normal,rd,dist,water);
float facing=max(dot(normal,normalize(LightDir)),0.0);
vec3 light=1.0 + Relight*near*(LightGain*facing - 0.30*(1.0 - facing));
scene*=light;
float occluded=0.0;
if (Occlusion > 0.0 && near > 0.0) {
occluded=ambientOcclusion(uv,hit,normal,dist);
scene*=1.0 - Occlusion*near*occluded*0.75;
}
if (SnowCover > 0.0 && Ground > 0.0) {
if (Kind==1) {
float terrainDepth=textureLod(Sampler3,uv,0.0).r;
vec3 terrainHit=worldPosFromDepth(uv,terrainDepth);
if (!depthIsFar(terrainDepth) && distance(terrainHit,hit) <= max(0.002,dist*0.00002))
snowSettle(scene,sceneLum,uv,hit,normal,rd,dist,near,water,occluded);
}
else if (Kind==3) sakuraSettle(scene,sceneLum,hit,normal,rd,dist,water,occluded);
else if (Kind==4) autumnSettle(scene,sceneLum,hit,normal,dist,water);
}
if (LampCount > 0) {
if (dist < LampReach) {
if (Kind==6) scene=halloweenLampLight(scene,hallowBase,hallowWet,hit - ro,normal,rd,dist);
else scene +=lampAlbedo(scene)*lampLight(hit - ro,normal);
}
sceneLum=luminance(scene);
}
if (Kind==6) {
scene=halloweenNight(scene,hallowCrown);
sceneLum=luminance(scene);
}
}
vec3 skyCol=(isSky || farHaze > 0.0)?moodSky(rd,mu):vec3(0.0);
vec4 skyOver=Kind==4 && (isSky || farHaze > 0.0)?autumnSkyOver(rd,mu):vec4(0.0);
vec3 color=mix(scene,skyCol,skyMask*SkyMix);
if (skyOver.a > 0.0) color=mix(color,skyOver.rgb,skyOver.a*skyMask);
vec3 glow=Lights > 0.001?textureLod(Sampler2,uv,0.0).rgb*Lights:vec3(0.0);
vec3 hazeTint=HazeColor*(0.85 + 0.15*saturate(rd.y + 0.5));
float hazeSun=sunOn > 0.0?henyeyGreenstein(mu,0.7)*0.035*sunOn:0.0;
hazeTint +=SkySun*hazeSun;
hazeTint +=glow*1.5;
if (Kind==7) hazeTint +=STORM_FLASH*stormAir(rd);
color=mix(color,hazeTint,fogAmount);
if (farHaze > 0.0) {
float skyFog=saturate(1.0 - exp(-sigma*heightIntegral(ro,rd,400.0,GroundY - 2.0,thickness)))
*(1.0 - 0.85*pow(up,0.6));
vec3 farSky=mix(scene,skyCol,SkyMix);
if (skyOver.a > 0.0) farSky=mix(farSky,skyOver.rgb,skyOver.a);
color=mix(color,mix(farSky,hazeTint,skyFog),farHaze);
}
float hallowFog=0.0;
if (Kind==6) {
vec4 mist=halloweenMist(ro,rd,dist,hazeTint);
color=mix(color,mist.rgb,mist.a);
hallowFog=mist.a;
}
else if (Kind==1) color=snowAir(color,ro,rd,dist,sigma,thickness,fogAmount);
else if (Kind==3) color=mix(color,mix(hazeTint,vec3(0.62,0.64,0.80),0.4),sakuraMist(ro,rd,dist));
else if (Kind==4) color=autumnMist(color,ro,rd,dist,mu);
if (LampCount > 0) color +=lampGlow(rd,dist,sigma,thickness);
float shaft=1.0;
float sunOnScreen=SunScreen.z
*(1.0 - smoothstep(0.55,0.8,max(abs(SunScreen.x - 0.5),abs(SunScreen.y - 0.5))));
if (Rays > 0.001 && sunOnScreen > 0.001 && sunOn > 0.0) {
float jitter=hash12(gl_FragCoord.yx + vec2(17.0,59.0));
float mask=godRaysMask(uv,SunScreen.xy,jitter);
float angular=pow(saturate(mu*0.5 + 0.5),3.0);
float texture3=0.75 + 0.25*snoise(vec3(rd*6.0 + vec3(0.0,Time*0.1,0.0)));
float rays=mask*angular*sunOnScreen*Rays*texture3;
rays*=Kind==6?saturate(fogAmount*2.0 + hallowFog + farHaze*0.5)
:0.45 + 0.55*saturate(fogAmount + skyMask*0.85 + farHaze);
shaft=mix(1.0,0.35 + 0.9*mask*angular,sunOnScreen);
float dy=rd.y - sun.y;
float angSq=max(2.0*(1.0 - mu),0.0);
float disc=Kind==6?0.0:exp(-angSq*2600.0);
float dx2=max(angSq - dy*dy,0.0);
float streak=exp(-(dy*dy*850.0 + dx2*34.0));
float canvas=saturate(skyMask + farHaze);
vec3 sunGlow=SkySun*(disc*canvas + streak*0.35*mix(0.25,1.0,canvas));
sunGlow*=sunOnScreen*Rays;
color=screenBlend(color,SkySun*rays*0.8 + sunGlow);
}
color=mix(color,gradeColor(color),Grade);
if (Lights > 0.001) color=screenBlend(color,glow);
if (Kind==6) {
color=halloweenShafts(color,rd,dist);
color=halloweenWispCores(color,ro,rd,dist,uv);
color=halloweenSpectre(color,ro,rd,dist,uv);
}
if (Kind==7) color=stormBolt(color,rd,max(skyMask,farHaze)*(1.0 - 0.6*fogAmount));
if (Amount > 0.001) {
if (Kind==3) {
color +=hotaru(ro,rd,dist);
} else {
float lit=0.3 + 0.7*sceneLum;
color +=particles(ro,rd,dist,sun,lit,shaft);
}
}
vec2 corner=(uv - 0.5)*vec2(aspect,1.0);
if (Kind==1) color=snowFrost(color,corner);
else if (Kind==0 && sunOnScreen > 0.001 && sunOn > 0.0)
color=dustGlare(color,corner,uv,aspect,mu,sunOnScreen);
color*=1.0 - Vignette*smoothstep(0.4,1.25,length(corner)*1.35);
float grain=hash12(gl_FragCoord.xy + vec2(fract(Time*13.7)*311.0,74.3)) - 0.5;
color +=grain*(Kind==6?MoodDetail[2].z*0.035:0.012)*(1.2 - saturate(luminance(color)));
float outLum=luminance(color);
color/=1.0 + max(outLum - 0.985,0.0)*1.6;
OutColor=vec4(saturate3(color),1.0);
}
