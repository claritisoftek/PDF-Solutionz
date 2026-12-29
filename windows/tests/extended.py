"""Run with the shipped interpreter, after smoke.py has created the sample PDF."""
import datetime as dt
import json
import sys
import hashlib
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO
from tempfile import TemporaryDirectory
import pymupdf as pdf
from PIL import Image,ImageDraw
import actions,office,desktop

sys.excepthook=sys.__excepthook__
root=Path(sys.argv[1])
shared=Path(__file__).resolve().parents[2]/'shared'
source=root/'Coastal survey.pdf'
original=source.read_bytes()
cases=json.loads((shared/'cases.json').read_text())
def check(cond,name):
    if not cond:raise AssertionError(name)
    print('PASS',name,flush=True)

def identity(file):
    from cryptography import x509
    from cryptography.hazmat.primitives import serialization, hashes
    from cryptography.hazmat.primitives.asymmetric import rsa
    from cryptography.hazmat.primitives.serialization import pkcs12
    name=x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME,'Test signer')])
    now=dt.datetime.now(dt.timezone.utc)
    key=rsa.generate_private_key(public_exponent=65537,key_size=2048)
    cert=(x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
          .serial_number(x509.random_serial_number()).not_valid_before(now-dt.timedelta(days=1))
          .not_valid_after(now+dt.timedelta(days=1)).sign(key,hashes.SHA256()))
    file.write_bytes(pkcs12.serialize_key_and_certificates(b'test',key,cert,None,
                     serialization.BestAvailableEncryption(b'fixture-only')))

def draw():
    im=Image.new('RGBA',(300,80))
    ImageDraw.Draw(im).line([(0,70),(50,12),(95,60),(160,22),(178,66),(292,41)],fill='#13283c',width=5)
    out=BytesIO()
    im.save(out,format='PNG')
    return out.getvalue()

with pdf.open(source) as doc:
    def run(key,ext='pdf',**kwargs):
        dst=root/(key+'.'+ext)
        actions.produce(dst,lambda path:actions.run(doc,0,key,path,**kwargs))
        return dst
    check(desktop.pages(cases['order'],3)==[2,0,1],'shared range')
    for value in cases['invalid']:
        try:desktop.pages(value,3)
        except ValueError:continue
        raise AssertionError(value)
    check(True,'reject malformed and duplicate pages')
    with ZipFile(run('split','zip')) as z:
        check(len(z.namelist())==4 and len(pdf.open(stream=z.read('page-0001.pdf'),filetype='pdf'))==1,'split ZIP')
    for key,order,count,needle in [('order',[1,0,3,2],4,'Water levels'),('delete',[0,3],2,'Water levels'),('compress',None,4,'coast')]:
        with pdf.open(run(key,order=order)) as result:
            check(len(result)==count and needle in result[0].get_text(),key)
    for key in ('note','highlight','type','stamp','draw','watermark','redact'):
        with pdf.open(run(key,text=cases.get(key,cases['signature']),image=draw(),
                          box=cases['redaction' if key=='redact' else 'mark'])) as result:
            ix=1 if key=='watermark' else 0
            check(len(result)==4 and result[ix].get_pixmap().samples!=doc[ix].get_pixmap().samples,key)
            if key=='redact':
                check(not result[0].get_text() and not result.embfile_count()
                      and result[0].get_pixmap().pixel(70,40)==(0,0,0),'redacted text and pixels removed')
    with pdf.open(run('protect',text=cases['secret'])) as result:
        check(result.needs_pass and not result.authenticate('wrong') and result.authenticate(cases['secret'])
              and len(result)==4,'password protection')
    jpg=run('jpg','jpg')
    with Image.open(jpg) as im:check(im.format=='JPEG','JPEG export')
    office.convert([jpg,jpg],'pictures',root/'images.pdf')
    with pdf.open(root/'images.pdf') as images:check(len(images)==2,'images to PDF')
    for ext,kind in [('docx','word'),('xlsx','excel'),('pptx','slides')]:
        pack=run(ext,ext)
        with ZipFile(pack) as z:check(z.testzip() is None,'valid '+ext+' archive')
        for name in (shared/'fixtures'/('sample.'+ext),pack):
            dst=root/(name.name+'.pdf')
            office.convert([name],kind,dst)
            with pdf.open(dst) as converted:
                page=converted[0]
                if name==pack:
                    ok=len(converted)==4 and page.get_images() if kind=='slides' else 'coast' in page.get_text().lower()
                else:ok=all(word in page.get_text() for word in cases['office'])
                check(ok,name.name+' to PDF')
with TemporaryDirectory() as private:
    key=Path(private)/'test.p12'
    identity(key)
    signed=root/'signed.pdf'
    actions.produce(signed,lambda dst:actions.certify(source,dst,key,'fixture-only'))
    check(actions.check(signed)[0][1],'certificate signature')
    changed=root/'altered.pdf'
    data=bytearray(signed.read_bytes())
    data[7]=ord('5') if data[7]!=ord('5') else ord('6')
    changed.write_bytes(data)
    check(not actions.check(changed)[0][1],'altered document rejected')
check(original==source.read_bytes(),'source unchanged')
try:
    actions.produce(root/'signed.pdf',lambda dst:actions.run(None,0,'bad',dst))
except Exception:pass
check(actions.check(root/'signed.pdf')[0][1],'failed export preserves previous file')
