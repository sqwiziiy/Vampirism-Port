#!/usr/bin/env python3
import argparse, io, json, pathlib, zipfile, hashlib

def nested_bytes(built_path, descriptor, expected_id):
    with zipfile.ZipFile(built_path) as z:
        names=z.namelist()
        if len(names)!=len(set(names)): raise ValueError(f'duplicate entries in {built_path}')
        if 'fabric.mod.json' in names:
            meta=json.loads(z.read('fabric.mod.json'))
            if meta != descriptor: raise ValueError(f'unexpected nested descriptor in {built_path}')
            return pathlib.Path(built_path).read_bytes()
        payload=[(info,z.read(info.filename)) for info in z.infolist()]
    if descriptor.get('id')!=expected_id or descriptor.get('version')!='3.6.7':
        raise ValueError(f'wrong Loom nested descriptor: {descriptor}')
    out=io.BytesIO()
    with zipfile.ZipFile(out,'w') as z:
        for info,data in payload: z.writestr(info,data)
        z.writestr('fabric.mod.json',(json.dumps(descriptor,separators=(',',':'))+'\n').encode())
    return out.getvalue()

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--input',required=True); p.add_argument('--core',required=True); p.add_argument('--toml',required=True); p.add_argument('--output',required=True)
    a=p.parse_args(); inp=pathlib.Path(a.input).resolve(); out=pathlib.Path(a.output).resolve()
    if out.exists(): raise SystemExit('output already exists; choose a new path')
    specs={'META-INF/jars/core-3.6.7.jar':(pathlib.Path(a.core).resolve(),'com_electronwill_night-config_core'),'META-INF/jars/toml-3.6.7.jar':(pathlib.Path(a.toml).resolve(),'com_electronwill_night-config_toml')}
    replacements={}
    with zipfile.ZipFile(inp) as z:
        names=z.namelist()
        if len(names)!=len(set(names)): raise SystemExit('input JAR contains duplicate entries')
        for path,(built,expected_id) in specs.items():
            old=z.read(path)
            with zipfile.ZipFile(io.BytesIO(old)) as inner: descriptor=json.loads(inner.read('fabric.mod.json'))
            replacements[path]=nested_bytes(built,descriptor,expected_id)
        out.parent.mkdir(parents=True,exist_ok=True)
        with zipfile.ZipFile(out,'w') as target:
            for info in z.infolist(): target.writestr(info,replacements.get(info.filename,z.read(info.filename)))
    with zipfile.ZipFile(inp) as before, zipfile.ZipFile(out) as after:
        if before.namelist()!=after.namelist(): raise SystemExit('outer entry order/set changed')
        for n in before.namelist():
            if n not in replacements and before.read(n)!=after.read(n): raise SystemExit(f'unexpected outer entry change: {n}')
        if after.testzip() is not None: raise SystemExit('recombined archive failed ZIP CRC')
    print('RELINK_DEMO_OK',out,hashlib.sha256(out.read_bytes()).hexdigest())
if __name__=='__main__': main()
