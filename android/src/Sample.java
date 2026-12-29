package app.pdfsolutionz.offline;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;

final class Sample {
    static void label(Canvas c, String s, int x,int y, int size, int color,boolean bold) {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size); p.setColor(color);
        p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        c.drawText(s,x,y,p);
    }
    static void block(Canvas c,int x,int y,int w,int h,int color){
        Paint p=new Paint();p.setColor(color);c.drawRect(x,y,x+w,y+h,p);
    }
    static Engine.Source create(File dir) throws IOException {
        int ink=0xff153b34,green=0xff007058, muted=0xff47645e, pale=0xffeef5f2;
        File f=File.createTempFile("sample",".pdf",dir);
        PdfDocument doc=new PdfDocument();try{
            for(int i=1;i<=3;i++){
                PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(540,710,i).create());
                Canvas c=page.getCanvas();
                block(c,38,40,28,27,green);label(c,"Z",46,61,21,Color.WHITE,true);
                label(c,"PDF Solutionz",77,60,18,ink,true);
                block(c,38,89,464,1,0xffcadbd5);
                if(i==1){
                    label(c,"FIELD NOTES    /    01",38,149,15,green,true);
                    label(c,"A day at the coast",38,201,40,ink,true);
                    label(c,"A sample document for exploring PDF Solutionz.",38,236,18,muted,false);
                    c.save();c.clipRect(38,270,502,482);
                    block(c,38,270,464,212,0xffc6ece0);
                    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xffffcc79);c.drawCircle(396,339,44,p);
                    for(int j=0;j<3;j++){
                        p.setColor(new int[]{0xff71bea7,0xff288772,ink}[j]);
                        Path wave=new Path();wave.moveTo(10,355+52*j);
                        wave.cubicTo(185,265+82*j,256,502-53*j,535,360+51*j);
                        wave.lineTo(530,500);wave.lineTo(10,500);wave.close();c.drawPath(wave,p);
                    }
                    c.restore();
                    label(c,"Try the reader",38,537,22,ink,true);
                    label(c,"Pinch to zoom or swipe left for the next page.",38,571,18,muted,false);
                    label(c,"Use Tools to save a copy, extract text or export a PNG.",38,600,17,muted,false);
                } else if(i==2) {
                    label(c,"FIELD NOTES    /    02",38,149,15,green,true);
                    label(c,"Tide observations",38,201,39,ink,true);
                    label(c,"Select Table CSV in Tools to extract these rows.",38,242,18,muted,false);
                    String[][] data={{"Location","Time","Height"},{"North beach","07:40","1.6 m"},{"Rock pools","09:10","1.3 m"},{"Harbour","11:30","0.8 m"},{"South cove","13:15","0.5 m"}};
                    int[] starts={55,263,398};
                    for(int r=0;r<data.length;r++){
                        block(c,38,285+r*49,464,49,r==0?ink:r%2==0?pale:0xfff9fbfa);
                        for(int col=0;col<3;col++)label(c,data[r][col],starts[col],316+49*r,18,r==0?Color.WHITE:ink,r==0);
                    }
                    label(c,"These readings are examples for testing.",38,570,16,muted,false);
                } else {
                    label(c,"FIELD NOTES    /    03",38,149,15,green,true);
                    label(c,"A scanned note",38,201,40,ink,true);
                    label(c,"Use Scan text to recognize the image below.",38,242,18,muted,false);
                    Bitmap note=Bitmap.createBitmap(920,520,Bitmap.Config.ARGB_8888);
                    Canvas scan=new Canvas(note);scan.drawColor(0xfffff8e9);
                    label(scan,"Coastal survey",52,117,65,ink,true);
                    label(scan,"We reached the lighthouse just",52,226,46,ink,false);
                    label(scan,"before noon. The sea was calm",52,299,46,ink,false);
                    label(scan,"and the sky was clear.",52,372,46,ink,false);
                    c.drawBitmap(note,null,new Rect(38,282,498,542),new Paint(Paint.FILTER_BITMAP_FLAG));
                }
                block(c,38,636,464,1,0xffcadbd5);
                label(c,"SAMPLE DOCUMENT",38,668,13,muted,true);
                label(c,i+" / 3",464,668,14,muted,false);
                doc.finishPage(page);
            }
            try(FileOutputStream stream=new FileOutputStream(f)){doc.writeTo(stream);}
        }finally{doc.close();}
        Engine.Source s=new Engine.Source("Coastal notes.pdf",f);Engine.inspect(s);return s;
    }
}
