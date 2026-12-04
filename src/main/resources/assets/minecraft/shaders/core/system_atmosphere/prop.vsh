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
#define ViewProj sys_ViewProj
#define Props sys_Props
#define PropVerts int(sys_PropVerts.x)
#define PropDetail sys_PropDetail
#define Time sys_Time.x
#define PixelWorld sys_PixelWorld.x
out vec3 propPos;
out vec3 propLocal;
out vec3 propNormal;
flat out vec4 propLook;



flat out vec4 propShape;
const float TAU=6.2831853;
vec2 gridCorner(int index,int cols,out ivec2 cell) {
const vec2 CORNERS[6]=vec2[6](vec2(0.0,0.0),vec2(0.0,1.0),vec2(1.0,1.0),
vec2(0.0,0.0),vec2(1.0,1.0),vec2(1.0,0.0));
int quad=index/6;
cell=ivec2(quad - (quad/cols)*cols,quad/cols);
return CORNERS[index - quad*6];
}
const float HP_PI=3.14159265;
const float HP_A=0.275;
const float HP_HEAD=1.70;
const vec2 HP_WIND=vec2(0.8335,0.5524);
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
float hpGust(vec2 world,float t) {
float s=sin(0.45*t - 0.06*dot(world,HP_WIND));
float s2=s*s;
float s4=s2*s2;
return s4*s4;
}
bool hpInView(vec3 centre,float radius) {
vec4 clip=ViewProj*vec4(centre,1.0);
vec3 r0=vec3(ViewProj[0][0],ViewProj[1][0],ViewProj[2][0]);
vec3 r1=vec3(ViewProj[0][1],ViewProj[1][1],ViewProj[2][1]);
vec3 r3=vec3(ViewProj[0][3],ViewProj[1][3],ViewProj[2][3]);
float left=(clip.w + clip.x)/max(length(r3 + r0),1.0e-6);
float right=(clip.w - clip.x)/max(length(r3 - r0),1.0e-6);
float low=(clip.w + clip.y)/max(length(r3 + r1),1.0e-6);
float high=(clip.w - clip.y)/max(length(r3 - r1),1.0e-6);
return min(min(left,right),min(low,high)) > -radius && clip.w > -radius;
}
vec3 hpQuad(vec2 c,vec3 p00,vec3 p01,vec3 p11,vec3 p10) {
return mix(mix(p00,p10,c.x),mix(p01,p11,c.x),c.y);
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
vec3 hpBillboard(vec2 c,vec3 foot,vec3 up,vec3 eye,float width,float height) {
vec3 toEye=eye - foot;
vec3 side=cross(up,toEye);
side=dot(side,side) > 1.0e-8?normalize(side):vec3(1.0,0.0,0.0);
return foot + side*(c.x - 0.5)*width + up*(c.y*height);
}
bool hpLantern(int q,vec2 c,int n,int rings,int stemRows,int floorN,float hs,int kind,uint r,
float light,vec3 eye,vec2 lean,float px,
out vec3 p,out vec3 nrm,out vec3 lv,out float part,out float extra) {
p=vec3(0.0);
nrm=vec3(0.0,1.0,0.0);
lv=vec3(0.0);
part=0.0;
extra=0.0;
bool tall=kind==1;
float b=(tall?1.05:0.80)*HP_A;
float cy=-0.07/hs + 0.9*b + 0.002;
float floorY=0.01/hs;
vec2 wob=vec2(hpRand(r,5u),hpRand(r,6u))*TAU;
float ribs=tall?8.0:10.0;
int body=n*rings;
if (q < body) {
int iy=q/n;
int ix=q - iy*n;
float u=(float(ix) + c.x + fract(float(n)/(2.0*ribs)))/float(n);
float phi=(float(iy) + c.y)*(HP_PI/float(rings));
float theta=-TAU*u;
vec3 s=hpShell(theta,phi,ribs,0.08,b,wob);
if (kind==3) s=hpRot(s,theta,phi,b);
p=s + vec3(0.0,cy,0.0);
lv=p;
nrm=vec3(1.0,phi,0.0);
return true;
}
q -=body;
int stemQuads=6*stemRows;
if (q < stemQuads) {
int it=q/6;
int ia=q - it*6;
float ang=TAU*(float(ia) + c.x)/6.0;
bool cut=stemRows > 1 && it==stemRows - 1;
float t=cut?1.0:(float(it) + c.y)/float(max(stemRows - 1,1));
float len=stemRows > 1?0.09 + 0.05*hpRand(r,7u):0.045;
float bend=stemRows > 1?0.03 + 0.05*hpRand(r,8u):0.0;
float dir=TAU*hpRand(r,9u);
float radius=mix(0.055,0.04,t)*(1.0 + 0.4*(1.0 - smoothstep(0.0,0.3,t)));
if (cut) radius*=1.0 - c.y;
vec3 axis=vec3(cos(dir)*bend*t*t,cy + (kind==3?0.62:0.80)*b + t*len,
sin(dir)*bend*t*t);
p=axis + radius*vec3(sin(ang),0.0,cos(ang));
lv=p;
nrm=cut?vec3(0.0,1.0,0.0):normalize(vec3(sin(ang),0.25,cos(ang)));
part=cut?2.0:1.0;
extra=ang;
return true;
}
q -=stemQuads;
if (q < 8) {
if (px*0.09 < 3.0) return false;
float y0=floorY;
float y1=floorY + (light > 0.0?0.07:0.03);
if (q < 6) {
float a0=TAU*float(q)/6.0;
float a1=TAU*float(q + 1)/6.0;
vec3 e0=vec3(sin(a0),0.0,cos(a0))*0.045;
vec3 e1=vec3(sin(a1),0.0,cos(a1))*0.045;
p=hpQuad(c,e0 + vec3(0.0,y0,0.0),e0 + vec3(0.0,y1,0.0),e1 + vec3(0.0,y1,0.0),
e1 + vec3(0.0,y0,0.0));
nrm=vec3(sin(0.5*(a0 + a1)),0.0,cos(0.5*(a0 + a1)));
} else {
float k=float((q - 6)*3);
vec3 h0=vec3(sin(TAU*k/6.0),0.0,cos(TAU*k/6.0))*0.045;
vec3 h1=vec3(sin(TAU*(k + 1.0)/6.0),0.0,cos(TAU*(k + 1.0)/6.0))*0.045;
vec3 h2=vec3(sin(TAU*(k + 2.0)/6.0),0.0,cos(TAU*(k + 2.0)/6.0))*0.045;
vec3 h3=vec3(sin(TAU*(k + 3.0)/6.0),0.0,cos(TAU*(k + 3.0)/6.0))*0.045;
vec3 up=vec3(0.0,y1,0.0);
p=hpQuad(c,h0 + up,h1 + up,h2 + up,h3 + up);
}
lv=p;
part=3.0;
extra=y1;
return true;
}
q -=8;
if (q < 1) {
float h=0.12*(0.85 + 0.3*light);
if (light <=0.0 || px*h < 4.0) return false;
float fast=PropDetail[1].z;
float ph=hpRand(r,11u)*TAU;
vec2 waver=vec2(sin(fast*7.3 + ph) + 0.6*sin(fast*12.9 + 2.0*ph),
sin(fast*5.9 + 3.0*ph) + 0.6*sin(fast*11.3 + ph))*0.06;
vec3 up=normalize(vec3(lean.x + waver.x,1.0,lean.y + waver.y));
vec3 foot=vec3(0.0,floorY + 0.07,0.0);
p=hpBillboard(c,foot,up,eye,0.06 + 0.5*h*length(lean),h);
lv=vec3(c,length(lean));
part=4.0;
return true;
}
q -=1;
if (q < 12) {
int m=q/2;
float count=floor(6.0*PropDetail[1].y*(PropDetail[1].w < 0.5?0.5:1.0) + 0.5);
if (float(m) >=count || light <=0.0) return false;
uint mr=hpMix(r*13u + uint(m) + 101u);
float span=(0.03 + 0.02*hpRand(mr,1u))/hs;
if (px*span < 3.0) return false;
float dir=hpRand(mr,2u) < 0.5?-1.0:1.0;
float ang=dir*Time*(1.6 + 1.6*hpRand(mr,3u)) + TAU*hpRand(mr,4u)
+ 0.5*sin(Time*(2.3 + hpRand(mr,5u)) + 7.0*hpRand(mr,6u));
float radius=(0.18 + 0.3*hpRand(mr,7u))/hs;
vec3 centre=hpRand(mr,8u) < 0.55?vec3(0.0,cy + b + 0.06/hs,0.0)
:vec3(0.0,cy + 0.15*b,HP_A + 0.12/hs);
vec3 at=centre + vec3(sin(ang)*radius,
(0.07*sin(Time*2.1 + 9.0*hpRand(mr,9u)) + 0.03*sin(Time*8.3 + 5.0*hpRand(mr,10u)))/hs,
cos(ang)*radius*0.8);
vec3 heading=normalize(vec3(cos(ang),0.15*sin(Time*4.0),-0.8*sin(ang))*dir);
vec3 side=normalize(cross(vec3(0.0,1.0,0.0),heading));
float beat=0.9*sin(TAU*(15.0 + 5.0*hpRand(mr,11u))*PropDetail[1].z + TAU*hpRand(mr,12u));
float wing=(q - m*2)==0?1.0:-1.0;
vec3 out1=side*(wing*cos(beat)) + vec3(0.0,sin(beat)*0.9 + 0.2,0.0);
float len=span*0.8;
p=hpQuad(c,at - heading*0.5*len,at + heading*0.5*len,
at + out1*span + heading*0.15*len,at + out1*span - heading*0.55*len);
nrm=normalize(cross(heading,out1));
lv=vec3(c,0.0);
part=5.0;
return true;
}
q -=12;
if (q < floorN) {
float a0=TAU*float(q)/float(floorN);
float a1=TAU*float(q + 1)/float(floorN);
float cphi=clamp((cy - floorY)/b,-1.0,1.0);
float rr=HP_A*sqrt(1.0 - cphi*cphi)*0.9;
vec3 o=vec3(0.0,floorY,0.0);
p=hpQuad(c,o,o + vec3(sin(a0),0.0,cos(a0))*rr,o + vec3(sin(a1),0.0,cos(a1))*rr,o);
lv=p;
part=6.0;
return true;
}
return false;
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
bool hpWhole(int q,vec2 c,uint bits,float hs,vec3 eye,float px,
out vec3 p,out vec3 nrm,out vec3 lv,out float part,out float extra) {
p=vec3(0.0);
nrm=vec3(0.0,1.0,0.0);
lv=vec3(0.0);
part=0.0;
extra=0.0;
uint r=hpMix(bits & 0x7FFFFFu);
bool rotten=bits >=0x800000u;
vec4 kind=hpVariety(hpRand(r,20u));
float b=kind.z*HP_A;
float cy=-0.07/hs + 0.9*b + 0.002;
vec2 wob=vec2(hpRand(r,5u),hpRand(r,6u))*TAU;
int n=int(kind.w);
int rings=n >=42?10:n >=32?13:14;
float shift=fract(float(n)/(2.0*kind.x));
int body=n*rings;
if (q < body) {
int iy=q/n;
int ix=q - iy*n;
float u=(float(ix) + c.x + shift)/float(n);
float phi=(float(iy) + c.y)*(HP_PI/float(rings));
float theta=-TAU*u;
vec3 s=hpShell(theta,phi,kind.x,kind.y,b,wob);
if (rotten) s=hpRot(s,theta,phi,b);
p=s + vec3(0.0,cy,0.0);
lv=p;
nrm=vec3(1.0,phi,0.0);
return true;
}
q -=body;
float dir=TAU*hpRand(r,9u);
float topY=cy + (rotten?0.62:0.80)*b;
if (q < 36) {
int it=q/6;
int ia=q - it*6;
float ang=TAU*(float(ia) + c.x)/6.0;
bool cut=it==5;
float t=cut?1.0:(float(it) + c.y)/5.0;
float len=0.10 + 0.10*hpRand(r,7u);
float bend=0.04 + 0.08*hpRand(r,8u);
float radius=mix(0.05,0.032,t)*(1.0 + 0.5*(1.0 - smoothstep(0.0,0.3,t)));
if (cut) radius*=1.0 - c.y;
vec3 axis=vec3(cos(dir)*bend*t*t,topY + t*len,sin(dir)*bend*t*t);
p=axis + radius*vec3(sin(ang),0.0,cos(ang));
lv=p;
nrm=cut?vec3(0.0,1.0,0.0):normalize(vec3(sin(ang),0.25,cos(ang)));
part=cut?2.0:1.0;
extra=ang;
return true;
}
q -=36;
if (q < 48) {
if (px*0.012 < 0.8) return false;
int it=q/6;
int ia=q - it*6;
float t=(float(it) + c.y)/8.0;
float ang=TAU*(float(ia) + c.x)/6.0;
float heading=dir + 2.2 + 0.8*hpRand(r,21u);
float reach=0.06 + 0.42*t;
vec2 out2=vec2(sin(heading + 0.6*t),cos(heading + 0.6*t));
float over=max(1.0 - (reach*reach)/(1.08*1.08*HP_A*HP_A),0.0);
float y=max(cy + b*sqrt(over),0.01/hs) + 0.012;
float curl=TAU*3.0*t + hpRand(r,22u)*TAU;
vec3 centre=vec3(out2.x*reach,y,out2.y*reach)
+ vec3(cos(curl)*out2.y,0.6*sin(curl),-cos(curl)*out2.x)*(0.012 + 0.03*t);
vec3 radial=normalize(vec3(cos(ang)*out2.y,sin(ang),-cos(ang)*out2.x));
p=centre + radial*0.006;
lv=p;
nrm=radial;
part=7.0;
return true;
}
q -=48;
if (q < 4) {
int leaf=q/2;
float half1=(q - leaf*2)==0?-1.0:1.0;
float a=dir + (leaf==0?1.1:-1.4) + 0.4*hpRand(r,23u + uint(leaf));
vec2 along=vec2(sin(a),cos(a));
vec2 across=vec2(along.y,-along.x);
float size=0.16 + 0.06*hpRand(r,25u + uint(leaf));
vec2 root=along*0.05;
float rootY=topY + 0.01;
float tipR=0.05 + size;
float over=max(1.0 - (tipR*tipR)/(1.05*1.05*HP_A*HP_A),0.0);
float tipY=max(cy + b*sqrt(over),0.01/hs) + 0.01;
vec3 r0=vec3(root.x,rootY,root.y);
vec3 r1=vec3(along.x*tipR,tipY,along.y*tipR);
vec3 edge=vec3(across.x,-0.35,across.y)*(0.5*size*half1);
p=hpQuad(c,r0,r1,r1 + edge,r0 + edge);
lv=vec3(c.y,c.x*half1,float(leaf));
nrm=normalize(cross(r1 - r0,edge))*half1;
part=8.0;
return true;
}
return false;
}
bool hpCandles(int q,vec2 c,uint r,float light,vec3 eye,vec2 lean,float px,
out vec3 p,out vec3 nrm,out vec3 lv,out float part,out float extra) {
p=vec3(0.0);
nrm=vec3(0.0,1.0,0.0);
lv=vec3(0.0);
part=0.0;
extra=0.0;
int pillars=3 + int(hpRand(r,1u)*2.999);
if (q < 210) {
int i=q/42;
if (i >=pillars) return false;
int k=q - i*42;
uint pr=hpMix(r*7u + uint(i) + 1u);
float around=TAU*(float(i)/float(pillars) + 0.15*hpRand(pr,1u)) + TAU*hpRand(r,2u);
float off=i==0?0.015:0.07 + 0.05*hpRand(pr,2u);
vec3 at=vec3(sin(around)*off,0.0,cos(around)*off);
float radius=0.035 + 0.025*hpRand(pr,3u);
float height=i==0?0.30 + 0.10*hpRand(pr,4u):0.12 + 0.22*hpRand(pr,4u);
extra=float(i) + hpRand(pr,5u)*0.5;
if (k < 30) {
int ir=k/10;
int ia=k - ir*10;
float ang=TAU*(float(ia) + c.x)/10.0;
float y=height*(float(ir) + c.y)/3.0;
float rr=radius*(1.0 + 0.25*(1.0 - smoothstep(0.0,0.05,y)));
p=at + vec3(sin(ang)*rr,y - 0.01,cos(ang)*rr);
nrm=vec3(sin(ang),0.0,cos(ang));
lv=vec3(ang,y/height,height);
part=9.0;
return true;
}
if (k < 40) {
float a0=TAU*float(k - 30)/10.0;
float a1=TAU*float(k - 29)/10.0;
float rim=height - 0.01 + 0.006;
vec3 o=at + vec3(0.0,height - 0.025,0.0);
p=hpQuad(c,o,at + vec3(sin(a0)*radius,rim,cos(a0)*radius),
at + vec3(sin(a1)*radius,rim,cos(a1)*radius),o);
lv=vec3(p.xz - at.xz,height);
part=10.0;
return true;
}
if (k==40) {
if (px*0.03 < 2.0) return false;
p=hpBillboard(c,at + vec3(0.0,height - 0.03,0.0),vec3(0.0,1.0,0.0),eye,0.008,0.03);
lv=vec3(c,0.0);
part=11.0;
return true;
}
if (light <=0.0) return false;
float fast=PropDetail[1].z;
float ph=hpRand(pr,6u)*TAU;
vec2 waver=vec2(sin(fast*8.1 + ph) + 0.5*sin(fast*13.7 + 2.0*ph),
sin(fast*6.7 + 3.0*ph))*0.07;
float h=0.075*(0.85 + 0.3*light);
float grow=max(1.0,3.0/max(px*h,1.0e-3));
vec3 up=normalize(vec3(lean.x*1.6 + waver.x,1.0,lean.y*1.6 + waver.y));
p=hpBillboard(c,at + vec3(0.0,height - 0.012,0.0) - up*(grow - 1.0)*0.5*h,up,eye,
(0.034 + 0.4*h*length(lean))*grow,h*grow);
lv=vec3(c,length(lean));
part=4.0;
return true;
}
q -=210;
if (q < 16) {
float a0=TAU*float(q)/16.0;
float a1=TAU*float(q + 1)/16.0;
float rr=0.17 + 0.04*hpRand(r,3u);
vec3 top=vec3(0.0,0.016,0.0);
p=hpQuad(c,top,vec3(sin(a0)*rr,0.003,cos(a0)*rr),vec3(sin(a1)*rr,0.003,cos(a1)*rr),top);
lv=p;
part=12.0;
return true;
}
return false;
}
float hpStoneTop(float u,int shape,float h,uint r) {
float x=abs(u);
if (shape==0) return h - 0.13*(1.0 - sqrt(max(1.0 - x*x,0.0)));
if (shape==1) return h - 0.32 + 0.32*pow(max(1.0 - pow(x,0.9),0.0),0.6);
if (shape==3) {
float k=(u + 1.0)*4.0;
float i=floor(min(k,7.999));
float h0=hpRand(r,30u + uint(i));
float h1=hpRand(r,31u + uint(i));
return h*(0.62 + 0.12*hpRand(r,29u)) + 0.11*mix(h0,h1,k - i) - 0.05;
}
return h - 0.03*smoothstep(0.85,1.0,x);
}
bool hpGrave(int q,vec2 c,uint r,float hs,float dist,
out vec3 p,out vec3 nrm,out vec3 lv,out float part,out float extra) {
p=vec3(0.0);
nrm=vec3(0.0,1.0,0.0);
lv=vec3(0.0);
part=13.0;
extra=0.0;
float v=hpRand(r,1u);
int shape=v < 0.35?0:v < 0.55?1:v < 0.75?2:v < 0.90?3:4;
bool slate=shape==4;
float w=slate?0.50:0.60;
float h=(slate?0.80:0.90)*(0.88 + 0.22*hpRand(r,2u));
float t=slate?0.05:0.12;
float tiltF=(hpRand(r,3u) - 0.5)*(slate?0.42:0.28);
float tiltS=(hpRand(r,4u) - 0.5)*0.17;
float sink=0.05 + 0.15*hpRand(r,5u);
extra=float(shape);
vec3 s=vec3(0.0);
vec3 n=vec3(0.0,0.0,1.0);
bool built=false;
if (shape==2) {
if (q < 12) {
built=true;
int box=q/6;
int face=q - box*6;
vec3 half1=box==0?vec3(0.07,0.5*h,0.07):vec3(0.26,0.07,0.07);
vec3 mid=box==0?vec3(0.0,0.5*h,0.0):vec3(0.0,h - 0.24,0.0);
vec3 axis=face < 2?vec3(1.0,0.0,0.0):face < 4?vec3(0.0,1.0,0.0):vec3(0.0,0.0,1.0);
float sgn=(face - (face/2)*2)==0?1.0:-1.0;
vec3 e1=face < 2?vec3(0.0,1.0,0.0):face < 4?vec3(0.0,0.0,1.0):vec3(1.0,0.0,0.0);
vec3 e2=cross(axis,e1);
vec2 cc=(c - 0.5)*2.0;
s=mid + (axis*sgn + e1*cc.x + e2*cc.y*sgn)*half1;
n=axis*sgn;
lv=vec3((s.x/w + 0.5),s.y/h,s.z*sgn);
} else if (q < 144) {
return false;
}
}
if (built) {
} else if (q < 128) {
int g=q - (q/64)*64;
bool back=q >=64;
int iy=g/8;
int ix=g - iy*8;
float u=(float(ix) + (back?1.0 - c.x:c.x))/4.0 - 1.0;
float y=hpStoneTop(u,shape,h,r)*(float(iy) + c.y)/8.0;
s=vec3(u*0.5*w,y,(back?-0.5:0.5)*t);
n=vec3(0.0,0.0,back?-1.0:1.0);
lv=vec3(u*0.5 + 0.5,y/h,back?-1.0:1.0);
} else if (q < 144) {
int k=q - 128;
float z=(c.x - 0.5)*t;
if (k < 4 || k >=12) {
float sgn=k < 4?-1.0:1.0;
float side=hpStoneTop(sgn,shape,h,r);
float f=(float(k < 4?k:k - 12) + c.y)/4.0;
s=vec3(sgn*0.5*w,side*f,z);
n=vec3(sgn,0.0,0.0);
} else {
float u=(float(k - 4) + c.y)/4.0 - 1.0;
float y=hpStoneTop(u,shape,h,r);
float du=0.01;
float slope=(hpStoneTop(u + du,shape,h,r) - hpStoneTop(u - du,shape,h,r))/(2.0*du*0.5*w);
s=vec3(u*0.5*w,y,z);
n=normalize(vec3(-slope,1.0,0.0));
}
lv=vec3(s.x/w + 0.5,s.y/h,0.0);
} else if (q < 149) {
int face=q - 144;
vec3 half1=vec3(0.5*w + 0.07,0.07,0.5*t + 0.07);
vec3 mid=vec3(0.0,0.02,0.0);
vec2 cc=(c - 0.5)*2.0;
if (face==0) { s=mid + vec3(cc.x*half1.x,half1.y,cc.y*half1.z);n=vec3(0.0,1.0,0.0);}
else if (face==1) { s=mid + vec3(cc.x*half1.x,cc.y*half1.y,half1.z);n=vec3(0.0,0.0,1.0);}
else if (face==2) { s=mid + vec3(cc.x*half1.x,cc.y*half1.y,-half1.z);n=vec3(0.0,0.0,-1.0);}
else if (face==3) { s=mid + vec3(half1.x,cc.x*half1.y,cc.y*half1.z);n=vec3(1.0,0.0,0.0);}
else { s=mid + vec3(-half1.x,cc.x*half1.y,cc.y*half1.z);n=vec3(-1.0,0.0,0.0);}
lv=vec3(s.x/w + 0.5,s.y/h,2.0);
part=13.0;
} else if (q < 197) {
int k=q - 149;
int ir=k/12;
int ia=k - ir*12;
float psi=TAU*(float(ia) + c.x)/12.0;
float rho=(float(ir) + c.y)/4.0;
float zc=0.5*t + 0.95;
float lift=(0.002 + 0.0004*dist)/hs;
float rho4=rho*rho*rho*rho;
float bump=0.06*sqrt(max(1.0 - rho4,0.0));
float rim=1.0 + 0.08*(0.6*sin(3.0*psi + TAU*hpRand(r,60u)) + 0.4*sin(5.0*psi + TAU*hpRand(r,61u)));
vec2 squarish=vec2(sign(sin(psi))*sqrt(abs(sin(psi))),sign(cos(psi))*sqrt(abs(cos(psi))));
p=vec3(0.30*rho*rim*squarish.x,bump + lift - 0.004,zc + 0.80*rho*rim*squarish.y);
nrm=normalize(vec3(squarish.x*rho4*3.0,1.0,squarish.y*rho4*1.2));
lv=vec3(p.x,p.z - zc,rho);
part=14.0;
return true;
} else {
return false;
}
float cf=cos(tiltF),sf=sin(tiltF),cs=cos(tiltS),ss=sin(tiltS);
s=vec3(s.x,cf*s.y - sf*s.z,sf*s.y + cf*s.z);
n=vec3(n.x,cf*n.y - sf*n.z,sf*n.y + cf*n.z);
s=vec3(cs*s.x - ss*s.y,ss*s.x + cs*s.y,s.z);
n=vec3(cs*n.x - ss*n.y,ss*n.x + cs*n.y,n.z);
p=s - vec3(0.0,sink,0.0);
nrm=n;
return true;
}
vec3 hpRing(float ang,vec2 rad,vec3 centre) {
return centre + vec3(sin(ang)*rad.x,0.0,cos(ang)*rad.y);
}
bool hpScarecrow(int q,vec2 c,uint r,float s,float hs,float light,vec3 eye,vec2 lean,float px,
out vec3 p,out vec3 nrm,out vec3 lv,out float part,out float extra) {
p=vec3(0.0);
nrm=vec3(0.0,1.0,0.0);
lv=vec3(0.0);
part=15.0;
extra=0.0;
float flutter=sin(Time*9.0 + c.x*5.0 + float(q))*length(lean);
if (q < 32) {
bool bar=q >=16;
int k=q - (bar?16:0);
int row=k/4;
int side=k - row*4;
float a0=TAU*(float(side) + 0.125)/4.0;
float a1=TAU*(float(side) + 1.125)/4.0;
float hw=bar?0.045:0.055;
vec2 e0=vec2(sin(a0),cos(a0))*hw*1.4142;
vec2 e1=vec2(sin(a1),cos(a1))*hw*1.4142;
vec2 e=mix(e0,e1,c.x);
float along=(float(row) + c.y)/4.0;
if (bar) {
p=vec3(mix(-0.68,0.68,along),1.40 + e.x,e.y);
nrm=normalize(vec3(0.0,sin(0.5*(a0 + a1)),cos(0.5*(a0 + a1))));
} else {
p=vec3(e.x,mix(-0.1,HP_HEAD + 0.05,along),e.y);
nrm=normalize(vec3(sin(0.5*(a0 + a1)),0.0,cos(0.5*(a0 + a1))));
}
lv=p;
part=15.0;
return true;
}
q -=32;
if (q < 50) {
bool hem=q >=40;
int k=q - (hem?40:0);
int row=hem?0:k/10;
int ia=k - (hem?0:row*10);
float ang=TAU*(float(ia) + c.x)/10.0;
float y;
float grow;
if (hem) {
y=mix(0.55,0.80,c.y);
grow=1.0 + 0.35*(1.0 - c.y) + 0.06*flutter*(1.0 - c.y);
} else {
y=mix(0.80,1.56,(float(row) + c.y)/4.0);
grow=1.0 - 0.32*smoothstep(1.38,1.56,y) + 0.06*sin(y*9.0 + ang*2.0);
}
p=hpRing(ang,vec2(0.21,0.14)*grow,vec3(0.0,y,0.0));
nrm=normalize(vec3(sin(ang)/0.21,0.0,cos(ang)/0.14));
lv=vec3(ang,y,hem?1.0:0.0);
part=16.0;
return true;
}
q -=50;
if (q < 48) {
int sleeve=q/24;
int k=q - sleeve*24;
int row=k/8;
int ia=k - row*8;
float sgn=sleeve==0?1.0:-1.0;
float ang=TAU*(float(ia) + c.x)/8.0;
float t=(float(row) + c.y)/3.0;
float x=sgn*mix(0.14,0.60,t);
float rr=mix(0.09,0.075,t)*(1.0 + 0.2*smoothstep(0.85,1.0,t)) + 0.01*flutter;
vec3 mid=vec3(x,1.40 - 0.06*t*t,0.0);
p=mid + vec3(0.0,sin(ang)*rr,cos(ang)*rr);
nrm=vec3(0.0,sin(ang),cos(ang));
lv=vec3(ang,t,2.0);
part=16.0;
return true;
}
q -=48;
if (q < 24) {
int tuft=q/3;
int card=q - tuft*3;
vec3 at;
vec3 dir;
if (tuft < 2) { float sgn=tuft==0?1.0:-1.0;at=vec3(sgn*0.60,1.38,0.0);dir=vec3(sgn,-0.25,0.0);}
else if (tuft < 4) { at=vec3((float(tuft) - 2.5)*0.08,1.54,0.02);dir=vec3((float(tuft) - 2.5)*0.6,1.0,0.0);}
else { float a=TAU*(float(tuft - 4) + 0.3)/4.0;at=vec3(sin(a)*0.20,0.57,cos(a)*0.14);dir=vec3(sin(a)*0.4,-1.0,cos(a)*0.3);}
dir=normalize(dir + vec3(lean.x,0.0,lean.y)*0.4);
float a=TAU*float(card)/6.0 + float(tuft);
vec3 across=normalize(cross(dir,vec3(sin(a),0.3,cos(a))));
float len=tuft < 4?0.16:0.18;
p=hpQuad(c,at - across*0.06,at - across*0.07 + dir*len,at + across*0.07 + dir*len,at + across*0.06);
nrm=normalize(cross(dir,across));
lv=vec3(c,float(tuft));
part=17.0;
return true;
}
q -=24;
if (q < 6) {
float a0=TAU*float(q)/6.0;
float a1=TAU*float(q + 1)/6.0;
float ang=mix(a0,a1,c.x);
p=hpRing(ang,vec2(0.205,0.140)*1.04,vec3(0.0,0.98 + 0.035*c.y,0.0));
nrm=normalize(vec3(sin(ang),0.0,cos(ang)));
lv=vec3(ang,c.y,0.0);
part=18.0;
return true;
}
q -=6;
float hb=0.80*HP_A;
float headTop=HP_HEAD + (-0.07 + (0.9*hb + 0.002)*hs + hb*hs*0.82)/s;
float headR=HP_A*hs/s;
if (q < 48) {
bool brim=q >=36;
int k=q - (brim?36:0);
int row=brim?0:k/12;
int ia=k - (brim?0:row*12);
float ang=TAU*(float(ia) + c.x)/12.0;
if (brim) {
float rr=mix(headR*0.92,headR*1.85,c.y);
p=vec3(sin(ang)*rr,headTop - 0.04*c.y*c.y + 0.015*sin(3.0*ang),cos(ang)*rr);
nrm=vec3(0.0,1.0,0.0);
} else {
float t=(float(row) + c.y)/3.0;
float rr=headR*0.92*(1.0 - t) + 0.01;
vec3 bendTip=vec3(0.10,-0.03,0.04)*t*t;
p=vec3(sin(ang)*rr,headTop + 0.30*t,cos(ang)*rr) + bendTip;
nrm=normalize(vec3(sin(ang),0.45,cos(ang)));
}
lv=vec3(ang,brim?0.0:1.0,0.0);
part=19.0;
return true;
}
q -=48;
return false;
}
void halloweenVertex(int type,int index,vec4 base,vec4 look) {
float s=max(look.y,0.05);
bool lit=type !=2 && type !=5;
float flat1=length(base.xz);
float key=flat1*(lit?0.7:1.0);
if (key > PropDetail[2].w) return;
float cyaw=cos(look.x);
float syaw=sin(look.x);
vec2 bound=type==6?vec2(0.9,2.3):type==5?vec2(1.3,1.0):type==4?vec2(0.3,0.6)
:vec2(0.6,0.7);
float solid=type==6?0.22:type==5?0.0:type==4?0.1:0.3;
if (flat1 < solid*s && base.y < 0.1 && -base.y < bound.y*s) return;
vec3 reach=type==5?vec3(syaw,0.0,cyaw)*0.8*s:vec3(0.0);
if (!hpInView(base.xyz + reach + vec3(0.0,0.5*bound.y*s,0.0),length(vec2(bound.x,0.5*bound.y))*s))
return;
uint bits=hpBits(base.w);
uint r=bits & 255u;
float light=look.w;
vec3 eyeW=-base.xyz;
vec3 eye=vec3(cyaw*eyeW.x - syaw*eyeW.z,eyeW.y,syaw*eyeW.x + cyaw*eyeW.z)/s;
vec2 world=mod(PropDetail[2].xy + base.xz,4096.0);
float gust=hpGust(world,Time)*PropDetail[2].z;
vec2 wind=vec2(cyaw*HP_WIND.x - syaw*HP_WIND.y,syaw*HP_WIND.x + cyaw*HP_WIND.y);
vec2 lean=wind*(0.55*gust);
float dist=max(length(base.xyz),0.1);
float px=s/(dist*PixelWorld);
ivec2 cell;
vec2 c=gridCorner(index,1,cell);
int q=cell.y;
vec3 p;
vec3 nrm;
vec3 lv;
float part;
float extra;
bool drawn=false;
if (type <=1 || type==3) {
int kind=type;
bool tallOne=type==1;
drawn=hpLantern(q,c,tallOne?32:30,tallOne?13:14,6,20,s,kind,r,light,eye,lean,px,
p,nrm,lv,part,extra);
} else if (type==2) {
drawn=hpWhole(q,c,bits,s,eye,px,p,nrm,lv,part,extra);
} else if (type==4) {
drawn=hpCandles(q,c,r,light,eye,lean,px,p,nrm,lv,part,extra);
} else if (type==5) {
drawn=hpGrave(q,c,hpMix(bits),s,dist,p,nrm,lv,part,extra);
} else if (type==6) {
float hs=0.5 + 0.1*float((bits >> 8u) & 15u);
if (q < 208) {
drawn=hpScarecrow(q,c,r,s,hs,light,eye,lean,px,p,nrm,lv,part,extra);
} else {
float frameScale=hs/s;
vec3 frameBase=vec3(0.0,HP_HEAD,0.0);
vec3 headEye=(eye - frameBase)/frameScale;
drawn=hpLantern(q - 208,c,20,10,1,10,hs,0,r,light,headEye,lean,px*frameScale,
p,nrm,lv,part,extra);
p=frameBase + p*frameScale;
}
float sway=0.02*(gust*1.6 - 0.2) + 0.004*sin(Time*0.8 + float(r));
p.xz +=wind*(p.y*sway);
}
if (!drawn) return;
propPos=base.xyz + vec3(cyaw*p.x + syaw*p.z,p.y,cyaw*p.z - syaw*p.x)*s;
propLocal=lv;
propNormal=nrm;
propLook=vec4(look.w,base.w,float(type*4),s);
propShape=vec4(part,key,extra,look.x);
gl_Position=ViewProj*vec4(propPos,1.0);
}
vec3 latheRing(vec2 a,vec2 b,float u,float v,float mid,bool faceted,out vec3 n) {
vec2 p=mix(a,b,v);
float th=u*TAU;
float tn=faceted?mid*TAU:th;
vec2 d=b - a;
n=normalize(vec3(cos(tn)*d.y,-d.x,sin(tn)*d.y) + vec3(0.0,0.000001,0.0));
return vec3(p.x*cos(th),p.y,p.x*sin(th));
}
bool lathePart(inout int index,int cols,vec2 pts[8],int count,float turn,bool faceted,vec3 at,
out vec3 local,out vec3 normal) {
int verts=cols*(count - 1)*6;
if (index < 0 || index >=verts) {
index -=verts;
return false;
}
ivec2 cell;
vec2 c=gridCorner(index,cols,cell);
float u=(float(cell.x) + c.x + turn)/float(cols);
float mid=(float(cell.x) + 0.5 + turn)/float(cols);
local=latheRing(pts[cell.y],pts[cell.y + 1],u,c.y,mid,faceted,normal) + at;
return true;
}
bool boxPart(inout int index,vec3 lo,vec3 hi,out vec3 local,out vec3 normal) {
if (index < 0 || index >=36) {
index -=36;
return false;
}
const vec2 CORNERS[6]=vec2[6](vec2(0.0,0.0),vec2(0.0,1.0),vec2(1.0,1.0),
vec2(0.0,0.0),vec2(1.0,1.0),vec2(1.0,0.0));
int face=index/6;
vec2 c=CORNERS[index - face*6];
int axis=face/2;
bool high=face - axis*2==0;
float side=high?1.0:0.0;
vec3 t=axis==0?vec3(side,c.x,c.y):axis==1?vec3(c.x,side,c.y):vec3(c.x,c.y,side);
local=mix(lo,hi,t);
normal=vec3(axis==0?1.0:0.0,axis==1?1.0:0.0,axis==2?1.0:0.0)*(high?1.0:-1.0);
return true;
}
vec3 chochinBody(float u,float v,float y0) {
float th=u*TAU;
float r=0.11 + 0.075*pow(max(sin(v*3.14159265),0.0),0.7);
return vec3(r*cos(th),y0 + 0.05 + 0.5*v,r*sin(th));
}
bool chochin(inout int index,float y0,float cord,out vec3 local,out vec3 normal,out float part) {
part=0.0;
if (index >=0 && index < 1152) {
ivec2 cell;
vec2 c=gridCorner(index,16,cell);
float u=(float(cell.x) + c.x)/16.0;
float v=(float(cell.y) + c.y)/12.0;
local=chochinBody(u,v,y0);
normal=normalize(cross(chochinBody(u,v + 0.01,y0) - chochinBody(u,v - 0.01,y0),
chochinBody(u + 0.01,v,y0) - chochinBody(u - 0.01,v,y0)));
return true;
}
index -=1152;
part=1.0;
vec2 bottom[8]=vec2[8](vec2(0.0,0.0),vec2(0.125,0.0),vec2(0.125,0.055),vec2(0.105,0.06),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
vec2 top[8]=vec2[8](vec2(0.105,0.54),vec2(0.125,0.545),vec2(0.125,0.6),vec2(0.0,0.6),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
vec3 lift=vec3(0.0,y0,0.0);
if (index >=0 && index < 216) return lathePart(index,12,bottom,4,0.0,false,lift,local,normal);
index -=216;
if (index >=0 && index < 216) return lathePart(index,12,top,4,0.0,false,lift,local,normal);
index -=216;
part=2.0;
vec2 rope[8]=vec2[8](vec2(0.012,0.6),vec2(0.012,0.6 + cord),vec2(0.0),vec2(0.0),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
return lathePart(index,4,rope,2,0.0,false,lift,local,normal);
}
bool postLantern(int index,out vec3 local,out vec3 normal,out float part) {
if (chochin(index,1.2,0.17,local,normal,part)) return true;
part=2.0;
vec2 post[8]=vec2[8](vec2(0.065,0.0),vec2(0.065,2.02),vec2(0.0,2.02),vec2(0.0),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
if (lathePart(index,4,post,3,0.5,true,vec3(0.45,0.0,0.0),local,normal)) return true;
return boxPart(index,vec3(-0.04,1.93,-0.035),vec3(0.52,2.0,0.035),local,normal);
}
bool toro(int index,out vec3 local,out vec3 normal,out float part) {
part=3.0;
vec2 foot[8]=vec2[8](vec2(0.0,0.0),vec2(0.3,0.0),vec2(0.3,0.1),vec2(0.2,0.15),
vec2(0.11,0.15),vec2(0.0),vec2(0.0),vec2(0.0));
if (lathePart(index,6,foot,5,0.0,true,vec3(0.0),local,normal)) return true;
vec2 pillar[8]=vec2[8](vec2(0.11,0.15),vec2(0.1,0.62),vec2(0.0),vec2(0.0),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
if (lathePart(index,10,pillar,2,0.0,false,vec3(0.0),local,normal)) return true;
vec2 shelf[8]=vec2[8](vec2(0.1,0.62),vec2(0.27,0.66),vec2(0.27,0.72),vec2(0.0,0.72),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
if (lathePart(index,6,shelf,4,0.0,true,vec3(0.0),local,normal)) return true;
part=1.0;
vec2 box[8]=vec2[8](vec2(0.2,0.72),vec2(0.2,1.02),vec2(0.0),vec2(0.0),
vec2(0.0),vec2(0.0),vec2(0.0),vec2(0.0));
if (lathePart(index,4,box,2,0.5,true,vec3(0.0),local,normal)) return true;
part=3.0;
vec2 roof[8]=vec2[8](vec2(0.0,1.0),vec2(0.43,1.03),vec2(0.45,1.08),vec2(0.32,1.12),
vec2(0.1,1.24),vec2(0.06,1.26),vec2(0.07,1.31),vec2(0.0,1.36));
return lathePart(index,6,roof,8,0.0,true,vec3(0.0),local,normal);
}
bool sakuraProp(int type,int index,out vec3 local,out vec3 normal,out float part) {
local=vec3(0.0);
normal=vec3(0.0,1.0,0.0);
part=0.0;
if (type==16 || type==17) {
int i=index;
return chochin(i,0.0,0.8,local,normal,part);
}
if (type==18 || type==19) return postLantern(index,local,normal,part);
if (type==20) return toro(index,local,normal,part);
return false;
}
void main() {
int prop=gl_VertexID/PropVerts;
int index=gl_VertexID - prop*PropVerts;
vec4 base=Props[2*prop];
vec4 look=Props[2*prop + 1];
propPos=vec3(0.0);
propLocal=vec3(0.0);
propNormal=vec3(0.0,1.0,0.0);
propLook=vec4(0.0);
propShape=vec4(0.0);
gl_Position=vec4(0.0,0.0,0.0,1.0);
int type=int(look.z + 0.5);
if (type < 16) {
halloweenVertex(type,index,base,look);
return;
}
vec3 local;
vec3 normal;
float part;
bool drawn=false;
if (type >=16 && type <=23) drawn=sakuraProp(type,index,local,normal,part);
if (!drawn) return;
float cy=cos(look.x);
float sy=sin(look.x);
propPos=base.xyz + vec3(cy*local.x + sy*local.z,local.y,cy*local.z - sy*local.x)*look.y;
propLocal=local;
propNormal=vec3(cy*normal.x + sy*normal.z,normal.y,cy*normal.z - sy*normal.x);
propLook=vec4(look.w,base.w,float(type*4) + part,look.y);
gl_Position=ViewProj*vec4(propPos,1.0);
}