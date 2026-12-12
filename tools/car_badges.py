"""Local coordinates for the decorative trim on the six imported bodies."""
from math import sin, cos, pi, radians
import numpy as np
from build_pitbike import triangle, quad

# Mount height, distance along the vehicle, upward tilt, half width.
mounts = {
    'm3': ((.685,2.201,59,.059),(.942,2.404,0,.055)),
    'challenger': ((.691,2.293,0,.095),(.873,2.448,0,.155)),
    'supra': ((.633,2.121,53,.078),(.874,2.132,-10,.068)),
    'gtr': ((.682,2.299,0,.058),(.907,2.271,17,.075)),
    'g63': ((.848,2.202,4,.151),(1.057,2.529,0,.150)),
    'lc200': ((1.007,2.344,13,.113),(1.186,2.515,10,.081))
}
chrome, white, dark = 0xd3dfef, 0xf8fafc, 0x090c12

# Stroke paths in a unit square for small raised lettering.
letters = {
    'B': [[(0,0),(0,1),(.8,1),(1,.8),(.8,.5),(0,.5)],[(.8,.5),(1,.2),(.8,0),(0,0)]],
    'M': [[(0,0),(0,1),(.5,.38),(1,1),(1,0)]],
    'W': [[(0,1),(.19,0),(.5,.55),(.81,0),(1,1)]],
    'N': [[(0,0),(0,1),(1,0),(1,1)]],
    'I': [[(.5,0),(.5,1)]],
    'S': [[(1,1),(0,1),(0,.5),(1,.5),(1,0),(0,0)]],
    'A': [[(0,0),(.5,1),(1,0)],[(.21,.36),(.79,.36)]],
    'D': [[(0,0),(0,1),(.68,1),(1,.75),(1,.25),(.68,0),(0,0)]],
    'O': [[(0,0),(0,1),(1,1),(1,0),(0,0)]],
    'G': [[(1,1),(0,1),(0,0),(1,0),(1,.48),(.55,.48)]],
    'E': [[(1,1),(0,1),(0,0),(1,0)],[(0,.5),(.8,.5)]]
}

def add_badges(body,key):
    for side,(height,depth,tilt,radius) in zip((1,-1),mounts[key]):
        a=radians(tilt)
        def point(x,y,z):
            return (side*x*radius, height+radius*(y*cos(a)+z*sin(a)),
                    side*(depth+radius*(z*cos(a)-y*sin(a))))

        def polygon(points,z,color):
            p=[point(x,y,z) for x,y in points]
            for i in range(1,len(p)-1):
                triangle(body,p[0],p[i],p[i+1],color)

        def ellipse(rx,ry,z,color,inner=0,cy=0):
            for i in range(40):
                def vertex(j,scale):
                    t=j*pi/20
                    return point(rx*scale*cos(t),cy+ry*scale*sin(t),z)
                if inner:
                    quad(body,vertex(i,1),vertex(i+1,1),vertex(i+1,inner),vertex(i,inner),color)
                else:
                    triangle(body,point(0,cy,z),vertex(i,1),vertex(i+1,1),color)

        def word(text,x,y,w,h,thickness):
            unit=w/(len(text)*1.4-.4)
            for j,ch in enumerate(text):
                for path in letters[ch]:
                    for start,end in zip(path,path[1:]):
                        p,q=[np.array([x+unit*(u+j*1.4),y+v*h]) for u,v in (start,end)]
                        dx,dy=q-p
                        normal=np.array([-dy,dx])*thickness/np.hypot(dx,dy)
                        polygon([p-normal,q-normal,q+normal,p+normal],.095,white)

        ratio=.68 if key in ('lc200','supra') else 1
        if key=='challenger':ratio=.26 if side==1 else .17
        for i in range(40):
            def edge(j,z):
                return point(cos(j*pi/20),ratio*sin(j*pi/20),z)
            quad(body,edge(i,-.18),edge(i+1,-.18),edge(i+1,0),edge(i,0),0x39434f)
        if key=='g63' and side<0:
            # Cover the original tuner's wordmark on the spare wheel cover.
            ellipse(2.23,2.23,-.043,0x171a20)
            ellipse(2.23,2.23,-.035,0x515761,.986)
        ellipse(1,ratio,0,dark)
        if key=='m3':
            ellipse(1,1,.018,chrome,.934)
            ellipse(.68,.68,.026,white)
            for j in (0,2):
                for i in range(j*10,j*10+10):
                    polygon([(0,0)]+[(.65*cos(t*pi/20),.65*sin(t*pi/20)) for t in (i,i+1)],.046,0x1576dc)
            word('BMW',-.346,.707,.692,.154,.018)
        elif key in ('lc200','supra'):
            ellipse(1,.68,.023,chrome,.89)
            ellipse(.33,.616,.045,white,.73)
            ellipse(.827,.235,.064,chrome,.67,.236)
        elif key=='g63':
            ellipse(1,1,.018,chrome,.919)
            for i in range(3):
                t=2*pi*i/3
                tip=(.96*sin(t),.96*cos(t))
                for sign,color in [(1,white),(-1,0x8694a5)]:
                    p=(.148*sin(t+sign*pi/3),.148*cos(t+sign*pi/3))
                    triangle(body,point(0,0,.13),point(*tip,.044),point(*p,.045),color)
        elif key=='challenger':
            word('DODGE',-.81,-.085,1.2,.18,.014)
            for x in (.465,.64):
                polygon([(x,-.137),(x+.13,-.137),(x+.26,.137),(x+.13,.137)],.08,0xef182c)
        elif key=='gtr':
            ellipse(.87,.87,.025,chrome,.83)
            polygon([(-1,-.234),(1,-.234),(1,.234),(-1,.234)],.045,0x333c48)
            word('NISSAN',-.868,-.136,1.736,.272,.023)
