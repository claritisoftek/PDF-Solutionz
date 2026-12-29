"""Exercise the installed application with synthetic files, without network access.

Run with app/runtime/python.exe -I -B tests/smoke.py <new-test-directory>.
"""
import csv
import hashlib
from pathlib import Path
import sys
import time

import desktop
import pymupdf as pdf
from PySide6.QtGui import QImage

# Report exceptions on the console instead of opening a modal during testing.
sys.excepthook = sys.__excepthook__
root = Path(sys.argv[1]).absolute()
root.mkdir(parents=True, exist_ok=False)
source = root / "Coastal survey.pdf"
extra = root / "Survey notes.pdf"


def fixture():
    ink = (0.055, 0.24, 0.22)
    teal = (0.045, 0.49, 0.40)
    mint = (0.40, 0.81, 0.67)
    gold = (1, 0.76, 0.39)
    white = (1, 1, 1)
    sky = (0.84, 0.96, 0.93)
    doc = pdf.open()

    def text(x, y, message, size=14, color=ink, bold=False):
        page.insert_text((x, y), message, fontsize=size, color=color,
                         fontname="hebo" if bold else "helv")

    def block(x, y, w, h, color):
        page.draw_rect((x, y, x+w, y+h), fill=color, color=None)

    def footer(number):
        block(38, 655, 464, 1, mint)
        text(38, 681, "FIELD NOTES    /    SAMPLE DOCUMENT", 10, teal, True)
        text(474, 681, f"{number} / 4", 11, ink, True)

    with doc:
        page = doc.new_page(width=540, height=710)
        block(0, 0, 540, 241, ink)
        text(38, 52, "COASTAL OBSERVATORY     /     RESEARCH SERIES", 12, mint, True)
        text(38, 134, "A day at the coast", 48, white, True)
        text(38, 178, "Water levels and shoreline observations", 20, white)
        block(0, 241, 540, 205, sky)
        page.draw_circle((404, 312), 45, color=None, fill=gold)
        for start, end, left, right, color in [
                (295, 301, 225, 474, mint), (334, 378, 510, 273, teal),
                (406, 367, 306, 535, ink)]:
            shape = page.new_shape()
            shape.draw_bezier((0, start), (160, left), (380, right), (540, end))
            shape.draw_line((540, end), (540, 446))
            shape.draw_line((540, 446), (0, 446))
            shape.finish(fill=color, color=None)
            shape.commit()
        text(38, 494, "SURVEY AT A GLANCE", 13, teal, True)
        for j, (value, title) in enumerate([("04", "Locations"), ("1.6 m", "High tide"), ("0.5 m", "Low tide")]):
            x = 38 + 159 * j
            block(x, 516, 146, 101, sky)
            text(x + 15, 561, value, 30, ink, True)
            text(x + 15, 590, title, 15)
        footer(1)

        page = doc.new_page(width=540, height=710)
        text(38, 58, "COASTAL OBSERVATORY", 12, teal, True)
        text(38, 122, "Water levels", 38, ink, True)
        rows = [("Location", "Time", "Height"), ("North beach", "07:40", "1.6 m"),
                ("Rock pools", "09:10", "1.3 m"), ("Harbour", "11:30", "0.8 m"),
                ("South cove", "13:15", "0.5 m")]
        block(38, 178, 464, 45, ink)
        cols = [38, 258, 388, 502]
        for i, row in enumerate(rows):
            for j, value in enumerate(row):
                text(cols[j]+12, 207+45*i, value, 16, ink if i else white, True)
        for y in range(178, 405, 45):
            page.draw_line((38, y), (502, y), color=teal)
        for x in cols:
            page.draw_line((x, 178), (x, 403), color=teal)
        text(38, 462, "Readings are illustrative and should not be used for navigation.", 14)
        footer(2)
        page = doc.new_page(width=540, height=710)
        text(38, 62, "COASTAL OBSERVATORY", 12, teal, True)
        text(38, 126, "Shoreline profile", 38, ink, True)
        for i, h in enumerate([128, 185, 212, 235, 264, 271, 247, 218, 171, 112]):
            block(38 + i*47, 480-h, 37, h, teal if i != 5 else gold)
        footer(3)
        page = doc.new_page(width=540, height=710)
        with pdf.open() as temp:
            scan = temp.new_page(width=540, height=710)
            scan.insert_text((48, 114), "Coastal survey", fontsize=36, fontname="hebo")
            scan.insert_text((48, 188), "We visited the lighthouse at noon.", fontsize=21)
            scan.insert_text((48, 225), "The water was clear and calm.", fontsize=21)
            page.insert_image(page.rect, stream=scan.get_pixmap(dpi=150).tobytes("png"))
        desktop.save_pdf(doc,source)
    with pdf.open() as doc:
        doc.new_page().insert_text((50, 80), "Extra page")
        desktop.save_pdf(doc,extra)


def main():
    fixture()
    orig = hashlib.sha256(source.read_bytes()).digest()
    app = desktop.application()
    win = desktop.Desk()
    win.resize(1190, 820)
    win.show()

    def capture(name):
        for _ in range(16):
            app.processEvents()
            time.sleep(.045)
        assert win.grab().save(str(root / (name + ".png")))

    assert win.windowTitle() == app.applicationName() == "PDF Solutionz"
    assert not app.windowIcon().isNull()
    import studio
    from PySide6.QtCore import QTimer
    from PySide6.QtWidgets import QLineEdit,QPushButton
    if studio.SETTINGS.value("theme")=="dark":win.switch_theme()
    capture("home")
    win.switch_theme()
    assert studio.SETTINGS.value('theme')=='dark'
    capture("dark")
    checked=[]
    def test_menu():
        dialog=app.activeModalWidget()
        if dialog:
            try:
                btns=dialog.findChildren(QPushButton)
                assert set(studio.LABELS.values())=={btn.text() for btn in btns}
                assert dialog.grab().save(str(root / "tools.png"))
                dialog.findChild(QLineEdit).setText("Excel")
                assert sum(b.isVisible() for b in btns)==2
                checked.append(True)
            finally:dialog.reject()
    QTimer.singleShot(600,test_menu)
    win.library()
    assert checked
    win.switch_theme()
    assert studio.SETTINGS.value('theme')=='light'
    print("PASS themes and tool search",flush=True)
    assert studio.encode(studio.typeset("A. Rivera")).startswith(b"\x89PNG")
    capture("light")
    assert win.openfile(str(source))
    assert win.windowTitle().endswith("PDF Solutionz")
    capture("reader")
    from types import SimpleNamespace
    from PySide6.QtCore import QPointF
    from unittest.mock import patch
    from PySide6.QtGui import QImage
    ink=studio.Pad()
    def drag(pad,x,y,endx,endy):
        start=SimpleNamespace(position=lambda:QPointF(x,y))
        end=SimpleNamespace(position=lambda:QPointF(endx,endy))
        pad.mousePressEvent(start)
        pad.mouseMoveEvent(end)
        pad.mouseReleaseEvent(end)
        assert pad.changed
    drag(ink,55,40,133,104)
    typed=studio.typeset("A. Rivera")
    image=ink.ink
    for key,img in [('type',typed),('draw',image),('stamp',QImage(str(root/'home.png')))]:
        pad=studio.Pad(desktop.raster(win.doc[0],1),img)
        drag(pad,90,458,390,508)
        dest=root/('ui-'+key+'.pdf')
        studio.actions.produce(dest,lambda tmp:studio.actions.run(win.doc,0,key,tmp,box=pad.area(),image=studio.encode(img)))
        with pdf.open(dest) as result:
            assert result[0].get_images() and result[0].get_pixmap().samples!=win.doc[0].get_pixmap().samples
    with patch.object(studio,'QFileDialog',SimpleNamespace(getSaveFileName=lambda *args:("",""))):
        win.dispatch('split')
    assert not win.doc.is_dirty and len(win.doc)==4
    print('PASS typed, drawn and imported visuals, placement and cancel',flush=True)
    assert len(win.doc) == 4 and not win.paper.pixmap().isNull()
    print("PASS viewer, title, application icon and rendering", flush=True)
    assert desktop.pages("4, 1-2", 4) == [3, 0, 1]
    for spec in ["", "-3", "2-1", "5", "1,,2"]:
        try:
            desktop.pages(spec, 4)
        except ValueError:
            continue
        raise AssertionError(spec)
    print("PASS page ranges and input validation", flush=True)
    desktop.export(win.doc, 0, "png", root / "page.png")
    assert QImage(str(root / "page.png")).width() > 1000
    desktop.export(win.doc, 0, "text", root / "all.txt")
    assert "Water levels" in (root / "all.txt").read_text(encoding="utf-8")
    print("PASS PNG and text", flush=True)
    win.go(1)
    capture("table")
    import pymupdf.layout
    page = win.doc[1]
    page.get_layout()
    assert page.layout_information
    print("PASS local layout inference", flush=True)
    desktop.export(win.doc, 1, "table", root / "readings.csv")
    with (root / "readings.csv").open(encoding="utf-8-sig", newline="") as f:
        assert ["North beach", "07:40", "1.6 m"] in list(csv.reader(f))
    print("PASS table CSV", flush=True)
    desktop.export(win.doc, 3, "ocr", root / "ocr.txt")
    assert "lighthouse" in (root / "ocr.txt").read_text(encoding="utf-8").lower()
    print("PASS English OCR from a scanned page", flush=True)
    win.append([str(extra)])
    assert len(win.doc) == 5
    win.go(0)
    win.rotate()
    assert win.doc[0].rotation == 90
    desktop.export(win.doc, 0, "copy", root / "merged.pdf")
    desktop.export(win.doc, 0, "pages", root / "excerpt.pdf", [4, 0])
    with pdf.open(str(root / "merged.pdf")) as doc:
        assert len(doc) == 5 and doc[0].rotation == 90
    with pdf.open(str(root / "excerpt.pdf")) as doc:
        assert len(doc) == 2 and "Extra page" in doc[0].get_text()
    assert hashlib.sha256(source.read_bytes()).digest() == orig
    print("PASS merge, rotation, extraction, save and original preservation", flush=True)
    win.dirty = False
    win.close()


if __name__ == "__main__":
    main()
