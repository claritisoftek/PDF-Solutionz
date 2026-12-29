from pathlib import Path
import hashlib, zipfile, subprocess,os,io,sys,re,struct
apk=Path('artifacts/PDF-Solutionz-1.0.0.apk')
with zipfile.ZipFile(apk) as z:
 assert z.testzip()==None
 print('Integrity checked',len(z.namelist()),'entries')
 assert z.read('assets/eng.traineddata')==Path('assets/eng.traineddata').read_bytes()
 for k in z.namelist():
  if k.endswith('.dex'):
   assert b'Landroid/webkit/WebView;' not in z.read(k)
 print('No WebView in DEX')
 for arch in ('arm64-v8a','x86_64','armeabi-v7a','x86'):
  linked=set()
  libs=set()
  for lib in Path('deps').glob('*/jni/'+arch+'/*.so'):
   libs.add(lib.name)
   assert z.read('lib/'+arch+'/'+lib.name)==lib.read_bytes()
   elf=subprocess.check_output(['readelf','-d',lib],text=True)
   linked.update(re.findall(r'Shared library: \[(.*?)\]',elf))
   if '64' in arch:
    for line in subprocess.check_output(['readelf','-lW',lib],text=True).splitlines():
     if line.strip().startswith("LOAD "):assert int(line.split()[-1],16)>=16384
  assert len(libs)==5
  print(arch,'System libraries:',sorted(linked-libs))
  assert not (linked-libs-{'libandroid.so','liblog.so','libz.so','libjnigraphics.so','libc.so','libdl.so','libm.so','libstdc++.so'})
 print('Native dependencies bundled. Verified 16 KB alignment for 64-bit ELF files.')
out=subprocess.check_output(['aapt','dump','permissions',apk],text=True)
print(out)
assert "uses-permission" not in out
print(apk.stat().st_size,hashlib.sha256(apk.read_bytes()).hexdigest())
