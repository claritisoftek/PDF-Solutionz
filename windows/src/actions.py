"""Exports create a separate file and replace it atomically after success."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import os
import tempfile
import math
import pymupdf as pdf
import office


def produce(path, job):
    path = Path(path)
    fd, name = tempfile.mkstemp(prefix='solutionz-',suffix=path.suffix,dir=path.parent)
    os.close(fd)
    tmp = Path(name)
    try:
        job(tmp)
        if not tmp.stat().st_size:
            raise ValueError("The export was empty.")
        os.replace(tmp,path)
    finally:
        tmp.unlink(missing_ok=True)


def certify(source, target, identity, password):
    from pyhanko.sign import signers
    from pyhanko.pdf_utils.incremental_writer import IncrementalPdfFileWriter
    from uuid import uuid4
    signer = signers.SimpleSigner.load_pkcs12(str(identity),passphrase=password.encode())
    if signer is None:
        raise ValueError('Check the signing ID and password.')
    meta = signers.PdfSignatureMetadata(field_name='Approval_'+uuid4().hex, md_algorithm='sha256')
    with open(source,'rb') as stream, target.open('wb') as result:
        signers.sign_pdf(IncrementalPdfFileWriter(stream), meta, signer=signer, output=result)
    if not any(ok for _,ok in check(target)):
        raise ValueError('Could not confirm the new signature.')


def check(source):
    from pyhanko.pdf_utils.reader import PdfFileReader
    from pyhanko.sign.validation import validate_pdf_signature
    from pyhanko.sign.validation.status import SignatureCoverageLevel
    from pyhanko_certvalidator import ValidationContext
    results = []
    with open(source,'rb') as stream:
        reader = PdfFileReader(stream)
        for embedded in reader.embedded_signatures:
            # Only claim integrity. No online certificate or revocation lookups.
            ctx = ValidationContext(trust_roots=[],allow_fetching=False)
            status = validate_pdf_signature(embedded,signer_validation_context=ctx)
            valid = status.valid and status.intact and status.coverage==SignatureCoverageLevel.ENTIRE_FILE
            results.append((status.signing_cert.subject.human_friendly, bool(valid)))
    return results


def region(page, box):
    r = page.rect
    x0, y0, x1, y1 = box
    if not (0 <= x0 < x1 <= 1 and 0 <= y0 < y1 <= 1):
        raise ValueError('Drag a rectangle within the page.')
    return pdf.Rect(r.width*x0,r.height*y0,r.width*x1,r.height*y1)


def scrub(doc, index, box, target):
    """New image-only document, without metadata, layers or the original streams."""
    with pdf.open() as out:
        for n,page in enumerate(doc):
            r = page.rect
            scale = min(3,3200/max(r.width,r.height))
            pix = page.get_pixmap(matrix=pdf.Matrix(scale,scale),alpha=False,colorspace=pdf.csRGB)
            if n == index:
                area = region(page,box)*pdf.Matrix(scale,scale)
                if not pix.set_rect(area.irect,(0,0,0)):
                    raise ValueError('The selected region is outside the page.')
            dest = out.new_page(width=r.width,height=r.height)
            dest.insert_image(dest.rect,pixmap=pix,keep_proportion=False)
        out.save(str(target),garbage=4,deflate=True)


def run(doc,index,key,dst,*,text='',box=None,image=None,order=None):
    if key in ('xlsx','pptx','docx','jpg','redact') and not doc.permissions & pdf.PDF_PERM_COPY:
        raise ValueError('Copying is restricted in this document.')
    if key in ('xlsx','pptx','docx'):
        return office.package(doc,dst,key)
    if key=='jpg':
        page=doc[index]
        s=min(2.5,3200/max(page.rect.width,page.rect.height))
        dst.write_bytes(page.get_pixmap(matrix=pdf.Matrix(s,s)).tobytes("jpeg",jpg_quality=92))
        return
    if key=='redact':
        return scrub(doc,index,box,dst)
    if key=='split':
        with ZipFile(dst,'w',ZIP_DEFLATED) as out:
            for n in range(len(doc)):
                with pdf.open() as single:
                    single.insert_pdf(doc,from_page=n,to_page=n)
                    out.writestr(f'page-{n+1:04d}.pdf',single.tobytes(garbage=4,deflate=True))
        return

    # Work on a clone, including any unsaved changes in the reader.
    with pdf.open(stream=doc.tobytes(),filetype='pdf') as result:
        if key in ('order','delete'):
            if not order or len(order)!=len(set(order)) or not set(order)<=set(range(len(doc))):
                raise ValueError('Enter each selected page only once.')
            if key=='order' and len(order)!=len(doc):
                raise ValueError('Include every page exactly once.')
            if key=='delete':
                order = [i for i in range(len(doc)) if i not in order]
                if not order:
                    raise ValueError('Keep at least one page.')
            result.select(order)
        elif key=='protect':
            if not 8<=len(text.encode())<=32 or not text.isascii() or not text.isprintable():
                raise ValueError('Use 8 to 32 printable ASCII characters.')
            result.save(str(dst),garbage=4,deflate=True,encryption=pdf.PDF_ENCRYPT_AES_256,
                        user_pw=text,owner_pw=text)
            return
        elif key=='watermark':
            for page in result:
                r=page.rect
                bounds=pdf.Rect(r.width*.06,r.height*.435,r.width*.94,r.height*.565)
                size=min(bounds.width*.94/pdf.get_text_length(text,fontname='hebo',fontsize=1),r.height*.063)
                if page.insert_textbox(bounds*page.derotation_matrix,text,fontsize=size,fontname='hebo',
                      align=1,rotate=page.rotation,color=(.05,.37,.28),fill_opacity=.33)<0:
                    raise ValueError("Choose a shorter watermark.")
        elif key!='compress':
            page=result[index]
            rect=region(page,box)*page.derotation_matrix
            if key=='highlight':
                annot=page.add_highlight_annot(rect)
                annot.set_colors(stroke=(1,.79,.18))
                annot.update()
            elif key=='note':
                size=min(18,rect.height*.52,rect.width/(len(text)*.75+1))
                if size<5:
                    raise ValueError('Choose a larger area or shorter text.')
                annot=page.add_freetext_annot(rect,text,fontsize=size,text_color=(0,.25,.17),
                                             fill_color=(.84,.98,.92),rotate=page.rotation)
                annot.update()
            elif key in ('draw','stamp','type'):
                page.insert_image(rect,stream=image,rotate=page.rotation,keep_proportion=True)
            else:
                raise ValueError('Unknown tool.')
        result.save(str(dst),garbage=4,deflate=True,deflate_images=True,deflate_fonts=True,use_objstms=1)
