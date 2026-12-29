# PDF Solutionz. Distributed under AGPL-3.0-or-later. See Licenses.
import os, sys, traceback, tempfile, csv, math
from types import SimpleNamespace
from pathlib import Path

BASE = Path(__file__).resolve().parent
os.environ['TESSDATA_PREFIX'] = str(BASE / 'tessdata')
os.environ['PYMUPDF_SUGGEST_LAYOUT_ANALYZER'] = '0'
for var in ('QT_PLUGIN_PATH','QT_QPA_PLATFORM_PLUGIN_PATH','QT_QPA_PLATFORM'):
    os.environ.pop(var, None)

def startup_error(t, e, tb):
    import ctypes
    ctypes.windll.user32.MessageBoxW(0, str(e) or t.__name__, "PDF Solutionz", 0x10)
    if sys.stderr:
        traceback.print_exception(t, e, tb)
sys.excepthook = startup_error

import pymupdf as pdf
from PySide6.QtWidgets import (QApplication, QMainWindow, QWidget, QHBoxLayout,
    QVBoxLayout, QLabel, QPushButton, QFrame, QScrollArea, QSpinBox, QListWidget,
    QListWidgetItem, QFileDialog, QMessageBox, QInputDialog, QLineEdit, QMenu,
    QStackedWidget, QAbstractItemView)
from PySide6.QtCore import Qt, QSize, QByteArray, QTimer
from PySide6.QtGui import QPixmap, QImage, QIcon, QPainter, QShortcut, QKeySequence
from PySide6.QtSvg import QSvgRenderer

C=Qt.AlignmentFlag.AlignCenter
GREEN='#126453'
INK='#173D37'
ICONS={
 'open':'M3 18V5h6l3 3h8v3 M3 19l3-8h16l-3 8z',
 'plus':'M12 5v14 M5 12h14',
 'minus':'M5 12h14',
 'prev':'M14 6l-6 6 6 6', 'next':'M10 6l6 6-6 6',
 'save':'M12 3v12m-5-5 5 5 5-5 M4 15v5h16v-5',
 'rotate':'M19 9a8 8 0 1 0 0 7 M19 4v6h-6',
 'delete':'M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7',
 'pages':'M8 3h12v14H8z M4 7v14h12',
 'merge':'M4 3h7v7H4z M4 14h7v7H4z M15 7l5 5-5 5 M20 12h-7',
 'split':'M4 7V3h6 M14 3h6v4 M20 17v4h-6 M10 21H4v-4 M2 12h4m4 0h4m4 0h4',
 'text':'M5 4h14v4M5 4v4m7-4v16m-4 0h8',
 'fit':'M3 4v16 M21 4v16 M6 12h12m-3-3 3 3-3 3 M9 9l-3 3 3 3',
 'export':'M13 4H4v16h16v-9 M11 13 20 4m-6 0h6v6',
 'info':'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 11v5M12 8v.1',
 'lock':'M6 10h12v10H6zM8 10V7a4 4 0 0 1 8 0v3M12 14v2'
}
def svg(s,w,h):
    p=QPixmap(w*2,h*2)
    p.fill(Qt.GlobalColor.transparent)
    painter=QPainter(p)
    QSvgRenderer(QByteArray(s.encode())).render(painter)
    painter.end()
    p.setDevicePixelRatio(2)
    return p

def glyph(name, color=GREEN, size=20):
    return svg(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="{ICONS[name]}" stroke="{color}" fill="none" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"/></svg>',size,size)

def label(text, name=''):
    l=QLabel(text)
    l.setTextFormat(Qt.TextFormat.PlainText)
    l.setObjectName(name)
    return l

def button(text, icon, fn, style='', tip=''):
    b=QPushButton(text)
    b.setObjectName(style)
    if icon:
        b.setIcon(QIcon(glyph(icon,'white' if style=='primary' else GREEN,18)))
        b.setIconSize(QSize(18,18))
    if fn: b.clicked.connect(lambda checked=False: fn())
    if tip:
        b.setToolTip(tip)
        b.setAccessibleName(tip)
    b.setCursor(Qt.CursorShape.PointingHandCursor)
    return b

def row(parent, margin=0, spacing=8, vertical=False):
    box=(QVBoxLayout if vertical else QHBoxLayout)(parent)
    box.setContentsMargins(margin,margin,margin,margin)
    box.setSpacing(spacing)
    return box

def pane(name=''):
    w=QFrame()
    w.setObjectName(name)
    return w

def raster(page,scale):
    pix=page.get_pixmap(matrix=pdf.Matrix(scale,scale),colorspace=pdf.csRGB,alpha=False)
    return QPixmap.fromImage(QImage(pix.samples,pix.width,pix.height,pix.stride,QImage.Format.Format_RGB888).copy())

def pages(spec,count):
    result=[]
    for part in spec.split(','):
        pair=part.strip().split('-')
        if len(pair)>2 or not all(v.strip().isdecimal() for v in pair): raise ValueError("Enter page numbers or ranges, like 1-3, 5.")
        a,b=int(pair[0]),int(pair[-1])
        if not 1<=a<=b<=count: raise ValueError(f"Use ascending ranges between 1 and {count}.")
        result.extend(range(a-1,b))
    return result

def save_pdf(doc, path):
    # Expose the streaming API only. A named handle would reopen the path.
    with path.open("w+b") as stream:
        output=SimpleNamespace(write=stream.write,seek=stream.seek,tell=stream.tell,truncate=stream.truncate)
        doc.save(output,garbage=3,deflate=True)

def export(doc, index, mode, destination, selection=None):
    path=Path(destination)
    fd, name=tempfile.mkstemp(prefix='solutionz-',suffix=path.suffix,dir=path.parent)
    os.close(fd)
    tmp=Path(name)
    try:
        if mode=='copy':
            save_pdf(doc,tmp)
        elif mode=='pages':
            with pdf.open() as out:
                for i in selection: out.insert_pdf(doc,from_page=i,to_page=i)
                save_pdf(out,tmp)
        elif mode=='png':
            page=doc[index]
            if page.rect.get_area()*(150/72)**2>50_000_000: raise ValueError("This page is too large to export at 150 dpi.")
            tmp.write_bytes(page.get_pixmap(dpi=150,alpha=False).tobytes("png"))
        elif mode=='table':
            tables=doc[index].find_tables().tables
            if not tables: raise ValueError("No table was detected on this page.")
            with tmp.open('w',newline='',encoding='utf-8-sig') as f:
                writer=csv.writer(f)
                for n,table in enumerate(tables):
                    if n: writer.writerow([])
                    for record in table.extract():
                        writer.writerow([("'"+v if v and v.lstrip().startswith(('=','+','-','@')) else v) for v in record])
        elif mode=='ocr':
            p=doc[index]
            if p.rect.get_area()*(200/72)**2>45_000_000: raise ValueError("This page is too large for OCR.")
            txt=p.get_text(textpage=p.get_textpage_ocr(language='eng',dpi=200,full=True,tessdata=str(BASE/'tessdata')))
            if not txt.strip(): raise ValueError("No text was recognized on this page.")
            tmp.write_text(txt,encoding='utf-8')
        elif mode=='text':
            with tmp.open('w',encoding='utf-8') as f:
                for n,p in enumerate(doc):
                    if n: f.write('\n\f\n')
                    f.write(p.get_text(sort=True))
            if tmp.stat().st_size<=4*(len(doc)-1):
                raise ValueError("No text was found. Try English OCR for a scanned page.")
        else: raise ValueError('Unknown output format')
        os.replace(tmp,path)
    finally:
        tmp.unlink(missing_ok=True)

STYLE="""
QWidget {font: 14px "Segoe UI", "Arial"; color:#193e38;}
QMainWindow, #home {background:#F6F8F6}
#bar, #rail {background:white}
#bar {border-bottom:1px solid #dfe6e1}
#rail {border-right:1px solid #dde3df}
#brand {font-size:20px;font-weight:700;letter-spacing:-.7px;}
#headline {font-size:32px;font-weight:700;letter-spacing:-1px;}
#name {font-weight:600;font-size:14px}
#subtitle {color:#5C716C;font-size:15px}
#fine {color:#59706a;font-size:13px}
#count {font-size:12px;font-weight:600;letter-spacing:1.4px;color:#627b73}
QPushButton {background:white; color:#16483f; font-weight:600; padding:8px 13px; border:1px solid #cddad3; border-radius:7px;}
QPushButton:hover, QPushButton#flat:hover {background:#e1f1e9;border-color:#b2dace}
QPushButton:pressed {background:#d4e8db}
QPushButton#primary {background:#126453;color:white;border:1px solid #126453;}
QPushButton#primary:hover {background:#0b5345}
QPushButton#flat {background:transparent;border:1px solid transparent;padding:6px}
QPushButton#action {padding:15px 18px;border-radius:10px}
QPushButton:disabled {color:#95a6a1}
QPushButton::menu-indicator {image:none}
QPushButton:focus {border:1px solid #32977E}
#drop {background:#FFFFFF;border:2px dashed #bed4ca;border-radius:22px}
#board, #paper {background:#E5EBE8;border:0}
#paper {border:1px solid #d0d7d4}
QListWidget {background:white;border:0;outline:none;padding:5px}
QListWidget::item {padding:8px;border-radius:6px;margin:3px;color:#4d6761}
QListWidget::item:selected {background:#dff3e9;color:#115344}
QListWidget::item:hover {background:#eff7f3}
QSpinBox {padding:4px;border:1px solid #ccd9d3;border-radius:5px;background:white;}
QStatusBar {background:white; border-top:1px solid #dae4de}
QStatusBar::item {border:0}
QMenu {background:white;border:1px solid #ceded6;padding:5px}
QMenu::item {padding:8px 24px 8px 14px}
QMenu::item:selected {background:#ddf0e7}
QToolTip {color:white;background:#153f38;padding:4px}
"""

class Desk(QMainWindow):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("PDF Solutionz")
        self.setMinimumSize(900,610)
        self.resize(1120,780)
        self.setAcceptDrops(True)
        self.doc=None
        self.filename=None
        self.source_paths=set()
        self.dirty=False
        self.encrypted=False
        self.index=0
        self.zoom=0
        self.resizeTimer=QTimer(self)
        self.resizeTimer.setSingleShot(True)
        self.resizeTimer.timeout.connect(self.draw)
        self.thumbTimer=QTimer(self)
        self.thumbTimer.timeout.connect(self.thumb)
        container=QWidget()
        self.setCentralWidget(container)
        layout=row(container,0,0,True)
        top=pane("bar")
        top.setFixedHeight(72)
        layout.addWidget(top)
        tb=row(top,0,10)
        tb.setContentsMargins(24,0,24,0)
        logo=label('')
        logo.setPixmap(QPixmap(str(BASE/'solutionz.png')).scaledToWidth(38,Qt.TransformationMode.SmoothTransformation))
        tb.addWidget(logo)
        tb.addWidget(label("PDF Solutionz","brand"))
        tb.addSpacing(20)
        self.filenameLabel=label('','name')
        tb.addWidget(self.filenameLabel,1)
        tb.addWidget(button(' Open','open',self.openfile,tip='Open a PDF   Ctrl+O'))
        self.addbtn=button(" Add PDF","plus",self.append)
        self.savebtn=button(" Save as","save",lambda:self.save('copy'),'primary','Save a PDF copy   Ctrl+S')
        for b in (self.addbtn,self.savebtn):
            tb.addWidget(b)
            b.hide()
        tb.addWidget(button("","info",self.about,'flat','About PDF Solutionz'))
        self.stack=QStackedWidget()
        layout.addWidget(self.stack,1)
        self.stack.addWidget(self.home())
        self.stack.addWidget(self.viewer())
        self.statusBar().setSizeGripEnabled(False)
        self.statusBar().hide()
        for key,fn in [('Ctrl+O',self.openfile),('Ctrl+S',lambda:self.save('copy')),('Ctrl+=',lambda:self.magnify(1.2)),('Ctrl+-',lambda:self.magnify(1/1.2)),('Ctrl+0',lambda:self.magnify(0)),('PgDown',lambda:self.go(self.index+1)),('PgUp',lambda:self.go(self.index-1)),('Ctrl+R',self.rotate),('Ctrl+W',self.reset)]:
            QShortcut(QKeySequence(key),self,activated=fn)
    def home(self):
        w=pane("home")
        box=row(w,12,20,True)
        box.addStretch(3)
        area=pane("drop")
        area.setFixedSize(662,328)
        a=row(area,0,7,True)
        a.addStretch()
        art=label('')
        art.setPixmap(svg('''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 180 100">
        <ellipse cx="90" cy="89" rx="67" ry="6" fill="#E5F2EA"/>
        <g transform="rotate(-15 90 60)"><rect x="49" y="14" width="57" height="72" rx="6" fill="#96DAB8" stroke="#26896A" stroke-width="2"/></g>
        <g transform="rotate(8 98 50)"><path d="M75 7H112L129 24V79Q129 85 123 85H75Q69 85 69 79V13Q69 7 75 7Z" fill="#FFFEF9" stroke="#174F42" stroke-width="2.5"/>
        <path d="M111 8V24H128" fill="#CAEAD8" stroke="#174F42" stroke-width="2"/>
        <path d="M81 34H115M81 43H106M81 52H111" stroke="#8AB7A1" stroke-linecap="round" stroke-width="3"/>
        <rect x="81" y="60" width="35" height="17" rx="4" fill="#136653"/>
        <text x="98" y="72" fill="white" font-size="11" font-weight="bold" font-family="Arial" text-anchor="middle">PDF</text></g>
        <path d="M35 24H23M29 18V30M149 62H161M155 56V68" stroke="#DE9D44" stroke-width="3" stroke-linecap="round"/></svg>''',180,100))
        a.addWidget(art,0,C)
        a.addWidget(label("Drop a PDF here","headline"),0,C)
        a.addWidget(label("View pages, combine files or export the content you need.","subtitle"),0,C)
        a.addSpacing(13)
        start=button("  Choose a PDF","open",self.openfile,"primary")
        start.setFixedSize(184,44)
        a.addWidget(start,0,C)
        a.addStretch()
        box.addWidget(area,0,C)
        actions=QWidget()
        ab=row(actions,0,12)
        for text,icon,fn in [('Combine PDFs','merge',self.combine),('Extract pages','split',lambda:self.quick('pages')),('Export text','text',lambda:self.quick('text'))]:
            b=button('  '+text,icon,fn,'action')
            b.setFixedWidth(213)
            ab.addWidget(b)
        box.addWidget(actions,0,C)
        box.addStretch(4)
        foot=QWidget()
        fb=row(foot)
        lock=label('')
        lock.setPixmap(glyph('lock','#628078',15))
        fb.addWidget(lock)
        fb.addWidget(label('Files stay on this computer. No connection required.','fine'))
        box.addWidget(foot,0,C)
        box.addSpacing(6)
        return w
    def viewer(self):
        view=QWidget()
        outer=row(view,0,0,True)
        tools=pane('bar')
        tools.setFixedHeight(59)
        outer.addWidget(tools)
        bar=row(tools,0,4)
        bar.setContentsMargins(18,0,18,0)
        self.prev=button('','prev',lambda:self.go(self.index-1),'flat','Previous page   PgUp')
        self.next=button('','next',lambda:self.go(self.index+1),'flat','Next page   PgDown')
        bar.addWidget(self.prev)
        self.number=QSpinBox()
        self.number.setAlignment(C)
        self.number.setFixedWidth(65)
        self.number.setButtonSymbols(QSpinBox.ButtonSymbols.NoButtons)
        self.number.setKeyboardTracking(False)
        self.number.valueChanged.connect(lambda n:self.go(n-1))
        bar.addWidget(self.number)
        self.total=label('','fine')
        bar.addWidget(self.total)
        bar.addWidget(self.next)
        bar.addStretch()
        bar.addWidget(button('','minus',lambda:self.magnify(1/1.2),'flat','Zoom out'))
        self.percent=label('')
        self.percent.setAlignment(C)
        self.percent.setFixedWidth(58)
        bar.addWidget(self.percent)
        bar.addWidget(button('','plus',lambda:self.magnify(1.2),'flat','Zoom in'))
        bar.addWidget(button('Fit page','fit',lambda:self.magnify(0),'flat','Fit page   Ctrl+0'))
        bar.addStretch()
        bar.addWidget(button(" Rotate","rotate",self.rotate,'flat','Rotate clockwise   Ctrl+R'))
        self.removebtn=button('','delete',self.remove,'flat','Delete this page')
        bar.addWidget(self.removebtn)
        bar.addSpacing(8)
        bar.addWidget(button(" Extract","split",lambda:self.save('pages'),tip='Save a page range as PDF'))
        menu=QMenu(view)
        for mode,desc in [('text','All text (.txt)'),('png','Current page (.png)'),('table','Tables on this page (.csv)'),('ocr','English OCR on this page (.txt)')]:
            menu.addAction(desc,lambda checked=False,m=mode:self.save(m))
        exp=button(' Export  ▾','export',None)
        exp.setMenu(menu)
        bar.addWidget(exp)
        mid=QWidget()
        outer.addWidget(mid,1)
        body=row(mid,0,0)
        rail=pane('rail')
        rail.setFixedWidth(164)
        body.addWidget(rail)
        nav=row(rail,0,0,True)
        title=label('PAGES','count')
        title.setContentsMargins(20,15,0,8)
        nav.addWidget(title)
        self.list=QListWidget()
        self.list.setIconSize(QSize(72,85))
        self.list.setVerticalScrollMode(QAbstractItemView.ScrollMode.ScrollPerPixel)
        self.list.currentRowChanged.connect(self.go)
        self.list.verticalScrollBar().valueChanged.connect(lambda:self.thumbTimer.start(55))
        nav.addWidget(self.list)
        nav.addWidget(button("Close PDF","",self.reset,"flat","Close document   Ctrl+W"))
        self.scroll=QScrollArea()
        self.scroll.setObjectName('board')
        self.scroll.setAlignment(C)
        self.paper=label('','paper')
        self.paper.setAlignment(C)
        self.scroll.setWidget(self.paper)
        body.addWidget(self.scroll,1)
        return view
    def about(self):
        QMessageBox.about(self,'About PDF Solutionz','PDF Solutionz 1.0\n\nAn independent desktop app powered by PyMuPDF '+pdf.VersionBind+' and MuPDF '+pdf.VersionFitz+'.\n\nCtrl+O    Open a PDF\nCtrl+S    Save a copy\nCtrl+R    Rotate a page\nCtrl+0    Fit the page\nPgUp / PgDown    Navigate\n\nSee the Licenses folder for source and license details.')
    def prompt(self):
        if not self.dirty: return True
        opt=QMessageBox.StandardButton
        ans=QMessageBox.question(self,'Unsaved changes','Save a copy before closing?', opt.Save|opt.Discard|opt.Cancel,opt.Save)
        return ans==opt.Discard or (ans==opt.Save and self.save('copy'))
    def closeEvent(self,event):
        if self.prompt(): event.accept()
        else: event.ignore()
    def reset(self):
        if not self.doc or not self.prompt(): return
        self.thumbTimer.stop()
        self.doc.close()
        self.doc=None
        self.dirty=False
        self.addbtn.hide()
        self.savebtn.hide()
        self.stack.setCurrentIndex(0)
        self.filenameLabel.clear()
        self.statusBar().hide()
        self.setWindowTitle('PDF Solutionz')
        self.paper.clear()
    def read(self,path):
        d=pdf.open(path)
        try:
            if not d.is_pdf: raise ValueError('Please choose a PDF file.')
            locked=d.needs_pass
            if locked:
                pw,ok=QInputDialog.getText(self,'Password required',Path(path).name,QLineEdit.EchoMode.Password)
                if not ok: d.close(); return None,False
                if not d.authenticate(pw): raise ValueError('The password did not unlock the PDF.')
            if not len(d): raise ValueError('The file has no pages.')
            return d,locked
        except Exception:
            d.close()
            raise
    def openfile(self,path=None):
        if not path: path=QFileDialog.getOpenFileName(self,'Open a PDF','','PDF documents (*.pdf)')[0]
        if not path or not self.prompt(): return False
        try:
            doc,locked=self.read(path)
            if doc is None: return False
        except Exception as e:
            QMessageBox.warning(self,'Cannot open PDF',str(e)); return False
        if self.doc: self.doc.close()
        self.doc=doc
        self.encrypted=locked
        self.filename=Path(path)
        self.source_paths={self.filename.resolve()}
        self.dirty=False
        self.zoom=0
        self.stack.setCurrentIndex(1)
        self.addbtn.show()
        self.savebtn.show()
        self.statusBar().show()
        self.reload(0)
        return True
    def combine(self):
        paths=QFileDialog.getOpenFileNames(self,'Choose PDFs to combine','','PDF documents (*.pdf)')[0]
        if paths and self.openfile(paths[0]):
            if len(paths)>1: self.append(paths[1:])
            else: self.append()
    def quick(self,mode):
        if self.openfile(): self.save(mode)
    def append(self,paths=None):
        if paths is None: paths=QFileDialog.getOpenFileNames(self,'Add PDFs at the end','','PDF documents (*.pdf)')[0]
        if not paths:return
        before=len(self.doc)
        for path in paths:
            try:
                other,locked=self.read(path)
                if other is None: break
                with other: self.doc.insert_pdf(other)
                self.source_paths.add(Path(path).resolve())
                self.encrypted|=locked
            except Exception as e:
                QMessageBox.warning(self,'Cannot add PDF',str(e)); break
        if len(self.doc)>before:
            self.dirty=True
            self.reload(before)
    def rotate(self):
        if not self.doc:return
        pg=self.doc[self.index]
        pg.set_rotation((pg.rotation+90)%360)
        self.dirty=True
        self.list.item(self.index).setIcon(QIcon())
        self.go(self.index)
        self.thumbTimer.start(40)
    def remove(self):
        if not self.doc or len(self.doc)<2:return
        if QMessageBox.question(self,'Delete page',f'Remove page {self.index+1} from the working copy?')==QMessageBox.StandardButton.Yes:
            self.doc.delete_page(self.index)
            self.dirty=True
            self.reload(min(len(self.doc)-1,self.index))
    def reload(self,i):
        self.list.blockSignals(True)
        self.number.blockSignals(True)
        self.number.setRange(1,len(self.doc))
        self.list.clear()
        for n in range(len(self.doc)):
            item=QListWidgetItem(str(n+1))
            item.setSizeHint(QSize(124,104))
            self.list.addItem(item)
        self.list.blockSignals(False)
        self.number.blockSignals(False)
        self.total.setText(f' / {len(self.doc)}')
        self.removebtn.setEnabled(len(self.doc)>1)
        self.go(i)
        self.thumbTimer.start(40)
        self.resizeTimer.start(60)
    def thumb(self):
        if not self.doc:
            self.thumbTimer.stop(); return
        start=max(0,self.list.indexAt(self.list.viewport().rect().topLeft()+self.list.viewport().rect().center()*0.06).row())
        for i in range(start,min(len(self.doc),start+self.list.height()//96+3)):
            item=self.list.item(i)
            if item.icon().isNull():
                try:
                    p=self.doc[i]
                    pix=raster(p,min(72/max(p.rect.width,1),85/max(p.rect.height,1)))
                    icon=QIcon(pix)
                    icon.addPixmap(pix,QIcon.Mode.Selected)
                    item.setIcon(icon)
                except Exception: item.setIcon(QIcon(glyph('pages')))
                return
        self.thumbTimer.stop()
    def go(self,i):
        if not self.doc or i<0 or i>=len(self.doc):return
        self.index=i
        for item,fun,val in ((self.number,self.number.setValue,i+1),(self.list,self.list.setCurrentRow,i)):
            item.blockSignals(True)
            fun(val)
            item.blockSignals(False)
        self.prev.setEnabled(i>0)
        self.next.setEnabled(i+1<len(self.doc))
        self.draw()
        self.scroll.verticalScrollBar().setValue(0)
        self.scroll.horizontalScrollBar().setValue(self.scroll.horizontalScrollBar().maximum()//2)
        self.title()
        self.statusBar().showMessage(f'    Page {i+1} of {len(self.doc)}     •     '+('Unsaved changes' if self.dirty else 'Original file unchanged'))
    def title(self):
        name=self.filename.name+('  *' if self.dirty else '')
        self.setWindowTitle(name+'  —  PDF Solutionz')
        self.filenameLabel.setText(self.filenameLabel.fontMetrics().elidedText(name,Qt.TextElideMode.ElideMiddle,max(155,self.width()-720)))
        self.filenameLabel.setToolTip(str(self.filename))
    def resizeEvent(self,e):
        super().resizeEvent(e)
        if self.doc:
            self.title()
            self.resizeTimer.start(90)
            self.thumbTimer.start(85)
    def magnify(self,factor):
        if not self.doc: return
        self.zoom=min(5,max(.08,self.scale*factor)) if factor else 0
        self.draw()
    def draw(self):
        if not self.doc:return
        self.scale=1
        try:
            p=self.doc[self.index]
            w,h=max(1,p.rect.width),max(1,p.rect.height)
            s=self.zoom or max(.001,min((self.scroll.width()-54)/w,(self.scroll.height()-46)/h))
            res=self.devicePixelRatioF()
            self.scale=min(s,math.sqrt(16000000/(w*h))/res,15000/max(w,h)/res)
            img=raster(p,self.scale*res)
            img.setDevicePixelRatio(res)
            self.paper.setPixmap(img)
            self.paper.resize(img.deviceIndependentSize().toSize()+QSize(2,2))
            self.percent.setText(f'{self.scale*100:.0f}%')
        except Exception as e:
            self.paper.setText('Unable to display this page.\n'+str(e))
            self.paper.adjustSize()
    def save(self,mode):
        if not self.doc:return False
        ext={'copy':'pdf','pages':'pdf','png':'png','text':'txt','table':'csv','ocr':'txt'}[mode]
        selection=None
        if mode=='pages':
            value,ok=QInputDialog.getText(self,'Extract pages',f'Choose from 1 to {len(self.doc)}. For example, 1-3, 5',text=str(self.index+1))
            if not ok:return False
            try: selection=pages(value,len(self.doc))
            except ValueError as e: QMessageBox.warning(self,'Check page range',str(e));return False
        if self.encrypted and QMessageBox.question(self,'Export unlocked file','This copy will have no password. Continue?')!=QMessageBox.StandardButton.Yes:return False
        suffix={'copy':'copy','pages':'selection','text':'text'}.get(mode,f'{mode}-{self.index+1}')
        suggested=self.filename.with_name(self.filename.stem+'-'+suffix+'.'+ext)
        dst=QFileDialog.getSaveFileName(self,'Save a copy',str(suggested),f'{ext.upper()} (*.{ext})')[0]
        if not dst:return False
        path=Path(dst)
        if path.suffix.lower()!='.'+ext:
            path=Path(dst+'.'+ext)
            if path.exists() and QMessageBox.question(self,'Replace file?',str(path))!=QMessageBox.StandardButton.Yes:return False
        if path.resolve() in self.source_paths:
            QMessageBox.warning(self,'Choose a new name','Choose another file to keep the original PDF intact.')
            return False
        if mode=='copy' and self.encrypted is False and self.doc.get_sigflags()>0:
            if QMessageBox.question(self,'Signed document','Rewriting a signed PDF can invalidate its signatures. Save a separate copy?')!=QMessageBox.StandardButton.Yes:return False
        self.statusBar().showMessage('    Exporting…')
        QApplication.setOverrideCursor(Qt.CursorShape.WaitCursor)
        try:
            export(self.doc,self.index,mode,path,selection)
        except Exception as e:
            self.statusBar().showMessage('    Export canceled')
            QApplication.restoreOverrideCursor()
            QMessageBox.warning(self,'Cannot export',str(e));return False
        QApplication.restoreOverrideCursor()
        if mode=='copy':
            self.dirty=False
            self.title()
        self.statusBar().showMessage('    Saved   '+str(path))
        return True
    def dragEnterEvent(self,event):
        if any(s.toLocalFile().lower().endswith('.pdf') for s in event.mimeData().urls()):event.acceptProposedAction()
    def dropEvent(self,event):
        files=[s.toLocalFile() for s in event.mimeData().urls() if s.toLocalFile().lower().endswith('.pdf')]
        if files and self.openfile(files[0]) and len(files)>1:self.append(files[1:])
        event.acceptProposedAction()

def application():
    import ctypes
    ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID('PDFSolutionz.Desktop')
    app=QApplication(['PDF Solutionz'])
    app.setApplicationName('PDF Solutionz')
    app.setApplicationVersion('1.0.0')
    app.setStyle('Fusion')
    app.setWindowIcon(QIcon(str(BASE/'solutionz.ico')))
    app.setStyleSheet(STYLE)
    return app

if __name__=='__main__':
    app=application()
    win=Desk()
    win.show()
    if len(sys.argv)>1:QTimer.singleShot(0,lambda: win.openfile(sys.argv[1]))
    sys.exit(app.exec())
