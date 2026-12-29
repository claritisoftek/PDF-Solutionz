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
            test("OCR",()->{String txt=ocr(ctx,s,2);log(txt);verify(txt.toLowerCase(Locale.US).contains("lighthouse"),"OCR from image");});
        }catch(Throwable e){log("FAIL "+Log.getStackTraceString(e));}
        if(dir!=null)MainActivity.clear(dir);
        log("Tests finished");b.putString("stream","\n"+notes.toString());finish(notes.indexOf("FAIL")<0?-1:0,b);
    }
}
