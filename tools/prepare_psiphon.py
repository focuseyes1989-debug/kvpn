import hashlib,io,os,pathlib,subprocess,sys,urllib.request,zipfile
root=pathlib.Path(__file__).resolve().parent.parent
props=dict(line.split('=',1) for line in (root/'psiphon/artifact.properties').read_text().splitlines() if '=' in line)
source=root/'app/libs/psiphon-upstream.aar'
if not source.exists():
 source.parent.mkdir(exist_ok=True)
 with urllib.request.urlopen(props['url'],timeout=30) as response:source.write_bytes(response.read())
if hashlib.sha256(source.read_bytes()).hexdigest()!=props['sha256']:raise SystemExit('Psiphon upstream AAR checksum mismatch')
engine=root/'app/libs/kvpnengine.aar';pin=dict(line.split('=',1) for line in (root/'android-engine/artifact.properties').read_text().splitlines() if '=' in line)
if hashlib.sha256(engine.read_bytes()).hexdigest()!=pin['sha256']:raise SystemExit('Engine upstream AAR checksum mismatch')
work=root/'work/psiphon-prepared';work.mkdir(parents=True,exist_ok=True)
java=pathlib.Path(sys.argv[1])/'bin';suffix='.exe' if os.name=='nt' else '';exports='java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED'
subprocess.run([str(java/('javac'+suffix)),'--add-exports',exports,'-d',str(work),str(root/'tools/PsiphonRuntimeTool.java')],check=True)
with zipfile.ZipFile(engine) as outer:
 with zipfile.ZipFile(io.BytesIO(outer.read('classes.jar'))) as classes:(work/'Seq.class').write_bytes(classes.read('go/Seq.class'))
subprocess.run([str(java/('java'+suffix)),'--add-exports',exports,'-cp',str(work),'PsiphonRuntimeTool',str(work/'Seq.class'),str(work/'Seq-patched.class')],check=True)
def build(src,dest,psiphon):
 result=io.BytesIO()
 with zipfile.ZipFile(src) as outer,zipfile.ZipFile(result,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as out:
  for name in sorted(outer.namelist()):
   if name.endswith('/'):continue
   data=outer.read(name)
   if name=='classes.jar':
    jar=io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(data)) as original,zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as modified:
     for entry in sorted(original.namelist()):
      if entry.endswith('/') or psiphon and entry.startswith('go/'):continue
      content=(work/'Seq-patched.class').read_bytes() if not psiphon and entry=='go/Seq.class' else original.read(entry)
      info=zipfile.ZipInfo(entry,(2026,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;modified.writestr(info,content)
    data=jar.getvalue()
   info=zipfile.ZipInfo(name,(2026,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;out.writestr(info,data)
 target=root/dest
 if not target.exists() or target.read_bytes()!=result.getvalue():target.write_bytes(result.getvalue())
 print(target.name,hashlib.sha256(result.getvalue()).hexdigest())
build(engine,'app/libs/kvpnengine-runtime.aar',False);build(source,'app/libs/psiphon.aar',True)
