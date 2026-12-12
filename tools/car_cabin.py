"""Cabin liners and precomputed render distances for imported CAR1 meshes."""
import gzip
import numpy as np
from scipy.spatial import cKDTree
from build_cars import face, cars, glass, bake, wheel
from sport_trim import reduce_parts


def panel(part, x, y, z, color):
    for axis in range(3):
        for side in (0, 1):
            pts = []
            for a, b in ((0,0),(1,0),(1,1),(0,1)):
                ijk = np.roll([side,a,b], axis)
                pts.append([v[i] for v,i in zip((x,y,z),ijk)])
            face(part, pts, color, np.roll([side*2-1,0,0],axis))


def cabin(k, parts):
    body, windows = parts[:2]
    _,_,w,_,belt,h,_,_,_,_,_,doors = cars[k]
    suv = k in ('g63','lc200')
    if k == 'lc200':
        # The original glass material contains only the left movable panes.
        for i in [2,4]:
            parts[i+1].extend((a*[-1,1,1],c*[-1,1,1],b*[-1,1,1],glass)
                              for a,b,c,col in parts[i] if col == glass)
        face(windows,[(-.79,1.24,.89),(.79,1.24,.89),(.69,1.80,.08),(-.69,1.80,.08)],glass,[0,1,1])
    if k == 'g63':
        # Original front pane is in the opaque Charcoal material.
        for i in range(len(body)-1,-1,-1):
            t = np.array(body[i][:3])
            if t[:,1].min()>1.30 and t[:,1].max()<1.82 and t[:,2].min()>.43 and t[:,2].max()<.74 and np.ptp(t[:,0])>1.5:
                windows.append((*body.pop(i)[:3],glass))
    floor = .58 if suv else .31
    end = -1.87 if suv else (-1.22 if doors==4 else -.99)
    inner = w*.76
    panel(body,(-inner,inner),(floor-.055,floor),(end,.73),0x14151a)
    panel(body,(-inner,inner),(floor,belt-.07),(end,end+.10),0x191b20)
    panel(body,(-inner,inner),(floor,belt-.11),(.48,.68),0x101217)
    panel(body,(-inner,inner),(belt-.12,belt-.065),(.30,.68),0x292b30)
    panel(body,(-.115,.115),(floor,floor+.17),(-.56,.48),0x191a1e)
    for side in (-1,1):
        x=side*.4
        for z in ([-.20,-.96] if doors==4 else [-.20]):
            panel(body,(x-.234,x+.234),(floor,floor+.135),(z-.20,z+.21),0x23252a)
            panel(body,(x-.226,x+.226),(floor+.11,h-.39),(z-.27,z-.17),0x191b20)
            panel(body,(x-.13,x+.13),(h-.39,h-.22),(z-.26,z-.16),0x27292d)
        for idx in range(2,2+doors,2):
            i=idx+int(side>0)
            start,stop= ((-.12 if doors==4 else -.66),.53) if idx==2 else (-.91,-.17)
            panel(parts[i], sorted([side*inner,side*(inner+.044)]),(floor,belt-.05),(start,stop),0x1d2026)
            panel(parts[i], sorted([side*(inner-.058),side*inner]),(belt-.26,belt-.21),
                  (start+.09,stop-.08),0x32353c)


def lod(key, parts, far):
    work=[]
    for i,part in enumerate(parts[:-1]):
        target = (2700 if far else 11200) if i==0 else (250 if far else 1000)
        pts=np.array([row[:3] for row in part])
        colors=np.array([row[3] for row in part])
        for pane in (True,False):
            mask=(colors==glass)==pane
            if not mask.any():continue
            t=pts[mask]
            work.append((i,t,colors[mask],(100 if far else 320) if pane else target))
    meshes=[(t.reshape(-1,3),np.arange(t.size//3).reshape(-1,3),target) for _,t,_,target in work]
    result=[[] for p in parts]
    for (idx,t,c,_),small in zip(work,reduce_parts(meshes)):
        if not len(small):small=t
        # A reduced triangle can span the entire bonnet. Sample its actual
        # source vertices so nearby trim does not bleed across painted faces.
        nearest=cKDTree(t.reshape(-1,3)).query(small)[1]//3
        a,b,d=c[nearest].T
        colormap=np.where((a==b)|(a==d),a,np.where(b==d,b,c[cKDTree(t.mean(axis=1)).query(small.mean(axis=1))[1]]))
        result[idx].extend((*tri,int(col)) for tri,col in zip(small,colormap))
    result[-1]=wheel(cars[key][3],key,far)
    return result


def save_cars(dest,key,parts):
    cabin(key,parts)
    for suffix,mesh in [('',parts),('_mid',lod(key,parts,False)),('_far',lod(key,parts,True))]:
        print(key,suffix,sum(map(len,mesh))+3*len(mesh[-1]),flush=True)
        data=b'CAR1'+b''.join(map(bake,mesh))
        (dest/'models'/f'{key}{suffix}.mesh.gz').write_bytes(gzip.compress(data,mtime=0))
