package app.pdfsolutionz.offline;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static app.pdfsolutionz.offline.Art.*;
import static app.pdfsolutionz.offline.Engine.Source;

public class MainActivity extends Ui {
    static final int PICK=51,SAVE_AS=52,OPEN=-1;
    static final int HOME=0,READER=1,COMBINE=2,RESULT=3;
    static final String PDF="application/pdf";
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final ArrayList<Source> sources=new ArrayList<>();
    File dir,pending;
    int pendingTool=OPEN,mode=HOME,page,renderToken;
    boolean busy;
    Source current;
    Reader reader;
    TextView position;
    LinearLayout prev,next;
    SeekBar scrub;
    View loading;
    Dialog modal;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        long cutoff=System.currentTimeMillis()-24*3600_000L;
        File[] items=getCacheDir().listFiles();
        if(items!=null)for(File f:items)if(f.getName().startsWith("session-") && f.lastModified()<cutoff)clear(f);
        String id=state==null?null:state.getString("session");
        dir=new File(getCacheDir(),id!=null?id:"session-"+UUID.randomUUID());
        dir.mkdirs();home();
        if(state!=null){
            pendingTool=state.getInt("tool",OPEN);page=state.getInt("page");
            if(state.getString("pending")!=null)pending=new File(dir,state.getString("pending"));
            int last=state.getInt("mode");
            int n=state.getInt("count");
            ArrayList<Source> previous=new ArrayList<>();
            for(int i=0;i<n;i++){
                File f=new File(dir,state.getString("file"+i));
                if(f.exists())previous.add(new Source(state.getString("name"+i),f));
            }
            if(!previous.isEmpty()){
                if(last==COMBINE){sources.addAll(previous);mergeUi();}
                else {current=previous.get(0);current.pages=state.getInt("pages",1);viewer();}
            }
            return;
        }
        Intent incoming=getIntent();
        if(incoming!=null && PDF.equals(incoming.getType())){
            Uri u=null;
            if(Intent.ACTION_VIEW.equals(incoming.getAction()))u=incoming.getData();
            else if(Intent.ACTION_SEND.equals(incoming.getAction())){
                Object obj=incoming.getParcelableExtra(Intent.EXTRA_STREAM);
                if(obj instanceof Uri)u=(Uri)obj;
            }
            if(u!=null)load(Collections.singletonList(u),OPEN);
        }
    }
    static void clear(File directory){
        File[] files=directory.listFiles();
        if(files!=null)for(File file:files)file.delete();
        directory.delete();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString("session",dir.getName());state.putInt("tool",pendingTool);
        state.putInt("page",page);state.putInt("mode",mode);
        if(pending!=null)state.putString("pending",pending.getName());
        List<Source> save=mode==COMBINE?sources:current!=null?Collections.singletonList(current):Collections.emptyList();
        state.putInt("count",save.size());if(current!=null)state.putInt("pages",current.pages);
        for(int i=0;i<save.size();i++){
            state.putString("file"+i,save.get(i).file.getName());state.putString("name"+i,save.get(i).name);
        }
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        if(mode==HOME)homeUi(()->pick(OPEN),this::about,this::startTool);
        if(mode==READER)viewer();
        if(mode==COMBINE)mergeUi();
    }
    @Override public void onDestroy(){
        renderToken++;
        if(modal!=null)modal.dismiss();
        if(isFinishing()){File old=dir;worker.execute(()->clear(old));}
        worker.shutdown();super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(busy)return;
        if(mode==HOME)super.onBackPressed();
        else if(mode==RESULT || (mode==COMBINE && current!=null))viewer();
        else home();
    }
    void home(){
        mode=HOME;renderToken++;page=0;current=null;reader=null;sources.clear();
        homeUi(()->pick(OPEN),this::about,this::startTool);
    }
    static final String OFFICE="application/vnd.openxmlformats-officedocument.";
    static final int IMPORT=61,IDENTITY=62,STAMP=63;
    static String mime(String kind){
        switch(kind){
            case "docx":case "word":return OFFICE+"wordprocessingml.document";
            case "xlsx":case "excel":return OFFICE+"spreadsheetml.sheet";
            case "pptx":case "slides":return OFFICE+"presentationml.presentation";
            case "pictures":return "image/*";
            case "jpg":return "image/jpeg";
            case "zip":return "application/zip";
            default:return PDF;
        }
    }
    static boolean conversion(String key){return Arrays.asList("pictures","word","excel","slides").contains(key);}
    void browse(int code,String kind){
        Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(code==IDENTITY?"*/*":mime(kind))
            .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if(kind.equals("pictures")){
            in.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png"});
            in.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,code==IMPORT);
        }
        try{startActivityForResult(in,code);}catch(ActivityNotFoundException e){alert("Files unavailable","Enable the Android Files app.");}
    }
    void makePdf(Intent data){
        ArrayList<Uri> inputs=new ArrayList<>();
        if(data.getClipData()!=null){
            ClipData c=data.getClipData();
            for(int i=0;i<c.getItemCount();i++)inputs.add(c.getItemAt(i).getUri());
        }else if(data.getData()!=null)inputs.add(data.getData());
        if(inputs.isEmpty()||pendingTool<0)return;
        String kind=keys[pendingTool];
        task("Converting to PDF…",()->{
            ArrayList<Source> parts=new ArrayList<>();
            try{
                for(Uri uri:inputs)parts.add(Engine.importFile(this,dir,uri));
                Source output=new Source(parts.get(0).name.replaceFirst("\\.[^.]+$","")+".pdf",temp(".pdf"));
                Office.convert(parts,kind,output.file);Engine.inspect(output);return output;
            }finally{for(Source input:parts)input.file.delete();}
        },out->save(out.file,PDF,out.name));
    }
    void ask(String title,String help,String initial,boolean secret,Consumer<String> done){
        LinearLayout view=column();pad(view,23,5,23,0);
        EditText field=put(view,new EditText(this),M,W);field.setSingleLine();
        field.setText(initial);field.setSaveEnabled(false);field.setContentDescription(title);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(secret?128:1000)});
        if(secret)field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        else field.selectAll();
        AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setMessage(help).setView(view)
            .setNegativeButton("Cancel",null).setPositiveButton("Continue",null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=field.getText().toString();
            if(value.trim().isEmpty()){field.setError("Enter a value.");return;}
            if(!secret&&!initial.contains("-")&&initial.isEmpty()&&value.length()>100){field.setError("Use up to 100 characters.");return;}
            d.dismiss();done.accept(value);
        });
    }
    void signID(Uri uri){
        if(current==null||uri==null)return;
        Source s=current;int n=page;
        ask("Sign with ID","Password for the PKCS#12 signing ID. This adds an invisible certificate signature.","",true,
            pass->task("Signing and verifying…",()->{
                try(InputStream in=getContentResolver().openInputStream(uri)){
                    File out=temp(".pdf");Certificates.sign(s,n,in,pass.toCharArray(),out);return out;
                }
            },out->save(out,PDF,s.stem()+"-signed.pdf")));
    }
    void signImage(Uri uri){
        if(current==null||uri==null)return;
        task("Opening signature…",()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                byte[] data=Office.bytes(in);
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(data,0,data.length,opts);
                if(opts.outWidth<=0||opts.outHeight<=0||(long)opts.outWidth*opts.outHeight>10000000)
                    throw new IOException("Choose a signature image under 10 megapixels.");
                return data;
            }
        },data->position("stamp","",data));
    }
    void placeDialog(String key,String text,Bitmap preview,byte[] image){
        boolean draw=preview==null;
        CanvasPad pad=new CanvasPad(this,preview,image,key.equals("redact"));
        Dialog window=new Dialog(this,dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=column();body.setBackgroundColor(LIGHT);
        LinearLayout h=header(body,names[id(key)],window::dismiss);
        put(h,button("Clear",-1,TINT,GREEN,pad::clear),W,W);
        String hint=draw?"Draw your signature. This adds a visible mark only.":"Drag a rectangle on page "+(page+1)+". Drag again to adjust.";
        if(key.equals("redact"))hint+=" This permanently removes the selected content. All pages become images without searchable text, forms or signatures.";
        TextView help=put(body,label(hint,14,MUTED,false),M,W);pad(help,18,12,18,12);
        put(body,pad,M,0,1);
        LinearLayout footer=put(body,column(),M,W);pad(footer,16,12,16,16);
        put(footer,button(draw?"Place signature":"Save copy",SAVE,GREEN,ON,()->{
            if(!pad.changed){toast(draw?"Draw a signature first.":"Choose an area on the page.");return;}
            if(draw){
                Bitmap ink=pad.signature();
                try{byte[] data=Edits.png(ink);window.dismiss();position(key,text,data);}
                catch(IOException ex){alert("Signature",ex.getMessage());}finally{ink.recycle();}
            }else{float[] area=pad.selection();window.dismiss();produce(key,text,area,image);}
        }),M,W);
        window.setOnDismissListener(d->{if(preview!=null)preview.recycle();if(pad.stamp!=null)pad.stamp.recycle();});
        if(Build.VERSION.SDK_INT>=30)body.setOnApplyWindowInsetsListener((v,in)->{
            Insets a=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left,a.top,a.right,a.bottom);return in;
        });
        window.setContentView(body);window.show();
    }
    void position(String key,String text,byte[] image){
        Source s=current;int n=page;
        task("Preparing page…",()->Engine.render(s,n,1500,false),b->placeDialog(key,text,b,image));
    }
    void produce(String key,String text,float[] area,byte[] image){
        String ext=key.equals("split")?"zip":Arrays.asList("jpg","docx","xlsx","pptx").contains(key)?key:"pdf";
        Source s=current;int n=page;
        task("Preparing "+ext.toUpperCase(Locale.US)+"…",()->{
            File out=temp("."+ext);
            Edits.process(this,s,n,key,text,area,image,out);return out;
        },out->{
            if(key.equals("compress"))toast(String.format(Locale.US,"%,d → %,d bytes",s.file.length(),out.length()));
            save(out,mime(ext),s.stem()+"-"+key+"."+ext);
        });
    }
    void more(int tool){
        String key=keys[tool],title=names[tool];
        switch(key){
            case "verify":
                task("Checking signatures…",()->Certificates.verify(current),msg->alert("Signatures",msg));return;
            case "sign":browse(IDENTITY,key);return;
            case "stamp":browse(STAMP,"pictures");return;
            case "draw":placeDialog(key,"",null,null);return;
            case "type":ask(title,"Type your name to add a visual signature.","",false,text->
                task("Creating signature…",()->Edits.typed(text),bytes->position(key,text,bytes)));return;
            case "highlight":case "redact":position(key,"",null);return;
            case "note":ask(title,"Enter a short note, then choose its position.","",false,v->position(key,v,null));return;
            case "protect":
                ask(title,"Choose 8–32 printable ASCII characters. Avoid commas and outer spaces.","",true,p->
                    ask(title,"Confirm the new password.","",true,c->{
                        if(c.equals(p))produce(key,p,null,null);else alert(title,"Passwords differ.");
                    }));return;
            case "delete":case "order":
                boolean order=key.equals("order");
                ask(title,order?"Enter every page exactly once, e.g. 3, 1-2.":"Enter pages to remove, e.g. 2, 4-5.",
                    order?"1-"+current.pages:""+(page+1),false,v->produce(key,v,null,null));return;
            case "watermark":ask(title,"Show this text across every page.","",false,v->produce(key,v,null,null));return;
            default:produce(key,"",null,null);
        }
    }
    void startTool(int tool){
        if(tool>=0&&conversion(keys[tool])){pendingTool=tool;browse(IMPORT,keys[tool]);return;}
        if(tool==SAMPLE) task("Creating sample…",()->Sample.create(dir),s->show(s,OPEN));
        else pick(tool);
    }
    void pick(int tool){
        pendingTool=tool;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(PDF).addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if(tool==MERGE)intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{startActivityForResult(intent,PICK);}catch(ActivityNotFoundException e){alert("Files unavailable","Enable the Android Files app to open a document.");}
    }
    void save(File file,String mime,String name){
        pending=file;
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime).putExtra(Intent.EXTRA_TITLE,name).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try{startActivityForResult(intent,SAVE_AS);}catch(ActivityNotFoundException e){alert("Save unavailable","Enable the Android Files app to save your export.");}
    }
    @Override protected void onActivityResult(int code,int status,Intent data){
        super.onActivityResult(code,status,data);
        if(status!=RESULT_OK || data==null){if(code==SAVE_AS)discard();return;}
        if(code==IMPORT){makePdf(data);return;}
        if(code==IDENTITY){signID(data.getData());return;}
        if(code==STAMP){signImage(data.getData());return;}
        if(code==SAVE_AS && pending!=null){
            final File output=pending;
            task("Saving a copy…",()->{Engine.export(this,output,data.getData());return true;},v->{discard();toast("Saved to the location you chose.");});
        } else if(code==PICK){
            ArrayList<Uri> list=new ArrayList<>();
            ClipData clip=data.getClipData();
            if(clip!=null)for(int i=0;i<clip.getItemCount();i++)list.add(clip.getItemAt(i).getUri());
            else if(data.getData()!=null)list.add(data.getData());
            if(!list.isEmpty())load(list,pendingTool);
        }
    }
    void discard(){if(pending!=null)pending.delete();pending=null;}
    void load(List<Uri> uris,int tool){
        task(uris.size()>1?"Opening PDFs…":"Opening PDF…",()->{
            List<Source> imported=new ArrayList<>();
            for(Uri uri:uris)imported.add(Engine.importFile(this,dir,uri));
            return imported;
        },files->task("Reading pages…",()->{
            for(Source s:files)Engine.inspect(s);
            return files;
        },items->{
            if(tool==MERGE){
                if(mode!=COMBINE)sources.clear();
                sources.addAll(items);mergeUi();
            }else show(items.get(0),tool);
        }));
    }
    void show(Source s,int tool){
        current=s;page=0;viewer();if(tool!=OPEN)act(tool);
    }
    <T> void task(String message,Callable<T> work,Consumer<T> done){
        if(busy)return; busy=true;
        LinearLayout row=row();pad(row,24,22,24,22);
        put(row,new ProgressBar(this),32,32);gap(row,18);put(row,label(message,16,INK,true),0,W,1);
        modal=new AlertDialog.Builder(this).setView(row).setCancelable(false).show();
        worker.execute(()->{
            try{
                T value=work.call();
                runOnUiThread(()->{if(endTask())done.accept(value);});
            }catch(Exception | LinkageError | OutOfMemoryError e){
                runOnUiThread(()->{if(endTask())problem(e,()->task(message,work,done));});
            }
        });
    }
    boolean endTask(){
        busy=false;if(isDestroyed()||isFinishing())return false;
        if(modal!=null)modal.dismiss();modal=null;return true;
    }
    void problem(Throwable e,Runnable retry){
        if(e instanceof Engine.Locked){
            Source s=((Engine.Locked)e).source;
            EditText password=new EditText(this);password.setSingleLine();
            password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
            password.setHint("PDF password");password.setSaveEnabled(false);
            LinearLayout form=column();pad(form,24,8,24,0);put(form,password,M,W);
            new AlertDialog.Builder(this).setTitle(s.password==null?"Unlock PDF":"Incorrect password")
                .setMessage(s.name).setView(form).setPositiveButton("Unlock",(d,i)->{s.password=password.getText().toString();retry.run();})
                .setNegativeButton("Cancel",null).show();return;
        }
        String msg=e instanceof OutOfMemoryError?"This page requires more memory than is available. Try a smaller PDF.":
                e instanceof IOException||e instanceof IllegalArgumentException?String.valueOf(e.getMessage()):
                "Check that your PDF is readable and try again.";
        alert("Couldn’t complete the action",msg);
    }
    void viewer(){
        mode=READER;sources.clear();
        LinearLayout body=column();
        LinearLayout h=header(body,current.name,this::home);
        put(h,icon(INFO,"Document details",()->alert("Document details",current.name+"\n"+current.pages+" pages\n"+
            String.format(Locale.US,"%.1f KB",current.file.length()/1024.0)+"\n\nPinch or double tap to zoom. Swipe between pages, or tap the page count to jump.")),48,48);
        FrameLayout display=put(body,new FrameLayout(this),M,0,1);
        reader=new Reader(this,step->go(page+step));reader.setBackgroundColor(BOARD);display.addView(reader,new FrameLayout.LayoutParams(M,M));
        loading=new ProgressBar(this);display.addView(loading,new FrameLayout.LayoutParams(dp(38),dp(38),Gravity.CENTER));
        LinearLayout bar=put(body,row(),M,60);bar.setBackgroundColor(WHITE);pad(bar,7,0,7,0);
        prev=put(bar,icon(LEFT,"Previous page",()->go(page-1)),48,48);
        position=put(bar,label("",15,INK,true),W,48);position.setGravity(Gravity.CENTER);position.setMinWidth(dp(60));
        tap(position,0,12,0,this::jump);
        scrub=put(bar,new SeekBar(this),0,48,1);scrub.setMax(current.pages-1);scrub.setEnabled(current.pages>1);scrub.setContentDescription("Page");
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int value,boolean user){if(user)position.setText((value+1)+" / "+current.pages);}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){go(s.getProgress());}
        });
        next=put(bar,icon(NEXT,"Next page",()->go(page+1)),48,48);
        LinearLayout actions=put(body,row(),M,W);actions.setBackgroundColor(WHITE);pad(actions,14,1,14,13);
        put(actions,button("Get text",TEXT,TINT,GREEN,()->act(TEXT)),0,W,1);gap(actions,10);
        put(actions,button("Tools",GRID,GREEN,ON,this::showTools),0,W,1);
        set(body);go(page);
    }
    void go(int index){
        if(index<0 || index>=current.pages)return;
        page=index;int token=++renderToken;
        position.setText((page+1)+" / "+current.pages);scrub.setProgress(page);
        disable(prev,page==0);disable(next,page+1==current.pages);
        loading.setVisibility(View.VISIBLE);reader.show(null);
        Source item=current;
        int resolution=Math.min(2304,Math.max(1450,getResources().getDisplayMetrics().widthPixels*2));
        worker.execute(()->{
            try{
                Bitmap b=Engine.render(item,index,resolution,false);
                runOnUiThread(()->{
                    if(token!=renderToken){b.recycle();return;}
                    loading.setVisibility(View.GONE);reader.show(b);
                });
            }catch(Exception | LinkageError | OutOfMemoryError e){
                runOnUiThread(()->{if(token==renderToken){loading.setVisibility(View.GONE);problem(e,()->go(index));}});
            }
        });
    }
    void jump(){
        EditText field=new EditText(this);field.setInputType(InputType.TYPE_CLASS_NUMBER);field.setHint("1 – "+current.pages);
        LinearLayout area=column();pad(area,22,6,22,0);put(area,field,M,W);
        new AlertDialog.Builder(this).setTitle("Go to page").setView(area).setNegativeButton("Cancel",null)
          .setPositiveButton("Go",(d,i)->{try{int p=Integer.parseInt(field.getText().toString());if(p>=1&&p<=current.pages){go(p-1);return;}}
            catch(NumberFormatException ignored){}toast("Enter a page from 1 to "+current.pages);}).show();
    }
    void showTools(){
        Dialog sheet=new Dialog(this,dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=column();body.setBackgroundColor(LIGHT);
        header(body,"PDF tools",sheet::dismiss);LinearLayout inner=column();scroll(body,inner);pad(inner,16,21,16,32);
        if(current!=null){put(inner,label("Page "+(page+1)+" of "+current.pages,16,MUTED,true),M,W);gap(inner,12);}
        tools(inner,false,id->{sheet.dismiss();if(current==null||conversion(keys[id]))startTool(id);else act(id);});
        if(Build.VERSION.SDK_INT>=30){
            sheet.getWindow().setDecorFitsSystemWindows(false);
            body.setOnApplyWindowInsetsListener((view,insets)->{
                Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(a.left,a.top,a.right,a.bottom);return insets;
            });
        }
        sheet.setContentView(body);sheet.show();
    }
    void act(int tool){
        if(tool>SAMPLE){
            if(current.password!=null&&!keys[tool].equals("protect")&&!keys[tool].equals("verify"))
                new AlertDialog.Builder(this).setTitle("Export unlocked copy").setMessage("The exported copy will have no password.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->more(tool)).show();
            else more(tool);
            return;
        }
        if(tool==MERGE){sources.clear();sources.add(current);mergeUi();pick(MERGE);return;}
        if(tool==EXTRACT || tool==ROTATE){editUi(tool);return;}
        Source s=current;int n=page;
        if(tool==IMAGE){
            task("Rendering PNG…",()->{File file=temp(".png");Engine.png(s,n,file);return file;},
                    file->save(file,"image/png",s.stem()+"-page-"+(n+1)+".png"));return;
        }
        task(tool==OCR?"Recognizing English text…":"Reading page "+(n+1)+"…",
              ()->tool==OCR?Engine.ocr(this,s,n):Engine.text(s,n,tool==TABLE),
              text->{
                  if(text.trim().isEmpty()){
                      if(tool==TEXT)new AlertDialog.Builder(this).setTitle("No selectable text")
                          .setMessage("Try offline English text recognition on this page.").setPositiveButton("Scan text",(d,i)->act(OCR))
                          .setNegativeButton("Cancel",null).show();
                      else alert(tool==TABLE?"No table detected":"No English text detected",
                          tool==TABLE?"Try a page with aligned columns of selectable text.":"Try another page or a clearer scan.");
                  }else outputUi(text,tool);
              });
    }
    File temp(String suffix) throws IOException{return File.createTempFile("export",suffix,dir);}
    void editUi(int tool){
        boolean rotate=tool==ROTATE;
        LinearLayout form=column();pad(form,22,9,22,0);
        put(form,label("Pages 1–"+current.pages+"   ·   Separate ranges with commas.",14,MUTED,false),M,W);
        EditText pages=put(form,new EditText(this),M,W);pages.setSingleLine();pages.setText(""+(page+1));pages.selectAll();
        pages.setHint("1, 3-5");pages.setContentDescription("Page numbers or ranges");
        LinearLayout options=put(form,row(),M,W);
        put(options,button("Current",-1,TINT,GREEN,()->pages.setText(""+(page+1))),W,W);gap(options,8);
        put(options,button("All pages",-1,TINT,GREEN,()->pages.setText("1-"+current.pages)),W,W);
        Spinner direction=new Spinner(this);
        if(rotate){
            gap(form,10);
            ArrayAdapter<String> choices=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"90° clockwise","90° counterclockwise","180°"});
            direction.setAdapter(choices);put(form,direction,M,48);
        }
        gap(form,12);put(form,label(rotate?"Save the full PDF with the selected pages rotated.":"Save only these pages, in the order entered.",14,MUTED,false),M,W);
        if(current.password!=null)put(form,label("Exported copies may be unprotected.",14,MUTED,true),M,W);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(names[tool]).setView(form).setPositiveButton("Save copy",null).setNegativeButton("Cancel",null).create();
        dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                int[] order=Engine.range(pages.getText().toString(),current.pages);
                int degrees=rotate?new int[]{90,-90,180}[direction.getSelectedItemPosition()]:0;
                dialog.dismiss();Source s=current;
                task("Creating PDF…",()->{File file=temp(".pdf");Engine.edit(s,order,degrees,file);return file;},
                    file->save(file,PDF,s.stem()+(rotate?"-rotated.pdf":"-pages.pdf")));
            }catch(IllegalArgumentException e){pages.setError(e.getMessage());}
        });
    }
    void mergeUi(){
        mode=COMBINE;renderToken++;
        LinearLayout body=column();header(body,"Merge PDFs",this::onBackPressed);
        LinearLayout list=column();scroll(body,list);pad(list,16,21,16,14);
        put(list,label("Arrange your files",21,INK,true),M,W);gap(list,6);
        put(list,label("Use the arrows to set the page order. Forms and annotations are flattened in the new PDF.",14,MUTED,false),M,W);gap(list,17);
        for(int i=0;i<sources.size();i++){
            int index=i;Source s=sources.get(i);
            LinearLayout item=put(list,row(),M,W);item.setBackground(shape(WHITE,14,EDGE));pad(item,13,9,3,9);
            LinearLayout left=put(item,column(),0,W,1);
            TextView name=put(left,label(s.name,15,INK,true),M,W);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if(s.pages>0)put(left,label(s.pages+(s.pages==1?" page":" pages"),13,MUTED,false),M,W);
            LinearLayout up=put(item,icon(UP,"Move up",()->{Collections.swap(sources,index,index-1);mergeUi();}),44,48);disable(up,i==0);
            LinearLayout down=put(item,icon(DOWN,"Move down",()->{Collections.swap(sources,index,index+1);mergeUi();}),44,48);disable(down,i==sources.size()-1);
            put(item,icon(CLOSE,"Remove file",()->{sources.remove(index);mergeUi();}),44,48);gap(list,10);
        }
        put(list,button("Add PDFs",PLUS,TINT,GREEN,()->pick(MERGE)),M,W);
        gap(list,12);
        put(list,label("Choose at least two files. The merged PDF is saved without a password.",14,MUTED,false),M,W);
        LinearLayout footer=put(body,column(),M,W);pad(footer,16,10,16,16);
        LinearLayout merge=put(footer,button("Merge and save",MERGE,GREEN,ON,()->{
            ArrayList<Source> inputs=new ArrayList<>(sources);
            task("Combining PDFs…",()->{File f=temp(".pdf");Engine.merge(inputs,f);return f;},f->save(f,PDF,"Combined.pdf"));
        }),M,W);
        disable(merge,sources.size()<2);set(body);
    }
    void outputUi(String text,int tool){
        mode=RESULT;renderToken++;
        LinearLayout body=column();boolean csv=tool==TABLE;
        header(body,tool==OCR?"Recognized text":csv?"Table CSV":"Page text",this::viewer);
        LinearLayout area=column();scroll(body,area);pad(area,18,20,18,22);
        put(area,label("Page "+(page+1)+(csv?"   ·   Check column alignment before use.":tool==OCR?"   ·   English OCR, review for errors.":"   ·   Select text to copy."),14,MUTED,true),M,W);
        gap(area,12);
        TextView copy=put(area,label(text,csv?14:17,INK,false),M,W);
        copy.setTextIsSelectable(true);copy.setBackground(shape(WHITE,15,EDGE));pad(copy,16,16,16,16);copy.setLineSpacing(dp(4),1);
        if(csv)copy.setTypeface(Typeface.MONOSPACE);
        LinearLayout bottom=put(body,row(),M,W);pad(bottom,14,12,14,14);
        put(bottom,button("Copy",COPY,TINT,GREEN,()->{
            ClipboardManager cb=getSystemService(ClipboardManager.class);cb.setPrimaryClip(ClipData.newPlainText("PDF text",text));
            if(Build.VERSION.SDK_INT<33)toast("Copied.");
        }),0,W,1);gap(bottom,10);
        put(bottom,button(csv?"Save CSV":"Save TXT",SAVE,GREEN,ON,()->{
            String suffix=csv?".csv":".txt";
            task("Preparing export…",()->{
                File f=temp(suffix);try(OutputStream out=new FileOutputStream(f)){out.write(text.getBytes(StandardCharsets.UTF_8));}return f;
            },file->save(file,csv?"text/csv":"text/plain",current.stem()+"-page-"+(page+1)+suffix));
        }),0,W,1);
        set(body);
    }
    void about(){
        new AlertDialog.Builder(this).setTitle("PDF Solutionz")
            .setMessage("Version 2.0.0 · Offline PDF toolkit.\n\nPDF files are processed locally. Temporary copies are private to the app and removed on exit or during later cleanup. Exports go to the location you select in Files.\n\nScan text uses English OCR. Table CSV looks for aligned text on the current page. Review the output before use.\n\nPowered by MuPDF 1.28.5 and Tesseract4Android 4.9.0.")
            .setPositiveButton("Done",null).setNeutralButton("Licenses",(d,i)->licenses()).show();
    }
    void licenses(){
        StringBuilder licenses=new StringBuilder();
        for(String name:new String[]{"Notices.txt","AGPL.txt","Apache.txt"})try(
            BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open(name),StandardCharsets.UTF_8))){
            for(String line;(line=r.readLine())!=null;)licenses.append(line).append('\n');
        }catch(IOException ignored){}
        new AlertDialog.Builder(this).setTitle("Open source licenses").setMessage(licenses.toString()).setPositiveButton("Done",null).show();
    }
}
