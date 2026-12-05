"""Export the nine Blender item collections to NeoForge's built-in OBJ loader."""
from pathlib import Path
import bpy, bmesh, json
from mathutils import Vector

root = Path(bpy.data.filepath).parents[2]
assets = root / "cosmic-zionic/src/main/resources/assets/cosmiczionic"
folder = assets / "models/item"
deps = bpy.context.evaluated_depsgraph_get()
materials = {}
for collection in bpy.data.collections:
    if not collection.name.startswith(("Zio_Sword_", "Zio_Chestplate_")):
        continue
    _, kind, tier = collection.name.split("_", 2)
    tier = tier.lower().replace("-", "_").replace("_zionic", "")
    name = tier if tier == "hell_annihilator" else tier + "_" + kind.lower()
    if name in ("proto_zio_sword", "solaris_sword", "entropic_sword", "sgardian_sword"):
        continue  # hybrid GeckoLib item (docs/architecture/HYBRID_RENDERING.md): do not overwrite its JSON
    pivot = next(o for o in collection.objects if o.type == "EMPTY")
    sword = kind == "Sword"
    scale = .42 if sword else .53
    origin = Vector((.5,.5-.43*scale,.5)) if sword else Vector((.5,.5-1.72*scale,.5))
    lines = ["mtllib zionic_equipment.mtl", "vt 0.5 0.5"]
    offset = 1
    for obj in collection.objects:
        if obj == pivot: continue
        evaluated = obj.evaluated_get(deps)
        mesh = evaluated.to_mesh()
        bm = bmesh.new()
        bm.from_mesh(mesh)
        bmesh.ops.recalc_face_normals(bm, faces=list(bm.faces))
        bm.to_mesh(mesh)
        bm.free()
        mesh.calc_loop_triangles()
        material = mesh.materials[0]
        key = material.name.lower()
        materials[key] = material
        lines.append("usemtl " + key)
        transform = pivot.matrix_world.inverted() @ obj.matrix_world
        for vertex in mesh.vertices:
            x,y,z = transform @ vertex.co
            point = origin + Vector((x,z,-y))*scale
            lines.append("v %.6f %.6f %.6f" % tuple(point))
        for tri in mesh.loop_triangles:
            lines.append("f " + " ".join(f"{i+offset}/1" for i in tri.vertices))
        offset += len(mesh.vertices)
        evaluated.to_mesh_clear()
    assert offset > 50
    (folder / (name+".obj")).write_text("\n".join(lines)+"\n")
    path = folder / (name+".json")
    display = json.loads(path.read_text())["display"]
    model = dict(loader="neoforge:obj", model="cosmiczionic:models/item/"+name+".obj", automatic_culling=False,
                 textures={"particle":"cosmiczionic:item/sword_metal_palette","surface":"minecraft:block/white_concrete"},display=display)
    path.write_text(json.dumps(model,indent=2)+"\n")
lines = []
for key,material in materials.items():
    node = next(n for n in material.node_tree.nodes if n.type=="BSDF_PRINCIPLED")
    color = node.inputs["Base Color"].default_value
    rgb = [min(1,1.055*c**(1/2.4)-.055) if c>.0031308 else 12.92*c for c in color[:3]]
    light = min(1,node.inputs["Emission Strength"].default_value)
    lines.extend(["newmtl "+key,"Kd %.4f %.4f %.4f"%tuple(rgb),"Ka %.4f %.4f %.4f"%(light,light,light),"map_Kd surface",""])
(folder/"zionic_equipment.mtl").write_text("\n".join(lines))
print("Exported nine OBJ models")
