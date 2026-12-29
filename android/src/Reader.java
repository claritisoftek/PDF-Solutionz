package app.pdfsolutionz.offline;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.function.IntConsumer;

final class Reader extends View {
    final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    final ScaleGestureDetector scale;
    final GestureDetector taps;
    Bitmap bitmap;
    float zoom=1, dx,dy,x,y,downX,downY,pad;
    boolean touched;
    final IntConsumer turn;
    Reader(Context context,IntConsumer navigate){
        super(context);turn=navigate;
        setContentDescription("PDF page. Pinch or double tap to zoom. Swipe to change page.");
        pad=getResources().getDisplayMetrics().density*12;
        setBackgroundColor(0xffe3ebe8);
        scale=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){zoom(d.getFocusX(),d.getFocusY(),zoom*d.getScaleFactor());return true;}
        });
        scale.setQuickScaleEnabled(false);
        taps=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onDoubleTap(MotionEvent e){touched=true;zoom(e.getX(),e.getY(),zoom>1?1:2.5f);return true;}
        });
    }
    void show(Bitmap b){bitmap=b; zoom=1;dx=dy=0; invalidate();}
    float ratio(){return Math.min((getWidth()-2*pad)/bitmap.getWidth(),(getHeight()-2*pad)/bitmap.getHeight());}
    void zoom(float fx,float fy,float newZoom){
        float z=Math.min(6,Math.max(1,newZoom));
        dx=(dx+getWidth()/2f-fx)*z/zoom+fx-getWidth()/2f;
        dy=(dy+getHeight()/2f-fy)*z/zoom+fy-getHeight()/2f;
        zoom=z;invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(bitmap==null)return true;
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){touched=false;downX=x=e.getX();downY=y=e.getY();}
        taps.onTouchEvent(e);scale.onTouchEvent(e);
        if(e.getPointerCount()>1)touched=true;
        if(e.getActionMasked()==MotionEvent.ACTION_POINTER_UP){int k=e.getActionIndex()==0?1:0;x=e.getX(k);y=e.getY(k);}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1){
            if(zoom>1){dx+=e.getX()-x;dy+=e.getY()-y;invalidate();}x=e.getX();y=e.getY();
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP && !touched && zoom==1){
            float shift=e.getX()-downX;
            if(Math.abs(shift)>pad*4 && Math.abs(shift)>Math.abs(e.getY()-downY)*1.3f)turn.accept(shift<0?1:-1);
            else performClick();
        }
        return true;
    }
    public boolean performClick(){super.performClick();return true;}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(bitmap==null || getWidth()<=2*pad||getHeight()<=2*pad)return;
        float r=ratio()*zoom,w=bitmap.getWidth()*r,h=bitmap.getHeight()*r;
        float bx=Math.max(0,(w-getWidth())/2+pad),by=Math.max(0,(h-getHeight())/2+pad);
        dx=Math.min(bx,Math.max(-bx,dx));dy=Math.min(by,Math.max(-by,dy));
        float left=(getWidth()-w)/2+dx,top=(getHeight()-h)/2+dy;
        paint.setColor(0x20112d24);c.drawRect(left-1,top+2,left+w+1,top+h+4,paint);
        paint.setColor(Color.WHITE);c.drawRect(left,top,left+w,top+h,paint);
        c.drawBitmap(bitmap,null,new RectF(left,top,left+w,top+h),paint);
    }
}
