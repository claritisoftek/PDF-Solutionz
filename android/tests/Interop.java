package app.pdfsolutionz.offline;

import android.app.Instrumentation;
import android.os.Bundle;
import java.io.*;
import java.util.Arrays;
import java.util.Locale;
import static app.pdfsolutionz.offline.Engine.*;

/** Optional exchange tests using synthetic exports from windows/tests/extended.py. */
public class Interop extends Instrumentation {
    private File dir;
    private Source fromWindows(String name)throws IOException{
        Source input=new Source(name,new File(dir,name));
        try(InputStream stream=getContext().getAssets().open(name);
            OutputStream target=new FileOutputStream(input.file)){copy(stream,target);}
        return input;
    }
    private final StringBuilder result=new StringBuilder();
    private void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        result.append("PASS ").append(name).append('\n');
    }
    public void onCreate(Bundle state){super.onCreate(state);start();}
    @Override public void onStart(){
        dir=new File(getTargetContext().getCacheDir(),"exchange");dir.mkdirs();
        try{
            check(Certificates.verify(fromWindows("signed.pdf")).startsWith("Intact"),"Windows signature");
            check(Certificates.verify(fromWindows("altered.pdf")).startsWith("Invalid"),"Windows tampered signature");
            Source locked=fromWindows("protect.pdf");
            locked.password=Office.json(getContext(),"cases.json").getString("secret");
            inspect(locked);check(locked.pages==4,"Windows password protection");
            Source redacted=fromWindows("redact.pdf");
            check(text(redacted,0,false).isEmpty(),"Windows redaction");
            for(String ext:new String[]{"docx","xlsx","pptx"}){
                String kind=ext.equals("docx")?"word":ext.equals("xlsx")?"excel":"slides";
                Source out=new Source(ext+".pdf",new File(dir,ext+".pdf"));
                Office.convert(Arrays.asList(fromWindows(ext+"."+ext)),kind,out.file);
                inspect(out);
                check(ext.equals("pptx")?out.pages==4:text(out,0,false).toLowerCase(Locale.US).contains("coast"),"Windows "+ext);
            }
        }catch(Throwable failure){result.append("FAIL ").append(android.util.Log.getStackTraceString(failure));}
        finally{MainActivity.clear(dir);}
        Bundle report=new Bundle();report.putString("stream","\n"+result.toString());
        finish(result.indexOf("FAIL")<0?-1:0,report);
    }
}
