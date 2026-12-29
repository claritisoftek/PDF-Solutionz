"""Native tool library, placement preview, signature pad and theme preferences."""
from pathlib import Path
import json
import traceback
from PySide6.QtCore import Qt,QByteArray,QBuffer,QIODevice,QRect,QSettings,QTimer
from PySide6.QtGui import QColor,QFont,QImage,QPainter,QPen,QPalette,QPixmap,QIcon
from PySide6.QtWidgets import (QApplication,QWidget,QDialog,QLabel,QLineEdit,QInputDialog,
    QDialogButtonBox,QPushButton,QVBoxLayout,QHBoxLayout,QGridLayout,QFileDialog,
    QMessageBox,QScrollArea,QFrame)
import actions
import office

BASE=Path(__file__).resolve().parent
CONFIG=json.loads((BASE/'features.json').read_text(encoding='utf8'))
GROUPS=CONFIG['groups']
LABELS={key:title for group in GROUPS.values() for key,title in group.items()}
IMPORTS={'pictures':'Images (*.jpg *.jpeg *.png)','word':'Word (*.docx)','excel':'Excel (*.xlsx)','slides':'PowerPoint (*.pptx)'}
CENTER=Qt.AlignmentFlag.AlignCenter
SETTINGS=QSettings('PDF Solutionz','PDF Solutionz')
def colors():
    return CONFIG['theme'][SETTINGS.value('theme','light')]

def theme(app):
    c=colors()
    pal=QPalette()
    for role,token in [('Window','canvas'),('WindowText','ink'),('Base','surface'),('Button','surface'),
                       ('Text','ink'),('ButtonText','ink'),('Highlight','accent'),('HighlightedText','onAccent'),
                       ('ToolTipBase','surface'),('ToolTipText','ink'),('PlaceholderText','muted')]:
        pal.setColor(getattr(QPalette.ColorRole,role),QColor(c[token]))
    app.setPalette(pal)
    app.setStyleSheet("""
    QWidget {font:14px 'Segoe UI',Arial;color:@ink;}
    QMainWindow,QDialog,#home,QStatusBar {background:@canvas;}
    QFrame#bar,#rail,QMenu,QListWidget,QToolTip {background:@surface;}
    #bar {border-bottom:1px solid @border;}
    #rail {border-right:1px solid @border;}
    #brand {font-size:20px;font-weight:700;letter-spacing:-.6px;}
    #name {font-weight:600;}
    #subtitle,#fine,#count {color:@muted;}
    #fine {font-size:13px;}
    #count {font-size:12px;font-weight:700;letter-spacing:1.3px;}
    #heading {font-size:21px;font-weight:700;}
    #hero {background:#202D30;border-radius:22px;}
    #heroTitle {color:white;font-size:34px;font-weight:700;letter-spacing:-1px;}
    #heroHint {color:#D1E4E0;font-size:15px;}
    #heroOver {color:#86EFC1;font-weight:700;font-size:12px;letter-spacing:1.6px;}
    QPushButton {background:@surface;color:@ink;font-weight:600;padding:8px 12px;border-radius:8px;border:1px solid @border;}
    QPushButton#flat {background:transparent;border-color:transparent;padding:7px;}
    QPushButton#action {padding:13px 12px;border-radius:11px;text-align:left;}
    QPushButton#primary {background:@accent;color:@onAccent;border-color:@accent;}
    QPushButton:hover,QPushButton#flat:hover,QPushButton#action:hover,QMenu::item:selected,QListWidget::item:selected {background:@tint;color:@accent;border-color:@accent;}
    QPushButton#primary:hover {background:@onAccent;color:@accent;}
    QPushButton#mint {background:#7EE8B7;color:#123B2F;border:0;padding:12px 25px;border-radius:10px;}
    QPushButton#mint:hover {background:#AEFFDC;}
    QPushButton:disabled {color:@muted;}
    QPushButton:focus,QLineEdit:focus {border:2px solid @accent;}
    QPushButton::menu-indicator {image:none;}
    QLineEdit,QSpinBox {background:@surface;padding:7px;border:1px solid @border;border-radius:7px;}
    #board,#paper {background:@board;border:none;}
    QScrollArea {border:none;}
    QListWidget {border:0;outline:none;padding:5px;}
    QListWidget::item {padding:8px;border-radius:7px;margin:3px;color:@muted;}
    QListWidget::item:hover {background:@tint;}
    QMenu {padding:5px;border:1px solid @border;}
    QMenu::item {padding:9px 22px;}
    QToolTip {padding:6px;border:1px solid @border;}
    QStatusBar::item {border:0;}
    """.replace('@onAccent',c['onAccent']).replace('@surface',c['surface']).replace('@accent',c['accent'])
        .replace('@canvas',c['canvas']).replace('@muted',c['muted']).replace('@ink',c['ink'])
        .replace('@board',c['board']).replace('@border',c['border']).replace('@tint',c['tint']))


def encode(image):
    data=QByteArray()
    buf=QBuffer(data)
    buf.open(QIODevice.OpenModeFlag.WriteOnly)
    if image.isNull() or not image.save(buf,'PNG'):
        raise ValueError('Choose a readable PNG or JPEG.')
    return bytes(data)


def typeset(name):
    im=QImage(1400,280,QImage.Format.Format_ARGB32)
    im.fill(Qt.GlobalColor.transparent)
    p=QPainter(im)
    p.setRenderHint(QPainter.RenderHint.TextAntialiasing)
    p.setPen(QColor('#132F46'))
    font=QFont('Georgia')
    font.setItalic(True)
    for size in range(166,12,-3):
        font.setPixelSize(size)
        p.setFont(font)
        if p.fontMetrics().horizontalAdvance(name)<1340:break
    p.drawText(im.rect(),CENTER,name)
    p.end()
    return im


class Pad(QWidget):
    def __init__(self,background=None,stamp=None,redact=False):
        super().__init__()
        self.page=background
        self.stamp=stamp
        self.redact=redact
        self.setFixedSize(background.size() if background is not None else QPixmap(550,190).size())
        self.setCursor(Qt.CursorShape.CrossCursor)
        self.setAccessibleName('Drag to select an area' if background is not None else 'Draw your signature')
        self.clear()
    def clear(self):
        self.ink=QImage(self.size(),QImage.Format.Format_ARGB32)
        self.ink.fill(Qt.GlobalColor.transparent)
        self.rectangular=None
        self.start=None
        self.changed=False
        self.update()
    def mousePressEvent(self,e):
        self.start=e.position().toPoint()
    def mouseMoveEvent(self,e):
        if self.start is None:return
        point=e.position().toPoint()
        if self.page is not None:
            rect=QRect(self.start,point).normalized().intersected(self.rect())
            self.rectangular=rect
            self.changed=rect.width()>3 and rect.height()>3
        else:
            p=QPainter(self.ink)
            p.setRenderHint(QPainter.RenderHint.Antialiasing)
            p.setPen(QPen(QColor('#162F45'),3,Qt.PenStyle.SolidLine,Qt.PenCapStyle.RoundCap))
            p.drawLine(self.start,point)
            p.end()
            self.start=point
            self.changed=True
        self.update()
    def mouseReleaseEvent(self,e):
        self.start=None
    def paintEvent(self,e):
        p=QPainter(self)
        p.fillRect(self.rect(),Qt.GlobalColor.white)
        if self.page is None:
            p.drawImage(0,0,self.ink)
        else:
            p.drawPixmap(0,0,self.page)
            if self.rectangular:
                r=self.rectangular
                if self.stamp is not None:
                    preview=self.stamp.scaled(r.size(),Qt.AspectRatioMode.KeepAspectRatio,Qt.TransformationMode.SmoothTransformation)
                    p.drawImage(r.center()-preview.rect().center(),preview)
                else:
                    p.fillRect(r,QColor('black') if self.redact else QColor(253,196,18,130))
                p.setPen(QPen(QColor('#00A17A'),2))
                p.drawRect(r)
        p.end()
    def area(self):
        r=self.rectangular
        return [r.left()/self.width(),r.top()/self.height(),(r.right()+1)/self.width(),(r.bottom()+1)/self.height()]


def pad_dialog(owner,canvas,title,hint):
    d=QDialog(owner)
    d.setWindowTitle(title)
    layout=QVBoxLayout(d)
    layout.setContentsMargins(22,18,22,18)
    tip=QLabel(hint)
    tip.setWordWrap(True)
    tip.setMaximumWidth(max(canvas.width(),390))
    layout.addWidget(tip)
    layout.addWidget(canvas,0,CENTER)
    buttons=QDialogButtonBox(QDialogButtonBox.StandardButton.Ok|QDialogButtonBox.StandardButton.Cancel)
    buttons.addButton('Clear',QDialogButtonBox.ButtonRole.ResetRole).clicked.connect(canvas.clear)
    buttons.accepted.connect(lambda: d.accept() if canvas.changed else tip.setText("Drag on the preview to continue."))
    buttons.rejected.connect(d.reject)
    layout.addWidget(buttons)
    return bool(d.exec())


class Studio:
    def switch_theme(self):
        SETTINGS.setValue('theme','dark' if SETTINGS.value('theme','light')=='light' else 'light')
        theme(QApplication.instance())
        self.themebtn.setText('Light' if SETTINGS.value('theme')=='dark' else 'Dark')
        for btn in self.findChildren(QPushButton):
            sym=btn.property('symbol')
            if sym:btn.setIcon(QIcon(self.symbol(sym,'#103D30' if btn.objectName()=='mint' else colors()['onAccent' if btn.objectName()=='primary' else 'accent'],18)))
    def library(self):
        d=QDialog(self)
        d.setWindowTitle('PDF Solutionz')
        d.resize(780,min(730,self.screen().availableGeometry().height()-90))
        layout=QVBoxLayout(d)
        layout.setContentsMargins(22,22,22,16)
        title=QLabel('All tools')
        title.setObjectName('heading')
        layout.addWidget(title)
        search=QLineEdit()
        search.setPlaceholderText('Find a tool, e.g. merge, Excel or signature')
        search.setClearButtonEnabled(True)
        layout.addWidget(search)
        area=QScrollArea()
        area.setWidgetResizable(True)
        box=QWidget()
        grid=QGridLayout(box)
        grid.setContentsMargins(0,8,12,12)
        grid.setSpacing(9)
        area.setWidget(box)
        layout.addWidget(area)
        items=[]
        for group,entries in GROUPS.items():
            section=QLabel(group.upper())
            section.setObjectName('count')
            buttons=[]
            for key,label in entries.items():
                btn=QPushButton(label)
                btn.setObjectName('action')
                btn.setCursor(Qt.CursorShape.PointingHandCursor)
                btn.clicked.connect(lambda checked=False,k=key:(d.accept(),self.tool(k)))
                buttons.append((key,label,btn))
            items.append((group,section,buttons))
        empty=QLabel('No matching tools. Try another word.')
        def refresh(query=''):
            while grid.count():
                grid.takeAt(0).widget().hide()
            row=0
            for group,section,buttons in items:
                visible=[btn for key,label,btn in buttons if query.casefold() in (key+' '+label+' '+group).casefold()]
                if not visible:continue
                grid.addWidget(section,row,0,1,3)
                section.show()
                row+=1
                for i,btn in enumerate(visible):
                    grid.addWidget(btn,row+i//3,i%3)
                    btn.show()
                row+=(len(visible)+2)//3
            if not row:
                grid.addWidget(empty,0,0,1,3)
                empty.show()
            grid.setAlignment(Qt.AlignmentFlag.AlignTop)
        refresh()
        search.textChanged.connect(refresh)
        d.exec()

    def tool(self,key):
        try:
            self.dispatch(key)
        except Exception as error:
            if getattr(self,'testing',False):raise
            QMessageBox.warning(self,LABELS[key],str(error) or 'Check the input file and try again.')

    def dispatch(self,key):
        title=LABELS[key]
        extra=set()
        args={}
        def prompt(message,secret=False,initial=''):
            value,ok=QInputDialog.getText(self,title,message,QLineEdit.EchoMode.Password if secret else QLineEdit.EchoMode.Normal,initial)
            return value if ok else None
        if key in IMPORTS:
            selected=QFileDialog.getOpenFileNames(self,title,'',IMPORTS[key])[0] if key=='pictures' else [QFileDialog.getOpenFileName(self,title,'',IMPORTS[key])[0]]
            if not selected or not selected[0]:return
            extra.update(Path(s).resolve() for s in selected)
            origin=Path(selected[0])
            job=lambda dst:office.convert(selected,key,dst)
        else:
            if key=='merge':return self.append() if self.doc else self.combine()
            if not self.doc and not self.openfile():return
            if key=='rotate':return self.rotate()
            if key in ('pages','png','text','ocr','table'):return self.save(key)
            if key in ('verify','sign') and (self.encrypted or self.dirty or self.doc.is_dirty):
                raise ValueError('Open an unencrypted, saved PDF first. Save any edits and reopen the copy.')
            origin=self.filename
            if key=='verify':
                results=actions.check(origin)
                msg='\n'.join(('Intact' if ok else 'Invalid or modified')+' · '+name for name,ok in results)
                QMessageBox.information(self,title,msg+'\n\nIntegrity only. Certificate trust and revocation were not checked.' if msg else 'No signed fields found.')
                return
            if self.encrypted and key!='protect' and QMessageBox.question(self,title,'This export will have no password. Continue?')!=QMessageBox.StandardButton.Yes:return
            if key in ('order','delete'):
                value=prompt('Enter every page once, e.g. 3, 1-2.' if key=='order' else 'Pages to delete, e.g. 2, 4-6',
                             initial=f'1-{len(self.doc)}' if key=='order' else str(self.index+1))
                if value is None:return
                args['order']=self.parse_pages(value,len(self.doc))
            if key in ('note','type','watermark','protect'):
                value=prompt({'note':'Short text for the selected area','type':'Full name for a visual signature',
                              'watermark':'Text across every page','protect':'New PDF password · 8–32 ASCII characters'}[key],key=='protect')
                if value is None:return
                if not value.strip() or len(value)>100:raise ValueError('Enter 1 to 100 characters.')
                if key=='protect':
                    confirm=prompt('Confirm password',True)
                    if confirm is None:return
                    if confirm!=value:raise ValueError('Passwords differ.')
                args['text']=value
            stamp=None
            if key=='type':
                stamp=typeset(value)
            elif key=='draw':
                pad=Pad()
                if not pad_dialog(self,pad,title,'Draw in the white area. This is a visual signature.'):return
                stamp=pad.ink
            elif key=='stamp':
                src=QFileDialog.getOpenFileName(self,title,'',IMPORTS['pictures'])[0]
                if not src:return
                extra.add(Path(src).resolve())
                stamp=QImage(src)
            if stamp is not None:args['image']=encode(stamp)
            if key in ('highlight','redact','note','type','stamp','draw'):
                page=self.doc[self.index]
                usable=self.screen().availableGeometry()
                scale=min((usable.height()-280)/page.rect.height,(usable.width()*.72)/page.rect.width)
                pad=Pad(self.rasterize(page,scale),stamp,key=='redact')
                hint='Drag over the area on this page. Drag again to adjust.'
                if key=='redact':hint+=' The saved PDF contains only page images. Text, forms, attachments and signatures will be removed from the entire copy.'
                if not pad_dialog(self,pad,title,hint):return
                args['box']=pad.area()
            if key=='sign':
                identity=QFileDialog.getOpenFileName(self,title,'','Signing ID (*.p12 *.pfx)')[0]
                if not identity:return
                extra.add(Path(identity).resolve())
                password=prompt('Password for your signing ID',True)
                if password is None:return
                job=lambda dst:actions.certify(origin,dst,identity,password)
            else:
                job=lambda dst:actions.run(self.doc,self.index,key,dst,**args)
        ext=key if key in ('jpg','docx','xlsx','pptx') else 'zip' if key=='split' else 'pdf'
        suggested=origin.with_name(origin.stem+'-'+key+'.'+ext)
        name=QFileDialog.getSaveFileName(self,title,str(suggested),f'{ext.upper()} (*.{ext})')[0]
        if not name:return
        dest=Path(name)
        if dest.suffix.lower()!='.'+ext:
            dest=Path(name+'.'+ext)
            if dest.exists() and QMessageBox.question(self,'Replace file?',str(dest))!=QMessageBox.StandardButton.Yes:return
        if dest.resolve() in self.source_paths | extra:raise ValueError('Choose a different name to preserve the original.')
        QApplication.setOverrideCursor(Qt.CursorShape.WaitCursor)
        self.statusBar().show()
        self.statusBar().showMessage('    '+title+'…')
        try:
            actions.produce(dest,job)
        finally:
            QApplication.restoreOverrideCursor()
            self.statusBar().clearMessage()
        message='Saved '+dest.name
        if key=='compress':
            message+=f'    ·    {origin.stat().st_size:,} → {dest.stat().st_size:,} bytes'
        self.statusBar().showMessage('    '+message)
        if not self.doc:QMessageBox.information(self,title,message)
