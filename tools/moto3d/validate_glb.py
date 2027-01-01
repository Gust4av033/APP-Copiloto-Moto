"""Check the pilot GLB's local packaging and paint contract with stdlib only."""
import json, struct, sys
from pathlib import Path
p=Path(sys.argv[1])
raw=p.read_bytes()
magic, version, size=struct.unpack_from('<4sII',raw)
assert (magic,version,size)==(b'glTF',2,len(raw))
n,kind=struct.unpack_from('<I4s',raw,12)
assert kind==b'JSON'
d=json.loads(raw[20:20+n])
binary_len,binary_kind=struct.unpack_from('<I4s',raw,20+n)
assert binary_kind==b'BIN\0' and 28+n+binary_len==len(raw)
assert d['asset']['version']=='2.0'
assert len(d['buffers'])==1 and 'uri' not in d['buffers'][0]
assert d['buffers'][0]['byteLength']<=binary_len
assert not d.get('images') and not d.get('animations') and not d.get('cameras')
for v in d['bufferViews']:
    assert v['buffer']==0 and v.get('byteOffset',0)+v['byteLength']<=binary_len
expected={'tank','side_panels','front_fender','front_cowl'}
paint_nodes={}
for node in d['nodes']:
    part=node.get('extras',{}).get('paint_part_id')
    if part:
        assert part not in paint_nodes
        primitives=d['meshes'][node['mesh']]['primitives']
        assert all(d['materials'][prim['material']]['name']==part for prim in primitives)
        paint_nodes[part]=node
assert set(paint_nodes)==expected
for m in d['meshes']:
    for prim in m['primitives']:
        assert prim.get('mode',4)==4
        assert 'POSITION' in prim['attributes'] and 'NORMAL' in prim['attributes']
triangles=sum(d['accessors'][prim['indices']]['count']//3 for m in d['meshes'] for prim in m['primitives'])
assert triangles<60000 and len(d['meshes'])<=20 and len(raw)<2_000_000
print(f'GLB 2.0 PASS: {len(raw)} bytes; {len(d["nodes"])} nodes; {triangles} triangles; paint IDs {sorted(paint_nodes)}; no network assets.')
