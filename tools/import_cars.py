"""Convert licensed GLBs into the articulated CAR1 garage format.

Run with Python, trimesh 4/5, scipy, numpy, fast-simplification and Pillow.
For all render distances install the Node.js dependency with npm install meshoptimizer@0.24.0.
Supply a directory of <Sketchfab UID>.glb files. See VEHICLE-CREDITS.txt.
"""
from pathlib import Path
import sys
import numpy as np
import trimesh
import fast_simplification
from car_badges import add_badges
from sport_trim import reduce_parts, sport_rim, detail
from build_cars import cars, wheel, root, thumbnail, glass, rod

# Source axle centres in a five-unit bounding box, transverse scale, door limits.
sources = {
    'm3': ('3be9ac82a47e4639b7d0698e1697feb9',-1.37,1.635,.969,-.99,-.12,.73),
    'challenger': ('38a1fd572beb433fa2d26d8c1070c8fa',-1.41,1.54,1.02,-.84,-.84,.77),
    'supra': ('86f609515557438e93bd3c6145ef99ca',-1.41,1.40,.894,-.86,-.86,.57),
    'gtr': ('3b9783a52c754dbba6f7e08bb27c89a3',-1.52,1.445,.898,-.73,-.73,.65),
    'g63': ('c92158ae4faf422e870319d0e92703ac',-1.38,1.61,.97,-1.05,-.15,.89),
    'lc200': ('83c6c2d57b5f4e8386100e18ca1bd9ef',-1.32,1.55,1.014,-1.03,-.14,.82)
}
black,metal,light,red=0x191c22,0xaeb9c6,0xd5efff,0xb31d28

def material(key,index,name,c):
    if key=='lc200':
        if name=='tinted_window':return None  # duplicated reversed SketchUp surfaces
        if name=='windows':return glass
        if name=='body':return 0xedeff6
        if name=='Material__1498':return None
        if name in ('Material__1399','Material__1408','Material__1389'):return metal
    if key=='m3':
        if name=='body':return 0x1351bf
        if index==33:return glass
        if index in (31,32):return None
        if index==66:return 0x161b21
        if name=='r_glass' or index==9:return red
        if 4<=index<=8 or index==80:return light
        if name=='chrome_ok':return 0x585e66
    if key=='challenger':
        if index==22:return glass
        if name=='Carbon':return 0x1c1f24
        if name=='Carosserie':return 0x2a2c31
        if index==14:return None
        if index==12:return light
        if index in (24,25,26):return red
    if key=='gtr':
        if index in (37,39,41):return glass
        if index==25:return None
        if index in (16,18):return light
        if index==24:return 0x161e29
        if index==26:return 0x43141c
        if name=='Material':return 0xa8b2bf
        if name=='Material.013':return red
    if key=='supra':
        if name=='Car_Paint':return 0x2a2d33
        if name=='Ext_Glass':return glass if index in (69,77,94) else None
        if name=='Glass_Light':return None
        if 'Tail' in name or 'Breaking_light' in name:return red
        if 'Light_on' in name or 'Headlight' in name:return light
        if 'Leather_Red' in name:return 0x732127
    if key=='g63':
        if name=='Translucent_Glass_Gray':return glass
        if name.startswith('primary') or name=='Arctic_White':return 0x363c46
        if name.startswith('right_front_light'):return light
        if name.startswith('bonnet'):return 0x292f38
        if name.startswith('salon'):return 0x26252a
        if index in (235,244):return None
    r,g,b=map(int,c[:3])
    return (r<<16 | g<<8 | b) if max(r,g,b)>21 else black

def compress(v,f,target):
    if len(f)<=target:return v[f]
    # Collapse seams that only differed in the original UV/normal attributes.
    vertices,indices=np.unique(np.round(v,6),axis=0,return_inverse=True)
    faces=indices.reshape(-1)[f].astype(np.int32)
    verts,faces=fast_simplification.simplify(vertices,faces,target_count=target,agg=6)
    if len(faces)>target*1.4:
        verts,faces=fast_simplification.simplify(verts,faces,target_count=target,agg=10)
    return verts[faces]

def factory_wheel(scene,k,radius):
    # Extract the outward-facing front wheel. All four corners instance this mesh.
    selected = ({21:0x17181c,22:0x343941,23:0xb8c1cb,35:0x666970} if k=='supra'
                else {0:metal,3:0x60636b,4:0xadb5bc,5:0x17191e,6:0x69737f})
    parts={}
    for i,node in enumerate(scene.graph.nodes_geometry):
        if i not in selected:continue
        transform,name=scene.graph[node]
        g=scene.geometry[name]
        v=trimesh.transform_points(g.vertices,transform)
        t=v[g.faces]
        if k=='challenger':
            x,_,z=t.mean(axis=1).T
            t=t[(x>scene.centroid[0]) & (z>scene.centroid[2])]
        parts[i]=t
    tyre=parts[21 if k=='supra' else 5]
    low,high=tyre.min((0,1)),tyre.max((0,1))
    origin=(low+high)/2
    scale=2*radius/(high[1]-low[1])
    result=[]
    for index,pts in parts.items():
        pts=(pts-origin)*scale
        if len(pts)>2000:
            pts=compress(pts.reshape(-1,3),np.arange(pts.size//3).reshape(-1,3),1700)
        result.extend((*tri,selected[index]) for tri in pts)
    if k=='challenger':
        # Close the back of the hollow rim and seat the disc behind the spokes.
        rod(result,(-.079,0,0),(.007,0,0),radius*.81,0x181a1e,40)
        rod(result,(.008,0,0),(.024,0,0),radius*.61,0x51545a,40)
        rod(result,(.024,0,0),(.046,0,0),radius*.25,0x292c30,24)
    return result

def convert(k,folder):
    uid,back,front,sx,rear,split,hinge=sources[k]
    L,A,W,R,B,H,*_=cars[k]
    scene=trimesh.load(folder/(uid+'.glb'),process=False)
    lo,hi=scene.bounds
    pieces=[[] for _ in range(2+cars[k][-1])]
    sources_to_reduce=[]
    for i,node in enumerate(scene.graph.nodes_geometry):
        transform,name=scene.graph[node]
        g=scene.geometry[name]
        m=g.visual.material
        c=m.baseColorFactor
        colour=material(k,i,m.name or '',c if c is not None else [160]*3)
        if colour is None:continue
        if ((k=='gtr' and i<16) or (k=='challenger' and i<7) or
            (k=='supra' and 20<=i<=35) or (k=='lc200' and i<472) or
            (k=='m3' and (i in (12,14,15,16,18,39,40,42,83) or 68<=i<=77))):continue
        v=trimesh.transform_points(g.vertices,transform)
        v=(v-(hi+lo)/2)*5/max(hi-lo)
        if hi[0]-lo[0]>hi[2]-lo[2]:
            v=v[:,[2,1,0]]
            v[:,0]*=-1
        v[:,0]*=sx
        v[:,1]=(v[:,1]-{'g63':-1.115,'lc200':-.96}.get(k,vmin(k)))*H/({'g63':2.09,'lc200':1.92}.get(k,(hi[1]-lo[1])*5/max(hi-lo)))
        v[:,2]=(v[:,2]-(front+back)/2)*2*A/(front-back)
        ratio={'m3':.035,'supra':.062,'gtr':.134,'lc200':.34,'challenger':.94,'g63':.57}[k]
        if k=='m3' and m.name not in ('body','glass','r_glass','glass_toit','black','gris','wire_087225143','wire_060110190','chrome_ok','alum','sieges','miroir','logo'):
            continue
        if k=='supra' and m.name=='Car_Paint':ratio=.48
        if k=='supra' and 'Head' in m.name:ratio=.42
        if k=='challenger' and i==10:ratio=.19
        if k=='challenger' and i!=10:ratio=1
        if colour==glass:ratio=1
        if k=='supra' and (m.name.startswith('Int') or 'Stitches' in m.name):ratio=.014
        if k=='m3':
            ratio=.122 if m.name=='body' else .045
            if i==66:ratio=.135
            if colour==glass:ratio=1
        if k=='gtr':
            ratio=.39 if m.name=='Material' else .25
            if i in (16,17,18,19,24,26,27,37,39,41):ratio=1
        sources_to_reduce.append((v,g.faces,max(50,int(len(g.faces)*ratio)),colour))
    meshes=[part[:3] for part in sources_to_reduce]
    geometry=reduce_parts(meshes) if k in ('m3','gtr') else (compress(*args) for args in meshes)
    for t,(_,_,_,colour) in zip(geometry,sources_to_reduce):
        if not len(t):continue
        x,y,z=t.mean(axis=1).T
        d=np.abs(x)
        labels=np.zeros(len(x),int)
        if colour==glass:labels[:]=1
        side=(d>W*(.69 if k in ('g63','lc200') else .63)) & (y>.19) & (y<H-.095)
        side &= (z>rear)&(z<hinge)&((z<hinge-.50*(y-B))|(y<B))
        if colour==glass:
            # Keep the full windscreen and rear window on the chassis.
            side &= (np.ptp(t[:,:,0],axis=1)<.32) & (d>.70*W)
        side &= (np.hypot(abs(z)-A,y-R)>R+.026)
        labels[side]=2+(x[side]>0).astype(int)+2*(z[side]<split).astype(int)
        if k=='m3':
            labels[(d>.56)&(np.hypot(abs(z)-A,y-R)<.343)]=-1
            if colour==glass:
                labels[(z>1.65)&(y<.91)]=-1
        for label in np.unique(labels):
            if label>=0:pieces[label].extend((*tri,colour) for tri in t[labels==label])
    add_badges(pieces[0],k)
    if k in ('m3','gtr'):
        detail(pieces[0],k,A,W,R)
        pieces.append(sport_rim(scene,k,R))
    else:
        pieces.append(factory_wheel(scene,k,R) if k in ('supra','challenger') else wheel(R,k))
    for j,part in enumerate(pieces):
        points=np.round(np.asarray([row[:3] for row in part]),4)
        good=np.linalg.norm(np.cross(points[:,1]-points[:,0],points[:,2]-points[:,0]),axis=1)>1e-10
        pieces[j]=[(*pts,row[3]) for pts,row,valid in zip(points,part,good) if valid]
    return pieces

def vmin(k):
    return {'m3':-.773,'gtr':-.774,'supra':-.736,'challenger':-.708}.get(k,0)

if __name__=='__main__':
    if len(sys.argv)<2:
        raise SystemExit('Usage: python tools/import_cars.py GLB_DIRECTORY [model ...]')
    dest=root/'src/main/resources/assets/recoin'
    for key in sys.argv[2:] or sources:
        parts=convert(key,Path(sys.argv[1]))
        print(key,flush=True)
        from car_cabin import save_cars
        save_cars(dest,key,parts)
        image=thumbnail(key,parts)
        image.save(dest/'textures/bike'/f'{key}.png')
