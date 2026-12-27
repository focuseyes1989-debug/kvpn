"""Keep the signed APK within the existing updater's 100 MiB asset limit."""
import copy,os,pathlib,subprocess,sys,zipfile
root=pathlib.Path(__file__).resolve().parent.parent
apk=pathlib.Path(sys.argv[1]).resolve();java=pathlib.Path(sys.argv[2]);limit=100*1024*1024
if apk.stat().st_size<=limit:print('APK fits updater limit');raise SystemExit(0)
work=root/'work/apk-compact';work.mkdir(parents=True,exist_ok=True)
unsigned=work/'unsigned.apk';aligned=work/'aligned.apk';signed=work/'signed.apk'
with zipfile.ZipFile(apk) as source,zipfile.ZipFile(unsigned,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as target:
 for original in source.infolist():
  name=original.filename
  if name.upper().startswith('META-INF/') and name.upper().endswith(('.RSA','.DSA','.EC','.SF','MANIFEST.MF')):continue
  info=copy.copy(original);info.extra=b'';target.writestr(info,source.read(name),compresslevel=9)
if unsigned.stat().st_size>limit-131072:raise SystemExit('Compressed APK still exceeds updater compatibility limit')
props={}
for line in (root/'signing.properties').read_text().splitlines():
 if '=' in line:
  key,value=line.split('=',1);props[key.strip()]=value.strip().replace('\\:',':').replace('\\\\','\\')
tools=pathlib.Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/build-tools/35.0.0';env=os.environ.copy();env['JAVA_HOME']=str(java);env['KVPN_COMPACT_STORE_PASS']=props['storePassword'];env['KVPN_COMPACT_KEY_PASS']=props['keyPassword']
subprocess.run([str(tools/'zipalign.exe'),'-f','-P','16','4',str(unsigned),str(aligned)],check=True,env=env)
subprocess.run([str(tools/'apksigner.bat'),'sign','--ks',str((root/props['storeFile']).resolve()),'--ks-key-alias',props['keyAlias'],'--ks-pass','env:KVPN_COMPACT_STORE_PASS','--key-pass','env:KVPN_COMPACT_KEY_PASS','--out',str(signed),str(aligned)],check=True,env=env,stdout=subprocess.DEVNULL)
subprocess.run([str(tools/'apksigner.bat'),'verify',str(signed)],check=True,env=env)
if signed.stat().st_size>limit:raise SystemExit('Signed APK exceeds updater compatibility limit')
apk.write_bytes(signed.read_bytes());print('APK recompressed and re-signed with existing certificate:',apk.stat().st_size,'bytes')
