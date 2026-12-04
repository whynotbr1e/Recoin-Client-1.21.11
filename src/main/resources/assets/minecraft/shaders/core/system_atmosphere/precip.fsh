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
#define Resolution sys_Resolution.xy
#define Tint sys_Tint.xyz
#define Time sys_Time.x
#define Kind int(sys_Kind.x)
#define Vignette sys_Vignette.x
#define FallDetail sys_FallDetail
uniform sampler2D Scene;






in vec2 precipUv;
flat in vec4 precipLook;
flat in vec4 hallowLook;
flat in vec3 hallowLight;
flat in vec4 precipAutumn;
flat in vec4 boltLook;
out vec4 OutColor;
float autumnSaturate(float v) { return clamp(v,0.0,1.0);}
float autumnSegment(vec2 p,vec2 a,vec2 b) {
vec2 ab=b - a;
float t=autumnSaturate(dot(p - a,ab)/max(dot(ab,ab),1.0e-8));
return length(p - a - ab*t);
}
float autumnShape(vec2 o,float species,float px,bool detail,out float vein,out float fill) {
vein=0.0;
float sd;
if (species < 0.5) {
vec2 p=o - vec2(0.0,-0.18);
float r=length(p);
float a=atan(p.x,p.y);
float lobe=pow(abs(cos(2.5*a)),0.6);
float reach=(0.40 + 0.50*lobe)*(0.78 + 0.22*cos(a));
if (detail) {
reach -=0.022*abs(sin(26.0*a))*lobe;
float toward=floor(a/1.2566371 + 0.5)*1.2566371;
vein=(1.0 - smoothstep(0.010,0.022 + px,r*abs(sin(a - toward))))
*(1.0 - smoothstep(0.55,0.9,r/reach));
}
sd=r - reach;
fill=1.0 - autumnSaturate(r/reach);
} else if (species < 1.5) {
float y=o.y*1.05;
float w=0.50*pow(max(1.0 - y*y,0.0),0.6)*(0.66 + 0.34*cos(11.0*y + 0.6));
sd=max(abs(o.x) - w,abs(y) - 1.0);
fill=autumnSaturate(1.0 - abs(o.x)/max(w,0.01))*autumnSaturate(1.0 - abs(y));
if (detail) {
float rib=1.0 - smoothstep(0.012,0.026 + px,abs(o.x));
float side=fract((11.0*(y - 0.45*abs(o.x)) + 0.6)/6.2831853 + 0.5) - 0.5;
vein=max(rib,(1.0 - smoothstep(0.02,0.045 + px,abs(side)))*0.7*step(abs(o.x),w*0.85));
}
} else {
float t=autumnSaturate((o.y + 0.85)/1.85);
float w=1.37*0.42*sqrt(t)*pow(1.0 - t,0.9);
if (detail) w*=1.0 - 0.07*abs(sin(30.0*o.y));
sd=max(abs(o.x) - w,max(-0.85 - o.y,o.y - 1.0));
fill=autumnSaturate(1.0 - abs(o.x)/max(w,0.01));
if (detail) {
float rib=1.0 - smoothstep(0.012,0.026 + px,abs(o.x));
float side=fract((o.y - 0.75*abs(o.x))*7.0) - 0.5;
vein=max(rib,(1.0 - smoothstep(0.03,0.07 + px*7.0,abs(side)))*0.6*step(abs(o.x),w*0.85));
}
}
float stem=autumnSegment(o,vec2(0.0,-0.2),vec2(0.04,-1.0)) - 0.022;
return min(sd,stem);
}
void autumnLeafColours(float species,float pick,out vec3 edge,out vec3 middle) {
if (species < 0.5) {
edge=pick < 0.45?vec3(0.78,0.08,0.04):pick < 0.8?vec3(0.92,0.32,0.05):vec3(0.95,0.62,0.10);
middle=pick < 0.45?vec3(0.90,0.30,0.06):vec3(0.98,0.70,0.14);
} else if (species < 1.5) {
edge=pick < 0.4?vec3(0.48,0.24,0.08):pick < 0.75?vec3(0.62,0.30,0.08):vec3(0.55,0.16,0.07);
middle=pick < 0.4?vec3(0.66,0.44,0.14):vec3(0.78,0.55,0.18);
} else {
edge=pick < 0.6?vec3(0.92,0.66,0.10):vec3(0.72,0.68,0.16);
middle=pick < 0.6?vec3(0.98,0.84,0.28):vec3(0.90,0.84,0.30);
}
}
void autumnFragment() {
vec2 uv=gl_FragCoord.xy/max(Resolution,vec2(1.0));
vec3 behind=texture(Scene,uv).rgb;
float air=dot(behind,vec3(0.2126,0.7152,0.0722));
vec2 corner=(uv - 0.5)*vec2(Resolution.x/max(Resolution.y,1.0),1.0);
float vignette=1.0 - Vignette*smoothstep(0.4,1.25,length(corner)*1.35);
vec3 sun=FallDetail[2].rgb;
float day=smoothstep(0.04,0.35,air)*precipAutumn.w;
float px=max(fwidth(precipUv.x),fwidth(precipUv.y));
if (precipLook.y > 2.5) {
float s=precipUv.x;
float glintAt=precipAutumn.x + precipAutumn.y*s;
float glint=exp(-12.0*glintAt*glintAt)*(0.2 + 0.8*precipLook.w);
vec3 iris=0.8 + 0.2*cos(6.2831853*(s*0.4 + precipLook.x + vec3(0.0,0.33,0.67)));
float alpha=(1.0 - smoothstep(0.2,1.0,abs(precipUv.y)))*(1.0 - smoothstep(0.75,1.0,abs(s)))
*precipLook.z*(0.1 + 0.2*precipLook.w + 0.8*glint*day)*min(1.0,0.6 + precipAutumn.z);
if (alpha < 0.004) discard;
OutColor=vec4(mix(vec3(0.85,0.85,0.82)*(0.4 + 0.6*air),sun*iris*1.3,glint*day)*vignette,alpha);
return;
}
float species=precipLook.y;
float pick=precipLook.x;
float own=precipLook.w;
float size=1.0/max(px,0.0001);
bool shaped=FallDetail[3].w > 0.5;
bool detail=shaped && size > 5.0;
vec2 o=precipUv;
float curl=precipAutumn.z;
o.x +=curl*0.3*(o.y*o.y - 0.3);
float vein;
float fill;
float sd;
if (shaped && size > 2.5) {
sd=autumnShape(o,species,px,detail,vein,fill);
} else {
float w=0.55*(1.0 - o.y*o.y);
sd=abs(o.x) - w;
fill=autumnSaturate(1.0 - abs(o.x)/max(w,0.01));
vein=detail?1.0 - smoothstep(0.02,0.05 + px,abs(o.x)):0.0;
}
float alpha=(1.0 - smoothstep(-px,px,sd))*precipLook.z*0.97;
if (alpha < 0.004) discard;
vec3 edge,middle;
autumnLeafColours(species,pick,edge,middle);
vec3 albedo=mix(edge,middle,smoothstep(0.1,0.75,fill));
albedo=mix(albedo,vec3(0.42,0.26,0.12),(1.0 - smoothstep(0.0,0.12,fill))*0.35);
float spot=0.0;
if (detail && species < 0.5 && own > 0.55) {
for (int i=0;i < 3;++i) {
float fi=float(i);
vec2 at=vec2(fract(own*(7.3 + fi*3.1)) - 0.5,fract(own*(11.7 + fi*5.3)) - 0.45)*0.9;
float r=0.05 + 0.05*fract(own*(17.1 + fi));
float d=length(o - at);
albedo=mix(albedo,vec3(0.95,0.80,0.20),(1.0 - smoothstep(r,r*1.9,d))*0.5*step(fi,own*4.0 - 2.2));
spot=max(spot,(1.0 - smoothstep(r*0.7,r,d))*step(fi,own*4.0 - 2.2));
}
albedo=mix(albedo,vec3(0.08,0.06,0.04),spot);
}
albedo*=(1.0 + 0.18*vein)*(1.0 + 0.25*curl*o.x);
float ambient=0.22 + 0.6*smoothstep(0.0,0.6,air);
vec3 color=albedo*(ambient + sun*(0.85*precipAutumn.x*day));
float through=precipAutumn.y*day*FallDetail[2].w;
color +=albedo*albedo*sun*(2.6*through*(1.0 - 0.6*vein)*(1.0 - spot));
OutColor=vec4(color*vignette,alpha);
}
vec4 petalLook(vec2 o) {
vec2 fw=max(fwidth(o),vec2(0.0001));
float t=o.y*0.5 + 0.5;
float span=0.92*pow(max(t,0.0),0.6)*sqrt(max(1.0 - pow(t,4.0),0.0));
float notch=1.0 - 0.09*(1.0 - min(abs(o.x)/0.17,1.0));
float cover=(1.0 - smoothstep(-fw.x,fw.x,abs(o.x) - span))
*(1.0 - smoothstep(-fw.y,fw.y,(t - notch)*2.0));
float face=precipLook.w;
vec3 color=mix(Tint*vec3(0.96,0.70,0.84),mix(Tint,vec3(1.0,0.95,0.97),0.3 + 0.35*precipLook.x),
smoothstep(0.05,0.75,t));
float veins=1.0 - smoothstep(0.0,0.3,abs(sin(atan(o.x,t + 0.3)*13.0)));
color*=1.0 - 0.08*veins*smoothstep(0.1,0.45,t)*(1.0 - smoothstep(0.06,0.16,max(fw.x,fw.y)));
return vec4(color*(0.8 + 0.25*face),cover*0.95);
}
vec4 flowerLook(vec2 o) {
vec2 fw=max(fwidth(o),vec2(0.0001));
float edge=max(fw.x,fw.y);
float d=length(o);
float ang=atan(o.y,o.x);
float apart=abs(fract(ang*0.7957747 + precipLook.x) - 0.5)*2.0;
float rim=0.95*(0.56 + 0.44*sqrt(max(1.0 - apart*apart,0.0))
- 0.13*(1.0 - smoothstep(0.0,0.16,apart)));
float cover=1.0 - smoothstep(-edge,edge,d - rim);
float t=d/0.95;
vec3 color=mix(Tint*vec3(0.96,0.70,0.84),mix(Tint,vec3(1.0,0.95,0.97),0.45),
smoothstep(0.15,0.85,t));
color=mix(color,Tint*vec3(0.72,0.26,0.40),1.0 - smoothstep(0.1,0.19,t));
float stamens=smoothstep(0.17,0.24,t)*(1.0 - smoothstep(0.3,0.38,t))
*smoothstep(0.1,0.7,sin(ang*11.0 + precipLook.x*40.0));
color=mix(color,vec3(0.97,0.84,0.46),stamens*0.85);
return vec4(color*(0.8 + 0.25*precipLook.w),cover*0.97);
}
vec4 flakeLook(vec2 o) {
float pixels=precipLook.w;
float d=length(o);
float shaped=smoothstep(2.5,7.0,pixels);
if (shaped > 0.0 && d > 0.0001) {
float theta=atan(o.y,o.x);
float spin=Time*(0.4 + precipLook.x) + precipLook.x*6.2831853;
d/=mix(1.0,0.78 + 0.22*cos(6.0*(theta + spin)),shaped);
}
float inner=mix(0.35,0.05,smoothstep(4.0,22.0,pixels));
float alpha=(1.0 - smoothstep(inner,1.0,d))*mix(0.9,0.45,smoothstep(6.0,26.0,pixels));
return vec4(Tint,alpha);
}
float vignetteAt(vec2 uv) {
vec2 corner=(uv - 0.5)*vec2(Resolution.x/max(Resolution.y,1.0),1.0);
return 1.0 - Vignette*smoothstep(0.4,1.25,length(corner)*1.35);
}
const float HALLOW_PI=3.14159265;
float hallowHash(vec2 p) {
vec3 p3=fract(vec3(p.xyx)*0.1031);
p3 +=dot(p3,p3.yzx + vec3(33.33));
return fract((p3.x + p3.y)*p3.z);
}
float hallowNoise(vec2 p) {
vec2 i=floor(p);
vec2 f=p - i;
f=f*f*(3.0 - 2.0*f);
return mix(mix(hallowHash(i),hallowHash(i + vec2(1.0,0.0)),f.x),
mix(hallowHash(i + vec2(0.0,1.0)),hallowHash(i + vec2(1.0,1.0)),f.x),f.y);
}
float hallowSegment(vec2 p,vec2 a,vec2 b) {
vec2 ab=b - a;
return length(p - a - ab*clamp(dot(p - a,ab)/dot(ab,ab),0.0,1.0));
}
vec4 hallowLeafLook(vec2 o) {
float v=hallowLook.y;
if (precipLook.y < 3.0) {
vec3 albedo=mix(vec3(0.30,0.20,0.10),vec3(0.48,0.24,0.09),fract(v*5.13));
return vec4(albedo*hallowLight + precipLook.x*0.2,(1.0 - smoothstep(0.35,1.0,length(o)))*0.85);
}
float pick=fract(v*3.71);
float d;
float across;
float vein;
if (pick < 0.45) {
float y=o.y*1.1 + 0.08;
float w=0.56*pow(max(1.0 - y*y,0.0),0.65)*(1.0 - 0.22*y) + 0.012*sin(y*40.0);
d=abs(o.x) - w;
across=abs(o.x)/max(w,0.01);
vein=abs(fract((o.y - abs(o.x)*0.9)*5.5) - 0.5)*0.18;
} else if (pick < 0.75) {
float y=o.y*1.05 + 0.04;
float w=0.62*pow(max(1.0 - y*y,0.0),0.5)*(1.0 + 0.18*y)
*(0.56 + 0.44*abs(sin(y*7.2 + 0.6)));
d=abs(o.x) - w;
across=abs(o.x)/max(w,0.01);
vein=abs(fract((o.y - abs(o.x)*0.7)*3.6 + 0.1) - 0.5)*0.28;
} else {
vec2 p=o - vec2(0.0,-0.3);
float r=length(p);
float theta=atan(p.x,p.y);
float lobe=pow(abs(cos(theta*2.5)),0.7);
float reach=(0.36 + 0.56*lobe)*(1.0 - 0.3*smoothstep(1.6,2.7,abs(theta)))
+ 0.025*sin(theta*24.0);
d=(r - reach)*0.8;
across=r/max(reach,0.01);
vein=abs(fract(theta*2.5/HALLOW_PI + 0.5) - 0.5)*r*1.2;
}
float stalk=max(abs(o.x) - 0.022,-0.72 - o.y);
d=min(d,stalk);
if (fract(v*7.9) < 0.4) {
vec2 cell=o*2.2 + v*13.0;
vec2 ci=floor(cell);
float bite=hallowHash(ci + 3.1);
if (bite < 0.1) {
vec2 at=ci + 0.25 + 0.5*vec2(hallowHash(ci + 7.7),hallowHash(ci + 1.9));
d=max(d,(0.1 + bite)/2.2 - length(cell - at)/2.2);
}
}
float fw=max(fwidth(d),0.001);
float cover=1.0 - smoothstep(-fw,fw,d);
if (cover <=0.0) return vec4(0.0);
float tone=fract(v*5.13);
vec3 albedo=tone < 0.40?vec3(0.30,0.20,0.10)
:tone < 0.78?vec3(0.48,0.24,0.09)
:tone < 0.88?vec3(0.55,0.42,0.17)
:vec3(0.12,0.09,0.07);
albedo*=0.85 + 0.3*fract(v*17.3);
albedo*=1.0 - 0.35*smoothstep(0.55,0.85,hallowNoise(o*3.0 + v*40.0));
if (hallowLook.z < 0.0) albedo=albedo*vec3(1.12,1.1,1.04) + 0.025;
float rib=1.0 - smoothstep(0.0,0.035,pick < 0.75?abs(o.x):1.0);
albedo*=1.0 - 0.3*rib - 0.18*(1.0 - smoothstep(0.0,0.02,vein))*step(-0.72,o.y);
vec3 color=albedo*(1.0 - 0.35*min(across*across,1.0))*hallowLight;
float rim=1.0 - smoothstep(0.0,0.1 + 2.0*fw,-d);
color +=precipLook.x*(0.3*rim*vec3(0.9,0.95,1.0) + 0.12*albedo);
return vec4(color,cover*0.97);
}
vec4 hallowBatLook(vec2 o) {
float u=o.x;
float v=o.y;
if (precipLook.y < 3.0) return vec4(vec3(0.03),(1.0 - smoothstep(0.3,1.0,abs(v)))*0.9);
const vec2 WRIST=vec2(0.42,0.56);
float lead=u < WRIST.x?mix(0.42,WRIST.y,u/WRIST.x):mix(WRIST.y,0.02,(u - WRIST.x)/(1.0 - WRIST.x));
float s;
float trail;
if (u < 0.44) {
s=u/0.44;
trail=mix(-0.66,-0.6,s) + 0.17*sin(HALLOW_PI*s);
} else if (u < 0.74) {
s=(u - 0.44)/0.3;
trail=mix(-0.6,-0.36,s) + 0.14*sin(HALLOW_PI*s);
} else {
s=(u - 0.74)/0.26;
trail=mix(-0.36,0.02,s) + 0.1*sin(HALLOW_PI*s);
}
float membrane=min(min(lead - v,v - trail),(1.0 - u)*2.0);
float body=(1.0 - length(vec2(u/0.13,(v + 0.12)/0.55)))*0.1;
float head=(1.0 - length(vec2(u/0.1,(v - 0.5)/0.14)))*0.08;
float ear=(1.0 - length(vec2((u - 0.05)/0.035,(v - 0.68)/0.12)))*0.04;
float solid=max(body,max(head,ear));
float inside=max(membrane,solid);
float fw=max(fwidth(inside),0.001);
float cover=smoothstep(-fw,fw,inside);
if (cover <=0.0) return vec4(0.0);
vec3 color=vec3(0.07,0.055,0.05)*hallowLight;
float back=precipLook.x;
if (back > 0.002 && solid < 0.0) {
float bone=min(min(hallowSegment(o,vec2(0.06,0.42),WRIST),hallowSegment(o,WRIST,vec2(1.0,0.02))),
min(hallowSegment(o,WRIST,vec2(0.44,-0.6)),hallowSegment(o,WRIST,vec2(0.74,-0.36))));
float skin=smoothstep(0.015,0.04,bone)*smoothstep(0.0,0.08,membrane);
color +=back*skin*vec3(0.55,0.22,0.12);
}
return vec4(color,cover);
}
vec4 hallowWebLook(vec2 o) {
float seed=hallowLook.y;
vec2 p=o - (vec2(fract(seed*7.1),fract(seed*3.3)) - 0.5)*0.3;
float r=length(p);
float theta=atan(p.y,p.x);
float spokes=floor(16.0 + 9.0*fract(seed*11.7));
float sector=(theta/6.2831853 + 1.0)*spokes + fract(seed*5.9);
float sid=floor(sector);
float f=fract(sector) - 0.5 - (hallowHash(vec2(sid,seed*29.0)) - 0.5)*0.25;
float px=max(fwidth(r),0.0005);
float thread=0.0045;
float coverage=min(1.0,thread/px);
float line=px*0.75 + thread*0.5;
float rIn=0.11;
float rOut=0.82 + 0.1*fract(seed*2.7);
float spacing=(rOut - rIn)/18.0;
float polygon=r*cos(HALLOW_PI/spokes - abs(f)*6.2831853/spokes)/cos(HALLOW_PI/spokes);
float sag=spacing*0.6*(1.0 - 4.0*f*f)*(p.y/max(r,0.001));
float wobble=0.12*sin(theta*3.0 + seed*40.0) + 0.08*sin(theta*7.0 + seed*13.0);
float ring=(polygon + sag - rIn)/spacing + theta/6.2831853 + wobble;
float toRing=abs(fract(ring + 0.5) - 0.5)*spacing;
float torn=hallowHash(vec2(sid,seed*91.0)) < 0.12 || hallowHash(vec2(sid,floor(ring) + seed*53.0)) < 0.06?1.0:0.0;
float lines=smoothstep(2.5,4.5,spacing/px);
float spiral=mix(min(1.0,2.0*line/spacing),1.0 - smoothstep(0.0,line,toRing),lines)
*step(rIn,polygon)*step(polygon,rOut)*(1.0 - torn*lines);
float toSpoke=abs(f)*6.2831853/spokes*r;
vec2 towards=p/max(r,0.001);
float fast=hallowLook.z > 0.5?abs(towards.x):abs(towards.y);
float anchor=fast > 0.6 && hallowHash(vec2(sid + 0.5,seed*17.0)) < 0.4?2.0:rOut + spacing;
float spoke=(1.0 - smoothstep(0.0,line,toSpoke))*step(polygon,anchor);
float frame=1.0 - smoothstep(0.0,line*1.6,abs(polygon - rOut - spacing));
float hub=(1.0 - smoothstep(rIn*0.6,rIn,r))*(0.25 + 0.3*hallowNoise(p*60.0));
float bead=0.0;
if (fract(seed*4.3) < 0.5 && lines > 0.0) {
float along=sector*3.0 + floor(ring)*0.37;
float spot=abs(fract(along) - 0.5)*spacing*3.0;
float id=hallowHash(vec2(floor(along),floor(ring)));
bead=(1.0 - smoothstep(line,line + px,length(vec2(spot,toRing)) - 0.006))*step(0.55,id)*spiral
*lines*min(1.0,0.012/px);
bead*=1.0 + 3.0*step(0.92,hallowHash(vec2(id*37.0,floor(precipLook.z*2.0 + id*11.0))));
}
float cover=max(max(spiral,spoke),max(frame,hub))*coverage + bead;
float shown=clamp(dot(hallowLight,vec3(0.2126,0.7152,0.0722))*5.0,0.0,1.0);
if (cover*shown <=0.004) return vec4(0.0);
return vec4(hallowLight/max(shown,0.05)*(1.0 + bead),clamp(cover*shown,0.0,1.0));
}
vec4 halloweenLook(vec2 o) {
float group=hallowLook.x;
vec4 look=group < 1.5?hallowLeafLook(o):(group < 3.5?hallowBatLook(o):hallowWebLook(o));
return vec4(look.rgb,look.a*hallowLook.w);
}
vec4 clumpLook(vec2 o) {
float pixels=precipLook.w;
if (pixels < 3.0) return flakeLook(o);
float spin=Time*(0.3 + 0.4*precipLook.x) + precipLook.x*6.2831853;
float cs=cos(spin);
float sn=sin(spin);
o=vec2(cs*o.x - sn*o.y,sn*o.x + cs*o.y);
float d=min(min(length(o - vec2(0.22,0.08)),length(o + vec2(0.2,0.06))*1.1),
length(o - vec2(-0.04,-0.26))*1.2);
float alpha=(1.0 - smoothstep(0.3,0.72,d))*mix(0.9,0.55,smoothstep(8.0,30.0,pixels));
return vec4(Tint,alpha);
}
vec4 driftLook(vec2 o) {
float along=1.0 - smoothstep(0.3,1.0,abs(o.x));
float across=1.0 - smoothstep(0.05,1.0,abs(o.y));
float strands=0.55 + 0.45*sin(o.y*7.0 + precipLook.x*40.0 + o.x*1.5);
return vec4(Tint,along*across*strands*0.3);
}
vec4 streakLook(vec2 o) {
float run=precipLook.y - 3.0;
vec4 look=flakeLook(vec2(max(abs(o.x) - run,0.0),o.y));
look.a/=1.0 + run*0.5;
return look;
}
vec4 snowLook(vec2 o) {
if (precipLook.y > 2.5) return streakLook(o);
if (precipLook.y > 1.5) return driftLook(o);
if (precipLook.y > 0.5) return clumpLook(o);
return flakeLook(o);
}
float snowFrostEdge(vec2 corner) {
float knob=FallDetail[1].y;
float reach=clamp(knob*2.2,0.0,1.0)*(0.9 + 0.1*sin(Time*0.21));
float creep=max(knob - 0.45,0.0)*0.6;
float edge=smoothstep(0.42 - creep,1.05 - creep,length(corner))*reach;
return smoothstep(0.35,0.9,clamp(edge*1.4 - 0.25,0.0,1.0));
}
vec4 stormBoltLook(vec2 o) {
vec3 white=vec3(1.0,0.97,1.0);
vec3 blue=vec3(0.55,0.62,1.0);
if (precipLook.y > 3.5) {
float r2=dot(o,o);
float heart=exp(-r2*14.0);
float glow=exp(-r2*3.5)*(1.0 - smoothstep(0.7,1.0,sqrt(r2)));
return vec4(mix(blue,white,heart),min(heart + 0.55*glow,1.0)*precipLook.z);
}
float d=length(vec2(max(abs(o.x) - boltLook.x,0.0),o.y));
float core=exp(-d*d/max(boltLook.y*boltLook.y,0.0001));
float glow=(1.0 - smoothstep(0.0,1.0,d))*exp(-2.5*d);
return vec4(mix(blue,white,core),min(core + 0.45*glow,1.0)*precipLook.z);
}
vec4 stormLook(vec2 o) {
if (precipLook.y > 2.5) return stormBoltLook(o);
float flash=FallDetail[0].z;
vec3 light=Tint*(FallDetail[1].x*1.6 + 0.04 + 1.4*flash);
if (precipLook.y < 0.5) {
float body=(1.0 - smoothstep(0.0,1.0,abs(o.y)))*(1.0 - smoothstep(0.6,1.0,abs(o.x)));
return vec4(light,body*precipLook.z*(0.45 + 0.4*flash));
}
float life=precipLook.w;
float r=length(o);
float ring;
if (precipLook.y < 1.5) {
float x=(r - mix(0.15,1.0,life))/0.18;
ring=exp(-x*x)*(1.0 - life) + (1.0 - smoothstep(0.0,0.3,r))*(1.0 - smoothstep(0.0,0.3,life));
} else {
float x1=(r - life)/0.08;
float x2=(r - 0.6*life)/0.08;
ring=(exp(-x1*x1) + 0.6*exp(-x2*x2))*(1.0 - life)*(1.0 - life);
}
return vec4(light,ring*precipLook.z*0.5);
}
void main() {
vec2 uv=gl_FragCoord.xy/max(Resolution,vec2(1.0));
if (Kind==6) {
vec4 hallow=halloweenLook(precipUv);
if (hallow.a < 0.004) discard;
OutColor=vec4(hallow.rgb*vignetteAt(uv),hallow.a);
return;
}
if (Kind==7) {
vec4 storm=stormLook(precipUv);
if (storm.a < 0.004) discard;
OutColor=vec4(storm.rgb*vignetteAt(uv),storm.a);
return;
}
if (Kind==4) {
autumnFragment();
return;
}
vec4 look;
if (Kind==3) look=precipLook.y > 0.5?flowerLook(precipUv):petalLook(precipUv);
else look=snowLook(precipUv);
float alpha=look.a*precipLook.z;
if (alpha < 0.004) discard;
vec3 behind=texture(Scene,uv).rgb;
float lit=0.4 + 0.6*dot(behind,vec3(0.2126,0.7152,0.0722));
if (Kind==1) {
if (FallDetail[1].w > 0.0) lit=max(min(FallDetail[1].w*1.1,1.0),0.15 + 0.85*(lit - 0.4)/0.6);
alpha*=1.0 - 0.9*snowFrostEdge((uv - 0.5)*vec2(Resolution.x/max(Resolution.y,1.0),1.0));
}
if (Kind==3) OutColor=vec4((look.rgb*lit + look.rgb*behind*0.35)*vignetteAt(uv),alpha);
else OutColor=vec4(look.rgb*lit*vignetteAt(uv),alpha);
}