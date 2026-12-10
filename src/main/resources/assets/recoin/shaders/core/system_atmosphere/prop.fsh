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
#define Time sys_Time.x
#define Kind int(sys_Kind.x)
#define PropDetail sys_PropDetail
#define PixelWorld sys_PixelWorld.x
in vec3 propPos;
in vec3 propLocal;
in vec3 propNormal;
flat in vec4 propLook;
flat in vec4 propShape;
out vec4 OutColor;
float saturate(float v) { return clamp(v,0.0,1.0);}
vec3 skyLight(vec3 n) {
vec3 dir=Kind==6?vec3(-0.36,0.80,0.48):vec3(0.30,0.90,0.32);
vec3 tint=Kind==6?vec3(0.62,0.66,0.82):vec3(0.80,0.78,0.82);
float wrap=saturate((dot(n,normalize(dir)) + 0.5)/1.5);
return tint*(0.22 + 0.42*wrap);
}
float sdBox(vec2 p,vec2 b) {
vec2 d=abs(p) - b;
return length(max(d,0.0)) + min(max(d.x,d.y),0.0);
}
float sdTriangle(vec2 p,vec2 p0,vec2 p1,vec2 p2) {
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
const float HP_A=0.275;
const float HP_PI=3.14159265;
const float HP_HEAD=1.70;
uint hpMix(uint x) {
x ^=x >> 16u;
x*=0x7FEB352Du;
x ^=x >> 15u;
x*=0x846CA68Bu;
x ^=x >> 16u;
return x;
}
float hpRand(uint r,uint k) {
return float(hpMix(r*0x9E3779B9u + k*0x632BE5ABu) >> 8u)*(1.0/16777216.0);
}
uint hpBits(float seed) {
return uint(round(seed*16777216.0));
}
float hpHash(vec2 p) {
vec3 p3=fract(vec3(p.xyx)*0.1031);
p3 +=dot(p3,p3.yzx + vec3(33.33));
return fract((p3.x + p3.y)*p3.z);
}
float hpNoise(vec2 p) {
vec2 i=floor(p);
vec2 f=p - i;
f=f*f*(3.0 - 2.0*f);
return mix(mix(hpHash(i),hpHash(i + vec2(1.0,0.0)),f.x),
mix(hpHash(i + vec2(0.0,1.0)),hpHash(i + vec2(1.0,1.0)),f.x),f.y);
}
vec3 hpShell(float theta,float phi,float ribs,float depth,float b,vec2 wob) {
float lobe=abs(cos(ribs*0.5*theta));
float sp=sin(phi);
float rib=mix(1.0,1.0 - depth + depth*sqrt(lobe),smoothstep(0.0,0.6,sp));
float w=1.0 + 0.035*sin(theta + wob.x) + 0.02*sin(2.0*theta + wob.y);
float r=HP_A*sp*rib*w;
float d=(HP_PI - phi)/0.32;
float y=max(-b*cos(phi) - 0.14*b*exp(-d*d),-0.9*b);
return vec3(r*sin(theta),y,r*cos(theta));
}
vec3 hpRot(vec3 p,float theta,float phi,float b) {
float wrinkle=1.0 - 0.03*abs(sin(17.0*theta + 5.0*phi));
float foot=1.0 + 0.14*smoothstep(-0.1,-0.85,p.y/b);
p.xz*=wrinkle*foot;
p.y*=mix(1.0,0.75,smoothstep(-0.3,0.5,p.y/b));
return p;
}
vec4 hpVariety(float v) {
if (v < 0.50) return vec4(10.0,0.08,0.80,30.0);
if (v < 0.60) return vec4(8.0,0.07,1.05,32.0);
if (v < 0.70) return vec4(14.0,0.17,0.55,42.0);
if (v < 0.80) return vec4(10.0,0.07,0.78,30.0);
if (v < 0.87) return vec4(10.0,0.13,0.62,30.0);
if (v < 0.95) return vec4(10.0,0.06,0.85,30.0);
return vec4(10.0,0.08,0.80,30.0);
}
vec3 hpShellNormal(float theta,float phi,float ribs,float depth,float b,vec2 wob,bool rotten) {
vec3 p0=hpShell(theta,phi,ribs,depth,b,wob);
vec3 p1=hpShell(theta + 0.004,phi,ribs,depth,b,wob);
vec3 p2=hpShell(theta,phi + 0.004,ribs,depth,b,wob);
if (rotten) {
p0=hpRot(p0,theta,phi,b);
p1=hpRot(p1,theta + 0.004,phi,b);
p2=hpRot(p2,theta,phi + 0.004,b);
}
vec3 n=cross(p1 - p0,p2 - p0);
return dot(n,n) > 1.0e-14?normalize(n):vec3(0.0,phi < 1.5?-1.0:1.0,0.0);
}
vec4 faceJitter(uint r) {
return vec4(0.9 + 0.2*hpRand(r,1u),(hpRand(r,2u) - 0.5)*0.06,(hpRand(r,3u) - 0.5)*0.06,
(hpRand(r,4u) - 0.5)*0.16);
}
float halloweenFaceShape(vec2 q,int face) {
vec2 m=vec2(abs(q.x),q.y);
bool upper=q.y > 0.0;
float nose=abs(q.y) < 0.14?sdTriangle(q,vec2(-0.065,-0.06),vec2(0.065,-0.06),vec2(0.0,0.055)):1.0;
if (face==0) {
if (upper) return min(sdTriangle(m,vec2(0.22,0.10),vec2(0.54,0.10),vec2(0.38,0.34)),nose);
float mouth=max(max(length(q - vec2(0.0,0.12)) - 0.56,0.60 - length(q - vec2(0.0,0.30))),
max(q.y + 0.12,-0.50 - q.y));
float teeth=min(sdBox(vec2(m.x - 0.17,q.y + 0.30),vec2(0.045,0.055)),
sdBox(vec2(q.x,q.y + 0.42),vec2(0.045,0.05)));
return min(nose,max(mouth,-teeth));
}
if (face==1) {
if (upper) {
vec2 e=m - vec2(0.38,0.18);
e=vec2(0.9394*e.x + 0.3429*e.y,-0.3429*e.x + 0.9394*e.y);
return min(sdTriangle(e,vec2(-0.17,0.06),vec2(0.17,0.06),vec2(0.03,-0.12)),nose);
}
float bend=0.22*q.x*q.x;
float top=-0.17 + bend - 0.065*abs(fract(q.x/0.14) - 0.5)*2.0;
float bottom=-0.41 + bend + 0.065*abs(fract(q.x/0.14 + 0.5) - 0.5)*2.0;
return min(nose,max(max(q.y - top,bottom - q.y)*0.75,m.x - 0.44));
}
if (face==2) {
float small=abs(q.y) < 0.12?sdTriangle(q,vec2(-0.05,-0.05),vec2(0.05,-0.05),vec2(0.0,0.03)):1.0;
if (upper) return min(length(m - vec2(0.36,0.20)) - 0.12,small);
return min(small,(length((q - vec2(0.0,-0.30))/vec2(0.13,0.17)) - 1.0)*0.13);
}
if (face==3) {
if (upper) return min(max(length(m - vec2(0.36,0.13)) - 0.15,0.155 - length(m - vec2(0.36,0.05))),nose);
float mouth=max(max(length(q - vec2(0.0,0.25)) - 0.72,0.74 - length(q - vec2(0.0,0.42))),
max(q.y + 0.10,-0.56 - q.y));
float teeth=min(sdBox(vec2(m.x - 0.12,q.y + 0.335),vec2(0.04,0.045)),
sdBox(vec2(m.x - 0.30,q.y + 0.39),vec2(0.04,0.045)));
return min(nose,max(mouth,-teeth));
}
if (face==4) {
float slit=abs(q.y) < 0.12?sdTriangle(q,vec2(-0.04,0.03),vec2(0.04,0.03),vec2(0.0,-0.06)):1.0;
if (upper) {
vec2 e=m - vec2(0.36,0.18);
e=vec2(0.9553*e.x + 0.2955*e.y,-0.2955*e.x + 0.9553*e.y);
return min(max(length(e - vec2(0.0,-0.2)) - 0.235,length(e - vec2(0.0,0.2)) - 0.235),slit);
}
float mid=-0.32 + 0.6*q.x*q.x;
float mouth=max(abs(q.y - mid) - 0.045,m.x - 0.48);
float fang=sdTriangle(vec2(m.x,q.y - (mid + 0.045)),vec2(0.105,0.01),vec2(0.195,0.01),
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
float knife=0.012*sin(q.x*41.0 + hpRand(r,10u)*9.0)*sin(q.y*37.0);
return (halloweenFaceShape(q,face) + knife)*j.x;
}
float hpBayer(vec2 f) {
ivec2 p=ivec2(mod(f,4.0));
int i=p.x + p.y*4;
const float M[16]=float[16](0.0,8.0,2.0,10.0,12.0,4.0,14.0,6.0,3.0,11.0,1.0,9.0,
15.0,7.0,13.0,5.0);
return (M[i] + 0.5)/16.0;
}
vec3 hpFlame(vec2 uv,float light,float lean,float phase) {
float y=uv.y;
float fast=PropDetail[1].z;
float x=(uv.x - 0.5)*2.0*(1.0 + lean);
x -=0.08*sin(fast*17.0 + y*6.0 + phase)*y;
float w=0.8*sin(HP_PI*pow(max(y,0.0),0.55))*(1.0 - 0.25*y);
float d=abs(x)/max(w,1.0e-3);
if (d >=1.0 || y <=0.0 || y >=1.0) discard;
vec3 col=mix(vec3(1.0,0.38,0.06),vec3(1.0,0.68,0.22),smoothstep(1.0,0.5,d));
col=mix(col,vec3(1.0,0.93,0.72),smoothstep(0.42,0.1,d)*smoothstep(0.08,0.25,y)*smoothstep(0.6,0.3,y));
col=mix(col,vec3(0.30,0.42,1.0)*0.6,smoothstep(0.2,0.0,y)*smoothstep(0.25,0.8,d)*0.8);
col=mix(col*vec3(1.0,0.72,0.5),col,saturate(light));
return col*(0.88 + 0.12*saturate(light));
}
vec3 hpLanternLook(int part,int kind,int face,uint r,float hs,float light,vec3 v,float px) {
float night=PropDetail[1].x;
vec3 tint=PropDetail[0].rgb;
float glow=light*min(PropDetail[0].w,1.3);
vec3 warm=mix(vec3(1.0),tint,0.6);
bool tall=kind==1;
bool rotten=kind==3;
float b=(tall?1.05:0.80)*HP_A;
float cy=-0.07/hs + 0.9*b + 0.002;
float floorY=0.01/hs;
vec3 p=propLocal;
vec3 flame=vec3(0.0,floorY + 0.13,0.0);
if (part==4) return hpFlame(propLocal.xy,light,propLocal.z,hpRand(r,11u)*6.2831853);
if (part==5) {
vec2 uv=propLocal.xy;
if (uv.x > 1.0 - pow(abs(uv.y - 0.62)*1.55,1.6) || uv.x < 0.0) discard;
float band=smoothstep(0.45,0.55,uv.x)*smoothstep(0.75,0.65,uv.x);
vec3 wing=mix(vec3(0.26,0.19,0.13),vec3(0.16,0.11,0.08),band);
return wing*(night*0.9 + 0.55*glow*warm);
}
if (part==1 || part==2) {
vec3 n=normalize(propNormal);
if (dot(n,v) > 0.0) n=-n;
float ang=propShape.z;
vec3 stem=part==2?vec3(0.62,0.56,0.38):vec3(0.42,0.40,0.22)*(0.75 + 0.25*cos(6.0*ang));
stem*=0.85 + 0.3*hpNoise(vec2(ang*9.0,p.y*60.0));
if (rotten) stem=mix(stem,vec3(0.14,0.11,0.07),0.6);
return stem*night*(0.75 + 0.25*n.y);
}
if (part==3) {
float top=propShape.z;
float h=saturate((p.y - floorY)/max(top - floorY,0.001));
vec3 wax=vec3(1.0,0.86,0.64);
if (glow <=0.0) return wax*night*0.25;
return min(wax*warm*glow*(0.3 + 0.5*h + 0.25*step(0.99,propNormal.y)),vec3(1.0));
}
vec3 rel=p - vec3(0.0,cy,0.0);
float theta=atan(rel.x,rel.z);
bool inside=part==6 || !gl_FrontFacing;
vec3 nrm=vec3(0.0,1.0,0.0);
if (part==0) {
vec2 wob=vec2(hpRand(r,5u),hpRand(r,6u))*6.2831853;
nrm=hpShellNormal(theta,propNormal.y,tall?8.0:10.0,0.08,b,wob,rotten);
}
vec2 q=vec2(theta,rel.y/HP_A);
if (rotten) q.y +=0.15*q.x*q.x;
bool detail=PropDetail[1].w > 0.5 && px*0.55 > 25.0;
float cut=part==0?halloweenFace(q,face,r):1.0;
if (inside) {
if (cut < 0.0) discard;
vec3 ni=part==6?vec3(0.0,1.0,0.0):-nrm;
vec3 toF=flame - p;
float d=length(toF);
float soot=smoothstep(0.55*b,0.95*b,rel.y);
float pulp=detail?0.78 + 0.32*hpNoise(vec2(theta*11.0,rel.y*9.0)):1.0;
if (glow <=0.0) {
vec3 dark=mix(vec3(0.07,0.045,0.025),vec3(0.03,0.02,0.015),soot)*pulp;
return dark*night*0.8;
}
float wrap=saturate((dot(ni,toF/max(d,1.0e-4)) + 0.3)/1.3);
float dw=d*hs;
float lit=0.35 + wrap/(1.0 + (dw/0.3)*(dw/0.3)) + 0.6*exp(-(dw/0.07)*(dw/0.07));
vec3 col=vec3(1.0,0.55,0.12)*warm*glow*lit*pulp;
col=mix(col,vec3(0.08,0.05,0.03)*(0.3 + 0.7*glow),soot*0.85);
if (rotten) col*=vec3(0.75,0.62,0.45);
return min(col,vec3(1.0));
}
if (cut < 0.0) {
float pixel=1.0/(px*HP_A);
float through;
if (detail) {
float wall=0.08*HP_A;
vec3 inner=rel + v*(wall/max(-dot(v,nrm),0.3));
vec2 qi=vec2(atan(inner.x,inner.z),inner.y/HP_A);
if (rotten) qi.y +=0.15*qi.x*qi.x;
through=halloweenFace(qi,face,r);
} else {
through=cut + pixel;
}
if (through < 0.0) discard;
float depthIn=saturate(-cut/(0.08*1.6));
vec3 flesh=vec3(1.0,0.78,0.38);
if (glow <=0.0) return flesh*vec3(0.9,0.85,0.7)*night*0.9;
vec3 col=flesh*mix(vec3(1.0),tint,0.45)*glow*mix(0.62,1.15,depthIn);
if (rotten) col=mix(col,vec3(0.75,0.74,0.68)*glow*0.6,0.35);
return min(col,vec3(1.0));
}
float ribs=tall?8.0:10.0;
float phi=propNormal.y;
float lobe=abs(cos(ribs*0.5*theta));
float valley=1.0 - smoothstep(0.0,0.55,lobe);
float hue=hpRand(r,12u);
vec3 skin=hue < 0.5?mix(vec3(0.78,0.36,0.06),vec3(0.80,0.30,0.06),hue*2.0)
:mix(vec3(0.78,0.36,0.06),vec3(0.90,0.55,0.10),hue*2.0 - 1.0);
skin*=mix(0.84,1.08,smoothstep(0.15,0.95,lobe));
skin=mix(skin,vec3(0.40,0.27,0.06),valley*0.45);
skin*=mix(1.0,0.72,valley);
if (detail) {
float streak=hpNoise(vec2(theta*34.0,phi*1.5));
skin*=0.93 + 0.1*streak;
float scar=smoothstep(0.82,0.88,hpNoise(vec2(theta*5.0,phi*4.0) + vec2(float(r),3.0)));
skin=mix(skin,skin*vec3(1.05,1.0,0.85) + vec3(0.10,0.08,0.03),scar*0.5);
}
skin=mix(skin,vec3(0.80,0.64,0.32),smoothstep(0.6,0.25,phi)*0.6);
skin*=mix(1.0,0.4,smoothstep(HP_PI - 0.30,HP_PI - 0.12,phi));
if (rotten) {
float mottle=hpNoise(vec2(theta*6.0,phi*5.0) + float(r));
skin=mix(skin,vec3(0.30,0.19,0.07),0.45 + 0.35*mottle);
float mould=smoothstep(0.55,0.78,hpNoise(vec2(theta*16.0,phi*14.0)))
*saturate(exp(-cut/0.05) + smoothstep(0.7,0.3,phi));
skin=mix(skin,vec3(0.74,0.74,0.68),mould*0.85);
}
vec3 col=skin*night*(0.75 + 0.25*nrm.y);
float saw=abs(fract(theta*(8.0/6.2831853)) - 0.5);
float seam=(phi - (HP_PI - 0.38 - 0.08*saw))*b;
float aa=max(fwidth(seam),1.0e-4);
float line=1.0 - smoothstep(0.004/hs,0.004/hs + aa,abs(seam));
float gap=(1.0 - smoothstep(0.004/hs,0.004/hs + aa,abs(seam - 0.009/hs)))*(1.0 - line);
col*=1.0 - 0.7*gap;
if (glow > 0.0) {
float hNorm=saturate(rel.y/(2.0*b) + 0.5);
float through=(0.04 + 0.10*valley + 0.35*exp(-cut/0.06))*(1.3 - 0.6*hNorm);
col +=vec3(1.0,0.42,0.06)*warm*glow*through*(rotten?0.5:1.0);
col=mix(col,vec3(1.0,0.70,0.36)*warm*glow,line*0.6);
} else {
col*=1.0 - 0.5*line;
}
return min(col,vec3(1.0));
}
vec3 hpWholeLook(int part,uint bits,float hs,vec3 v,float px) {
float night=PropDetail[1].x;
uint r=hpMix(bits & 0x7FFFFFu);
bool rotten=bits >=0x800000u;
float pick=hpRand(r,20u);
vec4 kind=hpVariety(pick);
vec3 p=propLocal;
vec3 n=normalize(propNormal);
if (part==1 || part==2) {
if (dot(n,v) > 0.0) n=-n;
float ang=propShape.z;
vec3 stem=part==2?vec3(0.58,0.52,0.34):vec3(0.34,0.31,0.15)*(0.75 + 0.25*cos(6.0*ang));
stem*=0.85 + 0.3*hpNoise(vec2(ang*9.0,p.y*60.0));
return stem*night*(0.75 + 0.25*n.y);
}
if (part==7) {
if (dot(n,v) > 0.0) n=-n;
return vec3(0.38,0.35,0.21)*night*(0.75 + 0.25*n.y);
}
if (part==8) {
float a=propLocal.x;
float x=abs(propLocal.y);
float w=sin(HP_PI*pow(saturate(a),0.8))*(0.85 + 0.18*cos(5.0*HP_PI*a));
if (x > w || a <=0.0) discard;
if (dot(n,v) > 0.0) n=-n;
vec3 leaf=mix(vec3(0.34,0.31,0.14),vec3(0.40,0.27,0.12),hpNoise(propLocal.xy*6.0 + propLocal.z));
float vein=max(1.0 - smoothstep(0.0,0.05,x),(1.0 - smoothstep(0.0,0.04,abs(fract(a*4.0 + x*1.5) - 0.5)))*0.5);
leaf*=1.0 - 0.35*vein;
return leaf*night*(0.75 + 0.25*abs(n.y));
}
float b=kind.z*HP_A;
float cy=-0.07/hs + 0.9*b + 0.002;
vec3 rel=p - vec3(0.0,cy,0.0);
float theta=atan(rel.x,rel.z);
float phi=propNormal.y;
vec2 wob=vec2(hpRand(r,5u),hpRand(r,6u))*6.2831853;
vec3 nrm=hpShellNormal(theta,phi,kind.x,kind.y,b,wob,rotten);
float lobe=abs(cos(kind.x*0.5*theta));
float valley=1.0 - smoothstep(0.0,0.55,lobe);
bool detail=PropDetail[1].w > 0.5 && px*0.55 > 25.0;
vec3 skin;
vec3 groove;
if (pick < 0.50) { skin=vec3(0.80,0.38,0.06);groove=vec3(0.42,0.28,0.06);}
else if (pick < 0.60) { skin=vec3(0.84,0.44,0.08);groove=vec3(0.45,0.30,0.07);}
else if (pick < 0.70) { skin=vec3(0.85,0.30,0.06);groove=vec3(0.45,0.16,0.04);}
else if (pick < 0.80) { skin=vec3(0.86,0.84,0.76);groove=vec3(0.62,0.64,0.56);}
else if (pick < 0.87) { skin=vec3(0.55,0.62,0.62);groove=vec3(0.38,0.44,0.44);}
else if (pick < 0.95) {
skin=mix(vec3(0.30,0.42,0.16),vec3(0.78,0.44,0.10),smoothstep(0.45,0.8,hpNoise(vec2(theta*1.5,phi*1.5) + 5.0)));
groove=vec3(0.18,0.26,0.08);
} else { skin=vec3(0.82,0.46,0.10);groove=vec3(0.45,0.30,0.07);}
skin*=mix(0.86,1.06,smoothstep(0.15,0.95,lobe));
skin=mix(skin,groove,valley*0.5);
skin*=mix(1.0,0.75,valley);
if (pick >=0.95) {
float wart=smoothstep(0.62,0.85,hpNoise(vec2(theta*10.0,phi*9.0)));
skin=mix(skin,vec3(0.70,0.60,0.26),wart*0.6);
nrm=normalize(nrm + vec3(sin(theta*31.0),0.4,cos(phi*27.0))*wart*0.25);
}
if (detail) {
skin*=0.93 + 0.1*hpNoise(vec2(theta*34.0,phi*1.5));
float scar=smoothstep(0.82,0.88,hpNoise(vec2(theta*5.0,phi*4.0) + vec2(float(r & 255u),3.0)));
skin=mix(skin,skin*vec3(1.05,1.0,0.85) + vec3(0.10,0.08,0.03),scar*0.5);
}
skin=mix(skin,skin*vec3(1.05,1.0,0.7) + vec3(0.12,0.10,0.04),smoothstep(0.6,0.25,phi)*0.6);
skin*=mix(1.0,0.45,smoothstep(HP_PI - 0.30,HP_PI - 0.12,phi));
if (rotten) {
float mottle=hpNoise(vec2(theta*6.0,phi*5.0) + float(r & 255u));
skin=mix(skin,vec3(0.28,0.18,0.07),0.45 + 0.35*mottle);
float mould=smoothstep(0.55,0.78,hpNoise(vec2(theta*16.0,phi*14.0)))*smoothstep(0.9,0.3,phi);
skin=mix(skin,vec3(0.74,0.74,0.68),mould*0.8);
}
return skin*night*(0.75 + 0.25*nrm.y);
}
vec3 hpCandlesLook(int part,uint r,float light,vec3 v) {
float night=PropDetail[1].x;
vec3 tint=PropDetail[0].rgb;
float glow=light*min(PropDetail[0].w,1.3);
vec3 warm=mix(vec3(1.0),tint,0.5);
if (part==4) return hpFlame(propLocal.xy,light,propLocal.z,propShape.z*3.1);
if (part==11) {
if (abs(propLocal.x - 0.5) > 0.5) discard;
return vec3(0.03,0.025,0.02);
}
float pick=fract(propShape.z);
bool black=pick < 0.15;
vec3 wax=black?vec3(0.06,0.055,0.065):vec3(0.88,0.82,0.68);
vec3 n=normalize(propNormal);
if (dot(n,v) > 0.0) n=-n;
if (part==9) {
float ang=propLocal.x;
float y=propLocal.y;
float height=propLocal.z;
float run=pow(max(cos(3.0*ang + 6.0*pick),0.0),8.0) + pow(max(cos(5.0*ang + 2.0),0.0),12.0);
float reach=1.0 - (0.25 + 0.5*hpNoise(vec2(ang*3.0,pick*7.0)))*min(run*2.0,1.0);
float drip=step(reach,y)*min(run*2.0,1.0);
vec3 col=wax*(0.92 + 0.12*drip)*(0.95 + 0.08*hpNoise(vec2(ang*5.0,y*20.0)));
vec3 lit=col*night*(0.75 + 0.25*n.y);
if (glow > 0.0) {
float under=(1.0 - y)*height;
lit +=vec3(1.0,0.66,0.32)*warm*glow*(black?0.06:0.7)*exp(-under/0.06);
lit +=col*warm*glow*0.35*exp(-under/0.15);
}
return min(lit,vec3(1.0));
}
if (part==10) {
float rr=length(propLocal.xy);
vec3 lit=wax*night;
if (glow > 0.0) lit +=mix(wax,vec3(1.0,0.75,0.4),0.5)*warm*glow*(black?0.2:0.8)*exp(-rr/0.035);
return min(lit,vec3(1.0));
}
float rr=length(propLocal.xz);
vec3 pool=mix(vec3(0.82,0.77,0.64),vec3(0.16,0.15,0.15),smoothstep(0.62,0.72,hpNoise(propLocal.xz*9.0))*0.5);
vec3 lit=pool*night*(0.75 + 0.25*n.y);
if (glow > 0.0) lit +=pool*warm*glow*0.45*exp(-rr/0.10);
return min(lit,vec3(1.0));
}
vec3 hpGraveLook(int part,uint r,vec3 v) {
float night=PropDetail[1].x;
vec3 n=normalize(propNormal);
if (dot(n,v) > 0.0) n=-n;
if (part==14) {
vec2 at=propLocal.xy;
float seed=float(r & 1023u);
vec3 earth=vec3(0.55,0.45,0.32)*(0.8 + 0.35*hpNoise(at*14.0 + seed));
earth*=0.85 + 0.2*hpNoise(at*40.0);
float leaf=smoothstep(0.62,0.68,hpNoise(at*11.0 + 3.0*seed));
earth=mix(earth,mix(vec3(0.46,0.24,0.09),vec3(0.30,0.20,0.10),hpNoise(at*23.0)),leaf*0.9);
float edge=smoothstep(0.55,1.0,propLocal.z)*smoothstep(0.4,0.7,hpNoise(at*31.0 + 1.0));
earth=mix(earth,vec3(0.30,0.42,0.16),edge*0.7);
return earth*night*(0.75 + 0.25*n.y);
}
vec2 at=propLocal.xy;
float face=propLocal.z;
float seed=float(r & 1023u);
vec3 stone=vec3(0.56,0.56,0.53)*(0.82 + 0.22*hpNoise(at*vec2(6.0,9.0) + seed));
stone*=0.9 + 0.12*hpNoise(at*vec2(30.0,40.0));
float streak=hpNoise(vec2(at.x*38.0 + seed,at.y*1.6));
stone*=1.0 - 0.2*smoothstep(0.55,0.9,streak)*smoothstep(0.0,0.5,at.y);
float lichen=smoothstep(0.72,0.78,hpNoise(at*vec2(10.0,14.0) + seed*1.7));
stone=mix(stone,mix(vec3(0.60,0.60,0.42),vec3(0.62,0.46,0.24),step(0.5,hpNoise(at*3.0 + seed))),lichen*0.75);
float moss=smoothstep(0.22,0.02,at.y)*smoothstep(0.35,0.65,hpNoise(at*vec2(18.0,6.0) + seed));
stone=mix(stone,vec3(0.16,0.24,0.09),moss*0.85);
if (face > 0.5 && face < 1.5 && propShape.z !=2.0) {
vec2 c=vec2(at.x - 0.5,at.y);
float cross1=min(sdBox(c - vec2(0.0,0.73),vec2(0.018,0.10)),sdBox(c - vec2(0.0,0.76),vec2(0.07,0.016)));
float lines=1.0;
for (int i=0;i < 4;++i) {
float row=0.50 - float(i)*0.075;
float width=0.30 - 0.06*hpRand(r,40u + uint(i));
float dash=fract(c.x*9.0 + hpRand(r,50u + uint(i))*3.0);
float on=step(dash,0.78)*step(abs(c.x),width);
lines=min(lines,mix(1.0,sdBox(vec2(0.0,c.y - row),vec2(1.0,0.011)),on));
}
float cut=min(cross1,lines);
stone*=1.0 - 0.55*(1.0 - smoothstep(-0.004,0.0,cut));
stone*=1.0 + 0.35*(1.0 - smoothstep(0.0,0.006,abs(cut - 0.004)))*step(0.0,cut);
}
return stone*night*(0.75 + 0.25*n.y);
}
vec3 hpScarecrowLook(int part,uint r,vec3 v) {
float night=PropDetail[1].x;
vec3 n=normalize(propNormal);
if (dot(n,v) > 0.0) n=-n;
float shade=night*(0.75 + 0.25*n.y);
if (part==15) {
vec3 wood=vec3(0.33,0.25,0.16)*(0.75 + 0.35*hpNoise(vec2(propLocal.x*30.0 + propLocal.z*30.0,propLocal.y*2.0)));
return wood*shade;
}
if (part==16) {
float ang=propLocal.x;
float y=propLocal.y;
float which=propLocal.z;
if (which > 0.5 && which < 1.5) {
float edge=0.56 + 0.13*hpNoise(vec2(ang*3.5,1.7)) + 0.05*hpNoise(vec2(ang*13.0,4.1));
if (y < edge) discard;
if (hpNoise(vec2(ang*9.0,y*30.0)) > 0.86) discard;
}
if (which > 1.5 && y > 0.93 && hpNoise(vec2(ang*7.0,2.3)) > 0.5) discard;
vec3 coat=vec3(0.36,0.31,0.24);
float patch1=step(0.74,hpNoise(vec2(ang*1.2,(which > 1.5?y:y*3.0)) + float(r)));
coat=mix(coat,vec3(0.46,0.32,0.17),patch1);
coat*=0.85 + 0.25*hpNoise(vec2(ang*14.0,y*40.0));
return coat*shade;
}
if (part==17) {
vec2 uv=propLocal.xy;
float strand=hpNoise(vec2(uv.x*22.0,propLocal.z*7.0));
if (uv.y > 0.55 + 0.45*strand || fract(uv.x*11.0 + strand) > 0.62) discard;
return vec3(0.82,0.70,0.40)*(0.7 + 0.4*strand)*shade;
}
if (part==18) {
float twist=0.8 + 0.2*sin(propLocal.x*40.0 + propLocal.y*6.0);
return vec3(0.46,0.38,0.24)*twist*shade;
}
vec3 hat=vec3(0.13,0.11,0.10)*(0.85 + 0.25*hpNoise(vec2(propLocal.x*8.0,propLocal.y*5.0)));
return hat*shade;
}
vec3 halloweenLook(int type) {
float fade=smoothstep(PropDetail[2].w,PropDetail[2].w - 1.5,propShape.y);
if (fade < 1.0 && hpBayer(gl_FragCoord.xy) >=fade) discard;
int part=int(propShape.x + 0.5);
float yaw=propShape.w;
vec3 vw=normalize(propPos);
vec3 v=vec3(cos(yaw)*vw.x - sin(yaw)*vw.z,vw.y,sin(yaw)*vw.x + cos(yaw)*vw.z);
uint bits=hpBits(propLook.y);
float s=propLook.w;
float light=propLook.x;
float dist=max(length(propPos),0.05);
if (type==2) return hpWholeLook(part,bits,s,v,s/(dist*PixelWorld));
if (type==4) return hpCandlesLook(part,bits & 255u,light,v);
if (type==5) return hpGraveLook(part,hpMix(bits),v);
int code=int(bits >> 20u);
uint r=bits & 255u;
if (type==6) {
if (part >=15) return hpScarecrowLook(part,r,v);
float hs=0.5 + 0.1*float((bits >> 8u) & 15u);
return hpLanternLook(part,0,code % 6,r,hs,light,v,hs/(dist*PixelWorld));
}
int face=type==3?int(r % 6u):code - (type==1?6:0);
return hpLanternLook(part,type,face,r,s,light,v,s/(dist*PixelWorld));
}
vec3 sakuraLook(float type,float part,float glow,float seed,vec3 n) {
vec3 p=propLocal;
vec3 inside=PropDetail[0].xyz*glow;
float sun=1.0 + 2.0*(1.0 - saturate((PropDetail[0].w - 0.25)/0.75));
vec3 sky=skyLight(n)*sun;
if (part < 0.5) {
float y0=type > 17.5?1.2:0.0;
float v=clamp((p.y - y0 - 0.05)/0.5,0.0,1.0);
bool red=type < 16.5 || (type > 17.5 && type < 18.5);
vec3 paper=red?vec3(0.62,0.07,0.05):vec3(0.88,0.84,0.74);
vec3 through=red?vec3(1.0,0.30,0.13):vec3(1.0,0.86,0.66);
float pixel=length(propPos)*PixelWorld*22.0;
float rib=(1.0 - smoothstep(0.04,0.1,abs(fract(v*11.0 + 0.5) - 0.5)))
*(1.0 - smoothstep(0.15,0.4,pixel));
float body=0.55 + 0.45*pow(max(sin(v*3.14159265),0.0),0.6);
return paper*sky*0.35 + through*inside*body*(1.0 - 0.55*rib)*1.3;
}
if (part < 1.5 && type > 19.5) {
vec2 face=abs(p.x) > abs(p.z)?vec2(p.z,p.y):vec2(p.x,p.y);
float window=step(abs(face.x),0.065)*step(0.8,face.y)*step(face.y,0.95);
vec3 stone=vec3(0.42,0.41,0.39)*sky;
return mix(stone,vec3(1.0,0.72,0.42)*inside*1.6,window);
}
if (part < 1.5) {
float sheen=pow(saturate(dot(reflect(normalize(propPos),n),normalize(vec3(0.3,0.9,0.3)))),12.0);
return vec3(0.035,0.03,0.03)*sky + vec3(0.25)*sheen;
}
if (part < 2.5) return vec3(0.22,0.15,0.09)*sky*(0.85 + 0.15*sin(p.y*40.0 + seed*9.0));
float moss=smoothstep(0.5,0.9,n.y)*smoothstep(0.3,0.7,fract(sin(dot(floor(p*24.0),vec3(12.9,78.2,37.7)))*43758.5));
vec3 granite=vec3(0.46,0.45,0.43)*(0.85 + 0.15*fract(sin(dot(floor(p*40.0),vec3(7.1,3.3,5.9)))*9631.7));
return mix(granite,vec3(0.26,0.32,0.16),moss*0.7)*sky;
}
void main() {
vec3 n=normalize(propNormal);
if (!gl_FrontFacing) n=-n;
float type=floor(propLook.z*0.25);
float part=propLook.z - type*4.0;
vec3 color=vec3(0.0);
if (Kind==6 && type < 15.5) color=halloweenLook(int(type + 0.5));
else if (type > 15.5 && type < 23.5) color=sakuraLook(type,part,propLook.x,propLook.y,n);
OutColor=vec4(color,1.0);
}