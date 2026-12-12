"""Detail pass for the F80 and R35 source meshes."""
from pathlib import Path
import subprocess
import struct
import numpy as np
from build_pitbike import rod, pipe, radial

def reduce_parts(parts):
    stream = bytearray()
    positions = []
    for vertices,faces,target in parts:
        v,ids=np.unique(np.round(vertices,5),axis=0,return_inverse=True)
        indices=ids.reshape(-1)[faces]
        positions.append(v)
        stream.extend(struct.pack('<III',v.size,indices.size,min(target*3,indices.size)))
        stream.extend(v.astype('<f4').tobytes())
        stream.extend(indices.astype('<u4').tobytes())
    output=subprocess.run(['node',str(Path(__file__).with_name('car_lod.cjs'))],
                          input=stream,stdout=subprocess.PIPE,check=True).stdout
    offset=0
    for vertices in positions:
        length,=struct.unpack_from('<I',output,offset)
        indices=np.frombuffer(output,dtype='<u4',count=length,offset=offset+4)
        offset+=4+length*4
        yield vertices[indices.reshape(-1,3)]

def sport_rim(scene,key,radius):
    bmw=key=='m3'
    palette={70:0x9eaabd} if bmw else {12:0x17191e,13:0x727982,15:0x929aa6}
    meshes=[]
    for index,node in enumerate(scene.graph.nodes_geometry):
        if index not in palette:continue
        matrix,name=scene.graph[node]
        mesh=scene.geometry[name]
        vertices=mesh.vertices@matrix[:3,:3].T+matrix[:3,3]
        if bmw:vertices=vertices[:,[2,1,0]]
        meshes.append((vertices,mesh.faces,4700 if index in (15,70) else 1800))
    v=meshes[0][0]
    origin=(v.max(0)+v.min(0))/2
    size=2*radius*(.79 if bmw else 1)/np.ptp(v[:,1])
    result=[]
    if bmw:
        from build_cars import wheel
        result=[t for t in wheel(radius,key) if min(np.linalg.norm(pt[1:]) for pt in t[:3])>radius*.72]
    for i,(tris,color) in enumerate(zip(reduce_parts(meshes),palette.values())):
        tris=(tris-origin)*size
        if bmw:tris[:,:,0]+=.095
        elif i==15:tris[:,:,0]=tris[:,:,0]*.55+.073
        result.extend((*triangle,color) for triangle in tris)
    rod(result,(-.095,0,0),(-.057,0,0),radius*.76,0x12141b,36)
    rod(result,(-.055,0,0),(.018,0,0),radius*.605,0x424851,48)
    for j in range(24):
        for r in [.48,.55]:
            a=(j+r*3)*np.pi/12
            rod(result,radial(.018,radius*r,a),radial(.020,radius*r,a),.006,0x20242a,5)
    rod(result,(.064,0,0),(.127,0,0),.045,0x242a32,24)
    for j in range(5):
        angle=j*2*np.pi/5
        rod(result,radial(.08,.052,angle),radial(.125,.052,angle),.009,0xb9c1cc,6)
    return result

def detail(body,key,axle,width,radius):
    # Brake callipers stay on the axle while the rotors turn with the wheel.
    for side in [-1,1]:
        for z in [-axle,axle]:
            x=side*(width-.075)
            pipe(body,[(x,radius+y,z-.156+.68*y*y) for y in [-.083,-.04,0,.04,.083]],
                 [.023,.032,.034,.032,.023],0xc72b26,10)

    for s in [-1,1]:
        if key=='m3':
            # Paired vertical bars inside each grille, following the nose curvature.
            for x in np.linspace(.055,.327,8):
                edge=abs(x-.19)/.145
                for offset in [-.005,.005]:
                    z=2.173-.48*x*x
                    rod(body,(s*(x+offset),.526+.026*edge,z+.009),
                        (s*(x+offset),.662-.048*edge**3,z),.004,0x4e5761,6)
            for y in [.248,.284,.32]:
                pipe(body,[(s*x,y,2.147-.27*x*x) for x in [.02,.13,.24,.34]],.006,0x1b202a,6)
            # Two angular white running lights under the projector lenses.
            for cx in [.494,.676]:
                line=[]
                for dx,dy in [(-.068,.05),(-.047,.005),(.035,0),(.064,.051)]:
                    x=cx+dx
                    line.append((s*x,.539+dy+.19*(x-.49),2.217-.53*x*x))
                pipe(body,line,.008,0xf1fbff,8)
            pipe(body,[(s*.468,.186,2.194),(s*.666,.184,2.133),(s*.811,.194,2.03),
                       (s*.896,.216,1.883)],.014,0x1e242e,8)
        else:
            # Bent LED strips and projector bezels sit inside the original lens openings.
            edge=[(.542,.663,2.183),(.551,.716,2.11),(.58,.77,2.018),(.615,.816,1.92),
                  (.651,.854,1.81),(.694,.879,1.69),(.754,.895,1.56)]
            pipe(body,[(s*x,y,z) for x,y,z in edge],.009,0xe9faff,8)
            for x,y,z in [(.635,.709,2.059),(.677,.784,1.912)]:
                for r,c,d in [(.048,0x778699,0),(.04,0x131c27,.005),(.025,0xcfeaff,.011)]:
                    rod(body,(s*x,y+d,z+d),(s*x,y+d+.006,z+d+.006),r,c,20)
            line=[(.386,.731,2.194),(.424,.662,2.253),(.457,.591,2.29),(.51,.329,2.319)]
            pipe(body,[(s*x,y,z) for x,y,z in line],.012,0x56606d,7)
            pipe(body,[(s*.598,.34,2.252),(s*.666,.336,2.196),(s*.775,.333,2.102)],
                 .008,0xcbefff,7)
            pipe(body,[(s*.006,.27,2.364),(s*.28,.272,2.337),(s*.553,.278,2.295),
                       (s*.78,.28,2.108),(s*.898,.285,1.985)],.009,0xc8212e,7)
            rod(body,(s*.953,.264,-.944),(s*.953,.264,.885),.008,0xbf202d,7)
