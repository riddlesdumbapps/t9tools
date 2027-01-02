import bpy, math, sys, random
from shapely.geometry import Polygon, Point
from shapely import affinity
S=0.01
def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
def link(o): bpy.context.scene.collection.objects.link(o); return o
def X(x): return x*S
def Y(y): return -y*S
# ---------- materials
def mat(name,col=(.8,.8,.8),metal=0,rough=.5,coat=0,emit=None,es=0,bump=None,alpha=1,aniso=0,spec=.5):
    m=bpy.data.materials.new(name);m.use_nodes=True;n=m.node_tree.nodes;b=n['Principled BSDF']
    b.inputs['Base Color'].default_value=(*col,1);b.inputs['Metallic'].default_value=metal;b.inputs['Roughness'].default_value=rough
    b.inputs['Coat Weight'].default_value=coat;b.inputs['Coat Roughness'].default_value=.08;b.inputs['Anisotropic'].default_value=aniso
    b.inputs['Specular IOR Level'].default_value=spec
    if emit: b.inputs['Emission Color'].default_value=(*emit,1);b.inputs['Emission Strength'].default_value=es
    if bump:  # (scale xyz, strength, colour variation)
        sc,st,var=bump;l=m.node_tree.links
        tc=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=sc
        nz=n.new('ShaderNodeTexNoise');nz.inputs['Scale'].default_value=1;nz.inputs['Detail'].default_value=6;nz.inputs['Roughness'].default_value=.65
        bp=n.new('ShaderNodeBump');bp.inputs['Strength'].default_value=st;bp.inputs['Distance'].default_value=.01
        l.new(tc.outputs['Object'],mp.inputs[0]);l.new(mp.outputs[0],nz.inputs['Vector']);l.new(nz.outputs[0],bp.inputs['Height']);l.new(bp.outputs[0],b.inputs['Normal'])
        if var:
            mr=n.new('ShaderNodeMapRange');mr.inputs['To Min'].default_value=max(.02,rough-var);mr.inputs['To Max'].default_value=rough+var
            l.new(nz.outputs[0],mr.inputs[0]);l.new(mr.outputs[0],b.inputs['Roughness'])
    return m
def wood(name,dark,mid,light,vertical=False,rough=.38,coat=.25,off=0):
    m=mat(name,mid,rough=rough,coat=coat);t=m.node_tree;n=t.nodes;l=t.links;b=n['Principled BSDF']
    tc=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');mp.inputs['Location'].default_value=(off,off*.7,off)
    mp.inputs['Scale'].default_value=(1.1,.16,1) if vertical else (.16,1.1,1.1)
    big=n.new('ShaderNodeTexNoise');big.inputs['Scale'].default_value=1.5;big.inputs['Detail'].default_value=2;big.inputs['Distortion'].default_value=.6
    w=n.new('ShaderNodeMath');w.operation='MULTIPLY';w.inputs[1].default_value=26
    sn=n.new('ShaderNodeMath');sn.operation='SINE'
    fib=n.new('ShaderNodeTexNoise');fib.inputs['Detail'].default_value=8;fib.inputs['Scale'].default_value=1
    mf=n.new('ShaderNodeMapping');mf.inputs['Scale'].default_value=(90,2.5,1) if vertical else (2.5,90,90)
    ad=n.new('ShaderNodeMath');ad.operation='MULTIPLY_ADD';ad.inputs[1].default_value=.22;
    mx=n.new('ShaderNodeMath');mx.operation='ADD'
    sc=n.new('ShaderNodeMath');sc.operation='MULTIPLY';sc.inputs[1].default_value=.75
    r=n.new('ShaderNodeValToRGB');e=r.color_ramp.elements;e[0].position=.12;e[0].color=(*dark,1);e[1].position=.95;e[1].color=(*light,1);k=e.new(.5);k.color=(*mid,1)
    l.new(tc.outputs['Object'],mp.inputs[0]);l.new(mp.outputs[0],big.inputs['Vector']);l.new(big.outputs[0],w.inputs[0]);l.new(w.outputs[0],sn.inputs[0])
    l.new(tc.outputs['Object'],mf.inputs[0]);l.new(mf.outputs[0],fib.inputs['Vector'])
    l.new(fib.outputs[0],sc.inputs[0]);l.new(sn.outputs[0],ad.inputs[0]);l.new(sc.outputs[0],ad.inputs[2])
    l.new(ad.outputs[0],mx.inputs[0]);mx.inputs[1].default_value=.13;l.new(mx.outputs[0],r.inputs[0]);l.new(r.outputs[0],b.inputs['Base Color'])
    bp=n.new('ShaderNodeBump');bp.inputs['Strength'].default_value=.12;bp.inputs['Distance'].default_value=.01;l.new(fib.outputs[0],bp.inputs['Height']);l.new(bp.outputs[0],b.inputs['Normal'])
    return m
def img(name,path,emit=0,rough=.5,coat=0,tint=1):
    m=mat(name,rough=rough,coat=coat);t=m.node_tree;n=t.nodes;b=n['Principled BSDF'];i=n.new('ShaderNodeTexImage');i.image=bpy.data.images.load(path);i.extension='EXTEND'
    if emit: 
        t.links.new(i.outputs[0],b.inputs['Emission Color']);b.inputs['Emission Strength'].default_value=emit;b.inputs['Base Color'].default_value=(.02,.02,.02,1)
    else: t.links.new(i.outputs[0],b.inputs['Base Color'])
    return m
# ---------- shapes (pixel coords, z in px too)
def box(x,y,w,h,z0,z1,m,bev=3,seg=3,rot=0):
    me=bpy.data.meshes.new('b');a,b,c=w/2*S,h/2*S,(z1-z0)/2*S
    v=[(i*a,j*b,k*c) for i in(-1,1) for j in(-1,1) for k in(-1,1)]
    me.from_pydata(v,[],[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]);o=link(bpy.data.objects.new('b',me))
    o.location=(X(x+w/2),Y(y+h/2),(z0+z1)/2*S);o.rotation_euler[2]=math.radians(rot);me.materials.append(m)
    if bev: d=o.modifiers.new('v','BEVEL');d.width=bev*S;d.segments=seg;d.harden_normals=True;me.shade_smooth()
    return o
def plate(poly,z0,z1,m,bev=1.2,res=2,at=(0,0)):
    """shapely polygon in px (y down) with holes -> extruded bevelled plate"""
    cu=bpy.data.curves.new('p','CURVE');cu.dimensions='2D';cu.fill_mode='BOTH'
    polys=poly.geoms if poly.geom_type=='MultiPolygon' else [poly]
    for p in polys:
        for ring in [p.exterior,*p.interiors]:
            c=list(ring.coords)[:-1];s=cu.splines.new('POLY');s.points.add(len(c)-1);s.use_cyclic_u=True
            for q,(x,y) in zip(s.points,c): q.co=(x*S,-y*S,0,1)
    cu.extrude=max(0,(z1-z0)/2-bev)*S;cu.bevel_depth=bev*S;cu.bevel_resolution=res;cu.offset=-bev*S
    o=link(bpy.data.objects.new('p',cu));o.location=(X(at[0]),Y(at[1]),(z0+z1)/2*S);cu.materials.append(m);return o
def rr(x,y,w,h,r): return Polygon([(x+r,y+r),(x+w-r,y+r),(x+w-r,y+h-r),(x+r,y+h-r)]).buffer(r,quad_segs=10)
def cyl(x,y,r,z0,z1,m,bev=2,n=96,seg=3,r2=None):
    import bmesh
    bm=bmesh.new();bmesh.ops.create_cone(bm,cap_ends=True,segments=n,radius1=r*S,radius2=(r2 or r)*S,depth=(z1-z0)*S);me=bpy.data.meshes.new('c');bm.to_mesh(me);bm.free()
    o=link(bpy.data.objects.new('c',me));o.location=(X(x),Y(y),(z0+z1)/2*S);me.materials.append(m);me.shade_smooth()
    if bev:d=o.modifiers.new('v','BEVEL');d.width=bev*S;d.segments=seg;d.limit_method='ANGLE';d.angle_limit=.8;d.harden_normals=True
    else:
        for p in me.polygons: p.use_smooth=len(p.vertices)==4
    return o
def pic(x,y,w,h,z,m,rot=0):
    me=bpy.data.meshes.new('i');a,b=w/2*S,h/2*S;me.from_pydata([(-a,-b,0),(a,-b,0),(a,b,0),(-a,b,0)],[],[(0,1,2,3)]);u=me.uv_layers.new()
    for l,c in zip(u.data,[(0,0),(1,0),(1,1),(0,1)]): l.uv=c
    me.materials.append(m);o=link(bpy.data.objects.new('i',me));o.location=(X(x+w/2),Y(y+h/2),z*S);o.rotation_euler[2]=math.radians(rot);return o
def tape(pts,z,h,m,w=1.3):
    """ribbon on edge seen from above"""
    cu=bpy.data.curves.new('t','CURVE');cu.dimensions='3D';s=cu.splines.new('POLY');s.points.add(len(pts)-1)
    for q,(x,y) in zip(s.points,pts):q.co=(x*S,-y*S,z*S,1)
    cu.bevel_depth=w*S;cu.bevel_resolution=3;cu.materials.append(m);return link(bpy.data.objects.new('t',cu))
def area(x,y,z,sx,sy,col,p,tgt=None):
    l=bpy.data.lights.new('a','AREA');l.shape='RECTANGLE';l.size=sx*S;l.size_y=sy*S;l.color=col;l.energy=p;o=link(bpy.data.objects.new('a',l));o.location=(X(x),Y(y),z*S)
    if tgt:
        from mathutils import Vector
        d=Vector((X(tgt[0]),Y(tgt[1]),tgt[2]*S))-o.location;o.rotation_euler=d.to_track_quat('-Z','Y').to_euler()
    o.visible_camera=False;return o
def point(x,y,z,col,p,r=5):
    l=bpy.data.lights.new('a','POINT');l.color=col;l.energy=p;l.shadow_soft_size=r*S;o=link(bpy.data.objects.new('a',l));o.location=(X(x),Y(y),z*S);o.visible_camera=False;return o
def spot(x,y,z,tgt,col,p,ang,blend=.5,r=10):
    from mathutils import Vector
    l=bpy.data.lights.new('s','SPOT');l.color=col;l.energy=p;l.spot_size=math.radians(ang);l.spot_blend=blend;l.shadow_soft_size=r*S;o=link(bpy.data.objects.new('s',l));o.location=(X(x),Y(y),z*S)
    d=Vector((X(tgt[0]),Y(tgt[1]),tgt[2]*S))-o.location;o.rotation_euler=d.to_track_quat('-Z','Y').to_euler();return o
def world(col,st):
    w=bpy.data.worlds.new('w');bpy.context.scene.world=w;w.use_nodes=True;b=w.node_tree.nodes['Background'];b.inputs[0].default_value=(*col,1);b.inputs[1].default_value=st
def render(path,w=480,h=854,samples=48,scale=2,persp=0,exposure=0,look='AgX - Medium High Contrast'):
    sc=bpy.context.scene;c=bpy.data.cameras.new('c');o=link(bpy.data.objects.new('c',c));sc.camera=o
    if persp: 
        D=persp*S;o.location=(X(w/2),Y(h/2),D);c.sensor_fit='VERTICAL';c.sensor_height=24;c.lens=24*D/(h*S)
    else: c.type='ORTHO';c.ortho_scale=max(w,h)*S;o.location=(X(w/2),Y(h/2),20)
    c.clip_end=500
    sc.render.engine='CYCLES';sc.cycles.device='CPU';sc.cycles.samples=samples;sc.cycles.use_denoising=True;sc.cycles.denoiser='OPENIMAGEDENOISE';sc.cycles.max_bounces=6;sc.cycles.sample_clamp_indirect=4
    sc.render.resolution_x=w*scale;sc.render.resolution_y=h*scale;sc.view_settings.view_transform='AgX';sc.view_settings.look=look;sc.view_settings.exposure=exposure
    sc.render.filepath=path;sc.render.image_settings.file_format='PNG';bpy.ops.render.render(write_still=True)
