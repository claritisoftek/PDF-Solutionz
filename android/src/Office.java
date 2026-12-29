package app.pdfsolutionz.offline;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.artifex.mupdf.fitz.*;
import com.artifex.mupdf.fitz.android.AndroidDrawDevice;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

final class Office {
    private final JSONObject parts;
    private final Context context;
    Office(Context ctx)throws Exception{
        context=ctx;
        parts=json(ctx,"office.json");
    }
    static JSONObject json(Context c,String name)throws Exception{
        try(InputStream in=c.getAssets().open(name)){
            return new JSONObject(new String(bytes(in), StandardCharsets.UTF_8));
        }
    }
    static byte[] bytes(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[32768];
        for(int n;(n=in.read(b))>=0;){
            if(out.size()+n>32*1024*1024)throw new IOException("This file part exceeds 32 MB.");
            out.write(b,0,n);
        }
        return out.toByteArray();
    }
    String xml(String name,Object... subs)throws Exception{
        String out=parts.getString(name);
        for(int i=0;i<subs.length;i+=2)out=out.replace("@"+subs[i]+"@",subs[i+1].toString());
        return out;
    }
    static String safe(String s){
        return s.replaceAll("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f]","")
            .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
    static void put(ZipOutputStream out,String path,String data)throws IOException{
        out.putNextEntry(new ZipEntry(path));
        out.write(data.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }
    static void write(Document d,String format,File dest){
        DocumentWriter w=new DocumentWriter(dest.getPath(),format,"");
        try{
            int count=d.countPages();
            if(count==0)throw new IllegalArgumentException("No readable pages.");
            for(int i=0;i<count;i++){
                Page page=d.loadPage(i);
                try{
                    Device dev=w.beginPage(page.getBounds());
                    try{page.run(dev,new Matrix()); w.endPage();}finally{dev.destroy();}
                }finally{page.destroy();}
            }
            w.close();
        }finally{w.destroy();}
    }
    String rows(Page page)throws Exception{
        StructuredText st=page.toStructuredText();
        try{
            String csv=Engine.csv(st);
            boolean table=!csv.isEmpty();
            String data=table?csv:st.asText();
            StringBuilder result=new StringBuilder();
            for(String line:data.split("\\r?\\n")){
                if(line.trim().isEmpty())continue;
                result.append("<row>");
                String[] items=table?line.substring(1,line.length()-1).split("\",\"",-1):line.trim().split("\\s{2,}");
                for(String item:items)result.append(xml("cell","text",safe(table?item.replace("\"\"","\""):item)));
                result.append("</row>");
            }
            return result.toString();
        }finally{st.destroy();}
    }
    void export(PDFDocument d,String kind,File dest)throws Exception{
        if("docx".equals(kind)){write(d,"docx",dest);return;}
        boolean slides=kind.equals("pptx"),populated=false;
        String tag=slides?"slide":"sheet",dir=slides?"ppt/":"xl/",main=slides?"presentation":"workbook";
        try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(dest)))){
            if(slides)try(ZipInputStream master=new ZipInputStream(context.getAssets().open("master.zip"))){
                for(ZipEntry entry;(entry=master.getNextEntry())!=null;){
                    out.putNextEntry(new ZipEntry(entry.getName()));Engine.copy(master,out);out.closeEntry();
                }
            }
            put(out,"_rels/.rels",xml(tag+"Root"));
            StringBuilder types=new StringBuilder(),list=new StringBuilder(),rels=new StringBuilder();
            for(int n=1;n<=d.countPages();n++){
                types.append(xml(tag+"Type","n",n));list.append(xml(tag+"Link","n",n,"id",255+n));rels.append(xml(tag+"Rel","n",n));
                Page page=d.loadPage(n-1);
                try{
                    if(slides){
                        Rect r=page.getBounds();float width=r.x1-r.x0,height=r.y1-r.y0;
                        float scale=Math.min(12192000/width,6858000/height);
                        int w=Math.round(width*scale),h=Math.round(height*scale);
                        Bitmap b=AndroidDrawDevice.drawPage(page,new Matrix(1920/Math.max(width,height)));
                        out.putNextEntry(new ZipEntry("ppt/media/page"+n+".jpg"));
                        try{if(!b.compress(Bitmap.CompressFormat.JPEG,91,out))throw new IOException("JPEG encoding failed.");}
                        finally{b.recycle();}
                        out.closeEntry();
                        put(out,"ppt/slides/_rels/slide"+n+".xml.rels",xml("imageRel","n",n));
                        put(out,"ppt/slides/slide"+n+".xml",xml("slide","n",n,"w",w,"h",h,"x",(12192000-w)/2,"y",(6858000-h)/2));
                    }else{
                        String cells=rows(page);
                        if(!cells.isEmpty())populated=true;
                        put(out,"xl/worksheets/sheet"+n+".xml",xml("sheet","items",cells));
                    }
                }finally{page.destroy();}
            }
            if(!populated&&!slides)throw new IOException("No selectable text. Try English OCR.");
            put(out,"[Content_Types].xml",xml(tag+"Types","items",types));
            put(out,dir+main+".xml",xml(tag+"s","items",list));
            put(out,dir+"_rels/"+main+".xml.rels",xml(tag+"Rels","items",rels));
        }
    }
    static byte[] read(ZipFile z,String name)throws IOException{
        ZipEntry entry=z.getEntry(name);
        if(entry==null)throw new IOException("Missing Office part "+name);
        try(InputStream in=z.getInputStream(entry)){return bytes(in);}
    }
    static Element parse(ZipFile z,String name)throws Exception{
        byte[] data=read(z,name);
        if(new String(data,StandardCharsets.UTF_8).contains("<!DOCTYPE"))throw new IOException("Unsupported XML declaration.");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);f.setExpandEntityReferences(false);
        javax.xml.parsers.DocumentBuilder parser=f.newDocumentBuilder();
        parser.setEntityResolver((pub,sys)->{throw new org.xml.sax.SAXException("External data disabled");});
        return parser.parse(new ByteArrayInputStream(data)).getDocumentElement();
    }
    static String value(Element node,String key){
        NodeList parts=node.getElementsByTagNameNS("*",key);StringBuilder text=new StringBuilder();
        for(int i=0;i<parts.getLength();i++)text.append(parts.item(i).getTextContent());
        return text.toString();
    }
    static byte[] spreadsheet(ZipFile z)throws Exception{
        List<String> labels=new ArrayList<>();
        if(z.getEntry("xl/sharedStrings.xml")!=null){
            NodeList strings=parse(z,"xl/sharedStrings.xml").getElementsByTagNameNS("*","si");
            for(int i=0;i<strings.getLength();i++)labels.add(value((Element)strings.item(i),"t"));
        }
        StringBuilder html=new StringBuilder("<style>td{border:1px solid #8aa39b;padding:5px}table{border-collapse:collapse}</style>");
        boolean populated=false;
        TreeMap<Integer,String> sheets=new TreeMap<>();
        for(ZipEntry e:Collections.list(z.entries()))if(e.getName().matches("xl/worksheets/sheet[0-9]+\\.xml"))
            sheets.put(Integer.parseInt(e.getName().replaceAll("\\D","")),e.getName());
        for(int sheet:sheets.keySet()){
            NodeList rows=parse(z,sheets.get(sheet)).getElementsByTagNameNS("*","row");
            List<List<String>> data=new ArrayList<>();int width=0;
            for(int i=0;i<rows.getLength();i++){
                NodeList cells=((Element)rows.item(i)).getElementsByTagNameNS("*","c");
                List<String> row=new ArrayList<>();
                for(int j=0;j<cells.getLength();j++){
                    Element c=(Element)cells.item(j);
                    int col=0;
                    for(char ch:c.getAttribute("r").toCharArray()){
                        if(ch<'A'||ch>'Z')break;
                        col=26*col+ch-64;
                        if(col>256)throw new IOException("Please use sheets with up to 256 columns.");
                    }
                    String val=value(c,"v");
                    if(val.isEmpty())val=value(c,"t");
                    if(val.isEmpty())val=value(c,"f");
                    if("s".equals(c.getAttribute("t")))val=labels.get(Integer.parseInt(val));
                    if(!val.isEmpty())populated=true;
                    while(row.size()<col-1)row.add("");
                    row.add(val);
                }
                width=Math.max(width,row.size());data.add(row);
            }
            for(int start=0;start<width;start+=6){
                html.append("<h3>Sheet "+sheet+" · columns "+(start+1)+"–"+Math.min(start+6,width)+"</h3><table>");
                for(List<String> r:data){
                    html.append("<tr>");
                    for(int i=start;i<Math.min(r.size(),start+6);i++)html.append("<td>").append(safe(r.get(i))).append("</td>");
                    html.append("</tr>");
                    if(html.length()>8000000)throw new IOException("Worksheet too large.");
                }
                html.append("</table>");
            }
        }
        if(!populated)throw new IOException("No readable worksheet values found.");
        return html.toString().getBytes(StandardCharsets.UTF_8);
    }
    static void picture(PDFDocument pdf,byte[] data,boolean deck)throws IOException{
        picture(pdf,data,deck,null);
    }
    static void picture(PDFDocument pdf,byte[] data,boolean deck,Rect original)throws IOException{
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(data,0,data.length,opts);
        int w=opts.outWidth,h=opts.outHeight;
        if(w<=0||h<=0||(long)w*h>45000000)throw new IOException("Select an image below 45 megapixels.");
        float scale=deck?Math.min(960f/w,540f/h):Math.min(1f,1200f/Math.max(w,h));
        float width=w*scale,height=h*scale,pw=deck?960:width,ph=deck?540:height;
        if(original!=null){
            pw=width=original.x1-original.x0;
            ph=height=original.y1-original.y0;
        }
        Image image=new Image(data);
        PDFObject resources=pdf.newDictionary(),images=pdf.newDictionary();
        try{
            images.put("Picture",pdf.addImage(image));resources.put("XObject",images);
            String commands=String.format(Locale.US,"q %.4f 0 0 %.4f %.4f %.4f cm /Picture Do Q",width,height,(pw-width)/2,(ph-height)/2);
            PDFObject page=pdf.addPage(new Rect(0,0,pw,ph),0,resources,commands);
            pdf.insertPage(-1,page);page.destroy();
        }finally{resources.destroy();images.destroy();image.destroy();}
    }
    static byte[] load(File input)throws IOException{
        try(InputStream in=new FileInputStream(input)){return bytes(in);}
    }
    static void convert(List<Engine.Source> files,String kind,File dest)throws Exception{
        if(kind.equals("pictures")){
            PDFDocument pdf=new PDFDocument();
            try{
                for(Engine.Source file:files)try(FileInputStream in=new FileInputStream(file.file)){picture(pdf,bytes(in),false);}
                pdf.save(dest.getPath(),"compress");
            }finally{pdf.destroy();}
            return;
        }
        File source=files.get(0).file;
        try(ZipFile z=new ZipFile(source)){
            long total=0;
            for(ZipEntry e:Collections.list(z.entries())){
                total+=e.getSize();
                if(total>100L*1024*1024)throw new IOException("Uncompressed file exceeds 100 MB.");
            }
            if(kind.equals("slides")&&z.getEntry("ppt/media/page1.jpg")!=null&&
                new String(read(z,"ppt/slides/slide1.xml"),StandardCharsets.UTF_8).contains("name=\"Page 1\"")){
                PDFDocument pdf=new PDFDocument();
                try{
                    for(int i=1;z.getEntry("ppt/slides/slide"+i+".xml")!=null;i++)
                        picture(pdf,read(z,"ppt/media/page"+i+".jpg"),true);
                    pdf.save(dest.getPath(),"compress");
                }finally{pdf.destroy();}
                return;
            }
            Document doc=kind.equals("excel")?Document.openDocument(spreadsheet(z),"html"):
                Document.openDocument(load(source),kind.equals("word")?"docx":"pptx");
            try{doc.layout(595,842,12);write(doc,"pdf",dest);}finally{doc.destroy();}
        }
    }
}
