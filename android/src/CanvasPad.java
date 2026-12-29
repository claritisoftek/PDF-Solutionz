package app.pdfsolutionz.offline;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Maps a touch selection into page fractions even when the preview is letterboxed. */
final class CanvasPad extends View {
    final Bitmap page,stamp;
    final boolean redact;
    final RectF paper=new RectF(),area=new RectF();
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Path strokes=new Path();
    float startX,startY;
    boolean changed;
    CanvasPad(Context context,Bitmap page,byte[] signature,boolean redact){
        super(context);this.page=page;this.redact=redact;
        stamp=signature==null?null:BitmapFactory.decodeByteArray(signature,0,signature.length);
        setBackgroundColor(page==null?Color.WHITE:0xff465052);
        setContentDescription(page==null?"Draw signature":"Drag on the page to select an area");
        pen.setStrokeWidth(getResources().getDisplayMetrics().density*2.2f);
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
    }
    void clear(){changed=false;strokes.reset();area.setEmpty();invalidate();}
    Bitmap signature(){
        Bitmap b=Bitmap.createBitmap(getWidth(),getHeight(),Bitmap.Config.ARGB_8888);
        paintInk(new Canvas(b));return b;
    }
    void paintInk(Canvas c){
        pen.setStyle(Paint.Style.STROKE);pen.setColor(0xff142e49);c.drawPath(strokes,pen);
    }
    static RectF fit(Bitmap b,RectF r){
        float scale=Math.min(r.width()/b.getWidth(),r.height()/b.getHeight());
        float dx=b.getWidth()*scale/2,dy=b.getHeight()*scale/2;
        return new RectF(r.centerX()-dx,r.centerY()-dy,r.centerX()+dx,r.centerY()+dy);
    }
    @Override protected void onDraw(Canvas c){
        if(page==null){paintInk(c);return;}
        paper.set(fit(page,new RectF(0,0,getWidth(),getHeight())));
        pen.setColor(Color.WHITE);pen.setStyle(Paint.Style.FILL);
        c.drawBitmap(page,null,paper,pen);
        if(area.isEmpty())return;
        if(stamp!=null)c.drawBitmap(stamp,null,fit(stamp,area),pen);
        else{pen.setColor(redact?Color.BLACK:0x88fbc737);c.drawRect(area,pen);}
        pen.setColor(0xff00a17a);pen.setStyle(Paint.Style.STROKE);c.drawRect(area,pen);
    }
    float[] selection(){
        return new float[]{(area.left-paper.left)/paper.width(),(area.top-paper.top)/paper.height(),
            (area.right-paper.left)/paper.width(),(area.bottom-paper.top)/paper.height()};
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float x=e.getX(),y=e.getY();
        if(page!=null){
            x=Math.min(paper.right,Math.max(x,paper.left));
            y=Math.min(paper.bottom,Math.max(y,paper.top));
        }
        if(action==MotionEvent.ACTION_DOWN){
            getParent().requestDisallowInterceptTouchEvent(true);
            startX=x;startY=y;
            if(page==null)strokes.moveTo(x,y);else clear();
        }else if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            if(page==null){strokes.lineTo(x,y);changed|=Math.hypot(startX-x,startY-y)>6;}
            else{
                area.set(startX,startY,x,y);area.sort();
                changed=area.width()>6&&area.height()>6;
            }
            if(action==MotionEvent.ACTION_UP)getParent().requestDisallowInterceptTouchEvent(false);
        }
        invalidate();return true;
    }
}
