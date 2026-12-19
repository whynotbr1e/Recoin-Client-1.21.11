#version 150
uniform sampler2D Sampler0;
in vec2 glowCoord;
flat in float clockTime;
flat in int reducedSamples;
flat in vec2 tips[15];
flat in vec3 primary;
flat in vec3 secondary;
flat in float opacity;
out vec4 fragColor;

const float PI = 3.14159265;
float sq(float x) {return x*x;}
float gauss(float x) {return exp2(-x*x);}
float ease(float a,float b,float t) {return smoothstep(a,b,t);}
mat2 turn(float a) {return mat2(cos(a),sin(a),-sin(a),cos(a));}
float ramp(float x) {
    // Short acceleration into the pass with a longer braking section.
    return mix(x, ease(.19,.79,x), .48);
}

float rand1(float s) {
    vec3 p = fract(vec3(s)*vec3(.1031,.1030,.0973));
    p += dot(p,p.yzx+33.33);
    return fract((p.x+p.y)*p.z);
}

float shotTime(float t) {
    // Decelerate the parts while the camera keeps moving. Catch up before contact.
    float hold = ease(6.29,6.91,t)*(1.-ease(6.91,7.06,t));
    return t-.345*hold;
}
// The atlas contains three independent outline fields, positive outside.
// Local coordinates span two world units across the original SVG.
float outline(vec2 p,float stroke) {
    vec2 uv = p*vec2(.4,2./3.)+.5;
    uv.y = (clamp(uv.y,.001,.999)+stroke)/3.;
    vec2 hiLo = textureLod(Sampler0,uv,0.).rg;
    return (dot(hiLo,vec2(65280.,255.))-32768.)/32768.;
}

float extrusion(float d,float z,float halfZ,float bevel) {
    vec2 e = vec2(d,abs(z)-halfZ)+bevel;
    return length(max(e,0.))+min(max(e.x,e.y),0.)-bevel;
}

// A long softbox and two moving strip lights reflected in the polished bevels.
vec3 studio(vec3 r,float t,vec3 dye) {
    r.xy = turn(-.47)*r.xy;
    float x = r.x+.36*r.z+.42*sin(t*1.34);
    float y = r.y-.27*r.x+.48*cos(t*.93);
    float panel = gauss((x-.26)*3.6)*gauss((y+.37)*1.48);
    float strip = gauss((y+.38)*24.)+.5*gauss((y+.46)*63.);
    float rim = gauss((x+.68)*12.)+.4*gauss((x-.85)*27.);
    return dye*(.13+1.45*panel+2.5*rim)+vec3(1.)*(strip*1.75+.22*panel);
}

vec3 surface(vec3 point,vec3 ray,float index,float d,float halfZ,float bevel,
             vec3 dye,float t,float white) {
    vec2 h = vec2(.0022,0.);
    vec2 g = vec2(outline(point.xy+h.xy,index)-outline(point.xy-h.xy,index),
                  outline(point.xy+h.yx,index)-outline(point.xy-h.yx,index));
    vec2 k = max(vec2(d,abs(point.z)-halfZ)+bevel,0.);
    vec3 normal = normalize(vec3(normalize(g+vec2(1.e-7))*k.x,k.y*sign(point.z))+vec3(0.,0.,.00001));
    float band = point.x+.42*point.y;
    // A shallow curved face keeps highlights moving across the metal.
    normal = normalize(normal+vec3(.18*point.x,.34*point.y+.046*sin(10.*band),0.)*abs(normal.z));
    vec3 reflected = reflect(ray,normal);
    // Refraction through the dyed layer above the chrome backing.
    vec3 transmitted = refract(ray,normal,1./1.51);
    vec2 back = point.xy + transmitted.xy*(2.*halfZ/max(.29,abs(transmitted.z)));
    float inner = outline(back,index);
    float edgeLight = exp(-abs(inner+.008)*84.);
    vec3 tangent = normalize(vec3(-g.y,g.x,.00001));
    vec3 key = normalize(vec3(cos(t*1.54),-.68,-.86));
    float brushed = gauss(dot(tangent,normalize(key-ray)) * 21.);
    float grazing = pow(1.-clamp(dot(-ray,normal),0.,1.),3.);
    float face = abs(normal.z);
    float seam = gauss((abs(point.z)-halfZ*.58)*275.);
    float sweep = band+1.53*cos(1.79*t+.41*index);
    vec3 light = studio(reflected,t,dye);
    float backlight = exp(-abs(d)*21.);
    vec3 metal = vec3(.0015,.002,.003)+light*(.043+.39*grazing);
    metal += dye*(.012+.42*edgeLight)*face;
    metal += (dye+.35)*brushed*(.05+.52*grazing);
    float vein = gauss((d+.015)*320.)*gauss((band+1.38*cos(2.54*t+.68*index))*3.4);
    metal += (dye+.35)*vein*3.2;
    float caustic = band+.12*sin(point.y*4.+t)-.79*cos(t*1.45+index);
    metal *= .23+.77*ease(-.18,.16,caustic);
    metal += (dye+.075)*gauss(sweep*5.)*(.35+.6*face);
    metal += (dye+.22)*gauss(caustic*12.)*.52;
    metal += vec3(.67)*gauss((caustic+.035)*53.);
    metal += (dye+.14)*(backlight*.073+grazing*.48);
    metal += (dye+.58)*seam*1.16;
    metal += vec3(.48)*gauss((d+.008)*240.)*face;
    // Follow the bevel with a grazing strip of light before the studio opens up.
    float scan = band - mix(-.98,.84,ease(-.36,2.18,t));
    float edge = gauss((d+.008)*205.)*face + .65*seam + .23*grazing;
    vec3 opening = metal*.065 + (dye+.12)*edge*(.11+1.85*gauss(scan*4.));
    opening += (dye+.46)*gauss(scan*22.)*(.048+edge);
    metal = mix(opening,metal,ease(.64,2.35,t));
    float wipe = ease(-.18,.18,2.6*white-1.3-band);
    metal += (dye+.35)*gauss((2.6*white-1.3-band)*9.)*2.;
    return mix(metal,vec3(3.1),wipe);
}

// Trace each part in its own object space. Slab clipping keeps the work
// bounded even for grazing angles during the camera pass.
void traceStroke(vec3 eye,vec3 ray,float index,float t,float pixel,float settle,
                 inout float nearest,inout vec3 color,inout vec3 halo) {
    t = shotTime(t);
    float signX = index<.5 ? 1. : -1.;
    float arrival = 7.06+.08*index;
    float age = max(0.,t-arrival);
    float release = 1.-ramp(ease(5.93+.12*index,arrival,t));
    release -= .105*sin(age*20.)*exp(-age*6.8);
    float separate = ease(1.48,3.69,t)*release;
    float drift = sin(2.03*t+index*2.09);
    vec3 delta = index<.5 ? vec3(.25,-.24,-.63) :
                 (index<1.5 ? vec3(.22,.18,.42) : vec3(-.52,.07,-.35));
    vec3 pivot = index<.5 ? vec3(.18,-.28,0.) :
                 (index<1.5 ? vec3(.06,.04,0.) : vec3(-.64,.26,0.));
    eye -= pivot+delta*separate+vec3(.24*drift,.12*cos(t*1.75+index),.21*drift)*separate;
    mat2 yaw = turn((.7*signX+.5*drift)*separate);
    mat2 roll = turn((index-1.3)*separate*.67);
    mat2 pitch = turn((.65*drift-.26)*separate);
    eye.xy = roll*eye.xy; ray.xy = roll*ray.xy;
    eye.xz = yaw*eye.xz; ray.xz = yaw*ray.xz;
    eye.yz = pitch*eye.yz; ray.yz = pitch*ray.yz;
    eye += pivot;
    float halfZ = mix(.061,.024,settle);
    float bevel = mix(.010,.0005,settle);
    vec3 extent = vec3(1.04,.55,halfZ)+.012;
    vec3 inv = 1./(ray+mix(vec3(-.000001),vec3(.000001),step(vec3(0.),ray)));
    vec3 a = (-extent-eye)*inv, b = (extent-eye)*inv;
    vec3 lo = min(a,b), hi = max(a,b);
    float travel = max(.01,max(lo.x,max(lo.y,lo.z)));
    float limit = min(nearest,min(hi.x,min(hi.y,hi.z)));
    if (limit<travel) return;
    vec3 dye = mix(primary,secondary,.5+.5*sin(index*2.7+t*.84));
    dye = max(dye,vec3(.032));
    vec3 point;
    float d=1., dist=1., closest=1.;
    float aa = max(.00012,pixel*travel*.69);
    for(int stepIndex=0;stepIndex<31;stepIndex++) {
        point = eye+ray*travel;
        d = outline(point.xy,index);
        dist = extrusion(d,point.z,halfZ,bevel);
        closest = min(closest,dist);

        if (dist<.000055 || travel>limit) break;
        travel += max(dist*.975,.00004);
    }
    float light = exp(-max(0.,closest)*56.)*smoothstep(0.,.09,limit-max(.01,max(lo.x,max(lo.y,lo.z))));
    halo += dye*light*.075*(1.-settle)*ease(.06,1.,t);
    if (travel>limit || dist>aa*1.5) return;
    nearest = travel;
    vec3 paint = surface(point,ray,index,d,halfZ,bevel,dye,t,settle);

    color = mix(color,paint,1.-smoothstep(.0,aa*1.36,dist));
}

// Swept light filaments in tilted orbital planes. The near and far
// halves composite separately so the metal can eclipse a passing arc.
vec3 orbit(vec2 p,float t,float i,float nearDepth,float px) {
    float phase = t*(1.39+.07*i)+i*2.09+1.8*ease(5.84,7.16,t);
    vec2 q = turn(.45+.22*sin(t*.94+i*.24)+.039*i)*p;
    float radius = .61+.011*i+.13*sin(t*1.51+i*.12)-.55*ease(5.7,7.24,t);
    float tilt = .22+.16*sin(t*1.38+i*.13);
    q.y /= tilt;
    float a = atan(q.y,q.x+.000001);
    float dir = sin(a);
    if (nearDepth<50. && dir<0.) return vec3(0.);
    float d = abs(length(q)-radius)*mix(1.,tilt,abs(dir));
    float tail = mod(phase-a,2.*PI);
    float streak = exp(-tail*1.04)*ease(0.,.055,tail);
    float beam = .00082+px*.48;
    float strength = gauss(d/beam)*1.95+.44*exp(-d*77.)+.10*exp(-d*23.);
    vec3 tint = mix(primary,secondary,.5+.5*cos(i*1.18));
    return (tint+.45*gauss(d/beam))*strength*streak;
}

float threadGlow(vec2 p,float px,float t) {
    float sum = 0.;
    for(int j=0;j<3;j++) {
        vec2 head = tips[5*j];
        for(int i=1;i<=4;i++) {
            vec2 last = tips[5*j+i];
            vec2 v = last-head;
            float u = clamp(dot(p-head,v)/max(.000001,dot(v,v)),0.,1.);
            float dist = length(p-head-v*u);
            float fade = 1.-(float(i-1)+u)*.25;
            sum += fade*fade*(gauss(dist/(px+.0011))+.14*exp(-dist*96.));
            head = last;
        }
        vec2 start = tips[5*j];
        vec2 axis = tips[5*((j+1)%3)]-start;
        float u = dot(p-start,axis)/max(.00001,dot(axis,axis));
        if (u>0. && u<1.) {
            float flick = floor(t*23.)+float(j)*7.;
            float f = u*17.+flick;
            float noise = mix(rand1(floor(f)),rand1(floor(f)+1.),fract(f))-.5;
            float bend = sin(u*PI)*(.037*noise+.007*sin(f*7.)+.002*sin(f*26.));
            float d = abs(dot(p-start,vec2(axis.y,-axis.x))/max(.001,length(axis))+bend);
            float pulse = gauss((t-6.56-.175*float(j))*14.);
            sum += pulse*(1.92*gauss(d/(px+.00072))+.32*exp(-d*83.));
        }
    }
    return sum;
}

float motes(vec2 p,float t,float layer,float px) {
    float r = length(p);
    float angle;
    float kick = ease(7.22,7.99,t);
    float attract = ease(5.83,7.15,t)*(1.-kick);
    p = turn(attract*.71+layer*.11)*p;
    angle = atan(p.y,p.x+.00001);
    float lane = (angle+.29*log(.1+r)-t*.14+.21*layer)*(172./(2.*PI));
    float id = mod(floor(lane),172.)+layer*217.;
    float h = rand1(id);
    float u = fract(rand1(id+99.)+.064*t*(1.+h)+kick*.52);
    float loc = (.076+1.04*u*u)*(1.-.78*attract);
    loc += .008*layer*sin(id+t*.68);
    float speed = .001+.005*h+.014*gauss((t-6.65)*5.)+.055*gauss((t-7.36)*4.);
    vec2 offset = vec2((fract(lane)-.5)*r*.03653,r-loc);
    float w = max(.0005+.00084*h,px*.68);
    float d = sq(offset.x/w)+sq(offset.y/speed);
    return exp2(-d)*ease(.15,.36,u)*h*h;
}

// Integrate the density on four planes along the camera ray.
float mist(vec2 p, float t) {
    float light = 0.;
    for(int j=0;j<4;j++) {
        float z = float(j)*.34+.51;
        vec2 q = turn(.48+.09*sin(.84*t+z))*p*z;
        float curl = sin(5.*q.x+1.7*z+t*.47)+.6*sin(9.*q.y+z*5.-t*.39);
        float shaft = q.y+.13*curl+.08*sin(2.*t+q.x)-.13;
        light += (.18+.11*sin(31.*shaft+z)+.08*cos(54.*shaft))*gauss(shaft*5.);
    }
    return light*exp(-length(p)*1.85);
}

vec3 scene(vec2 coord,float t,float px,vec2 lens) {
    float lock = ease(7.72,8.94,t);
    float hit = gauss((t-7.22)*6.);
    float age = max(0.,t-7.22);
    float recoil = ease(0.,.022,age)*exp(-age*8.1);
    vec2 p = coord+.011*recoil*vec2(sin(age*85.),cos(age*61.));
    float front = length(p)-1.85*age;
    float shock = gauss(front*24.)*ease(.0,.065,age)*(1.-ease(.32,.65,age));
    p *= 1.-.074*shock;
    float collapse = ease(5.89,6.86,t)*(1.-ease(6.95,7.23,t));
    float radius = length(p);
    p = turn(collapse*.27/(.2+radius))*p*(1.+.024*collapse/(.022+radius*radius));
    float glass = ease(7.22,7.36,t)*(1.-ease(7.42,7.94,t))*ease(.18,.36,radius);
    float crack = 0.;
    if (glass>0.) {
        float sector = (atan(p.y,p.x+.000001)/6.283185+.5)*19.+.093*abs(fract(radius*6.)-.5);
        float seed = rand1(floor(sector));
        float edge = fract(radius*3.8+seed+.54*(fract(sector)-.5)-age*1.57);
        crack = min(min(fract(sector),1.-fract(sector))*radius*.33,abs(edge-.5)*.263);
        p += glass*.034*vec2(seed-.5,rand1(seed*87.)-.5);
    }
    float r = length(p);
    vec3 dye = mix(primary,secondary,.5+.5*cos(t*.8));
    vec3 col = vec3(.00086,.0011,.0017)+dye*.009*exp(-r*3.);
    vec3 halo = vec3(0.);
    if (t >= 9.14) {
        // Camera at rest: evaluate the three outlines directly, with a
        // one-pixel coverage ramp. No 3D tracing while waiting for a reload.
        vec2 uv = (p+vec2(0.,.052))*(6.71/1.16);
        float d = 2.;
        if (t<=10.5 && abs(uv.x)<1.02 && abs(uv.y)<.54) {
            d = min(outline(uv,0.),min(outline(uv,1.),outline(uv,2.)));
        }
        col += dye*.038*exp(-r*6.);
        return mix(col,vec3(3.1),1.-smoothstep(-px*3.6,px*3.6,d));
    }
    float nearest = 100.;
    float activity = ease(.55,2.23,t)*(1.-ease(7.42,9.13,t));
    if (activity>0.) {
        float dust = motes(p,t,0.,px)+motes(p,t,1.,px)+motes(p,t,2.,px);
        col += (dye+.2)*dust*activity*(.31+2.6*hit);
        col += dye*activity*(.018*exp(-sq((p.y+.36*p.x+.12*sin(t))*4.8))+.104*mist(p,t));
        col += (dye+.09)*.18*shock;
        vec2 parallax = p+vec2(.08*cos(t*1.18),.044*sin(t*1.38));
        col += (.22+dye)*activity*.43*motes(parallax,t*.65,3.,px*1.6);
    }

    // Macro tracking shot, orbit through the separated pieces, then a dolly out.
    float first = ease(-.22,2.83,t);
    float cross = ramp(ease(2.35,4.9,t));
    float finish = ramp(ease(4.64,7.31,t));
    float pull = ease(6.38,8.72,t);
    float distanceToMark = .91+.80*first+1.76*cross-.60*finish+3.84*pull-.44*hit;
    vec3 focus = mix(vec3(-.29,-.355,0.),vec3(.25,-.183,0.),first);
    focus *= 1.-cross;
    float az = -.86+.73*first+3.14*cross+3.2731853*finish;
    float el = .72-.86*first+.59*sin(cross*PI)-.19*cross+.33*finish;
    float bank = -.31+.46*first+.67*sin(cross*PI)-.15*finish;
    vec3 eye = vec3(0.,0.,-distanceToMark);
    vec3 ray = normalize(vec3(turn(bank)*(p+vec2(0.,.052*ease(8.07,9.14,t))),1.16));
    // Aperture samples converge on the focus plane, independently of the dolly.
    float focusDistance = distanceToMark + mix(-.16,.25,ease(2.26,4.22,t))-.43*ease(4.54,6.53,t);
    vec3 aperture = vec3(lens,0.)*mix(.0015,.007,first)*(1.-ease(6.33,7.03,t));
    eye += aperture;
    ray = normalize(ray*(focusDistance/ray.z)-aperture);
    eye.yz = turn(el)*eye.yz; ray.yz = turn(el)*ray.yz;
    eye.xz = turn(az)*eye.xz; ray.xz = turn(az)*ray.xz;
    eye += focus;
    for(int j=0;j<3;j++)
        traceStroke(eye,ray,float(j),t,px,lock,nearest,col,halo);
    col += halo;
    if(t>2.01 && t<7.46) {
        float trail = threadGlow(p,px,t)*ease(2.2,3.25,t)*(1.-ease(7.06,7.42,t));
        col += (dye+.43)*trail;
    }
    if(glass>0.) col += (dye+.31)*glass*(.14*exp(-crack*755.)+.012*exp(-crack*50.));
    float ringGap = abs(radius-.12);
    col += (dye+.22)*collapse*(.54*exp(-ringGap*138.)+.058*exp(-ringGap*19.));
    float sweep = ease(2.36,4.22,t)*(1.-ease(6.89,7.26,t));
    if (sweep>0.) {
        for(int j=0;j<3;j++) col += orbit(p,t,float(j),nearest,px)*sweep;
    }
    float flare = exp(-abs(p.y+.18*p.x)*129.-abs(p.x)*3.);
    float anamorphic = gauss((p.y+.009)*490.)+.42*gauss((p.y-.017)*330.);
    col += (dye+.36)*hit*anamorphic*exp(-abs(p.x)*2.7);
    col += (dye+.26)*hit*(1.21*flare+.31*exp(-r*4.));
    col += dye*.038*exp(-r*6.);
    col *= 1.-.46*smoothstep(.3,1.23,r);
    return col;
}

void main() {
    float px = abs(dFdy(glowCoord.y));
    float t = clockTime;
    vec3 col = scene(glowCoord,t,px,vec2(0.));
    // A short shutter on fast turns. Dither exposure across the pixel
    // grid to avoid sharp double edges between samples.
    float shutter = ease(2.6,3.45,t)*(1.-ease(6.68,7.03,t));
    if (reducedSamples==0 && t<7.03 && px>=.00057) {
        float jitter = fract(dot(floor(gl_FragCoord.xy),vec2(.75487766,.56984029)))-.5;
        vec2 lens = vec2(cos(jitter*6.283),sin(jitter*6.283))*(1.-ease(6.45,7.03,t));
        col += scene(glowCoord,t+.007*jitter*shutter,px,lens);
        col += scene(glowCoord,t-.007*jitter*shutter,px,-lens);
        col /= 3.;
    }
    vec3 mapped = clamp((col*(2.51*col+.03))/(col*(2.43*col+.59)+.14),0.,1.);
    float grain = fract(52.982*fract(dot(gl_FragCoord.xy,vec2(.06711,.00584))+floor(t*24.)*.14));
    vec3 display = pow(mapped,vec3(.4545))+(grain-.5)*.017*(1.-ease(7.72,8.94,t));
    if (t>10.5) {
        // Match MenuKit's 1080-unit layout, including its half-unit x offset.
        float f = ease(10.5,11.5,t);
        vec2 center = mix(vec2(0.,-.052),vec2(-.5,-343.)/1080.,f);
        float scale = 1./mix(1.16/6.71,75./2160.,f);
        vec2 uv = (glowCoord-center)*scale;
        float mark = 0.;
        if (abs(uv.x)<1.06 && abs(uv.y)<.57) {
            float d = min(outline(uv,0.),min(outline(uv,1.),outline(uv,2.)));
            float aa = px*scale*.62;
            mark = 1.-smoothstep(-aa,aa,d);
        }
        vec3 ink = mix(vec3(.978),vec3(135.,189.,255.)/255.,f);
        float fade = opacity;
        float alpha = mix(fade,1.,mark);
        fragColor = vec4(mix(display*fade,ink,mark)/max(alpha,.0001),alpha);
    } else {
        fragColor = vec4(display*ease(0.,.5,t),opacity);
    }
}
