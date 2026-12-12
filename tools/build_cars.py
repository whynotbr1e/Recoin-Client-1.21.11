"""Generate the six vehicle meshes and their garage thumbnails. Python 3, NumPy, Pillow."""
import struct, gzip
from car_detail import contour, fascia
from math import pi, sin, cos, sqrt, exp
from pathlib import Path
import numpy as np
from PIL import Image
from build_pitbike import bake, rod, pipe, quad, triangle, revolve, radial, tau, root

# Half length, axle offset, half width, tyre radius, shoulder and roof height,
# paint, windscreen base, roof front/rear, rear window base, number of doors.
cars = {
 'm3': (2.40,1.429,.951,.36,1.01,1.435,0x1351bf,.98,.24,-.91,-1.63,4),
 'challenger': (2.51,1.476,.99,.37,1.035,1.45,0x2a2c31,1.01,.36,-.74,-1.76,2),
 'supra': (2.19,1.235,.927,.35,.915,1.29,0x2a2d33,.68,.012,-.58,-1.73,2),
 'gtr': (2.355,1.39,.948,.37,1.00,1.37,0x9aa3ae,.92,.31,-.74,-1.80,2),
 'g63': (2.36,1.445,.99,.46,1.18,1.98,0x303540,.93,.57,-2.08,-2.24,4),
 'lc200': (2.475,1.425,.99,.45,1.19,1.945,0xf3f5fb,.99,.445,-1.85,-2.22,4)
}
ink, tire, trim, silver, chrome, glass = 0x0b1018,0x20232a,0x323842,0xadb5bc,0xe0e8f0,0x203448
red, led, orange = 0xe92130,0xe2faff,0xff9018

def tint(c,k):
    return sum(min(255,int(((c>>i)&255)*k))<<i for i in (0,8,16))

def face(p,pts,c,n):
    for i in range(2,len(pts)):
        a,b,d=map(np.asarray,(pts[0],pts[i-1],pts[i]))
        normal=np.cross(b-a,d-a)
        if normal@normal<1e-14: continue
        if normal@n<0: b,d=d,b
        triangle(p,a,b,d,c)

def roundpanel(p,center,u,v,c,cut=.22):
    a,b=np.array(u),np.array(v)
    s=1-cut
    face(p,[np.array(center)+a*x+b*y for x,y in [(-s,-1),(s,-1),(1,-s),(1,s),(s,1),(-s,1),(-1,s),(-1,-s)]],c,np.cross(a,b))

def wheel(r,k,far=False):
    p=[]
    w=.145 if r>.4 else .137
    rim=r*(.69 if r>.4 else .755)
    if far:
        revolve(p,[(-w,rim),(-w,r),(w,r),(w,rim)],lambda j,i:tire,16)
        rod(p,(-w,0,0),(w,0,0),rim,trim,16)
        for j in range(6):
            a=j*tau/6
            face(p,[radial(w+.002,.025,a-.3),radial(w+.002,.025,a+.3),
                    radial(w+.002,rim,a+.08),radial(w+.002,rim,a-.08)],silver,[1,0,0])
        return p
    revolve(p,[(-w*.89,rim),(-w,r-.039),(-w*.91,r-.009),(-w*.69,r),(w*.69,r),
               (w*.91,r-.009),(w,r-.039),(w*.92,rim),(w*.92,rim-.016),(-w*.89,rim-.016)],
            lambda j,i: [tire,trim,tire,0x262932,tire,trim,tire,silver,ink][j],36)
    rod(p,(-.117,0,0),(.081,0,0),rim-.014,ink,32)
    rod(p,(.082,0,0),(.093,0,0),rim*.78,0x717782,28)
    rod(p,(.094,0,-rim*.62),(.109,0,-rim*.62),.052,red,10)
    for j in range(36):
        a=j*tau/36
        for s in [-1,1]:
            quad(p,radial(0,r+.0008,a),radial(s*.098,r+.0008,a+.042),radial(s*.098,r+.0008,a+.065),radial(0,r+.0008,a+.019),ink)
    spokes={'m3':8,'challenger':5,'supra':5,'gtr':6,'lc200':10,'g63':9}[k]
    if k=='lc200':
        for j in range(5):
            a=tau*j/5
            for sign in (-1,1):
                b=a+sign*.18
                face(p,[radial(.135,.045,a),radial(.136,.081,a+sign*.24),
                        radial(.137,rim-.016,b+sign*.091),radial(.138,rim-.015,b-sign*.042)],0xc5cbd3,[1,0,0])
        spokes=0
    for j in range(spokes):
        a=tau*j/spokes
        for sign in [-1,1]:
            b=a+sign*.108
            face(p,[radial(.132,.05,a-.13),radial(.132,.05,a+.13),radial(.133,rim-.009,b+.054),
                    radial(.133,rim-.009,b-.054)],silver if k in ('lc200','supra') else 0x515a68,[1,0,0])
            pipe(p,[radial(.134,.06,a),radial(.134,rim-.012,b)],.0045,chrome,4,False)
    rod(p,(.11,0,0),(.139,0,0),.064,trim,16)
    rod(p,(.139,0,0),(.143,0,0),.032,silver,12)
    for j in range(5):
        rod(p,radial(.139,.047,j*tau/5),radial(.146,.047,j*tau/5),.008,chrome,6)
    return p

def build(k):
    L,A,W,R,B,H,C,F,P,Q,T,doors=cars[k]
    suv=R>.4
    steel_trim=silver if suv else trim
    box=k=='g63'
    four=doors==4
    body,windows,left,right,rearL,rearR=[],[],[],[],[],[]
    nose={'g63':.24,'lc200':.45,'m3':.47,'supra':.84,'challenger':.31,'gtr':.54}[k]
    shoulder={'g63':.022,'lc200':.043,'m3':.081,'supra':.135,'challenger':.073,'gtr':.09}[k]
    waist={'g63':.0,'lc200':.014,'m3':.043,'supra':.101,'challenger':.041,'gtr':.047}[k]
    taper={'g63':.019,'lc200':.033,'m3':.057,'supra':.092,'challenger':.037,'gtr':.052}[k]
    base=.265 if suv else .155
    hinge=.81 if suv else .74
    rear=-.15 if four else -.73
    back=-.84 if four else rear
    roof=W*(.865 if box else .788 if suv else .727)
    def width(z):
        t=max(0,(abs(z)-L+nose)/nose)
        return W-taper*t*t-waist*exp(-((z+.12)/.79)**2)
    def belt(z):
        end=max(0,(abs(z)-A)/(L-A))
        fender=shoulder*exp(-((abs(z)-A)/.53)**2)
        nose_drop={'g63':.025,'lc200':.075,'m3':.092,'supra':.145,'challenger':.043,'gtr':.102}[k]
        return B+(.045 if z<0 else -.038)*abs(z)/L-nose_drop*end**2+fender*.37

    def hood_rise(f,z):
        ridge=exp(-((f-(.51 if box else .43))/.14)**2)
        if z>F:
            power={'g63':.047,'lc200':.045,'m3':.048,'supra':.072,'challenger':.072,'gtr':.042}[k]
            return (.067*(1-f*f)+power*ridge)*(.5+.5*sin(pi*(z-F)/(L-F)))
        return .045*(1-f*f)
    def arch(z):
        d=abs(abs(z)-A)
        return R+sqrt(max(0,(R+.055)**2-d*d)) if d<=R+.055 else base
    def window_x(y):
        return W-.073-(W-.073-roof)*(y-B)/(H-B)
    def side(s,y,z):
        return (s*window_x(y),y,z)
    zs=sorted(set(np.round(np.r_[np.linspace(-L,L,45),[F,T,hinge,rear,back],
                 [s*A+(R+.055)*cos(i*pi/20) for s in [-1,1] for i in range(21)]],6)))
    for s in [-1,1]:
        fore,aft=(left,rearL) if s<0 else (right,rearR)
        def section(z):
            w,h,low=width(z),belt(z),arch(z)
            flare=shoulder*exp(-((abs(z)-A)/.37)**2)
            skin=[(w-.035,low),(w+flare,low+.035),(w+.008+flare*.82,low+.24*(h-low)),
                  (w-.012+flare*.32,low+.66*(h-low)),(w-.022,h-.052),(w-.071,h)]
            skin.extend((w*f,h+hood_rise(f,z)) for f in [.875,.76,.62,.46,.31,.15,0])
            return [(s*x,y,z) for x,y in skin]
        for za,zb in zip(zs,zs[1:]):
            mid=(za+zb)/2
            a,b=section(za),section(zb)
            part=fore if rear<mid<hinge else aft if back<mid<rear else body
            for i in range(len(a)-1):
                if i>=5 and T<mid<F: continue
                pts=[a[i],b[i],b[i+1],a[i+1]]
                face(part,pts,[trim,tint(C,.82),tint(C,.92),C,tint(C,1.04)][i] if i<5 else C,
                     [s,0,0] if i<5 else [0,1,0])
            if part is not body:
                face(part,[(s*(width(za)-.115),max(base,arch(za)),za),(s*(width(zb)-.115),max(base,arch(zb)),zb),
                           (s*(width(zb)-.115),belt(zb)-.015,zb),(s*(width(za)-.115),belt(za)-.015,za)],trim,[-s,0,0])
        for z in [-A,A]:
            arc=[]
            for a in np.linspace(0,pi,29):
                u=z+(R+.048)*cos(a)
                fender=shoulder*exp(-((abs(u)-A)/.37)**2)
                arc.append((s*(width(u)+fender+.005),R+(R+.048)*sin(a),u))
            pipe(body,arc,.043 if box else .030 if suv else .020,tint(trim,.76) if suv else C,8)
            for a,b in zip(arc,arc[1:]):
                face(body,[a,b,(s*(W-.34),*b[1:]),(s*(W-.34),*a[1:])],ink,[0,-1,0])
        # Side windows, independent door skins, handles, shut lines and mirrors.
        for part,z0,z1 in [(fore,rear,hinge)]+([(aft,back,rear)] if four else []):
            high=H-.056
            zt=max(z0,Q)
            ze=min(z1,P)
            coords=[side(s,belt(z0),z0),side(s,belt(z1),z1),side(s,high,ze),side(s,high,zt)]
            face(part,coords,glass,[s,0,0])
            pipe(part,coords+[coords[0]],.019,ink,6)
            for z in [z0,z1]:
                pipe(part,[(s*W,base+.023,z),(s*(W+.009),belt(z)-.063,z),(s*(W-.069),belt(z),z)],.006,ink,5)
                face(part,[(s*W,base,z),(s*(W-.08),base,z),(s*(W-.08),belt(z),z),(s*W,belt(z)-.05,z)],tint(C,.65),[0,0,1])
            # Upper chrome reveal and a sculpted rocker along each door.
            pipe(part,[(s*(W-.065),belt(z0),z0),(s*(W-.065),belt(z1),z1)],.009,steel_trim,6)
            for level,colour in [(.072,trim),(.107,steel_trim)]:
                pipe(part,[(s*(width(z)-.004),base+level,z) for z in np.linspace(z0,z1,8)],.014,colour,6)
            y=belt(z0)-.137
            rod(part,(s*(W+.016),y,z0+.079),(s*(W+.016),y,z0+.25),.022,chrome if suv else trim,8)
        for z0,z1,zt in [(T,back,Q),(hinge,F,P)]:
            pts=[side(s,belt(z0),z0),side(s,belt(z1),z1),side(s,H-.056,zt)]
            if z0==T and Q<back:pts.insert(2,side(s,H-.056,back))
            face(body,pts,C if not suv else glass,[s,0,0])
        pipe(body,[side(s,belt(T),T),side(s,H-.043,Q),side(s,H-.043,P),side(s,belt(F),F)],.038,C,8)
        rod(body,(s*W,base,-A+R+.05),(s*W,base,A-R-.05),.038,ink)
        pipe(fore,[(s*(W-.075),B,hinge-.082),(s*(W+.058),B+.075,hinge-.1),
                   (s*(W+.209),B+.105,hinge-.112)],[.018,.067,.046],trim if box else C,10)
        # Window pillars are fixed to the cabin. Door glass rotates independently.
        if four:
            for u in (rear,back):
                pipe(body,[side(s,belt(u),u),side(s,H-.054,u)],.035 if suv else .026,ink,8)
        if suv:
            pipe(body,[side(s,belt(T),T),side(s,belt(back),back)],.014,silver,6)
            for part,lo,hi in [(fore,rear,hinge),(aft,back,rear)]:
                for y,r,col in [(.51,.031,0x777f8b),(.53,.009,chrome)]:
                    pipe(part,[(s*(width(u)+.009),y,u) for u in np.linspace(lo+.015,hi-.015,7)],r,col,6)
            for i in range(4):
                x=s*(W-.037+i*.044)
                rod(body,(x,base-.015,-A+R+.045),(x,base-.015,A-R-.045),.026,trim if i<3 else silver,8)
            for u in [Q+.10,P-.11,(Q+P)/2]:
                rod(body,(s*(roof-.072),H-.047,u),(s*(roof-.072),H+.037,u),.028,trim,8)
        if k in ('m3','gtr','supra'):
            # Recessed gills behind the front axle and dark aerodynamic skirts.
            a=A-R-.089
            pts=[(s*(width(u)+.018),y,u) for u,y in
                 [(a,.33),(a-.11,.43),(a-.155,.76),(a-.035,.795)]]
            face(body,pts,ink,[s,0,0])
            pipe(body,pts+[pts[0]],.008,trim,6)
            pipe(body,[(s*(W+.008),base,u) for u in [-A+R+.04,0,A-R-.04]],.039,trim,7)
        # Seats, head restraints and side bolsters.
        for z in ([.016,-.72] if four else [-.09]):
            x=s*.425
            rod(body,(x-.23,base+.19,z),(x+.23,base+.19,z),.17,trim,10)
            pipe(body,[(x,base+.16,z-.24),(x,B-.08,z-.34),(x,B+.16,z-.35)],[.214,.218,.132],tire,10)
        if suv:
            rod(body,(s*(roof-.072),H+.037,Q+.08),(s*(roof-.072),H+.037,P-.098),.022,trim)
    face(body,[(-W+.16,base,-L),(W-.16,base,-L),(W-.16,base,L),(-W+.16,base,L)],ink,[0,1,0])
    for z,top,sign in [(F,P,1),(T,Q,-1)]:
        pts=[side(-1,belt(z),z),side(1,belt(z),z),side(1,H-.045,top),side(-1,H-.045,top)]
        face(windows,pts,glass,[0,1,sign])
        # Join the crowned roof to the straight top seal of the windscreen.
        for a,b in zip(np.linspace(-1,1,13),np.linspace(-1,1,13)[1:]):
            face(body,[(a*roof,H-.046*a*a,top),(b*roof,H-.046*b*b,top),
                       (b*window_x(H-.045),H-.045,top),(a*window_x(H-.045),H-.045,top)],
                 ink if k in ('m3','gtr') else C,[0,0,sign])
        for a,b in zip(pts,pts[1:]+pts[:1]):
            pipe(body,[a,b],.021,ink,7)
        if sign==1:
            for side_sign in [-1,1]:
                x=side_sign*.376
                pipe(body,[(x-.295,belt(z)+.04,z-.01),(x,belt(z)+.057,z-.017),
                           (x+.256,belt(z)+.073,z-.031)],.011,ink,6)
        for j in (0,2):rod(body,pts[j],pts[j+1],.027,ink)
    for a,b in zip(np.linspace(Q,P,10),np.linspace(Q,P,10)[1:]):
        def row(z):
            crown=.021 if suv else .064
            return [(x*roof,H-.046*x*x+crown*sin((z-Q)/(P-Q)*pi)*(1-x*x),z) for x in np.linspace(-1,1,13)]
        ra,rb=row(a),row(b)
        for j in range(len(ra)-1):
            face(body,[ra[j],rb[j],rb[j+1],ra[j+1]],ink if k in ('m3','gtr') else C,[0,1,0])
    rod(body,(-.82,B-.098,F-.055),(.82,B-.098,F-.055),.109,trim,10)
    ring=[(.405+.173*cos(a),B-.044+.173*sin(a),.365-.063*sin(a)) for a in np.linspace(0,tau,25)]
    pipe(body,ring,.017,ink)
    for a in [0,pi,1.5*pi]:rod(body,(.405,B-.044,.365),ring[round(a/tau*24)],.017,trim)
    rod(body,(.405,B-.044,.34),(.405,B-.044,.395),.062,trim,12)

    # Front and rear fascias.
    for sign in [-1,1]:
        z=sign*L
        w=width(z)
        h=belt(z)
        for x0,x1 in zip(np.linspace(-w,w,13),np.linspace(-w,w,13)[1:]):
            def end(x):
                return [(x*.96,base,z),(x,base+.087,z),(x,h-.055,z),(x*.93,h+.043*(1-(x/w)**2),z)]
            a,b=end(x0),end(x1)
            for i,col in enumerate([ink,C,C]):
                face(body,[a[i],a[i+1],b[i+1],b[i]],col,[0,0,sign])
        def badge(x,y,dx,dy,col,d=.014,cut=.2):
            roundpanel(body,(x,y,z+sign*d),(sign*dx,0,0),(0,dy,0),col,cut)
        def disc(x,y,r,col,d=.025):
            rod(body,(x,y,z+sign*(d-.009)),(x,y,z+sign*d),r,col,24)
        # Close the joint between the hood and the curved bumper skin.
        for s in [-1,1]:
            lip=section(z)[5:]
            for a,b in zip(lip,lip[1:]):
                face(body,[a,b,(b[0],h-.04,z),(a[0],h-.04,z)],C,[0,0,sign])
        if sign<0:
            if suv:
                # Span the roof edge and rear glass with a continuous spoiler shell.
                for u,v in zip(np.linspace(-1,1,13),np.linspace(-1,1,13)[1:]):
                    def spoiler(t):
                        outer=H-.015-.046*t*t
                        return [(t*roof,H-.046*t*t,Q+.03),(t*roof,outer,Q-.116),
                                (t*roof,outer-.045,Q-.113),(t*roof,H-.061-.046*t*t,Q+.018)]
                    a,b=spoiler(u),spoiler(v)
                    for idx,normal in enumerate([(0,1,0),(0,0,-1),(0,-1,0)]):
                        face(body,[a[idx],b[idx],b[idx+1],a[idx+1]],C,normal)
                rod(body,(-.235,H-.043,Q-.121),(.235,H-.043,Q-.121),.011,red,8)
            elif k!='gtr':
                pipe(body,[(-.751,h+.027,-L+.026),(0,h+.062,-L+.016),(.751,h+.027,-L+.026)],
                     .029,ink if k=='challenger' else C,8)
            # Projecting bumper, lower valance, tailgate joint and plate recess.
            bumper=base+(.193 if suv else .182)
            for q in [-1,1]:
                profile=[(0,bumper+.077,-L-.035),(q*.49,bumper+.073,-L-.046),
                         (q*w*.93,bumper+.095,-L-.057),(q*w,bumper+.12,-L+.012)]
                pipe(body,profile,.025,tint(C,.86),8)
                for a,b in zip(profile,profile[1:]):
                    face(body,[a,b,(b[0],base+.043,b[2]-.016),(a[0],base+.043,a[2]-.016)],
                         C if suv else trim,[0,0,-1])
                pipe(body,[(q*.51,h-.012,-L-.004),(q*.52,h-.17,-L-.009),
                           (q*.49,bumper+.081,-L-.009)],.005,trim,5)
                badge(q*.707,bumper-.012,.095,.015,red,.084)
                if not suv:
                    for xx in [.17,.28,.383]:
                        rod(body,(q*xx,base+.033,-L-.079),(q*xx,base+.137,-L-.059),.012,ink,5)
            if k=='lc200':
                rod(body,(-.568,h-.192,-L-.039),(.568,h-.192,-L-.039),.018,silver,8)
            badge(0,h-.225,.242,.067,ink)
            badge(0,h-.22,.207,.043,silver,.019)
            for s in [-1,1]:
                if k=='gtr':
                    for x,r in [(.633,.124),(.382,.09)]:
                        disc(s*x,h-.142,r,ink)
                        disc(s*x,h-.142,r*.81,red,.038)
                        disc(s*x,h-.142,r*.48,0x5d111f,.046)
                elif k=='challenger':
                    badge(s*.47,h-.124,.384,.087,ink)
                    badge(s*.47,h-.124,.339,.057,red,.034)
                    badge(s*.47,h-.124,.292,.024,0x4b1320,.048)
                elif k=='supra':
                    pipe(body,[(s*.337,h-.11,-L-.034),(s*.579,h-.104,-L-.038),
                               (s*.758,h-.049,-L-.05)],.025,red,9)
                elif k=='lc200':
                    badge(s*.621,h-.094,.26,.098,0x631123)
                    badge(s*.621,h-.074,.241,.032,red,.028)
                    badge(s*.668,h-.141,.174,.015,silver,.031)
                elif k=='g63':
                    badge(s*.716,base+.14,.158,.047,red,.092)
                else:
                    badge(s*.54,h-.105,.266,.073,ink)
                    badge(s*.54,h-.105,.243,.044,red,.022)
                    badge(s*.55,h-.099,.211,.011,0xff8988,.026)
                if not suv:
                    for dx in [0,.108]:
                        disc(s*(.56+dx),base+.094,.052,chrome,.098)
                        disc(s*(.56+dx),base+.094,.04,ink,.108)
            if k=='g63':
                rod(body,(0,1.18,-L),(0,1.18,-L-.238),.397,tire,36)
                rod(body,(0,1.18,-L-.24),(0,1.18,-L-.27),.34,C,36)
                disc(0,1.18,.159,silver,.285)
                disc(0,1.18,.146,ink,.294)
                for a in range(3):
                    t=tau*a/3
                    rod(body,(0,1.18,-L-.3),(.145*sin(t),1.18+.145*cos(t),-L-.3),.012,chrome)
            if k=='gtr':
                y=h+(.208 if k=='gtr' else .097)
                for s in [-1,1]:
                    rod(body,(s*.51,h,-L+.139),(s*.51,y,-L+.123),.024,trim)
                pipe(body,[(-.85,y+.022,-L+.092),(0,y,-L+.116),(.85,y+.022,-L+.092)],.037,ink)
            continue
        fascia(body,k,L,C,base,h)
        if k=='lc200':
            continue
        if k!='supra':
            badge(0,base+.156,w*.91,.101,ink)
        if k=='challenger':
            for j in range(4):
                badge(0,base+.086+.045*j,.708,.006,0x414953,.035)
            for q in [-1,1]:
                disc(q*.756,base+.164,.052,silver,.05)
                disc(q*.756,base+.164,.043,ink,.059)
        if k=='m3':
            for s in [-1,1]:
                badge(.164*s,.548,.161,.253,trim,.022,.32)
                badge(.164*s,.548,.144,.233,ink,.026,.33)
                for j in range(7):badge(.164*s,.349+j*.064,.126,.007,0x515863,.03)
                badge(.649*s,.42,.132,.125,ink,.021,.45)
        elif k=='challenger':
            badge(0,h-.167,.834,.137,ink)
            for s in [-1,1]:
                for x in [.496,.721]:
                    disc(x*s,h-.166,.105,trim)
                    disc(x*s,h-.166,.091,led,.033)
                    disc(x*s,h-.166,.069,ink,.043)
                roundpanel(body,(s*.32,h+.122,L-.546),(.155,0,0),(0,.041,0),ink)
            for j in range(3):badge(0,h-.202+.039*j,.349,.008,trim,.023)
        elif k=='g63':
            badge(0,.896,.578,.249,ink)
            for j in range(-7,8):badge(.071*j,.896,.009,.214,silver,.022)
            disc(0,.896,.166,chrome,.032)
            disc(0,.896,.153,ink,.039)
            for a in range(3):
                t=tau*a/3
                rod(body,(0,.896,L+.048),(.145*sin(t),.896+.145*cos(t),L+.048),.012,chrome)
            for s in [-1,1]:
                disc(s*.749,.942,.148,ink)
                disc(s*.749,.942,.126,led,.04)
                disc(s*.749,.942,.102,glass,.052)
                disc(s*.749,.942,.049,silver,.061)
                rod(body,(s*.763,1.18,L-.209),(s*.763,1.244,L-.209),.074,orange,12)
        elif k=='supra':
            for s in [-1,1]:
                face(body,[(s*x,y,L+.021) for x,y in [(.38,.28),(.78,.27),(.71,.544),(.59,.494)]],ink,[0,0,1])
            badge(0,.347,.315,.145,ink,.021,.39)
        else:
            badge(0,.586,.443,.31,trim,.014,.44)
            badge(0,.58,.416,.285,ink,.02,.42)
            badge(0,.63,.055,.037,red,.031)
        if k=='g63':
            # Stacked bumper shells and recessed intakes.
            for x,dx in [(0,.48),(-.697,.19),(.697,.19)]:
                badge(x,base+.19,dx,.106,tint(C,.68),.052,.31)
                badge(x,base+.204,dx*.89,.078,ink,.064,.31)
                for j in range(3):
                    badge(x,base+.152+j*.041,dx*.85,.009,trim,.073,.44)
            for q in [-1,1]:
                pipe(body,[(q*.41,h+.037,L-.02),(q*.51,belt(A)+.088,A),
                           (q*.49,belt(F)+.033,F)],.019,tint(C,.82),8)
        if k not in ('challenger','g63'):
            for s in [-1,1]:
                x=.686 if suv else .599
                y=h-.102
                dx=.179 if suv else .20
                if k in ('m3','supra','gtr'):
                    # Headlight masks follow each car's outer fender line.
                    lower={'m3':-.055,'supra':-.071,'gtr':-.059}[k]
                    rise={'m3':.064,'supra':.087,'gtr':.047}[k]
                    poly=[(s*(x+a),y+b,L+.027) for a,b in [(-dx,.013),(.14,rise),(.205,rise*.9),
                                                              (.156,lower*.7),(-.114,lower),(-dx,lower*.37)]]
                    face(body,poly,ink,[0,0,1])
                    pipe(body,[(s*(x-dx+.025),y+lower*.34,L+.039),(s*(x+.045),y+lower*.75,L+.039),
                               (s*(x+.165),y+rise*.67,L+.039)],.012,led,7)
                    for offset in [-.055,.06]:
                        badge(s*(x+offset),y+.008,.028,.019,0x9bb5ce,.035)
                else:
                    badge(s*x,y,dx,.076,ink,.029,.31)
                    for j in [-1,1]:
                        badge(s*x+j*.071,y,.057,.038,0x9fb9cd,.039)
                    badge(s*x,y+.052,dx*.85,.012,led,.046)
                pipe(body,[(s*.34,belt(F)+.04,F),(s*.445,belt(A)+.038,A),
                           (s*.408,h+.035,L-.03)],.01,tint(C,.76),6)
        rod(body,(-w,base,L+.009),(w,base,L+.009),.025,trim)
    parts=[body,windows,left,right]+([rearL,rearR] if four else [])
    return [contour(part,k,L,W,H,B) for part in parts]+[wheel(R,k)]

def export(name):
    parts=build(name)
    path=root/f'src/main/resources/assets/recoin/models/{name}.mesh.gz'
    path.write_bytes(gzip.compress(b'CAR1'+b''.join(map(bake,parts)),mtime=0))
    return parts

def view(points,colors,angle,pitch,w,h):
 a,b=np.radians([angle,pitch])
 right=np.array([-np.sin(a),0,np.cos(a)])
 eye=np.array([np.cos(a)*np.cos(b),np.sin(b),np.sin(a)*np.cos(b)])
 down=np.cross(eye,right)
 t=np.array(points)@np.array([right,down,eye]).T
 low=t.min((0,1));high=t.max((0,1))
 t=(t-(high+low)/2)*min((w-60)/(high[0]-low[0]),(h-50)/(high[1]-low[1]))+[w/2,h/2,0]
 img=np.full((h,w,3),[227,232,238],dtype='uint8')
 depth=np.full((h,w),-1e6)
 for ((x,y,z),(u,v,q),(r,s,m)),color in zip(t,colors):
  l,o=int(min(x,u,r)),int(min(y,v,s));rr,bb=int(max(x,u,r))+1,int(max(y,v,s))+1
  u-=x;v-=y;r-=x;s-=y
  det=u*s-r*v
  if abs(det)<.001:continue
  Y,X=np.ogrid[o:bb,l:rr]
  A=((X-x)*s-(Y-y)*r)/det;B=((Y-y)*u-(X-x)*v)/det
  Z=z+A*(q-z)+B*(m-z)
  D=depth[o:bb,l:rr]
  good=(A>=0)&(B>=0)&(A+B<=1)&(Z>D)
  D[good]=Z[good]
  img[o:bb,l:rr][good]=color
 return Image.fromarray(np.dstack((img, (depth > -1e6).astype(np.uint8)*255))).resize((w//2,h//2),Image.Resampling.LANCZOS)


def thumbnail(k,parts):
    L,A,W,R,*_=cars[k]
    triangles=[tri for part in parts[:-1] for tri in part]
    for s in [-1,1]:
        for z in [-A,A]:
            for a,b,c,col in parts[-1]:
                v=np.array([a,b,c])*[s,1,s]+[s*(W-.108),R,z]
                triangles.append((*v,col))
    pts=np.array([row[:3] for row in triangles])
    n=np.cross(pts[:,1]-pts[:,0],pts[:,2]-pts[:,0])
    n/=np.linalg.norm(n,axis=1)[:,None]
    light=.56+.5*np.maximum(n@[.43,.83,.36],0)+.16*np.abs(n[:,1])
    rgb=np.array([[c>>16,(c>>8)&255,c&255] for *_,c in triangles])
    colors=np.clip(rgb*light[:,None],0,255).astype(np.uint8)
    return view(pts,colors,48,14,880,560)

if __name__=='__main__':
    import runpy
    runpy.run_path(str(Path(__file__).with_name('import_cars.py')),run_name='__main__')
