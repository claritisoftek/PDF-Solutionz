package app.pdfsolutionz.offline;
import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import static app.pdfsolutionz.offline.Art.*;

abstract class Ui extends Activity {
    static final int W=-2,M=-1,MINT=0xff7ee8b7,PINE=0xff202d30;
    int WHITE,INK,GREEN,MUTED,LIGHT,EDGE,TINT,ON,BOARD;
    boolean dark;
    final String[] keys={"merge","pages","rotate","png","text","ocr","table","sample",
        "split","order","delete","compress","note","highlight","watermark","redact",
        "type","draw","stamp","sign","verify","protect","pictures","word","excel","slides",
        "docx","xlsx","pptx","jpg"};
    final String[] names=new String[keys.length];
    final java.util.LinkedHashMap<String,java.util.List<Integer>> groups=new java.util.LinkedHashMap<>();
    int id(String key){return java.util.Arrays.asList(keys).indexOf(key);}
    int color(org.json.JSONObject theme,String key)throws Exception{return Color.parseColor(theme.getString(key));}
    void preferences(){
        dark=getSharedPreferences("appearance",MODE_PRIVATE).getBoolean("dark",
            (getResources().getConfiguration().uiMode&48)==32);
        if(dark)setTheme(getResources().getIdentifier("Dark","style",getPackageName()));
        try{
            org.json.JSONObject cfg=Office.json(this,"features.json");
            org.json.JSONObject c=cfg.getJSONObject("theme").getJSONObject(dark?"dark":"light");
            WHITE=color(c,"surface");INK=color(c,"ink");GREEN=color(c,"accent");MUTED=color(c,"muted");
            LIGHT=color(c,"canvas");EDGE=color(c,"border");TINT=color(c,"tint");ON=color(c,"onAccent");BOARD=color(c,"board");
            org.json.JSONObject sets=cfg.getJSONObject("groups");
            java.util.Iterator<String> it=sets.keys();
            while(it.hasNext()){
                String group=it.next();org.json.JSONObject entry=sets.getJSONObject(group);
                java.util.List<Integer> indexes=new java.util.ArrayList<>();
                java.util.Iterator<String> ids=entry.keys();
                while(ids.hasNext()){
                    String key=ids.next();int index=id(key);
                    names[index]=entry.getString(key);indexes.add(index);
                }
                groups.put(group,indexes);
            }
            names[SAMPLE]="Try sample";
        }catch(Exception e){throw new IllegalStateException("Invalid application catalog",e);}
    }
    void switchMode(){
        getSharedPreferences("appearance",MODE_PRIVATE).edit().putBoolean("dark",!dark).apply();
        recreate();
    }
    FrameLayout root;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int size(int n){return n<0?n:dp(n);}
    int screen(){return getResources().getConfiguration().screenWidthDp;}
    float fontScale(){return getResources().getConfiguration().fontScale;}
    @Override protected void onCreate(Bundle b){
        preferences();super.onCreate(b);
        root=new FrameLayout(this);root.setBackgroundColor(LIGHT);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            root.setOnApplyWindowInsetsListener((v,i)->{
                Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(a.left,a.top,a.right,a.bottom);return i;
            });
        }
        setContentView(root);
    }
    void set(View v){
        root.removeAllViews();root.addView(v,new FrameLayout.LayoutParams(M,M));
    }
    void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    LinearLayout box(boolean row){
        LinearLayout b=new LinearLayout(this);b.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)b.setGravity(Gravity.CENTER_VERTICAL);return b;
    }
    LinearLayout column(){return box(false);}
    LinearLayout row(){return box(true);}
    <V extends View> V put(LinearLayout container,V v,int w,int h,float weight){
        container.addView(v,new LinearLayout.LayoutParams(size(w),size(h),weight));return v;
    }
    <V extends View> V put(LinearLayout container,V v,int w,int h){return put(container,v,w,h,0);}
    void gap(LinearLayout parent,int d){put(parent,new Space(this),d,d);}
    void fill(LinearLayout p){put(p,new Space(this),0,0,1);}
    GradientDrawable shape(int color,int radius,int border){
        GradientDrawable gd=new GradientDrawable();gd.setColor(color);gd.setCornerRadius(dp(radius));if(border!=0)gd.setStroke(1,border);return gd;
    }
    void tap(View v,int color,int round,int edge,Runnable action){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2644aa80),shape(color,round,edge),shape(WHITE,round,0)));
        v.setOnClickListener(view->action.run());v.setFocusable(true);
    }
    TextView label(String s,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(dp(1),1f); return t;
    }
    TextView single(String s,int sp,int color,boolean bold){
        TextView t=label(s,sp,color,bold);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    LinearLayout centerIcon(int glyph,int tint,int side){
        LinearLayout cell=row();cell.setGravity(Gravity.CENTER);put(cell,new Art(this,glyph,tint),side,side);return cell;
    }
    LinearLayout icon(int glyph,String desc,Runnable action){
        LinearLayout v=centerIcon(glyph,INK,22);v.setContentDescription(desc);tap(v,0,24,0,action);return v;
    }
    LinearLayout button(String title,int symbol,int bg,int fg,Runnable click){
        LinearLayout b=row();tap(b,bg,14,0,click);b.setGravity(Gravity.CENTER);b.setMinimumHeight(dp(48));pad(b,15,9,15,9);
        if(symbol>=0){put(b,new Art(this,symbol,fg),20,20);gap(b,8);}
        TextView l=label(title,15,fg,true);l.setGravity(Gravity.CENTER);put(b,l,W,W);return b;
    }
    LinearLayout header(LinearLayout parent,String title,Runnable back){
        LinearLayout h=put(parent,row(),M,62);h.setBackgroundColor(WHITE);pad(h,6,0,12,0);
        put(h,icon(BACK,"Go back",back),48,48);gap(h,4);put(h,single(title,18,INK,true),0,M,1);
        gap(h,6);return h;
    }
    ScrollView scroll(LinearLayout parent,LinearLayout child){
        ScrollView s=put(parent,new ScrollView(this),M,0,1);s.setVerticalScrollBarEnabled(false);s.addView(child,new ScrollView.LayoutParams(M,W));return s;
    }
    int symbol(int index){
        if(index<=SAMPLE)return index;
        switch(keys[index]){
            case "sign":case "protect":case "verify":return LOCK;
            case "type":case "draw":case "highlight":case "note":return PEN;
            case "split":case "order":case "compress":return EXTRACT;
            case "delete":return CLOSE;
            case "redact":return MASK;
            case "xlsx":case "excel":return TABLE;
            case "pptx":case "slides":case "jpg":case "stamp":case "pictures":return IMAGE;
            default:return FILE;
        }
    }
    void grid(LinearLayout parent,java.util.List<Integer> ids,java.util.function.IntConsumer action){
        int cols=screen()/fontScale()<335?1:screen()>740&&fontScale()<1.2f?3:2;
        for(int i=0;i<ids.size();i+=cols){
            if(i>0)gap(parent,10);
            LinearLayout r=put(parent,row(),M,W);
            for(int j=0;j<cols;j++){
                if(j>0)gap(r,10);
                if(i+j>=ids.size()){put(r,new Space(this),0,1,1);continue;}
                int index=ids.get(i+j);
                LinearLayout b=put(r,row(),0,W,1);
                tap(b,WHITE,14,EDGE,()->action.accept(index));b.setMinimumHeight(dp(63));pad(b,9,10,7,10);
                b.setContentDescription(names[index]);
                LinearLayout art=put(b,centerIcon(symbol(index),GREEN,19),32,32);art.setBackground(shape(TINT,10,0));
                gap(b,8);put(b,label(names[index],14,INK,true),0,W,1);
            }
        }
    }
    void tools(LinearLayout parent,boolean sample,java.util.function.IntConsumer action){
        if(sample){
            grid(parent,java.util.Arrays.asList(MERGE,id("split"),id("compress"),id("pictures"),id("draw"),OCR),action);
            gap(parent,12);put(parent,button("Try sample",SAMPLE,TINT,GREEN,()->action.accept(SAMPLE)),M,W);
            return;
        }
        EditText search=put(parent,new EditText(this),M,W);
        search.setSingleLine();search.setHint("Find a tool");search.setContentDescription("Find a tool");
        search.setTextColor(INK);search.setHintTextColor(MUTED);search.setMinimumHeight(dp(50));pad(search,14,10,14,10);
        search.setBackground(shape(WHITE,12,EDGE));
        LinearLayout library=put(parent,column(),M,W);
        Runnable update=()->{
            String query=search.getText().toString().trim().toLowerCase(java.util.Locale.US);
            library.removeAllViews();
            for(String group:groups.keySet()){
                java.util.List<Integer> picks=new java.util.ArrayList<>();
                for(int ix:groups.get(group))if((names[ix]+" "+keys[ix]+" "+group).toLowerCase(java.util.Locale.US).contains(query))picks.add(ix);
                if(picks.isEmpty())continue;
                gap(library,20);put(library,label(group,17,INK,true),M,W);gap(library,10);grid(library,picks,action);
            }
            if(library.getChildCount()==0)put(library,label("No matching tools",15,MUTED,false),M,60);
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int a){}
            public void onTextChanged(CharSequence s,int i,int n,int a){}
            public void afterTextChanged(Editable text){update.run();}
        });
        update.run();
    }
    abstract void showTools();
    void homeUi(Runnable open,Runnable about,java.util.function.IntConsumer action){
        LinearLayout body=column();ScrollView outer=new ScrollView(this);outer.setVerticalScrollBarEnabled(false);
        outer.addView(body,new ScrollView.LayoutParams(M,W));set(outer);
        int gutter=Math.max(18,(screen()-630)/2);
        pad(body,gutter,8,gutter,23);
        LinearLayout head=put(body,row(),M,64);
        put(head,new Art(this,MARK,0),36,36);gap(head,11);
        TextView name=put(head,label("PDF Solutionz",screen()<375?19:22,INK,true),0,M,1);name.setLetterSpacing(-.025f);
        put(head,icon(dark?SUN:MOON,dark?"Switch to light mode":"Switch to dark mode",this::switchMode),46,48);
        put(head,icon(INFO,"About PDF Solutionz",about),48,48);
        gap(body,12);
        FrameLayout hero=put(body,new FrameLayout(this),M,W);
        hero.setBackground(shape(PINE,23,0));hero.setClipToOutline(true);
        if(screen()/fontScale()>320){
            FrameLayout.LayoutParams art=new FrameLayout.LayoutParams(dp(153),dp(163),Gravity.END|Gravity.BOTTOM);
            art.rightMargin=dp(screen()<380?-20:0);hero.addView(new Art(this,HERO,0),art);
        }
        LinearLayout inside=column();pad(inside,21,20,12,21);
        TextView title=put(inside,label("Open a PDF",26,Color.WHITE,true),W,W);title.setLetterSpacing(-.025f);
        gap(inside,3);put(inside,label("View and edit offline",14,0xffd0ece2,false),W,W);
        gap(inside,20);put(inside,button("Browse files",FOLDER,MINT,0xff103d30,open),W,W);hero.addView(inside);
        gap(body,18);
        LinearLayout h=put(body,row(),M,W);put(h,label("Quick actions",18,INK,true),W,W);
        fill(h);put(h,button("All tools",GRID,TINT,GREEN,this::showTools),W,W);
        gap(body,10);tools(body,true,action);
    }
    void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    void alert(String title,String message){new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
    void disable(View v,boolean disabled){v.setEnabled(!disabled);v.setAlpha(disabled?.28f:1f);}
}
