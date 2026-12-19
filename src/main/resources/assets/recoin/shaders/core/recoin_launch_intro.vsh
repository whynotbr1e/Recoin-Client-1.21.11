#version 150
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection { mat4 ProjMat; };
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 glowCoord;
in ivec2 UV2;
flat out float clockTime;
flat out int reducedSamples;
flat out vec3 primary;
flat out vec3 secondary;
flat out float opacity;
flat out vec2 tips[15];
const float PI = 3.14159265;
float gauss(float x) {return exp2(-x*x);}
float ease(float a,float b,float t) {return smoothstep(a,b,t);}
mat2 turn(float a) {return mat2(cos(a),sin(a),-sin(a),cos(a));}
float ramp(float x) {
    // Short acceleration into the pass with a longer braking section.
    return mix(x, ease(.19,.79,x), .48);
}


float shotTime(float t) {
    // Decelerate the parts while the camera keeps moving. Catch up before contact.
    float hold = ease(6.29,6.91,t)*(1.-ease(6.91,7.06,t));
    return t-.345*hold;
}
vec2 projectTip(float index,float t) {
    float first = ease(.14,2.83,t);
    float cross = ramp(ease(2.35,4.9,t));
    float finish = ramp(ease(4.64,7.31,t));
    float pull = ease(6.38,8.72,t);
    float hit = gauss((t-7.22)*6.);
    float distanceToMark = .59+1.12*first+1.76*cross-.60*finish+3.84*pull-.44*hit;
    vec3 focus = mix(vec3(-.29,-.355,0.),vec3(.25,-.183,0.),first);
    focus *= 1.-cross;
    float az = -.86+.73*first+3.14*cross+3.2731853*finish;
    float el = .72-.86*first+.59*sin(cross*PI)-.19*cross+.33*finish;
    float bank = -.31+.46*first+.67*sin(cross*PI)-.15*finish;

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
    vec3 offset = pivot+delta*separate+vec3(.24*drift,.12*cos(t*1.75+index),.21*drift)*separate;
    mat2 yaw = turn((.7*signX+.5*drift)*separate);
    mat2 roll = turn((index-1.3)*separate*.67);
    mat2 pitch = turn((.65*drift-.26)*separate);

    vec3 tip = index<.5 ? vec3(.935,-.465,0.) :
               (index<1.5 ? vec3(.56,.35,0.) : vec3(-.935,.46,0.));
    tip -= pivot;
    tip.yz = transpose(pitch)*tip.yz;
    tip.xz = transpose(yaw)*tip.xz;
    tip.xy = transpose(roll)*tip.xy;
    tip += offset-focus;
    tip.xz = turn(-az)*tip.xz;
    tip.yz = turn(-el)*tip.yz;
    return turn(-bank)*tip.xy*1.16/max(.3,tip.z+distanceToMark);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    glowCoord = UV0;
    clockTime = float(UV2.x & 65534) / 4096.;
    reducedSamples = UV2.x & 1;
    primary = Color.rgb;
    secondary = vec3((UV2.y >> 11) & 31, (UV2.y >> 5) & 63, UV2.y & 31) / vec3(31.,63.,31.);
    opacity = Color.a;
    for(int j=0;j<15;j++) {
        tips[j] = clockTime>2. && clockTime<7.48 ?
            projectTip(float(j/5),clockTime-.051*float(j%5)) : vec2(0.);
    }
}
