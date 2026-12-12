"""Build the Recoin 125 mesh. Coordinates are lateral, up, forward. Python 3 + NumPy."""
import gzip, struct
from math import sin, cos, pi
from pathlib import Path
import numpy as np

root = Path(__file__).resolve().parents[1]
parts = [[] for _ in range(5)]
body, fork, rear, front, stand = parts
black, rubber, charcoal, graphite = 0x11161d, 0x222328, 0x363942, 0x454952
steel, alloy, chrome, white = 0x87909c, 0xc2c7cd, 0xe4eaf0, 0xf9fbff
blue, ice, teal, gold, copper = 0x00cce7, 0x86faff, 0x007aa6, 0xffad13, 0xb5805a
tau = 2*pi
V = np.asarray

def unit(a):
    return a/np.linalg.norm(a)

def triangle(part, a,b,c,color):
    part.append((a,b,c,color))

def quad(part,a,b,c,d,color):
    triangle(part,a,b,c,color)
    triangle(part,a,c,d,color)

def connect(part, rings, color, caps=False):
    for j,(a,b) in enumerate(zip(rings,rings[1:])):
        for i in range(len(a)):
            quad(part,a[i-1],a[i],b[i],b[i-1],color(j,i) if callable(color) else color)
    if caps:
        for row in (rings[0][::-1], rings[-1]):
            for i in range(2,len(row)):
                triangle(part,row[0],row[i-1],row[i],caps if caps is not True else color)

def pipe(p, points, r, color, n=8, caps=True):
    pts=V(points,dtype=float)
    axis=unit(pts[1]-pts[0])
    u=np.eye(3)[np.argmin(abs(axis))]
    rings=[]
    for i,pt in enumerate(pts):
        axis=unit(pts[min(i+1,len(pts)-1)]-pts[max(i-1,0)])
        w=unit(np.cross(axis,u))
        u=np.cross(w,axis)
        radius=r[i] if isinstance(r,list) else r
        rings.append([pt+radius*(u*cos(t*tau/n)+w*sin(t*tau/n)) for t in range(n)])
    connect(p,rings,color,caps)

def rod(p,a,b,r,c,n=8):
    pipe(p,[a,b],r,c,n)

def revolve(p,profile,color,n=48):
    rings=[[(x,r*cos(t*tau/n),r*sin(t*tau/n)) for t in range(n)] for x,r in profile]
    connect(p,rings,color)

def radial(x,r,a):
    return (x,r*cos(a),r*sin(a))

def wheel(p,R,w,rim):
    # Cross-section of the tyre, bead, anodised rim and polished shoulders.
    profile=[(-w*.66,rim),(-w*.96,rim+.028),(-w,R-.053),(-w*.82,R-.031),
             (-w*.43,R-.019),(0,R-.016),(w*.43,R-.019),(w*.82,R-.031),
             (w,R-.053),(w*.96,rim+.028),(w*.66,rim)]
    revolve(p,profile,lambda j,i:[black,rubber,0x28292d,0x1b1d20,black,black,0x1b1d20,0x28292d,rubber,black][j])
    lip=w*.73
    revolve(p,[(-lip,rim+.006),(-lip,rim-.006),(-lip*.7,rim-.017),(lip*.7,rim-.017),
               (lip,rim-.006),(lip,rim+.006)],lambda j,i:[steel,graphite,black,graphite,steel][j])
    for s in [-1,1]:
        revolve(p,[(s*w*.99,rim+.032),(s*w*1.003,rim+.035)],charcoal)
        for j in range(16):
            a=(j+.25*s)*tau/16
            b=a+(.43 if j%2 else -.43)
            pipe(p,[radial(s*.038,.042,a),radial(s*.019,rim-.015,b)],.0026,chrome,4,False)
        rod(p,(s*.03,0,0),(s*.044,0,0),.052,graphite,16)
    rod(p,(-.095,0,0),(.095,0,0),.031,alloy,16)
    for j in range(32):
        for k in [-1,0,1]:
            a=tau*(j+.46*abs(k))/32
            center=k*w*.75
            width=w*(.37 if k==0 else .245)
            rows=[]
            for h,scale in [(-.024,1),(.001,.79)]:
                rows.append([radial(center+x*width*scale,R+h-.026*abs(k)-k*x*.012,
                             a+(z*.06+x*.014*(-1)**j)*scale) for x,z in [(-1,-1),(1,-1),(1,1),(-1,1)]])
            connect(p,[row[::-1] for row in rows],0x2d2e32)
            quad(p,*rows[1][::-1],0x393a3c)
    # Wave brake rotor with open web and ventilation holes.
    x=.077
    for j in range(48):
        a,b=tau*j/48,tau*(j+1)/48
        ra,rb=[.132+.004*cos(t*12) for t in (a,b)]
        for lo,hi in [(.099,.109),(.117,None)]+([(.109,.117)] if j%2 else []):
            quad(p,radial(x,lo,a),radial(x,hi or ra,a),radial(x,hi or rb,b),radial(x,lo,b),alloy)
        if j%8==0:
            quad(p,radial(x,.026,a),radial(x,.102,a+.26),radial(x,.102,a+.49),radial(x,.026,a+.47),steel)
            rod(p,radial(x,.044,a+.26),radial(x+.009,.044,a+.26),.007,chrome,6)

wheel(rear,.34,.076,.219)
wheel(front,.36,.059,.248)
for j in range(36):
    a,b=tau*j/36,tau*(j+1)/36
    x=-.116
    quad(rear,radial(x,.093,a),radial(x,.093,b),radial(x,.123,b),radial(x,.123,a),copper)
    if j%6==0:
        quad(rear,radial(x,.029,a),radial(x,.03,a+.55),radial(x,.1,a+.36),radial(x,.1,a+.06),steel)
        rod(rear,radial(x,.065,a+.22),radial(x-.013,.065,a+.22),.009,chrome,6)

def shell(p,sections,colors):
    # Rounded transverse sections (forward, top, bottom, half-width).
    rings=[]
    for z,t,b,w in sections:
        rings.append([(x*w,b+(t-b)*y,z) for x,y in
            [(-1,.45),(-.92,.78),(-.66,.96),(0,1),(.66,.96),(.92,.78),(1,.45),(.78,.07),(0,0),(-.78,.07)]])
    connect(p,rings[::-1],lambda j,i: colors[0 if 2<=i<=5 else 1 if i in (1,6) else 2],colors[2])

shell(body,[(-.99,1.064,1.049,.046),(-.92,1.065,1.03,.112),(-.7,1.045,.972,.137),
            (-.49,1.009,.914,.149),(-.31,.974,.871,.138)],(white,blue,black))
shell(body,[(-.76,1.045,1.017,.101),(-.64,1.046,.956,.124),(-.41,1.023,.886,.137),
            (-.20,1.004,.833,.138),(-.065,1.009,.845,.125),(.08,1.046,.929,.11),
            (.15,1.064,1.012,.097)],(charcoal,rubber,black))
shell(body,[(-.12,.971,.758,.094),(.07,1.04,.719,.147),(.17,1.073,.749,.15),
            (.29,1.026,.836,.11),(.375,.988,.887,.065)],(black,graphite,black))
for j in range(8):
    z=-.6+j*.064
    h=1.005+abs(z+.18)*.09
    pipe(body,[(-.108,h-.012,z),(0,h+.004,z),(.108,h-.012,z)],.004,0x474952,5)
rod(body,(0,1.055,.196),(0,1.09,.196),.047,black,16)
rod(body,(0,1.09,.196),(0,1.096,.196),.031,steel,16)
pipe(body,[(0,1.095,.196),(0,1.138,.193),(0,1.147,.244),(0,1.11,.355)],.005,black)

def side_panel(s,outline,center,colors):
    points=[(s*x,y,z) for z,y,x in outline]
    z,y,x=center
    for i,b in enumerate(points):
        triangle(body,points[i-1] if s>0 else b,b if s>0 else points[i-1],(s*x,y,z),colors[i])
        a=points[i-1]
        quad(body,a,b,(b[0]*.64,b[1]-.008,b[2]),(a[0]*.64,a[1]-.008,a[2]),graphite)

for s in [-1,1]:
    side_panel(s,[(-.776,1.022,.111),(-.543,1.002,.143),(-.141,.84,.154),
                  (-.347,.705,.173),(-.525,.759,.17),(-.675,.943,.14)],
               (-.447,.901,.175),[ice,blue,white,white,0xe1e6f1,white])
    side_panel(s,[(-.144,.842,.15),(.099,1.045,.142),(.208,1.043,.156),(.411,.96,.169),
                  (.48,.859,.182),(.32,.685,.161),(.253,.792,.174),(.088,.872,.186)],
               (.224,.918,.19),[blue,ice,white,blue,teal,blue,black,graphite])
    # Inlaid graphics on the angular radiator shrouds.
    def graphic(c,*points):
        pts=[(s*x,y,z) for z,y,x in points]
        for j in range(2,len(pts)):
            a,b,d=map(V,(pts[0],pts[j-1],pts[j]))
            if np.cross(b-a,d-a)[0]*s < 0: b,d=d,b
            triangle(body,a,b,d,c)
    graphic(black,(-.061,.887,.179),(.132,1.016,.183),(.414,.938,.191),(.443,.889,.198),(.217,.894,.218))
    graphic(white,(.012,.904,.208),(.156,.987,.196),(.35,.94,.212),(.206,.945,.221))
    graphic(blue,(.028,.889,.199),(.19,.93,.224),(.297,.901,.215))
    graphic(ice,(.244,.976,.199),(.412,.932,.198),(.332,.927,.211))
    graphic(black,(-.665,.983,.148),(-.524,.956,.168),(-.208,.843,.173),(-.459,.914,.193))
    for i in range(3):
        z=-.512+i*.057
        graphic(graphite,(z,.895,.18),(z+.034,.885,.18),(z+.001,.792,.18),(z-.029,.797,.18))
    for z,y,x in [(-.315,.822,.181),(.104,.942,.195),(.347,.864,.205)]:
        rod(body,(s*(x-.012),y,z),(s*x,y,z),.009,steel,6)
    x=s*.099
    pipe(body,[(x,.34,-.7),(x,.371,-.533),(x,.465,-.309),(x,.505,-.18)],
         [.03,.036,.049,.043],graphite,8)
    rod(body,(x,.5,-.185),(s*.07,.946,.345),.031,steel)
    pipe(body,[(x,.5,-.18),(x,.717,-.32),(x,.95,-.626)],.019,black)
    pipe(body,[(x,.492,-.181),(x,.365,-.09),(x,.364,.185),(x,.397,.292),(x,.584,.35),(x,.915,.33)],.019,alloy)
    rod(body,(x,.716,-.32),(x,.887,.272),.032,graphite)
    rod(body,(x,.425,-.15),(s*.264,.425,-.15),.016,steel)
    pipe(body,[(s*.156,.431,-.189),(s*.259,.431,-.189),(s*.27,.431,-.115),(s*.156,.431,-.115)],.009,alloy,6)
    for k in range(5):
        rod(body,(s*(.17+k*.02),.431,-.185),(s*(.17+k*.02),.431,-.118),.006,graphite,5)
    for y,z in [(.34,-.7),(.36,.73)]:
        p=body if z<0 else fork
        rod(p,(s*.083,y,z),(s*.144,y,z),.019,alloy,6)
        rod(p,(s*.144,y,z),(s*.15,y,z),.012,graphite,6)

# Rear shock, drivetrain and side stand.
rod(body,(-.103,.463,-.36),(.103,.463,-.36),.025,steel)
rod(body,(0,.462,-.359),(0,.861,-.26),.033,chrome)
pipe(body,[(.055*cos(a),.49+.334*a/(tau*8)+.023*sin(a),-.353+.079*a/(tau*8)-.05*sin(a))
           for a in np.linspace(0,tau*8,97)],.011,gold,6)
for y,z in [(.46,-.366),(.826,-.277)]:
    rod(body,(0,y,z),(0,y+.039,z+.018),.064,graphite,12)
for a,b in [((-.13,.46,-.718),(-.13,.561,-.144)),((-.13,.22,-.687),(-.13,.426,-.12))]:
    rod(body,a,b,.01,black,6)
    for k in range(21):
        pt=V(a)+(V(b)-a)*k/21
        rod(body,pt,pt+[-.009,0,0],.008,copper,6)
rod(stand,(-.115,.446,-.218),(-.347,.073,-.393),.014,steel)
rod(stand,(-.347,.073,-.393),(-.349,.073,-.439),.024,graphite)

# Horizontal cylinder engine with finned barrel and concentric cast covers.
rod(body,(-.134,.535,-.032),(.134,.535,-.032),.148,steel,24)
rod(body,(-.115,.528,.104),(.115,.528,.104),.116,alloy,20)
for s in [-1,1]:
    for a,b,r,c in [(.116,.15,.13,alloy),(.15,.157,.104,steel),(.157,.164,.094,graphite),(.164,.168,.078,0x606571)]:
        rod(body,(s*a,.535,-.032),(s*b,.535,-.032),r,c,24)
    for i in range(8):
        a=i*tau/8
        y,z=.535+.114*cos(a),-.032+.114*sin(a)
        rod(body,(s*.149,y,z),(s*.159,y,z),.01,chrome,6)
    rod(body,(s*.114,.541,.105),(s*.127,.541,.105),.065,steel,16)
rod(body,(0,.55,.082),(0,.617,.299),.089,graphite,12)
for i in range(9):
    a=V([0,.565+i*.007,.14+i*.019])
    rod(body,a,a+[0,.002,.008],.113 if i<7 else .105,alloy,12)
rod(body,(0,.62,.298),(0,.628,.326),.087,steel,12)
pipe(body,[(0,.685,.249),(0,.776,.22),(0,.79,.118),(0,.764,.009)],.039,steel)
rod(body,(0,.758,.075),(0,.742,-.122),.058,black,14)
pipe(body,[(.073,.565,.28),(.137,.526,.321),(.174,.451,.321),(.183,.403,.27),
           (.189,.39,.13),(.19,.411,.02),(.188,.518,-.13),(.177,.687,-.28),(.127,.789,-.44)],
     .024,copper,10)
def muffler(t):
    return (.127,.764+.196*t,-.384-.43*t)
pipe(body,[muffler(t) for t in [0,.15,.23,.89,.97,1]],[.026,.045,.073,.071,.055,.035],alloy,16)
for t in [.26,.79,.95]:
    rod(body,muffler(t),muffler(t+.042),.075 if t<.9 else .06,graphite,16)
rod(body,muffler(.999),muffler(1.056),.036,steel,16)
rod(body,muffler(1.056),muffler(1.06),.026,black,16)

# Fork, arched mudguard, number plate, brake hoses, grips and levers.
shell(fork,[(.362,.812,.753,.067),(.427,.866,.808,.102),(.541,.875,.832,.115),
            (.69,.866,.824,.12),(.848,.842,.807,.116),(.995,.795,.76,.103),
            (1.087,.737,.721,.065),(1.108,.724,.714,.029)],(white,0xd6dde4,graphite))
for s in [-1,1]:
    x=.105*s
    def leg(y):return (x,y,.73-(y-.36)*.485)
    for a,b,r,c in [(.334,.459,.033,graphite),(.459,.733,.022,chrome),(.701,.736,.037,black),
                    (.735,1.099,.032,alloy),(.762,.784,.034,steel),(1.094,1.11,.034,black)]:
        rod(fork,leg(a),leg(b),r,c,14)
    pipe(fork,[(x,.383,.739),(x,.461,.714),(x,.648,.621)], [.032,.039,.028],black,10)
    pipe(fork,[(x,.405,.772),(x,.471,.748),(x,.616,.671)],.009,blue,6)
    pipe(fork,[(0,1.136,.376),(s*.12,1.136,.376),(s*.175,1.156,.37),
               (s*.251,1.199,.349),(s*.31,1.2,.32),(s*.434,1.2,.313)],.016,graphite,10)
    rod(fork,(s*.304,1.2,.321),(s*.443,1.2,.313),.025,rubber,12)
    for i in range(10):
        a=.31+i*.013
        rod(fork,(s*a,1.2,.321-(a-.304)*.06),(s*(a+.004),1.2,.321-(a-.304)*.06),.0265,charcoal,10)
    rod(fork,(s*.303,1.2,.32),(s*.31,1.2,.32),.036,black,14)
    rod(fork,(s*.27,1.195,.335),(s*.303,1.199,.32),.029,steel)
    pipe(fork,[(s*.275,1.197,.343),(s*.285,1.19,.393),(s*.323,1.188,.405),
               (s*.418,1.178,.391),(s*.429,1.178,.382)],.008,chrome)
    pipe(fork,[(s*.27,1.197,.355),(s*.216,1.236,.4),(s*.118,1.242,.44),
               (s*.068,1.203,.439),(s*.057,1.114,.433),(s*.058,.956,.449)],.005,black,6)
    rod(fork,(s*.064,1.08,.376),(s*.064,1.14,.376),.022,steel)
    for y in (.975,1.071):
        rod(fork,(0,y,leg(y)[2]),leg(y),.026,graphite)
        rod(fork,leg(y-.017),leg(y+.017),.04,black,12)
rod(fork,(-.134,1.16,.386),(.134,1.16,.386),.032,black,16)
rod(fork,(-.134,1.162,.356),(.134,1.162,.356),.006,blue)
pipe(fork,[(.27,1.19,.38),(.17,1.141,.452),(.131,.9,.494),(.144,.68,.557),(.134,.441,.641)],.006,black)
for p,y,z in [(fork,.36,.73),(body,.34,-.70)]:
    pipe(p,[(.084,y+.012,z-.119),(.084,y+.064,z-.098),(.084,y+.098,z-.058)],.032,0x907e64)
    rod(p,(.111,y+.06,z-.098),(.121,y+.06,z-.098),.011,alloy,6)

def plate(x,y,off=0):
    return (x,y,.513-(y-.976)*.33+off)
outline=[(-.14,1.11),(-.124,1.138),(.124,1.138),(.14,1.11),(.123,.937),(.076,.873),(-.076,.873),(-.123,.937)]
for i,pt in enumerate(outline):
    a,b=outline[i-1],pt
    triangle(fork,plate(*b),plate(*a),plate(0,1.015),white)
    quad(fork,plate(*a),plate(*b),plate(*b,-.023),plate(*a,-.023),graphite)
    triangle(fork,plate(*b,-.023),plate(*a,-.023),plate(0,1.015,-.023),black)
for s in [-1,1]:
    def badge(c,*points):
        quad(fork,*[plate(s*x,y,.002) for x,y in points[::s]],c)
    badge(blue,(.078,.883),(.118,.942),(.135,1.097),(.098,.959))
    x=.052*s
    quad(fork,plate(x-.03,.944,.003),plate(x+.011,.944,.003),plate(x+.032,1.081,.003),plate(x-.009,1.081,.003),black)
    triangle(fork,plate(x-.009,1.081,.003),plate(x-.043,1.047,.003),plate(x-.008,1.047,.003),black)

# Preserve albedo. Minecraft applies directional shading and the world lightmap at draw time.
def bake(part):
    triangles=V([row[:3] for row in part])
    normal=np.cross(triangles[:,1]-triangles[:,0],triangles[:,2]-triangles[:,0])
    normal/=np.linalg.norm(normal,axis=1)[:,None]
    assert np.isfinite(normal).all()
    rgb=np.array([[c>>16,(c>>8)&255,c&255] for *_,c in part],dtype='uint8')
    vertices={}
    indexes=[]
    for tri,color in zip(np.rint(triangles*10000).astype(int),rgb):
        for x,y,z in tri:
            key=struct.pack('>hhhBBB',x,y,z,*color)
            indexes.append(vertices.setdefault(key,len(vertices)))
    print(len(vertices),'vertices',len(part),'triangles')
    return struct.pack('>II',len(vertices),len(indexes))+b''.join(vertices)+np.asarray(indexes,dtype='>u2').tobytes()

def variant(model):
    if model == 'pitbike':
        return parts
    # Maintain axle, steering and rider anchors across different body contours.
    paint, highlight, shade, tail, nose, width = {
        'crf110': (0xf32734,0xff6049,0xac0c23,.094,.045,1.04),
        'klx110': (0x73d619,0xb7f338,0x347118,.05,-.036,.95),
        'ttr110': (0x2344df,0x5276ff,0x151f87,.118,-.062,1.09)
    }[model]
    result=[[],[],rear,front,stand]
    chassis, steering=result[:2]
    def contour(pt, is_fork):
        x,y,z=pt
        if is_fork:
            if z>.53 and .71<y<.88:
                t=max(0,(z-.55)/.56)
                z+=t*nose
                y+=t*t*{'crf110':.036,'klx110':.057,'ttr110':-.014}[model]
                x*=1+(width-1)*t
        elif y>.68:
            factor=min(1,(y-.68)/.18)
            x*=1+(width-1)*factor
            z+=tail*max(0,-z-.34)*factor
            y+=factor*(max(0,-z-.4)*{'crf110':.046,'klx110':.024,'ttr110':-.05}[model]
                       +max(0,z)*{'crf110':-.06,'klx110':.04,'ttr110':-.09}[model])
        return (x,y,z)
    for original,dest in [(body,chassis),(fork,steering)]:
        for a,b,c,color in original:
            x,y,z=np.mean([a,b,c],axis=0)
            tint={blue:paint,ice:highlight,teal:shade}.get(color,color)
            if original is body:
                if z<-.67 and y>1 or (z>0 and y>.87 and color==white): tint=paint
                if color==gold: tint=0xe83027 if model!='ttr110' else 0xf5d429
                if color==charcoal and y>.97 and model=='ttr110': tint=shade
                if color==copper and x>.12: tint=steel
            elif z>.54 and .71<y<.88 and color in (white,0xd6dde4): tint=paint
            dest.append((*[contour(v,original is fork) for v in (a,b,c)],tint))
    for s in [-1,1]:
        if model=='crf110':
            pipe(chassis,[(s*.127,.484,-.17),(s*.147,.627,-.08),(s*.141,.813,.191),(s*.088,.94,.337)],
                 [.021,.032,.035,.021],paint,10)
            pipe(steering,[(s*.107,.394,.749),(s*.107,.51,.701),(s*.107,.63,.648)], [.033,.045,.034],paint)
        elif model=='klx110':
            pipe(steering,[(s*.284,1.19,.375),(s*.324,1.208,.447),(s*.404,1.211,.454),(s*.455,1.2,.389),(s*.444,1.2,.316)],
                 [.01,.033,.036,.019,.009],paint,8)
            for j in range(3):
                z=.263+j*.035
                pipe(chassis,[(s*.184,.834,z),(s*.183,.869,z+.048)],.009,black,6)
        else:
            for j in range(11):
                y=.488+.019*j
                rod(steering,(s*.105,y,.73-(y-.36)*.485),(s*.105,y+.014,.723-(y-.36)*.485),.036,graphite,10)
            pipe(chassis,[(s*.118,.37,-.109),(s*.133,.342,.112),(s*.124,.38,.26),(s*.121,.456,.319)],.022,steel)
    return result

if __name__=='__main__':
    for name in ['pitbike','crf110','klx110','ttr110']:
        asset=root/f'src/main/resources/assets/recoin/models/{name}.mesh.gz'
        asset.parent.mkdir(exist_ok=True,parents=True)
        asset.write_bytes(gzip.compress(b'PIT1'+b''.join(map(bake,variant(name))),mtime=0))
