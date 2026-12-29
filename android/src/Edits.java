package app.pdfsolutionz.offline;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import com.artifex.mupdf.fitz.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

final class Edits {
    static final String CLEAN="compress,compress-fonts,compress-images,garbage=deduplicate";
    static void check(PDFDocument doc,int permission)throws IOException{
        if(!doc.hasPermission(permission))throw new IOException("This document restricts that action.");
    }
    static int[] selection(Engine.Source s,String key,String value)throws IOException{
        int[] p=Engine.range(value,s.pages);
        if(key.equals("order")){
            if(p.length!=s.pages)throw new IOException("Include every page exactly once.");
            return p;
        }
        if(p.length>=s.pages)throw new IOException("Keep at least one page.");
        boolean[] deleted=new boolean[s.pages];
        for(int i:p)deleted[i]=true;
        int[] kept=new int[s.pages-p.length];
        for(int i=0,k=0;i<s.pages;i++)if(!deleted[i])kept[k++]=i;
        return kept;
    }
    static void split(Engine.Source s,File dest)throws Exception{
        try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(dest)))){
            File part=File.createTempFile("page",".pdf",dest.getParentFile());
            try{
                for(int i=0;i<s.pages;i++){
                    Engine.edit(s,new int[]{i},0,part);
                    out.putNextEntry(new ZipEntry(String.format(Locale.US,"page-%04d.pdf",i+1)));
                    try(InputStream in=new FileInputStream(part)){Engine.copy(in,out);}
                    out.closeEntry();
                }
            }finally{part.delete();}
        }
    }
    static byte[] png(Bitmap bitmap)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Image export failed.");
        return out.toByteArray();
    }
    static byte[] typed(String text)throws IOException{
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xff11344c);p.setTypeface(Typeface.create("serif",Typeface.ITALIC));p.setTextSize(96);
        Bitmap b=Bitmap.createBitmap(Math.round(p.measureText(text))+60,155,Bitmap.Config.ARGB_8888);
        try{new Canvas(b).drawText(text,25,110,p);return png(b);}finally{b.recycle();}
    }
    static void validate(float[] box)throws IOException{
        if(box==null||box.length!=4||!(box[0]>=0&&box[1]>=0&&box[2]<=1&&box[3]<=1&&box[0]<box[2]&&box[1]<box[3]))
            throw new IOException("Drag a rectangle on the page.");
    }
    /** Rebuild from opaque pixels. No source objects, metadata or embedded files survive. */
    static void redact(Engine.Source s,int index,float[] box,File dest)throws Exception{
        validate(box);
        PDFDocument result=new PDFDocument(),input=Engine.open(s);
        try{
            check(input,Document.PERMISSION_COPY);
            for(int n=0;n<s.pages;n++){
                Page source=input.loadPage(n);
                Rect dimensions;
                Bitmap b;
                try{
                    dimensions=source.getBounds();
                    float side=Math.max(dimensions.x1-dimensions.x0,dimensions.y1-dimensions.y0);
                    if(!(side>0&&side<10000000))throw new IOException("Invalid page size.");
                    b=com.artifex.mupdf.fitz.android.AndroidDrawDevice.drawPage(source,new Matrix(2200/side));
                }finally{source.destroy();}
                try{
                    if(n==index){
                        int w=b.getWidth(),h=b.getHeight();
                        Paint p=new Paint();p.setColor(Color.BLACK);
                        new Canvas(b).drawRect((float)Math.floor(w*box[0]),(float)Math.floor(h*box[1]),
                            (float)Math.ceil(w*box[2]),(float)Math.ceil(h*box[3]),p);
                    }
                    Office.picture(result,png(b),false,dimensions);
                }finally{b.recycle();}
            }
            result.save(dest.getPath(),"compress");
        }finally{input.destroy();result.destroy();}
    }
    static void mark(PDFPage page,String key,String text,float[] box,byte[] image)throws Exception{
        Rect r=page.getBounds();
        if(key.equals("watermark"))box=new float[]{.06f,.435f,.94f,.565f};
        validate(box);
        float w=r.x1-r.x0,h=r.y1-r.y0;
        Rect area=new Rect(r.x0+box[0]*w,r.y0+box[1]*h,r.x0+box[2]*w,r.y0+box[3]*h);
        int kind=key.equals("highlight")?PDFAnnotation.TYPE_HIGHLIGHT:
            key.equals("note")||key.equals("watermark")?PDFAnnotation.TYPE_FREE_TEXT:PDFAnnotation.TYPE_STAMP;
        PDFAnnotation a=page.createAnnotation(kind);
        try{
            if(kind==PDFAnnotation.TYPE_HIGHLIGHT){
                a.setQuadPoints(new Quad[]{new Quad(area)});a.setColor(new float[]{1,.79f,.18f});
            }else if(kind==PDFAnnotation.TYPE_FREE_TEXT){
                float size=Math.min((area.y1-area.y0)*.6f,(area.x1-area.x0)/(text.length()*.72f+1));
                if(key.equals("watermark")){a.setOpacity(.36f);a.setQuadding(1);}
                else {size=Math.min(18,size);a.setColor(new float[]{.84f,.98f,.92f});}
                if(size<5)throw new IOException("Choose a larger area or shorter text.");
                a.setRect(area);a.setContents(text);a.setDefaultAppearance("Helv",size,new float[]{.02f,.32f,.23f});
                a.setBorderWidth(0);
            }else{
                Image stamp=new Image(image);
                try{
                    a.setStampImage(stamp);
                    float scale=Math.min((area.x1-area.x0)/stamp.getWidth(),(area.y1-area.y0)/stamp.getHeight());
                    float x=(area.x1+area.x0)/2,y=(area.y0+area.y1)/2;
                    float dx=stamp.getWidth()*scale/2,dy=stamp.getHeight()*scale/2;
                    a.setRect(new Rect(x-dx,y-dy,x+dx,y+dy));
                }finally{stamp.destroy();}
            }
            a.update();
        }finally{a.destroy();}
    }
    static void process(Context ctx,Engine.Source s,int index,String key,String text,float[] box,byte[] image,File dest)throws Exception{
        if(key.equals("split")){split(s,dest);return;}
        if(key.equals("order")||key.equals("delete")){Engine.edit(s,selection(s,key,text),0,dest);return;}
        if(key.equals("redact")){redact(s,index,box,dest);return;}
        if(key.equals("jpg")){
            Bitmap b=Engine.render(s,index,2400,true);
            try(OutputStream out=new FileOutputStream(dest)){
                if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException("Could not encode JPEG.");
            }finally{b.recycle();}
            return;
        }
        PDFDocument d=Engine.open(s);
        try{
            if(key.equals("docx")||key.equals("xlsx")||key.equals("pptx")){
                check(d,Document.PERMISSION_COPY);
                new Office(ctx).export(d,key,dest);return;
            }
            if(key.equals("protect")){
                check(d,Document.PERMISSION_EDIT);
                if(!text.matches("[ -~]{8,32}")||text.contains(",")||!text.equals(text.trim()))
                    throw new IOException("Use 8–32 printable ASCII characters without commas or outer spaces.");
                d.save(dest.getPath(),CLEAN+",encrypt=aes-256,user-password="+text+",owner-password="+text);
                Engine.Source saved=new Engine.Source("Protected.pdf",dest);
                saved.password=text;Engine.inspect(saved);
                saved.password=null;
                try{Engine.inspect(saved);throw new IOException("Could not confirm the password.");}
                catch(Engine.Locked expected){return;}
            }
            if(!key.equals("compress")){
                check(d,Document.PERMISSION_ANNOTATE);
                boolean all=key.equals("watermark");
                for(int i=all?0:index;i<(all?s.pages:index+1);i++){
                    PDFPage page=(PDFPage)d.loadPage(i);
                    try{mark(page,key,text,box,image);}finally{page.destroy();}
                }
            }else check(d,Document.PERMISSION_EDIT);
            d.save(dest.getPath(),CLEAN);
        }finally{d.destroy();}
    }
}
