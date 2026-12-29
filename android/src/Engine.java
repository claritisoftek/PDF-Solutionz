package app.pdfsolutionz.offline;

import android.content.ContentResolver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.OpenableColumns;

import com.artifex.mupdf.fitz.Document;
import com.artifex.mupdf.fitz.Page;
import com.artifex.mupdf.fitz.PDFDocument;
import com.artifex.mupdf.fitz.PDFGraftMap;
import com.artifex.mupdf.fitz.PDFObject;
import com.artifex.mupdf.fitz.Rect;
import com.artifex.mupdf.fitz.StructuredText;
import com.artifex.mupdf.fitz.android.AndroidDrawDevice;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.util.*;

/** All native document calls are made on a single worker thread, never on the UI thread. */
final class Engine {
    static final class Source {
        final String name;
        final File file;
        int pages;
        String password;
        Source(String n, File f) { name=n; file=f; }
        String stem(){return name.replaceFirst("(?i)\\.pdf$","");}
    }
    static final class Locked extends IOException {
        final Source source;
        Locked(Source s){super("This PDF needs a password."); source=s;}
    }
    static void copy(InputStream input, OutputStream output) throws IOException {
        if (input==null || output==null) throw new IOException("The file provider is unavailable.");
        byte[] buf=new byte[65536];
        for(int n;(n=input.read(buf))!=-1;) output.write(buf,0,n);
    }
    static Source importFile(android.content.Context c,File dir,Uri uri) throws IOException {
        if(uri==null || !"content".equals(uri.getScheme())) throw new IOException("Choose a PDF using Files.");
        ContentResolver resolver=c.getContentResolver();
        String name="Document.pdf";
        try(Cursor cur=resolver.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cur!=null && cur.moveToFirst() && !cur.isNull(0)) name=cur.getString(0);
        }catch(RuntimeException ignored){}
        name=name.replaceAll("[\\p{Cntrl}/\\\\:*?\"<>|\\u202a-\\u202e]","_").trim();
        if(name.isEmpty())name="Document.pdf";
        if(name.length()>120)name=name.substring(0,115)+".pdf";
        File file=File.createTempFile("input", ".pdf",dir);
        try(InputStream input=resolver.openInputStream(uri);OutputStream output=new FileOutputStream(file)){
            copy(input,output);
        } catch(IOException | RuntimeException e){file.delete(); throw e;}
        return new Source(name,file);
    }
    static void export(android.content.Context c,File file,Uri uri) throws IOException {
        if(uri==null || !"content".equals(uri.getScheme())) throw new IOException("Choose a destination in Files.");
        try(InputStream in=new FileInputStream(file);OutputStream out=c.getContentResolver().openOutputStream(uri,"wt")){
            copy(in,out);
        }
    }
    static PDFDocument open(Source source) throws IOException {
        Document doc=Document.openDocument(source.file.getAbsolutePath());
        try {
            if(!doc.isPDF()) throw new IOException("Choose a valid PDF document.");
            if(doc.needsPassword() && (source.password==null || !doc.authenticatePassword(source.password)))throw new Locked(source);
            if(doc.countPages()<1)throw new IOException("This PDF has no readable pages.");
            source.pages=doc.countPages();
            PDFDocument pdf=doc instanceof PDFDocument?(PDFDocument)doc:doc.asPDF();
            if(pdf==doc)doc=null;
            return pdf;
        }finally{ if(doc!=null)doc.destroy(); }
    }
    static void inspect(Source s) throws IOException { open(s).destroy(); }
    private static void allow(PDFDocument pdf,int permission) throws IOException {
        if(!pdf.hasPermission(permission))throw new IOException("This PDF restricts that operation.");
    }
    static Bitmap render(Source s,int page,int maxSide,boolean export) throws IOException {
        PDFDocument pdf=open(s);
        try {
            if(export) allow(pdf,Document.PERMISSION_COPY);
            Page p=pdf.loadPage(page);
            try {
                Rect box=p.getBounds();
                float side=Math.max(box.x1-box.x0,box.y1-box.y0);
                if(!(side>0 && side<10000000)) throw new IOException("Invalid page dimensions.");
                return AndroidDrawDevice.drawPage(p,new com.artifex.mupdf.fitz.Matrix(maxSide/side));
            }finally{p.destroy();}
        }finally{pdf.destroy();}
    }
    static void png(Source s,int page,File dest) throws IOException {
        Bitmap b=render(s,page,2400,true);
        try(OutputStream os=new BufferedOutputStream(new FileOutputStream(dest))){
            if(!b.compress(Bitmap.CompressFormat.PNG,100,os)) throw new IOException("Could not encode PNG.");
        }finally{b.recycle();}
    }
    static String text(Source s,int page,boolean table) throws IOException {
        PDFDocument pdf=open(s);
        try{
            allow(pdf,Document.PERMISSION_COPY);
            Page p=pdf.loadPage(page);
            try{
                StructuredText st=p.toStructuredText();
                try{return table?csv(st):st.asText().trim();}finally{st.destroy();}
            }finally{p.destroy();}
        }finally{pdf.destroy();}
    }
    static class Cell {
        float x,y,h;
        String value;
        Cell(float left,float center,float height,String v){x=left;y=center;h=height;value=v;}
    }
    // Group text fragments by baseline, then by recurring column positions.
    static String csv(StructuredText st){
        List<Cell> cells=new ArrayList<>();
        for(StructuredText.TextBlock block:st.getBlocks()){
            if(block.lines==null)continue;
            for(StructuredText.TextLine line:block.lines){
                Rect b=line.bbox;
                float h=Math.abs(b.y1-b.y0),y=(b.y0+b.y1)/2f, start=b.x0,last=start;
                StringBuilder sb=new StringBuilder();
                for(StructuredText.TextChar ch:line.chars){
                    Rect r=ch.quad.toRect();
                    if(ch.isWhitespace()){if(sb.length()>0)sb.append(' '); continue;}
                    if(sb.length()>0 && r.x0-last>Math.max(5,h*.7f)){
                        cells.add(new Cell(start,y,h,sb.toString().trim()));sb.setLength(0);
                    }
                    if(sb.length()==0)start=r.x0;
                    if(Character.isValidCodePoint(ch.c)) sb.appendCodePoint(ch.c);
                    last=r.x1;
                }
                if(sb.length()>0)cells.add(new Cell(start,y,h,sb.toString().trim()));
            }
        }
        Collections.sort(cells,(a,b)->Float.compare(a.y,b.y));
        List<List<Cell>> rows=new ArrayList<>();
        List<Cell> row=null;
        for(Cell cell:cells){
            if(row==null || cell.y-row.get(0).y>Math.max(2,cell.h*.42f)){row=new ArrayList<>();rows.add(row);}
            row.add(cell);
        }
        StringBuilder out=new StringBuilder();
        // Require at least two adjacent rows with corresponding columns.
        for(List<Cell> r:rows) Collections.sort(r,(a,b)->Float.compare(a.x,b.x));
        boolean[] matched=new boolean[rows.size()];
        for(int i=1;i<rows.size();i++){
            List<Cell> prev=rows.get(i-1),now=rows.get(i);
            if(prev.size()!=now.size() || now.size()<2)continue;
            int same=0;
            for(int col=0;col<now.size();col++){
                Cell cell=now.get(col);
                if(Math.abs(cell.x-prev.get(col).x)<Math.max(8,cell.h*1.1f))same++;
            }
            if(same>=2)matched[i]=matched[i-1]=true;
        }
        for(int i=0;i<rows.size();i++){
            if(!matched[i])continue;
            List<Cell> r=rows.get(i);
            for(int j=0;j<r.size();j++){
                if(j>0)out.append(',');
                String val=r.get(j).value.replace("\"","\"\"");
                if(val.matches("^[=+@-].*")&&!val.matches("-?[0-9]+([.][0-9]+)?")) val="'"+val;
                out.append('"').append(val).append('"');
            }
            out.append("\r\n");
        }
        return out.toString();
    }
    static String ocr(android.content.Context context,Source s,int page) throws IOException {
        File base=new File(context.getNoBackupFilesDir(),"recognition");
        File dir=new File(base,"tessdata");
        if(!dir.isDirectory()&&!dir.mkdirs()) throw new IOException("OCR storage unavailable.");
        File trained=new File(dir,"eng.traineddata");
        if(!trained.exists()){
            File tmp=File.createTempFile("model",".tmp",dir);
            try(InputStream in=context.getAssets().open("eng.traineddata");FileOutputStream os=new FileOutputStream(tmp)){copy(in,os);}
            if(!tmp.renameTo(trained)&&!trained.isFile())throw new IOException("Could not prepare the OCR model.");
        }
        Bitmap b=render(s,page,2000,true);
        TessBaseAPI api=new TessBaseAPI();
        try{
            if(!api.init(base.getPath()+File.separator,"eng"))throw new IOException("Could not start English recognition.");
            api.setImage(b);
            String result=api.getUTF8Text();
            return result==null?"":result.trim();
        }finally{api.recycle();b.recycle();}
    }
    static int[] range(String value,int count){
        IllegalArgumentException bad=new IllegalArgumentException("Enter page numbers from 1 to "+count+" without duplicates. Use commas or ranges.");
        Set<Integer> chosen=new LinkedHashSet<>();
        try{
            for(String block:value.split(",",-1)){
                String[] p=block.trim().split("-",-1);
                if(p.length>2)throw bad;
                int from=Integer.parseInt(p[0].trim()),to=p.length==2?Integer.parseInt(p[1].trim()):from;
                if(from<1 || to<from || to>count)throw bad;
                for(int n=from-1;n<to;n++)if(!chosen.add(n))throw bad;
            }
        }catch(NumberFormatException e){throw bad;}
        int[] order=new int[chosen.size()];int at=0;
        for(Integer n:chosen)order[at++]=n;
        return order;
    }
    static void edit(Source s,int[] selection,int degrees,File dest) throws IOException {
        PDFDocument pdf=open(s);
        try{
            allow(pdf,Document.PERMISSION_ASSEMBLE);
            if(degrees==0)pdf.rearrangePages(selection);
            else for(int n:selection){
                PDFObject page=pdf.findPage(n);
                try{
                    PDFObject inherited=page.getInheritable("Rotate");
                    int now=inherited==null?0:inherited.asInteger();
                    page.put("Rotate",(now+degrees+360)%360);
                } finally {page.destroy();}
            }
            pdf.save(dest.getPath(),"compress,garbage=2");
        }finally{pdf.destroy();}
    }
    static void merge(List<Source> inputs,File dest) throws IOException {
        PDFDocument result=new PDFDocument();
        try{
            for(Source s:inputs){
                PDFDocument pdf=open(s);
                try{
                    allow(pdf,Document.PERMISSION_ASSEMBLE);
                    pdf.bake(true,true);
                    PDFGraftMap map=result.newPDFGraftMap();
                    try{
                        for(int n=0;n<s.pages;n++)map.graftPage(-1,pdf,n);
                    }finally{map.destroy();}
                }finally{pdf.destroy();}
            }
            result.save(dest.getPath(),"compress,garbage=2");
        }finally{result.destroy();}
    }
}
