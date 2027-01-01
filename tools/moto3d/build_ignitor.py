"""Original approximate Hero Ignitor mesh from supplied side-profile reference.
Run: blender -b -t 4 -P build_ignitor.py -- OUTPUT_DIRECTORY
No dependencies beyond Blender. Units: approximate metres; not OEM CAD.
"""
import bpy, math, sys, json, struct
from pathlib import Path
from mathutils import Vector
from math import sin, cos, pi

out = Path(sys.argv[sys.argv.index("--")+1] if "--" in sys.argv else ".").resolve()
out.mkdir(parents=True, exist_ok=True)
bpy.ops.object.select_all(action='SELECT'); bpy.ops.object.delete(use_global=False)
def mat(name, rgb, metal=0, rough=.45):
    m=bpy.data.materials.new(name); m.diffuse_color=(*rgb,1); m.use_nodes=True
    n=m.node_tree.nodes.get("Principled BSDF"); n.inputs["Base Color"].default_value=(*rgb,1); n.inputs["Metallic"].default_value=metal; n.inputs["Roughness"].default_value=rough
    return m
blue=(.012,.26,.62)
M={k:mat(k,blue,.38,.25) for k in ('tank','side_panels','front_fender','front_cowl')}
M.update({k:mat(k,c,m,r) for k,c,m,r in [
    ('rubber',(.025,.03,.038),0,.8),('seat',(.027,.033,.042),0,.73),('frame',(.035,.045,.058),.65,.42),
    ('alloy',(.16,.19,.22),.8,.33),('steel',(.48,.52,.55),.86,.24),('engine',(.26,.29,.32),.75,.47),
    ('black',(.015,.02,.027),.25,.44),('silver_panel',(.52,.57,.61),.55,.35),('red',(.66,.035,.032),.35,.35),
    ('lamp',(.75,.90,1),.3,.16),('tail_lamp',(.66,.019,.018),.2,.24),('amber',(.95,.30,.025),.25,.27),
    ('visor',(.04,.065,.09),.35,.22)]})
bike=bpy.data.collections.new("hero_ignitor125"); bpy.context.scene.collection.children.link(bike)
def finish(o,name,key):
    o.name=name; o.data.materials.append(M[key])
    for p in getattr(o.data,'polygons',[]): p.use_smooth=True
    for c in list(o.users_collection): c.objects.unlink(o)
    bike.objects.link(o)
    if key in ('tank','side_panels','front_fender','front_cowl'): o['paint_part_id']=key
    return o
def mesh(name,v,f,k):
    data=bpy.data.meshes.new(name); data.from_pydata(v,[],f); data.update()
    o=bpy.data.objects.new(name,data); bike.objects.link(o); return finish(o,name,k)
def loft(name, sections, k, n=16, sharp=False):
    # x, center Y, lower Z, upper Z, half-width; rounded cross-sections
    v=[]
    for x,y,z0,z1,w in sections:
        for i in range(n):
            a=2*pi*i/n
            c,t=cos(a),sin(a)
            if sharp: c=math.copysign(abs(c)**.60,c); t=math.copysign(abs(t)**.65,t)
            v.append((x,y+w*c,(z0+z1)/2+(z1-z0)/2*t))
    f=[tuple(reversed(range(n)))]
    for j in range(len(sections)-1):
        for i in range(n): f.append((j*n+i,j*n+(i+1)%n,(j+1)*n+(i+1)%n,(j+1)*n+i))
    f.append(tuple(range((len(sections)-1)*n,len(sections)*n)))
    o=mesh(name,v,f,k)
    mod=o.modifiers.new("Rounded body","SUBSURF"); mod.levels=1 if sharp else 2; mod.render_levels=mod.levels
    # Apply before export so material and picking IDs are preserved
    bpy.context.view_layer.objects.active=o; bpy.ops.object.modifier_apply(modifier=mod.name)
    return o
def rod(name,a,b,r,k,vertices=12):
    a,b=Vector(a),Vector(b); d=b-a
    bpy.ops.mesh.primitive_cylinder_add(vertices=vertices,radius=r,depth=d.length,location=(a+b)/2)
    o=bpy.context.object; o.rotation_euler=d.to_track_quat('Z','Y').to_euler()
    return finish(o,name,k)
def box(name,loc,dim,k,bevel=.02):
    bpy.ops.mesh.primitive_cube_add(size=1,location=loc); o=bpy.context.object; o.dimensions=dim
    bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
    if bevel:
        b=o.modifiers.new("Edges","BEVEL"); b.width=bevel; b.segments=2
        bpy.ops.object.modifier_apply(modifier=b.name)
    return finish(o,name,k)
def torus(name,x,z,y,major,minor,k):
    bpy.ops.mesh.primitive_torus_add(major_segments=48,minor_segments=12,location=(x,y,z),major_radius=major,minor_radius=minor,rotation=(pi/2,0,0))
    return finish(bpy.context.object,name,k)
def tube(name,points,r,k):
    d=bpy.data.curves.new(name,'CURVE'); d.dimensions='3D'; d.resolution_u=4; d.bevel_depth=r; d.bevel_resolution=2
    s=d.splines.new('POLY'); s.points.add(len(points)-1)
    for p,co in zip(s.points,points): p.co=(*co,1)
    o=bpy.data.objects.new(name,d); bike.objects.link(o); bpy.context.view_layer.objects.active=o; o.select_set(True)
    for ob in bpy.context.selected_objects:
        if ob!=o: ob.select_set(False)
    bpy.ops.object.convert(target='MESH'); return finish(bpy.context.object,name,k)

rear, front=-.63,.64
wz=.32
for x,label in [(rear,'rear'),(front,'front')]:
    # broad black tire, independent narrow rim lips and five paired cast spokes
    torus(label+'_tire',x,wz,0,.257,.061,'rubber')
    for y in (-.047,.047): torus(label+'_rim_lip',x,wz,y,.209,.012,'alloy')
    rod(label+'_hub',(x,-.073,wz),(x,.073,wz),.055,'alloy',20)
    for side in (-1,1):
        for i in range(5):
            a=2*pi*i/5+.25
            rod(label+'_spoke', (x+.04*cos(a),side*.028,wz+.04*sin(a)), (x+.203*cos(a+.14),side*.044,wz+.203*sin(a+.14)),.016,'alloy')
    for i in range(30):
        a=2*pi*i/30
        # subtle inset tread marks (short dark-gray sidewall bars)
        for s in (-1,1):
            p=(x+.277*cos(a),s*.049,wz+.277*sin(a)); q=(x+.292*cos(a+.035),s*.039,wz+.292*sin(a+.035))
            rod(label+'_tread',p,q,.004,'black',6)
# Front rotor and caliper
rod('front_brake_disc',(front,-.078,wz),(front,-.067,wz),.131,'steel',40)
torus('front_disc_edge',front,wz,-.082,.115,.009,'steel')
for i in range(12):
    a=2*pi*i/12
    rod('disc_detail',(front+.099*cos(a),-.084,wz+.099*sin(a)),(front+.099*cos(a),-.088,wz+.099*sin(a)),.009,'black',8)
box('front_caliper',(front-.103,-.102,wz+.07),(.067,.042,.105),'black')
# main chassis and suspension
for s in (-1,1):
    y=s*.078
    for a,b in [((-.39,y,.69),(.34,y,.79)),((.34,y,.79),(.16,y,.33)),((.16,y,.33),(-.29,y,.37)),((-.29,y,.37),(-.39,y,.69)),((-.39,y,.69),(-.77,y,.73)),((-.29,y,.37),(-.77,y,.73))]:
        rod('frame_tube',a,b,.021,'frame')
    rod('swingarm', (rear,s*.076,wz),(-.17,s*.076,.38),.03,'frame')
    rod('fork_lower',(front,s*.071,wz),(.51,s*.071,.61),.031,'black')
    rod('fork_upper',(.51,s*.071,.61),(.34,s*.071,.99),.022,'steel')
    a=Vector((-.54,s*.126,.40)); b=Vector((-.40,s*.126,.69)); d=b-a; axis=d.normalized()
    rod('shock_damper',a,b,.025,'steel'); u=axis.cross(Vector((0,1,0))).normalized(); v=axis.cross(u)
    points=[a+d*(i/96)+.034*(u*cos(2*pi*7*i/96)+v*sin(2*pi*7*i/96)) for i in range(97)]
    tube('rear_red_spring',points,.0065,'red')
    rod('footpeg',(-.06,s*.07,.36),(-.06,s*.21,.36),.016,'black')
# engine: crankcase and finned single-cylinder leaning forward
box('engine_crankcase',(.01,0,.405),(.29,.215,.20),'engine',.035)
for side in (-1,1):
    rod('crankcase_round_cover',(.02,side*.103,.405),(.02,side*.135,.405),.087,'steel',24)
for i in range(9):
    z=.50+i*.020
    box('cooling_fin',(.045+i*.006,0,z),(.19,.19,.012),'engine',.004)
box('cylinder_head',(.106,0,.69),(.16,.17,.085),'engine')
tube('header',[(.16,-.08,.61),(.235,-.085,.53),(.22,-.09,.38),(.06,-.105,.29),(-.29,-.14,.32)],.031,'black')
loft('exhaust_silencer',[(-.83,-.16,.32,.41,.047),(-.70,-.166,.31,.43,.057),(-.39,-.15,.30,.40,.06),(-.24,-.13,.30,.36,.034)],'black')
loft('exhaust_heatshield',[(-.73,-.209,.35,.414,.012),(-.63,-.217,.345,.415,.023),(-.39,-.201,.34,.39,.028),(-.31,-.18,.335,.37,.01)],'alloy')
# bodywork: each part has a stable separate material, geometry and extras key
loft('tank',[(-.14,0,.70,.78,.085),(-.05,0,.67,.91,.141),(.10,0,.65,.95,.162),(.25,0,.67,.88,.15),(.35,0,.70,.82,.09),(.39,0,.71,.79,.075)],'tank',sharp=True)
rod('fuel_cap',(.045,0,.913),(.045,0,.937),.041,'steel',24)
for s in (-1,1):
    loft('tank_shroud_'+str(s),[(-.015,s*.10,.70,.80,.016),(.08,s*.135,.67,.84,.033),(.18,s*.145,.64,.80,.036),(.29,s*.118,.60,.73,.032),(.40,s*.091,.64,.72,.018),(.44,s*.06,.67,.705,.01)],'tank',sharp=True)
    loft('rear_side_'+str(s),[(-.86,s*.058,.71,.775,.018),(-.70,s*.083,.64,.79,.039),(-.47,s*.107,.59,.75,.036),(-.27,s*.10,.61,.71,.02)],'side_panels',sharp=True)
    loft('side_insert_'+str(s),[(-.46,s*.115,.60,.72,.012),(-.34,s*.118,.50,.72,.028),(-.18,s*.09,.51,.68,.02),(-.12,s*.077,.60,.63,.009)],'silver_panel')
for s in (-1,1):
    tube('tank_trim',[(.02,s*.137,.83),(.10,s*.166,.86),(.21,s*.155,.83),(.31,s*.125,.74)],.006,'black')
loft('seat',[(-.86,0,.768,.815,.068),(-.73,0,.755,.84,.106),(-.50,0,.718,.795,.12),(-.28,0,.695,.753,.12),(-.10,0,.72,.783,.095)],'seat')
loft('tail_lamp',[(-.95,0,.713,.765,.04),(-.90,0,.716,.79,.062),(-.80,0,.73,.77,.071)],'tail_lamp')
tube('rear_grab_rail',[(-.61,-.098,.82),(-.79,-.116,.84),(-.88,-.08,.86),(-.9,0,.87),(-.88,.08,.86),(-.79,.116,.84),(-.61,.098,.82)],.012,'black')
box('plate_holder',(-.93,0,.61),(.04,.15,.16),'black')
# curved mudguard shell around the tire
def fender():
    v=[]; f=[]; n=24
    for i in range(n+1):
        a=math.radians(37+106*i/n); x=front+.342*cos(a); z=wz+.342*sin(a)
        for j in range(7):
            t=-1+2*j/6; v.append((x,.079*t,z-.027*t*t))
    for i in range(n):
        for j in range(6):
            k=i*7+j; f.append((k,k+1,k+8,k+7))
    o=mesh('front_fender',v,f,'front_fender'); mod=o.modifiers.new("Shell","SOLIDIFY"); mod.thickness=.007
    bpy.context.view_layer.objects.active=o; bpy.ops.object.modifier_apply(modifier=mod.name)
fender()
loft('front_cowl',[(.30,0,.86,1.015,.055),(.335,0,.84,1.015,.087),(.40,0,.80,.982,.104),(.49,0,.755,.931,.09),(.555,0,.772,.878,.05),(.565,0,.785,.852,.033)],'front_cowl',sharp=True)
loft('headlamp',[(.47,0,.84,.957,.069),(.51,0,.812,.946,.079),(.555,0,.779,.919,.075),(.59,0,.777,.887,.052),(.607,0,.79,.856,.029)],'lamp',sharp=True)
loft('upper_visor',[(.265,0,.99,1.06,.045),(.30,0,.987,1.073,.075),(.35,0,.969,1.035,.088),(.42,0,.947,.987,.07)],'visor',sharp=True)
for s in (-1,1):
    rod('handlebar',(.31,0,1.005),(.265,s*.23,1.095),.014,'steel')
    rod('grip',(.265,s*.21,1.095),(.265,s*.31,1.10),.023,'black')
    rod('mirror_stem',(.265,s*.245,1.10),(.22,s*.32,1.25),.009,'black')
    o=box('mirror',(.21,s*.33,1.273),(.045,.102,.065),'black',.014)
    box('indicator_front',(.43,s*.13,.875),(.056,.048,.035),'amber',.011)
    box('indicator_rear',(-.86,s*.12,.71),(.055,.045,.032),'amber',.011)
# Merge per material to keep draw calls low; the four paint parts stay independent.
for key, material in M.items():
    group=[o for o in bike.objects if o.type=='MESH' and o.data.materials and o.data.materials[0]==material]
    if not group: continue
    bpy.ops.object.select_all(action='DESELECT')
    for o in group: o.select_set(True)
    bpy.context.view_layer.objects.active=group[0]
    if len(group)>1: bpy.ops.object.join()
    obj=bpy.context.object; obj.name=key
    if key in ('tank','side_panels','front_fender','front_cowl'): obj['paint_part_id']=key
# Export only motorcycle. No cameras, lights or background in the asset.
bpy.ops.object.select_all(action='DESELECT')
for o in bike.objects: o.select_set(True)
bpy.ops.export_scene.gltf(filepath=str(out/'hero_ignitor125.glb'),export_format='GLB',use_selection=True,export_extras=True,export_apply=True)
# Mobile mesh: compact indexed triangles; world-space coordinates, smoothed normals.
# File format M3D1: batch count then [name length, UTF8 name, linear RGB, vertex count,
# index count, packed vertices xyz+normal (6 signed shorts), uint16 triangle indices].
# Coordinates use Blender's native Z-up, position scale = 2 metres, normals scale = 1.
with (out/'hero_ignitor125.m3d').open('wb') as f:
    batches=[o for o in bike.objects if o.type=='MESH']
    f.write(b'M3D1'+struct.pack('<I',len(batches)))
    for o in batches:
        me=o.data; me.calc_loop_triangles()
        name=o.name.encode(); color=o.data.materials[0].diffuse_color[:3]
        vertices=[]; indices=[]; unique={}
        normal_matrix=o.matrix_world.to_3x3().inverted().transposed()
        for tri in me.loop_triangles:
            for loop in tri.loops:
                vert=me.vertices[me.loops[loop].vertex_index]
                co=o.matrix_world@vert.co
                no=(normal_matrix@me.corner_normals[loop].vector).normalized()
                packed=tuple(round(max(-1,min(1,v))*32767) for v in (*[x/2 for x in co],*no))
                if packed not in unique: unique[packed]=len(vertices); vertices.append(packed)
                indices.append(unique[packed])
        assert len(vertices)<65536
        f.write(struct.pack('<I',len(name))+name+struct.pack('<3fII',*color,len(vertices),len(indices)))
        for v in vertices: f.write(struct.pack('<6h',*v))
        f.write(struct.pack('<'+'H'*len(indices),*indices))
# Still previews use a simple studio, not a texture applied to the model.
scene=bpy.context.scene
scene.render.engine='CYCLES'; scene.cycles.samples=20; scene.cycles.use_denoising=False
scene.render.resolution_x=1000; scene.render.resolution_y=700; scene.render.resolution_percentage=100
scene.world.color=(.24,.24,.24)
scene.view_settings.view_transform='AgX'
groundmat=mat('studio',(.045,.06,.085),.15,.6)
bpy.ops.mesh.primitive_plane_add(size=200,location=(0,0,-.004)); bpy.context.object.data.materials.append(groundmat)
def aim(o,p): o.rotation_euler=(Vector(p)-o.location).to_track_quat('-Z','Y').to_euler()
def light(name,pos,energy,size):
    bpy.ops.object.light_add(type='AREA',location=pos); o=bpy.context.object; o.name=name; o.data.energy=energy; o.data.shape='DISK'; o.data.size=size; aim(o,(0,0,.6))
light('key',(2,-3,5),350,4); light('fill',(-2,-1,3),220,3); light('rim',(-1,3,4),450,3)
bpy.ops.object.camera_add(location=(2.5,-4,1.7)); cam=bpy.context.object; cam.data.type='ORTHO'; cam.data.ortho_scale=2.65; scene.camera=cam
for name,position in [('three_quarter',(2.4,-4,1.7)),('side',(0,-4,.92))]:
    cam.location=position; aim(cam,(0,0,.64)); scene.render.filepath=str(out/(name+'.png')); bpy.ops.render.render(write_still=True)
