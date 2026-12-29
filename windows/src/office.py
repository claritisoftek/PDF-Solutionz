"""Local OOXML conversions. Use only embedded data, never evaluate a workbook."""
import json
import re
from html import escape
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from xml.etree import ElementTree as ET
import pymupdf as pdf

HERE = Path(__file__).resolve().parent
PARTS = json.loads((HERE / 'office.json').read_text(encoding='utf-8'))


def part(name, **kwargs):
    result = PARTS[name]
    for key, value in kwargs.items():
        result = result.replace('@'+key+'@', str(value))
    return result


def records(page):
    """Use ruled table geometry where present and ordinary text lines elsewhere."""
    tables = page.find_tables().tables
    if tables:
        for table in tables:
            yield from table.extract()
        return
    for line in page.get_text('text', sort=True).splitlines():
        if line.strip():
            yield re.split(r'\s{2,}', line.strip())


def package(doc, path, kind):
    if kind == 'docx':
        f = pdf.mupdf
        writer = f.FzDocumentWriter(str(path), '', f.FzDocumentWriter.PathType_DOCX)
        try:
            for page in doc:
                device = writer.fz_begin_page(f.FzRect(*page.rect))
                f.fz_run_page(page.this, device, f.FzMatrix(), f.FzCookie())
                writer.fz_end_page()
        finally:
            writer.fz_close_document_writer()
        return
    slides = kind == 'pptx'
    tag = 'slide' if slides else 'sheet'
    main = 'ppt/presentation' if slides else 'xl/workbook'
    directory, filename = main.split('/')
    with ZipFile(path, 'w', ZIP_DEFLATED) as out:
        if slides:
            with ZipFile(HERE / 'master.zip') as master:
                for member in master.namelist():
                    out.writestr(member, master.read(member))
        out.writestr('_rels/.rels', part(tag+'Root'))
        for name, template, child in [
                ('[Content_Types].xml', 'Types', 'Type'),
                (main+'.xml', 's', 'Link'),
                (f'{directory}/_rels/{filename}.xml.rels', 'Rels', 'Rel')]:
            items = ''.join(part(tag+child, n=n, id=255+n) for n in range(1,len(doc)+1))
            out.writestr(name, part(tag+template, items=items))
        populated = False
        for n, page in enumerate(doc, 1):
            if slides:
                width, height = page.rect.width, page.rect.height
                ratio = min(12192000/width, 6858000/height)
                w, h = round(width*ratio), round(height*ratio)
                scale = 1920/max(width,height)
                jpeg = page.get_pixmap(matrix=pdf.Matrix(scale,scale)).tobytes('jpeg', jpg_quality=91)
                out.writestr(f'ppt/media/page{n}.jpg', jpeg)
                out.writestr(f'ppt/slides/_rels/slide{n}.xml.rels', part('imageRel', n=n))
                out.writestr(f'ppt/slides/slide{n}.xml', part('slide', n=n, w=w, h=h,
                    x=(12192000-w)//2, y=(6858000-h)//2))
            else:
                rows = []
                for row in records(page):
                    cells = []
                    for value in row:
                        clean = re.sub('[\x00-\x08\x0b\x0c\x0e-\x1f]', '', value or '')
                        cells.append(part('cell', text=escape(clean)))
                    rows.append('<row>'+''.join(cells)+'</row>')
                populated |= bool(rows)
                out.writestr(f'xl/worksheets/sheet{n}.xml', part('sheet',items=''.join(rows)))
        if not slides and not populated:
            raise ValueError('No selectable text was found. Use English OCR first.')


def xml(archive, path):
    data = archive.read(path)
    if b'<!DOCTYPE' in data.upper():
        raise ValueError('Unsupported Office XML declaration.')
    return ET.fromstring(data)


def strings(node):
    return ''.join(el.text or '' for el in node.iter() if el.tag.endswith('}t'))


def spreadsheet(archive):
    labels = []
    if 'xl/sharedStrings.xml' in archive.namelist():
        labels = [strings(si) for si in xml(archive,'xl/sharedStrings.xml')]
    chunks = ['<style>td{border:1px solid #8aa39b;padding:5px}table{border-collapse:collapse}</style>']
    has_data = False
    for name in sorted((s for s in archive.namelist() if re.fullmatch(r'xl/worksheets/sheet\d+.xml',s)),
                       key=lambda s: int(re.search(r'\d+',s)[0])):
        rows = []
        for row in xml(archive,name).iterfind('.//{*}row'):
            cells = []
            for c in row.findall('{*}c'):
                letters = re.match('[A-Z]+',c.get('r',''))
                column = 0
                for char in letters[0] if letters else '':
                    column = column*26+ord(char)-64
                if column > 256:
                    raise ValueError('Please use a sheet with up to 256 columns.')
                value = c.findtext('{*}v') or strings(c) or c.findtext('{*}f') or ''
                if c.get('t') == 's':
                    value = labels[int(value)]
                if value:
                    has_data = True
                cells.extend(['']*max(0,column-1-len(cells)))
                cells.append(value)
            if cells:
                rows.append(cells)
        for start in range(0,max(map(len,rows),default=0),6):
            chunks.append('<h3>'+Path(name).stem+f' · columns {start+1}–{min(start+6,max(map(len,rows)))}</h3><table>')
            for row in rows:
                chunks.append('<tr>'+''.join('<td>'+escape(v)+'</td>' for v in row[start:start+6])+'</tr>')
            chunks.append('</table>')
    if not has_data:
        raise ValueError('No readable worksheet values found.')
    return ''.join(chunks).encode()


def flow(out, data, kind):
    with pdf.open(stream=data, filetype=kind) as source:
        if source.is_reflowable:
            source.layout(width=595,height=842,fontsize=12)
        with pdf.open(stream=source.convert_to_pdf(),filetype='pdf') as converted:
            if not any(p.get_text().strip() or p.get_images() or p.get_drawings() for p in converted):
                raise ValueError('No readable content was found.')
            out.insert_pdf(converted)


def picture(out, data, wide=False):
    with pdf.open(stream=data) as image:
        if image.is_pdf or len(image)!=1:
            raise ValueError('Select JPEG or PNG images.')
        with pdf.open(stream=image.convert_to_pdf(),filetype='pdf') as converted:
            if wide:
                p = out.new_page(width=960,height=540)
                p.show_pdf_page(p.rect,converted,0)
            else:
                out.insert_pdf(converted)


def convert(files, kind, destination):
    with pdf.open() as out:
        for source in files:
            if kind == 'pictures':
                picture(out,Path(source).read_bytes())
                continue
            with ZipFile(source) as archive:
                if sum(item.file_size for item in archive.infolist())>100*1024*1024:
                    raise ValueError('Uncompressed file exceeds 100 MB.')
                if kind == 'excel':
                    flow(out,spreadsheet(archive),'html')
                elif kind == 'slides' and 'ppt/media/page1.jpg' in archive.namelist() and 'ppt/slides/slide1.xml' in archive.namelist() and b'name="Page 1"' in archive.read('ppt/slides/slide1.xml'):
                    pages = [n for n in archive.namelist() if re.fullmatch('ppt/slides/slide[0-9]+.xml',n)]
                    for n in range(1,len(pages)+1):
                        picture(out,archive.read(f'ppt/media/page{n}.jpg'),True)
                else:
                    flow(out,Path(source).read_bytes(),{'slides':'pptx','word':'docx'}[kind])
        out.save(str(destination),garbage=4,deflate=True)
