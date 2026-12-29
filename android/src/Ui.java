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
    static final int W=-2,M=-1,WHITE=Color.WHITE,INK=0xff122e2a,GREEN=0xff006951,MUTED=0xff546c66,
        LIGHT=0xfff5f8f6,EDGE=0xffdbe6e1,MINT=0xffabf3cf,PINE=0xff103d35;
    static final String[] names={"Merge PDFs","Extract pages","Rotate pages","Export PNG","Get text","Scan text","Table CSV","Try sample"};
    static final int[] tints={0xff137353,0xff414ea2,0xffab532c,0xff3360a2,0xff70439e,0xff006b72,0xff9c5d16,0xff2b6b55};
    static final int[] pastels={0xffdaf5e8,0xffe9ecff,0xffffeadc,0xffe1eeff,0xfff0e6ff,0xffd7f3f3,0xffffefd4,0xffe1f1e9};
    FrameLayout root;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int size(int n){return n<0?n:dp(n);}
    int screen(){return getResources().getConfiguration().screenWidthDp;}
    float fontScale(){return getResources().getConfiguration().fontScale;}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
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
    void tools(LinearLayout parent,boolean sample,java.util.function.IntConsumer action){
        int cols=screen()/fontScale()<335?1:2;
        if(screen()>740 && fontScale()<1.2f)cols=3;
        int count=sample?8:7;
        for(int i=0;i<count;i+=cols){
            if(i>0)gap(parent,10);
            LinearLayout r=put(parent,row(),M,W);
            for(int j=0;j<cols;j++){
                final int id=i+j;
                if(j>0)gap(r,10);
                if(id>=count){put(r,new Space(this),0,1,1);continue;}
                LinearLayout b=put(r,row(),0,W,1);
                tap(b,WHITE,17,EDGE,()->action.accept(id));b.setMinimumHeight(dp(70));pad(b,11,10,6,10);
                LinearLayout art=put(b,centerIcon(id,tints[id],20),34,34);art.setBackground(shape(pastels[id],11,0));
                gap(b,9);TextView t=put(b,label(names[id],14,INK,true),0,W,1);t.setMaxLines(2);
            }
        }
    }
    void homeUi(Runnable open,Runnable about,java.util.function.IntConsumer action){
        LinearLayout body=column();ScrollView outer=new ScrollView(this);outer.setVerticalScrollBarEnabled(false);
        outer.addView(body,new ScrollView.LayoutParams(M,W));set(outer);
        int gutter=Math.max(18,(screen()-630)/2);
        pad(body,gutter,8,gutter,23);
        LinearLayout head=put(body,row(),M,64);
        put(head,new Art(this,MARK,0),36,36);gap(head,11);
        TextView name=put(head,label("PDF Solutionz",22,INK,true),0,M,1);name.setLetterSpacing(-.025f);
        put(head,icon(INFO,"About PDF Solutionz",about),48,48);
        gap(body,12);
        FrameLayout hero=put(body,new FrameLayout(this),M,W);
        hero.setBackground(shape(PINE,23,0));hero.setClipToOutline(true);
        if(screen()/fontScale()>320){
            FrameLayout.LayoutParams art=new FrameLayout.LayoutParams(dp(153),dp(163),Gravity.END|Gravity.BOTTOM);
            art.rightMargin=dp(screen()<380?-20:0);hero.addView(new Art(this,HERO,0),art);
        }
        LinearLayout inside=column();pad(inside,21,20,12,21);
        TextView title=put(inside,label("Open a PDF",26,WHITE,true),W,W);title.setLetterSpacing(-.025f);
        gap(inside,3);put(inside,label("View and edit offline",14,0xffd0ece2,false),W,W);
        gap(inside,20);put(inside,button("Browse files",FOLDER,MINT,INK,open),W,W);hero.addView(inside);
        gap(body,23);
        LinearLayout h=put(body,row(),M,W);put(h,label("PDF tools",20,INK,true),W,W);
        fill(h);put(h,new Art(this,LOCK,GREEN),15,15);gap(h,5);put(h,label("On device",13,GREEN,true),W,W);
        gap(body,14);tools(body,true,action);
    }
    void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    void alert(String title,String message){new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
    void disable(View v,boolean disabled){v.setEnabled(!disabled);v.setAlpha(disabled?.28f:1f);}
}
