package app.pdfsolutionz.offline;
import android.app.*;
import android.os.*;
import android.graphics.*;
import android.util.Log;
import java.io.*;
import java.util.*;
import static app.pdfsolutionz.offline.Engine.*;

public class Suite extends Instrumentation {
    StringBuilder notes=new StringBuilder();
    public void onCreate(Bundle b){super.onCreate(b);start();}
    void log(String msg){Log.i("SolutionzTest",msg);notes.append(msg).append("\n");}
    void verify(boolean ok,String title){if(!ok)throw new AssertionError(title);log("PASS "+title);}
    File dir;
    void test(String name,CallableTest c){
        try{c.run();}catch(Throwable e){log("FAIL "+name+" "+Log.getStackTraceString(e));}
    }
    interface CallableTest {void run()throws Exception;}
    Source file(String name){return new Source(name,new File(dir,name));}
    float[] area(org.json.JSONArray a)throws Exception{
        float[] b=new float[4];
        for(int i=0;i<4;i++)b[i]=(float)a.getDouble(i);
        return b;
    }
    Source runTool(Source s,String tool,String value,float[] box,byte[] ink)throws Exception{
        String ext=Arrays.asList("jpg","xlsx","docx","pptx").contains(tool)?tool:tool.equals("split")?"zip":"pdf";
        Source out=file(tool+"."+ext);
        Edits.process(getTargetContext(),s,0,tool,value,box,ink,out.file);
        if(ext.equals("pdf")&&!tool.equals("protect"))inspect(out);
        return out;
    }
    void expanded(Source s)throws Exception{
        org.json.JSONObject tc=Office.json(getContext(),"cases.json");
        float[] mark=area(tc.getJSONArray("mark"));
        byte[] ink=Edits.typed(tc.getString("signature"));
        byte[] original=java.nio.file.Files.readAllBytes(s.file.toPath());
        test("organize",()->{
            Source ordered=runTool(s,"order",tc.getString("order"),null,null);
            verify(ordered.pages==3&&text(ordered,0,false).contains("A scanned note"),"Reorder all pages");
            Source kept=runTool(s,"delete",tc.getString("remove"),null,null);
            verify(kept.pages==1&&text(kept,0,false).contains("North beach"),"Delete selected pages");
            for(String invalid:new String[]{"1-3","3-1","1,1"}){
                try{Edits.selection(s,"delete",invalid);throw new AssertionError("accepted "+invalid);}
                catch(IOException|IllegalArgumentException expected){}
            }
            verify(true,"Reject bad deletions");
            try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(runTool(s,"split","",null,null).file)){
                Source first=file("first.pdf");
                java.nio.file.Files.write(first.file.toPath(),Office.read(zip,"page-0001.pdf"));
                inspect(first);verify(zip.size()==3&&first.pages==1&&text(first,0,false).contains("A day at the coast"),"Split ZIP");
            }
        });
        test("compression",()->{
            Source compact=runTool(s,"compress","",null,null);
            verify(compact.pages==3&&text(compact,0,false).contains("A day at the coast"),"Lossless compression");
        });
        test("encryption",()->{
            Source locked=runTool(s,"protect",tc.getString("secret"),null,null);
            locked.password="wrong";try{inspect(locked);throw new AssertionError("accepted wrong password");}catch(Locked expected){}
            locked.password=tc.getString("secret");inspect(locked);
            verify(locked.pages==3&&text(locked,0,false).contains("A day at the coast"),"Password protection");
        });
        for(String key:new String[]{"note","highlight","watermark","type","draw","stamp","redact"})test(key,()->{
            float[] rect=key.equals("redact")?area(tc.getJSONArray("redaction")):mark;
            byte[] image=ink;
            if(key.equals("draw")){
                Bitmap b=Bitmap.createBitmap(180,50,Bitmap.Config.ARGB_8888);
                Paint p=new Paint();p.setStrokeWidth(6);
                new Canvas(b).drawLine(0,40,156,10,p);
                image=Edits.png(b);b.recycle();
            }
            Source out=runTool(s,key,tc.getString(key.equals("watermark")?"watermark":"note"),rect,image);
            int page=key.equals("watermark")?1:0;
            Bitmap before=render(s,page,600,false),after=render(out,page,600,false);
            try{
                verify(!before.sameAs(after)&&out.pages==s.pages,"Visible "+key);
                if(key.equals("redact"))verify(text(out,0,false).isEmpty()&&Color.red(after.getPixel(30,30))<3,"Removed text and pixels");
            }finally{before.recycle();after.recycle();}
        });
        test("JPG and images",()->{
            Source jpg=runTool(s,"jpg","",null,null);
            Source out=file("pictures.pdf");Office.convert(Arrays.asList(jpg,jpg),"pictures",out.file);inspect(out);
            verify(out.pages==2&&jpg.file.length()>2000,"JPEG and images to PDF");
        });
        for(String extension:new String[]{"docx","xlsx","pptx"}){
            String kind=extension.equals("docx")?"word":extension.equals("xlsx")?"excel":"slides";
            test(extension+" import",()->{
                Source in=file("sample."+extension),out=file("import-"+extension+".pdf");
                try(InputStream stream=getContext().getAssets().open(in.name);OutputStream target=new FileOutputStream(in.file)){copy(stream,target);}
                Office.convert(Arrays.asList(in),kind,out.file);inspect(out);
                String content=text(out,0,false);log(content.substring(0,Math.min(content.length(),140)));
                verify(content.contains("Coastal records")&&content.contains("Tide 38"),extension+" to PDF");
            });
            test(extension+" export",()->{
                Source pack=runTool(s,extension,"",null,null),back=file(extension+"-back.pdf");
                try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(pack.file)){
                    verify(zip.getEntry("[Content_Types].xml")!=null,"Office archive "+extension);
                }
                Office.convert(Arrays.asList(pack),kind,back.file);inspect(back);
                verify(extension.equals("pptx")?back.pages==3:text(back,0,false).toLowerCase(Locale.US).contains("coast"),extension+" round trip");
            });
        }
        test("certificates",()->{
            Source signed=file("signed.pdf");
            try(InputStream id=getContext().getAssets().open("test.p12")){
                Certificates.sign(s,0,id,"fixture-only".toCharArray(),signed.file);
            }
            verify(Certificates.verify(signed).startsWith("Intact"),"PKCS12 signing and verification");
            byte[] data=java.nio.file.Files.readAllBytes(signed.file.toPath());
            data[7]=data[7]=='6'?(byte)'5':(byte)'6';
            Source tampered=file("changed.pdf");java.nio.file.Files.write(tampered.file.toPath(),data);
            verify(Certificates.verify(tampered).startsWith("Invalid"),"Reject altered PDF");
        });
        verify(Arrays.equals(original,java.nio.file.Files.readAllBytes(s.file.toPath())),"Source preserved");
        File results=getTargetContext().getExternalFilesDir("checks");
        if(results!=null)for(File f:dir.listFiles())if(f.getName().matches("(signed|redact|docx|xlsx|pptx|import-.*|protect|note|type|draw|stamp|highlight|watermark)\\..+")){
            try(InputStream in=new FileInputStream(f);OutputStream out=new FileOutputStream(new File(results,f.getName()))){copy(in,out);}
        }
    }
    MainActivity launch(){
        android.content.Intent in=new android.content.Intent(getTargetContext(),MainActivity.class);
        in.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return (MainActivity)startActivitySync(in);
    }
    void waitDraw(MainActivity a,boolean reader)throws Exception{
        long timeout=SystemClock.elapsedRealtime()+60000;
        while(SystemClock.elapsedRealtime()<timeout){
            boolean[] ready={false};
            runOnMainSync(()->ready[0]=a.root.getWidth()>0&&!a.busy&&(!reader||a.reader!=null&&a.reader.bitmap!=null));
            if(ready[0]){waitForIdleSync();return;}
            SystemClock.sleep(200);
        }
        throw new AssertionError("Screen did not load within 60 seconds");
    }
    void capture(android.view.View view,String name)throws Exception{
        waitForIdleSync();
        Bitmap[] screen={null};
        runOnMainSync(()->{
            screen[0]=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(screen[0]));
        });
        File f=new File(getTargetContext().getExternalFilesDir("checks"),name+".png");
        try(OutputStream stream=new FileOutputStream(f)){
            screen[0].compress(Bitmap.CompressFormat.PNG,100,stream);
        }finally{screen[0].recycle();}
    }
    void screens(Source sample)throws Exception{
        android.content.Context ctx=getTargetContext();
        android.content.SharedPreferences prefs=ctx.getSharedPreferences("appearance",0);
        boolean existing=prefs.contains("dark"),initial=prefs.getBoolean("dark",false);
        try{
            prefs.edit().putBoolean("dark",false).commit();
            MainActivity a=launch();waitDraw(a,false);
            verify("PDF Solutionz".contentEquals(ctx.getApplicationInfo().loadLabel(ctx.getPackageManager()))&&!a.dark,"App label and light appearance");
            capture(a.root,"home");
            verify(a.groups.size()==5&&a.names.length==30&&!java.util.Arrays.asList(a.names).contains(null),"29 tools and sample");
            runOnMainSync(()->a.show(sample,MainActivity.OPEN));waitDraw(a,true);
            capture(a.root,"reader");
            runOnMainSync(()->{a.next.performClick();});
            waitDraw(a,true);
            verify(a.page==1,"Next page button");
            runOnMainSync(()->a.prev.performClick());waitDraw(a,true);
            verify(a.page==0,"Previous page button");
            runOnMainSync(()->a.act(Art.TEXT));
            waitDraw(a,false);
            verify(a.mode==MainActivity.RESULT,"Text screen");
            capture(a.root,"text");
            runOnMainSync(()->a.onBackPressed());waitDraw(a,true);
            File cancel=File.createTempFile("cancel",".pdf",a.dir);
            runOnMainSync(()->{
                a.pending=cancel;a.onActivityResult(MainActivity.SAVE_AS,Activity.RESULT_CANCELED,null);
            });
            verify(!cancel.exists()&&a.pending==null&&sample.file.isFile(),"Cancel export preserves input");
            runOnMainSync(()->{a.sources.add(sample);a.sources.add(sample);a.mergeUi();});
            capture(a.root,"merge");
            runOnMainSync(()->{a.home();a.finish();});waitForIdleSync();
            prefs.edit().putBoolean("dark",true).commit();
            MainActivity dark=launch();waitDraw(dark,false);
            verify(dark.dark&&dark.INK!=a.INK&&dark.WHITE!=a.WHITE,"Saved dark appearance");
            capture(dark.root,"dark");
            runOnMainSync(()->dark.showTools());waitForIdleSync();
            SystemClock.sleep(400);
            android.app.UiAutomation automation=getUiAutomation();
            Bitmap frame=automation.takeScreenshot();
            if(frame!=null){
                try(OutputStream out=new FileOutputStream(new File(ctx.getExternalFilesDir("checks"),"tools.png"))){
                    frame.compress(Bitmap.CompressFormat.PNG,100,out);
                }finally{frame.recycle();}
            }
            runOnMainSync(()->dark.finish());waitForIdleSync();
        }finally{
            if(existing)prefs.edit().putBoolean("dark",initial).commit();
            else prefs.edit().remove("dark").commit();
        }
    }
    @Override public void onStart(){
        Bundle b=new Bundle();
        try{
            android.content.Context ctx=getTargetContext();
            dir=new File(ctx.getCacheDir(),"apptest");dir.mkdirs();
            log("Starting "+ctx.getPackageName()+" API "+Build.VERSION.SDK_INT);
            verify(ctx.checkSelfPermission("android.permission.INTERNET")!=0,"No internet permission");
            Source s=Sample.create(dir);
            verify(s.pages==3,"Read generated three-page PDF");
            test("page ranges",()->{
                verify(Arrays.equals(range("3, 1-2",3),new int[]{2,0,1}),"Page order");
                String[] invalid={"","0","-1","1-4","2,2","1-","3-2","1,,3"};
                for(String v:invalid){try{range(v,3);throw new AssertionError(v);}catch(IllegalArgumentException wanted){}}
                verify(true,"Reject invalid page ranges");
            });
            test("extract text",()->{String txt=text(s,0,false);log(txt);verify(txt.contains("A day at the coast"),"Text extraction");});
            test("table",()->{String csv=text(s,1,true);log(csv);verify(csv.contains("\"North beach\",\"07:40\",\"1.6 m\""),"CSV columns");});
            test("render",()->{
                Bitmap img=render(s,0,720,false);verify(img.getHeight()>=720 && img.getWidth()>500,"Rendered page");img.recycle();
            });
            test("export PNG",()->{
                File png=new File(dir,"pic.png");png(s,0,png);
                BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                BitmapFactory.decodeFile(png.getPath(),opt);verify(opt.outHeight>=2400,"PNG export");
            });
            Source extract=new Source("extract.pdf",new File(dir,"extract.pdf"));
            test("extract",()->{
                edit(s,new int[]{2,0},0,extract.file);
                inspect(extract);verify(extract.pages==2&&text(extract,0,false).contains("A scanned note"),"Extract and reorder");
            });
            test("rotate",()->{
                Source rotated=new Source("r.pdf",new File(dir,"r.pdf"));
                edit(s,new int[]{1},90,rotated.file);inspect(rotated);
                Bitmap img=render(rotated,1,710,false);
                verify(rotated.pages==3&&img.getWidth()>img.getHeight(),"Rotate selected page");
                img.recycle();
                img=render(rotated,0,710,false);
                verify(img.getWidth()<img.getHeight(),"Retain unselected page orientation");img.recycle();
            });
            test("merge",()->{
                Source merged=new Source("m.pdf",new File(dir,"m.pdf"));
                merge(Arrays.asList(s,extract),merged.file);inspect(merged);
                verify(merged.pages==5&&text(merged,4,false).contains("A day at the coast"),"Merge and reopen");
            });
            expanded(s);
            test("OCR",()->{String txt=ocr(ctx,s,2);log(txt);verify(txt.toLowerCase(Locale.US).contains("lighthouse"),"OCR from image");});
            test("native screens",()->screens(s));
        }catch(Throwable e){log("FAIL "+Log.getStackTraceString(e));}
        if(dir!=null)MainActivity.clear(dir);
        log("Tests finished");b.putString("stream","\n"+notes.toString());finish(notes.indexOf("FAIL")<0?-1:0,b);
    }
}
