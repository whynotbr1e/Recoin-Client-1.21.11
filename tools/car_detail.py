"""Body tooling for the garage meshes, in metres. Positive Z faces forward."""
from math import pi, sin, cos
import numpy as np
from build_pitbike import pipe, rod, triangle

black, graphite, steel, bright, drl = 0x090d14,0x272d36,0x8c98a8,0xe4ebf5,0xe6faff

def fascia(p, k, length, paint, base, h):
    def line(points, depth, radius, colour):
        pipe(p, [(x,y,length+depth) for x,y in points],radius,colour,7,False)

    def oval(x,y,w,r,d,colour,thickness):
        line([(x+w*cos(t),y+r*sin(t)) for t in np.linspace(0,2*pi,33)],d,thickness,colour)

    def lens(x,y,r,d):
        for i,(scale,c) in enumerate([(1,black),(.89,steel),(.72,0x363f4c),(.56,0x121b2a),(.37,0x91b9da)]):
            z=length+d+i*.004
            rod(p,(x,y,z),(x,y,z+.004),r*scale,c,16)
        oval(x,y,r*.78,r*.78,d+.021,bright,.0025)

    def inset(points,depth,lip,colour=graphite,inside=black):
        # A rolled rim, recessed inner wall and a dark back plate.
        center=np.mean(points,axis=0)
        outside=[np.array((x,y,length+depth)) for x,y in points]
        inside_ring=[np.array((*(center+.90*(np.array(pt)-center)),length+.009)) for pt in points]
        hub=(*center,length+.009)
        for j,a in enumerate(outside):
            b=outside[j-1]
            u,v=inside_ring[j],inside_ring[j-1]
            triangle(p,b,a,u,colour)
            triangle(p,b,u,v,colour)
            triangle(p,hub,v,u,inside)
        line(points+[points[0]],depth,lip,colour)

    def emblem(x,y,d,scale):
        oval(x,y,.093*scale,.063*scale,d,bright,.006*scale)
        oval(x,y,.031*scale,.057*scale,d+.003,bright,.005*scale)
        oval(x,y+.024*scale,.078*scale,.021*scale,d+.005,bright,.0045*scale)

    if k=='lc200':
        inset([(-.53,1.069),(-.47,.696),(-.395,.631),(.395,.631),(.47,.696),(.53,1.069),
               (.456,1.112),(-.456,1.112)],.052,.018,steel)
        for j in range(4):
            y=.706+j*.102
            dx=.44+j*.022
            line([(-dx,y+.018),(0,y),(dx,y+.018)],.045,.022,steel)
            line([(-dx,y+.03),(0,y+.012),(dx,y+.03)],.064,.006,bright)
        rod(p,(0,.883,length+.063),(0,.883,length+.079),.109,black,32)
        emblem(0,.883,.093,1.13)
        inset([(-.462,.55),(-.52,.342),(.52,.342),(.462,.55)],.093,.019,paint)
        for y in [.375,.418,.461,.504]:
            line([(-.46,y),(0,y-.014),(.46,y)],.042,.009,graphite)
        for side in [-1,1]:
            def mirror(points):
                return [(side*x,y) for x,y in points][::side]
            inset(mirror([(.536,.87),(.874,.9),(.926,1.073),(.53,1.052)]),.042,.009,steel)
            for x,r in [(.62,.069),(.764,.06),(.864,.033)]:
                lens(side*x,.968,r,.043)
            line(mirror([(.493,.903),(.805,.91),(.899,.958)]),.073,.01,drl)
            line(mirror([(.51,1.06),(.906,1.09)]),.056,.01,bright)
            inset(mirror([(.543,.565),(.598,.327),(.895,.354),(.914,.654),(.847,.665)]),.081,.016,paint)
            lens(side*.785,.55,.055,.044)
            for y in [.404,.457]:
                line(mirror([(.585,y),(.87,y+.017)]),.071,.011,steel)
            line(mirror([(.455,.665),(.535,.806),(.948,.838)]),.044,.012,bright)
        line([(-.875,.316),(-.48,.288),(0,.274),(.48,.288),(.875,.316)],.095,.026,steel)
    elif k=='g63':
        for side in [-1,1]:
            oval(.749*side,.942,.131,.131,.062,drl,.007)
            lens(side*.749,.942,.063,.063)
            inset([(side*x,y) for x,y in [(.534,.33),(.877,.33),(.9,.58),(.53,.58)]][::side],.107,.016,paint)
            for y in [.372,.438,.507]:
                line([(side*.56,y),(side*.87,y)],.085,.012,graphite)
        for y in [.33,.396,.46,.526]:
            line([(-.47,y),(0,y-.013),(.47,y)],.098,.02,graphite)
    else:
        for side in [-1,1]:
            if k=='challenger':
                for x in [.496,.721]:
                    lens(side*x,h-.166,.055,.045)
                    oval(side*x,h-.166,.083,.083,.061,drl,.005)
            else:
                for j in range(3 if k=='supra' else 2):
                    x=.556+j*(.083 if k=='supra' else .125)
                    lens(side*x,h-.101+.012*j,.034 if k=='supra' else .043,.042)
            if k in ('gtr','m3'):
                inlet=[(.464,.237),(.79,.218),(.799,.455),(.73,.497),(.561,.451)]
                inset([(side*x,y) for x,y in inlet][::side],.063,.011,graphite)
                for y in [.262,.307,.352,.397]:
                    line([(side*.558,y),(side*.766,y+.018)],.048,.008,graphite)
            if k=='gtr':
                line([(side*.16,.439),(side*.354,.513),(side*.444,.782)],.05,.023,steel)
            if k=='m3':
                line([(side*.413,h-.125),(side*.492,h-.151),(side*.537,h-.097)],.081,.009,drl)
                line([(side*.593,h-.112),(side*.666,h-.133),(side*.715,h-.072)],.081,.009,drl)
        if k=='supra':
            emblem(0,.62,.039,.62)
        if k=='m3':
            rod(p,(0,.87,length+.02),(0,.87,length+.042),.052,black,24)
            oval(0,.87,.05,.05,.044,steel,.004)
            for i in range(4):
                for j in range(5):
                    a=(i+j/5)*pi/2
                    b=a+pi/10
                    triangle(p,(0,.87,length+.045),(.033*cos(a),.87+.033*sin(a),length+.045),
                             (.033*cos(b),.87+.033*sin(b),length+.045),0x2288cc if i%2 else bright)
        line([(-.877,base+.014),(-.563,base-.006),(0,base-.016),(.563,base-.006),(.877,base+.014)],.065,.023,black)


def contour(part,k,length,width,roof,belt):
    # Subdivide long spans before wrapping lights, trim and body around the corners.
    curve={'m3':.285,'gtr':.314,'supra':.387,'lc200':.26,'g63':.135,'challenger':.195}[k]
    shaped=[]
    stack=list(part)
    while stack:
        a,b,c,col=stack.pop()
        if min(a[1],b[1],c[1]) < belt+.04 and max(abs(a[2]),abs(b[2]),abs(c[2]))>length-.45:
            vertices=(a,b,c)
            distances=[abs(vertices[i][0]-vertices[i-1][0]) for i in range(3)]
            if max(distances)>.14:
                i=distances.index(max(distances))
                a,b,c=vertices[i-1],vertices[i],vertices[(i+1)%3]
                mid=(np.asarray(a)+b)*.5
                stack.extend([(a,mid,c,col),(mid,b,c,col)])
                continue
        shaped.append((a,b,c,col))
    v=np.array([tri[:3] for tri in shaped],dtype=float)
    x,y,z=v.transpose(2,0,1)
    u=np.clip((abs(z)-length+.53)/.53,0,1)
    f=np.minimum(abs(x)/width,1.15)
    wrap=curve*(.34*f*f+.66*f**5)
    z-=np.sign(z)*u*u*(3-2*u)*wrap*np.where(z>0,1,.71)*np.clip((belt+.045-y)/.085,0,1)
    y+=np.clip((y-belt)/(roof-belt),0,1)**2*(.024-.065*f**3)
    return [(*pts,tri[3]) for pts,tri in zip(v,shaped)]
