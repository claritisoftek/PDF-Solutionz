from pathlib import Path
from PIL import Image,ImageDraw
import shutil
root=Path('build/app')
for path in [*Path('src').glob('*.py'), Path('src/Notes.txt')]:shutil.copy2(path,root/path.name)
import subprocess,sys
subprocess.run([sys.executable, '../shared/materialize.py',str(root)],check=True)
src=root/'Source'
src.mkdir(exist_ok=True)
for p in ['launch.c','mark.svg','app.rc','Setup.nsi']:shutil.copy2('src/'+p,src/p)
for p in ['stage.py','prepare.py','fetch.py','dependencies.json','make-launch.sh','build.sh']:shutil.copy2(p,src/p)
icon=Image.open(root/'solutionz.png').convert('RGBA')
for name,w,h,side in [('header',150,57,42),('side',164,314,72)]:
    b=Image.new('RGB',(w,h),'white' if name=='header' else '#ddf1e8')
    if name=='side':
        draw=ImageDraw.Draw(b)
        for j in range(6):
            draw.ellipse((-135+j*6,207+j*6,165-j*6,507-j*6),outline='#9fcebc',width=2)
    i=icon.resize((side,side),Image.Resampling.LANCZOS)
    b.paste(i,((w-side-13) if name=='header' else (w-side)//2,8 if name=='header' else 88),i)
    b.save('checks/'+name+'.bmp')
paths=sorted(root.rglob('*'))
with open('checks/remove.nsh','w') as f:
    for p in [x for x in paths if x.is_file()]+sorted([x for x in paths if x.is_dir()]+[root],key=lambda x:-len(x.parts)):
        path=str(p.relative_to('build')).replace('/','\\').replace('$','$$')
        print(('Delete' if p.is_file() else 'RMDir')+r' "$INSTDIR'+'\\'+path+'"',file=f)
