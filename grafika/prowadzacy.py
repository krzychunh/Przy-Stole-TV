"""Build the four original, articulated game hosts as one self-contained glTF 2.0 file.
Run with Python 3 and NumPy. Coordinates use glTF's Y-up convention, facing +Z.
"""
from collections import defaultdict
from pathlib import Path
import json
import math
import struct
import numpy as np

OUT = Path(__file__).resolve().parents[1] / 'app/src/main/assets/web/prowadzacy.glb'
palette = {
    'Peacock enamel':'22AC96', 'Ruby enamel':'EA4D59', 'Amber enamel':'EFA33C', 'Iris enamel':'A083CA',
    'Midnight wool':'26334E', 'Satin lapels':'334762', 'Trouser stripe':'596379',
    'Ivory silk':'FCF2D9', 'Glove':'F8EBD6', 'Glove seam':'CABBAA', 'Brass':'DFAC53',
    'Burnished gold':'A26338', 'Patent leather':'293246', 'Sole':'182135', 'Ink':'292035',
    'Iris':'3F7476', 'Eye white':'FFF6E3', 'Highlight':'FFFADE', 'Tongue':'D47777',
    'Bow tie':'BC6755', 'Rose':'DC8E81', 'Card stock':'FFF3D1', 'Card red':'C04A52',
}
enamels = list(palette)[:4]
parts = defaultdict(lambda: defaultdict(lambda: [[],[],[]]))
pivots = {'Body':(0,.82,0), 'Head':(0,1.58,0), 'Mask':(0,1.58,0),
          'EyeL':(-.205,2.13,.30), 'EyeR':(.205,2.13,.30), 'Mouth':(0,1.92,.32),
          'ArmL':(-.35,1.37,0), 'ArmR':(.35,1.37,0)}
for index in range(4):pivots['Mask'+str(index)]=pivots['Mask']
def unit(v):
    v=np.asarray(v,dtype=float);return v/max(float(np.linalg.norm(v)),1e-10)
def add(part,mat,pos,norm,faces):
    dst=parts[part][mat];start=len(dst[0]);pivot=np.asarray(pivots[part])
    dst[0].extend(np.asarray(pos)-pivot);dst[1].extend(norm)
    dst[2].extend(np.asarray(faces,dtype=int).reshape(-1)+start)
def surface(rings):
    rings=np.asarray(rings);n=len(rings[0]);f=[]
    for j in range(len(rings)-1):
        for i in range(n):
            a=j*n+i;b=j*n+(i+1)%n;c=a+n;d=b+n
            f.extend(((a,b,c),(b,d,c)))
    return rings.reshape(-1,3),f
def ell(part,mat,center,radii,tilt=0,steps=16,rows=10):
    pos=[];norm=[];cs=math.cos(tilt);sn=math.sin(tilt)
    rot=np.array([[cs,-sn,0],[sn,cs,0],[0,0,1]])
    for j in range(rows+1):
        lat=math.pi*(j/rows-.5)
        for i in range(steps):
            a=-2*math.pi*i/steps;v=np.array([math.cos(lat)*math.cos(a),math.sin(lat),math.cos(lat)*math.sin(a)])
            pos.append(np.asarray(center)+rot@(v*radii));norm.append(rot@unit(v/radii))
    _,f=surface(np.asarray(pos).reshape(rows+1,steps,3));add(part,mat,pos,norm,f)
def tube(part,mat,a,b,ra,rb=None,n=12):
    a=np.asarray(a);b=np.asarray(b);axis=unit(b-a);rb=ra if rb is None else rb
    ref=(0,1,0) if abs(axis[1])<.9 else (0,0,1)
    right=unit(np.cross(axis,ref));up=unit(np.cross(axis,right));pos=[];norm=[]
    for p,r in ((a,ra),(b,rb)):
        for i in range(n):
            angle=2*math.pi*i/n;d=right*math.cos(angle)+up*math.sin(angle)
            pos.append(p+d*r);norm.append(unit(d+axis*(ra-rb)/np.linalg.norm(b-a)))
    _,f=surface(np.asarray(pos).reshape(2,n,3));add(part,mat,pos,norm,f)
def stroke(part,mat,points,r=.014):
    for a,b in zip(points,points[1:]):tube(part,mat,a,b,r,n=8)
    for p in points:ell(part,mat,p,(r,r,r),steps=8,rows=5)
def patch(part,mat,coords):
    # Small raised panels and pieces of tailoring, all facing the audience.
    f=[(0,i,i+1) for i in range(1,len(coords)-1)]
    n=unit(np.cross(np.subtract(coords[1],coords[0]),np.subtract(coords[2],coords[0])))
    if n[2]<0:
        n=-n;f=[(a,c,b) for a,b,c in f]
    add(part,mat,coords,[n]*len(coords),f)
def outline(start,segments,steps=7):
    points=[];p=np.asarray(start,dtype=float)
    for c1,c2,end in segments:
        a,b,c=map(np.asarray,(c1,c2,end))
        for t in np.arange(steps)/steps:
            u=1-t;points.append(u**3*p+3*u*u*t*a+3*u*t*t*b+t**3*c)
        p=c
    return np.asarray(points)
def enamel(part,material,contour,y,z=.0):
    # Concentric bevels and a shallow domed front give the four suits real depth.
    rings=[];norms=[]
    area=sum(a[0]*b[1]-a[1]*b[0] for a,b in zip(contour,np.roll(contour,-1,axis=0)))
    if area<0:contour=contour[::-1]
    for scale,depth,out,front in [(.78,-.235,.12,-1),(.93,-.20,.56,-.83),(1.,-.095,1,-.28),
                                  (1.,.07,1,.25),(.96,.155,.75,.66),(.86,.235,.40,.92),
                                  (.64,.28,.16,.99),(.36,.304,.065,1)]:
        row=[]
        for i,(x,h) in enumerate(contour):
            delta=contour[(i+1)%len(contour)]-contour[i-1]
            outward=unit([delta[1],-delta[0]])
            row.append([x*scale,y+h*scale,z+depth]);norms.append(unit([out*outward[0],out*outward[1],front]))
        rings.append(row)
    p,f=surface(rings);pos=list(p);n=len(contour);a=len(pos);pos.append([0,y,z+.314]);norms.append([0,0,1])
    back=len(pos);pos.append([0,y,z-.235]);norms.append([0,0,-1])
    for i in range(n):f.extend([((len(rings)-1)*n+i,(len(rings)-1)*n+(i+1)%n,a),(i,back,(i+1)%n)])
    add(part,material,pos,norms,f)

# Lacquered shoes, a two-button dinner jacket, pocket square, chain and silk lapels.
for side in (-1,1):
    x=side*.205
    ell('Body','Sole',(x,.115,.10),(.208,.066,.30))
    ell('Body','Patent leather',(x,.164,.085),(.205,.121,.297))
    tube('Body','Midnight wool',(x,.20,-.025),(side*.184,.77,-.038),.122,.145,18)
    stroke('Body','Trouser stripe',[(x+side*.112,.26,0),(side*.292,.64,-.004)],.012)
ell('Body','Midnight wool',(0,1.04,-.015),(.415,.55,.262),steps=24,rows=16)
ell('Body','Ivory silk',(0,1.29,.170),(.223,.279,.108),steps=18)
for sign in (-1,1):
    def flap(points):return [(x*sign,y,z) for x,y,z in points]
    patch('Body','Satin lapels',flap([(.29,1.49,.153),(.18,1.49,.225),(.008,.94,.266),(.243,1.25,.236),(.185,1.28,.251)]))
    stroke('Body','Brass',flap([(.20,1.46,.218),(.07,1.07,.275)]),.009)
    ell('Body','Bow tie',(sign*.108,1.49,.265),(.113,.074,.054),sign*.31)
ell('Body','Brass',(0,1.49,.297),(.053,.056,.046))
for y in (.995,.866):ell('Body','Brass',(.012,y,.237),(.034,.034,.02),steps=12,rows=7)
patch('Body','Ivory silk',[(.204,1.22,.202),(.222,1.29,.189),(.271,1.25,.176),(.308,1.28,.159),(.297,1.216,.175)])
stroke('Body','Brass',[(.055,.946,.260),(.115,.889,.239),(.188,.875,.211),(.26,.912,.182)],.009)
tube('Head','Burnished gold',(0,1.44,.0),(0,1.69,.0),.105,.125)

# Each joint carries its own glove and arm. The left glove fans three dimensional cards.
for side,g in ((-1,'ArmL'),(1,'ArmR')):
    shoulder=(side*.35,1.37,0);elbow=(side*.49,1.17,.029);wrist=(side*.59,1.31 if side<0 else 1.07,.12)
    ell(g,'Midnight wool',shoulder,(.126,.139,.129))
    tube(g,'Midnight wool',shoulder,elbow,.116,.091)
    ell(g,'Midnight wool',elbow,(.095,.096,.096))
    tube(g,'Satin lapels',elbow,wrist,.091,.065)
    end=np.array(wrist)*.78+np.array(elbow)*.22
    tube(g,'Ivory silk',end,wrist,.076,.075)
    x,y,z=wrist;palm=(x+side*.042,y+.015,z+.035)
    ell(g,'Glove',palm,(.113,.112,.088),side*.20)
    ell(g,'Glove',(palm[0]-side*.061,y+.073,z+.098),(.051,.066,.042),side*.52)
    for finger in range(3):
        ell(g,'Glove',(palm[0]+side*(.04+finger*.023),y+.025+(1-finger)*.035,z+.042),(.053,.048,.057),steps=12,rows=7)
    if side<0:
        for i,angle in enumerate([.33,.06,-.22]):
            cs,sn=np.cos(angle),np.sin(angle);cx=x-.032-.051*i;cy=y+.162+.019*i;cz=z+.022*i
            def cardpoint(a,b,d=0):return (cx+a*cs-b*sn,cy+a*sn+b*cs,cz+d)
            patch(g,'Card stock',[cardpoint(-.078,-.111),cardpoint(.078,-.111),cardpoint(.078,.111),cardpoint(-.078,.111)])
            patch(g,'Card red',[cardpoint(0,.06,.003),cardpoint(.023,.026,.003),cardpoint(0,-.008,.003),cardpoint(-.023,.026,.003)])

# Curves of the four face silhouettes, shaped individually around a common expressive face.
def mirror_half(start,segments):
    points=outline(start,segments)
    end=np.array(segments[-1][-1])
    return np.vstack([points,end,points[:0:-1]*[-1,1]])
spade=mirror_half((0,.70),[
    ((-.105,.54),(-.49,.34),(-.60,.075)),((-.78,-.31),(-.39,-.56),(-.12,-.342)),
    ((-.073,-.348),(-.12,-.515),(-.19,-.577)),((-.16,-.618),(-.075,-.605),(0,-.604))])
heart=mirror_half((0,.405),[
    ((-.25,.79),(-.686,.62),(-.662,.225)),((-.65,-.068),(-.37,-.35),(0,-.637))])
diamond=mirror_half((0,.67),[
    ((-.04,.67),(-.10,.565),(-.17,.48)),((-.37,.27),(-.57,.14),(-.62,.028)),
    ((-.65,-.035),(-.565,-.085),(-.49,-.157)),((-.24,-.385),(-.09,-.569),(0,-.657))])
club=mirror_half((0,.66),[
    ((-.295,.67),(-.435,.43),(-.32,.254)),((-.61,.349),(-.805,.13),(-.698,-.145)),
    ((-.62,-.404),(-.343,-.48),(-.104,-.318)),((-.076,-.407),(-.149,-.53),(-.203,-.572)),
    ((-.16,-.602),(-.066,-.591),(0,-.59))])
for i,shape in enumerate([spade,heart,diamond,club]):
    enamel('Mask'+str(i),enamels[i],shape,2.115)

# Eyes have modeled irises and two specular catchlights. Blinking scales the whole eye around its own center.
for side,g in ((-1,'EyeL'),(1,'EyeR')):
    x=side*.205
    ell(g,'Ink',(x,2.14,.296),(.153,.192,.076),side*-.07)
    ell(g,'Eye white',(x,2.14,.317),(.144,.181,.075),side*-.07,steps=20,rows=12)
    ell(g,'Iris',(x-.012,2.130,.375),(.086,.112,.034),steps=18)
    ell(g,'Ink',(x-.012,2.128,.401),(.061,.087,.019))
    ell(g,'Highlight',(x-.032,2.174,.420),(.024,.031,.009),steps=12,rows=8)
    ell(g,'Highlight',(x+.011,2.10,.422),(.010,.012,.006),steps=10,rows=6)
    points=[(x+side*a,y,z) for a,y,z in [(-.109,2.365,.298),(-.053,2.400,.295),(.027,2.413,.278),(.093,2.399,.249)]]
    stroke('Head','Ink',points,.024)
ell('Head','Burnished gold',(0,2.016,.303),(.077,.054,.072),steps=16)
ell('Head','Brass',(-.014,2.032,.349),(.041,.025,.028),steps=12,rows=7)
smile=outline((-.156,.027),[((-.09,.019),(.082,.010),(.158,.033)),((.099,-.115),(-.083,-.155),(-.156,.027))],12)
patch('Mouth','Ink',[(x,1.933+y,.315) for x,y in smile])
tongue=outline((-.067,-.062),[((-.031,-.04),(.036,-.041),(.062,-.058)),((.032,-.082),(-.02,-.090),(-.067,-.062))],7)
patch('Mouth','Tongue',[(x,1.933+y,.320) for x,y in tongue])
teeth=outline((-.116,.021),[((-.055,.015),(.065,.017),(.117,.025)),((.075,-.008),(-.055,-.015),(-.116,.021))],7)
patch('Mouth','Ivory silk',[(x,1.934+y,.321) for x,y in teeth])

# Standard glTF 2.0 with independently usable scenes. Each shares the mesh buffers for the suit-neutral pieces.
binary=bytearray();views=[];access=[];meshes=[];nodes=[];scenes=[]
def view(data,target):
    while len(binary)%4:binary.append(0)
    idx=len(views);views.append(dict(buffer=0,byteOffset=len(binary),byteLength=len(data),target=target));binary.extend(data)
    return idx
def accessor(a,kind,component,target,bounds=False):
    a=np.ascontiguousarray(a,dtype='<f4' if component==5126 else '<u2')
    ent=dict(bufferView=view(a.tobytes(),target),componentType=component,count=len(a),type=kind)
    if bounds:ent.update(min=a.min(axis=0).tolist(),max=a.max(axis=0).tolist())
    access.append(ent);return len(access)-1
def linear(h):
    x=int(h,16)/255
    return x/12.92 if x<.04045 else ((x+.055)/1.055)**2.4
materials=[]
for k,v in palette.items():
    materials.append(dict(name=k,doubleSided=True,pbrMetallicRoughness=dict(baseColorFactor=[linear(v[i:i+2]) for i in (0,2,4)]+[1],metallicFactor=.45 if k in ('Brass','Burnished gold') else .04,roughnessFactor=.29 if k in enamels or k in ('Patent leather','Eye white','Iris') else .59)))
mesh_ids={}
for group,batches in parts.items():
    prim=[]
    for mat,(pos,norm,f) in batches.items():
        prim.append(dict(attributes=dict(POSITION=accessor(pos,'VEC3',5126,34962,True),NORMAL=accessor(norm,'VEC3',5126,34962)),indices=accessor(f,'SCALAR',5123,34963),material=list(palette).index(mat)))
    mesh_ids[group]=len(meshes);meshes.append(dict(name=group,primitives=prim))
parents={'Body':None,'Head':'Body','Mask':'Head','EyeL':'Head','EyeR':'Head','Mouth':'Head','ArmL':'Body','ArmR':'Body'}
for suit,title in enumerate(['Pik','Kier','Karo','Trefl']):
    group_nodes={}
    for k,parent in parents.items():
        group=k+str(suit) if k=='Mask' else k
        ofs=np.array(pivots[k])-(np.array(pivots[parent]) if parent else np.zeros(3))
        ent=dict(name=k,translation=ofs.tolist(),mesh=mesh_ids[group]);idx=len(nodes);nodes.append(ent);group_nodes[k]=idx
        if parent:nodes[group_nodes[parent]].setdefault('children',[]).append(idx)
    scenes.append(dict(name=title,nodes=[group_nodes['Body']]))
while len(binary)%4:binary.append(0)
doc=dict(asset=dict(version='2.0',generator='Przy Stole — oryginalny model prowadzącego'),scene=0,scenes=scenes,nodes=nodes,meshes=meshes,materials=materials,buffers=[dict(byteLength=len(binary))],bufferViews=views,accessors=access)
js=json.dumps(doc,separators=(',',':'),ensure_ascii=False).encode()
js+=b' '*((-len(js))%4)
data=struct.pack('<4sII',b'glTF',2,28+len(js)+len(binary))+struct.pack('<I4s',len(js),b'JSON')+js+struct.pack('<I4s',len(binary),b'BIN\x00')+binary
OUT.write_bytes(data)
print(len(data),'bytes;',sum(len(j[2])//3 for b in parts.values() for j in b.values()),'triangles in the asset')
