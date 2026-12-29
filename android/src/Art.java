package app.pdfsolutionz.offline;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small native vector marks in a 24-unit coordinate system. */
final class Art extends View {
    static final int MERGE=0, EXTRACT=1, ROTATE=2, IMAGE=3, TEXT=4, OCR=5, TABLE=6, SAMPLE=7;
    static final int INFO=8, BACK=9, NEXT=10, LEFT=11, FOLDER=12, CLOSE=13, GRID=14,
                     UP=15, DOWN=16, MARK=17, HERO=18, SAVE=19, COPY=20, PLUS=21, FILE=22, LOCK=23, SUN=24, MOON=25, PEN=26, MASK=27;
    final int icon, color;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    Art(Context c,int type,int tint){super(c);icon=type;color=tint;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void fill(int tint){p.setStyle(Paint.Style.FILL);p.setColor(tint);}
    void stroke(int tint,float w){p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);
        p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);}
    void line(Canvas c,float... coords){
        Path path=new Path();path.moveTo(coords[0],coords[1]);
        for(int i=2;i<coords.length;i+=2)path.lineTo(coords[i],coords[i+1]);c.drawPath(path,p);
    }
    void rect(Canvas c,float x,float y,float r,float b,float radius){c.drawRoundRect(x,y,r,b,radius,radius,p);}
    void paper(Canvas c){
        fill(0xff165448);c.drawCircle(107,95,84,p);
        stroke(0xff29715f,1.1f);c.drawCircle(107,95,72,p);c.drawCircle(107,95,97,p);
        c.save();c.rotate(-15,87,93);fill(0xff5fc6a3);rect(c,36,37,114,139,9);c.restore();
        c.save();c.rotate(11,91,90);fill(0xfff4fff9);rect(c,52,26,132,131,9);
        fill(0xffb3d7cb);rect(c,65,43,98,49,3);rect(c,65,57,116,61,2);rect(c,65,67,108,71,2);
        fill(0xffe4f4ee);rect(c,65,84,118,117,4);fill(0xfffdb568);c.drawCircle(105,94,5,p);
        fill(0xff6ec7a7);line(c,65,113,82,95,94,108,100,102,118,117,65,117);c.restore();
        c.save();c.rotate(-6,64,104);fill(0xffffcc84);rect(c,26,87,94,121,8);
        fill(0xff4b3210);p.setTextSize(19);p.setTypeface(Typeface.DEFAULT_BOLD);c.drawText("PDF",41,111,p);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.save();
        if(icon==HERO){float s=getHeight()/160f;c.scale(s,s);paper(c);c.restore();return;}
        float side=Math.min(getWidth(),getHeight());
        c.translate((getWidth()-side)/2,(getHeight()-side)/2);c.scale(side/24,side/24);
        stroke(color,1.8f);
        switch(icon){
            case SUN:c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){line(c,12,2,12,4);c.rotate(45,12,12);}break;
            case MOON:c.drawArc(3,3,21,21,-8,275,false,p);c.drawArc(10,-2,26,14,92,85,false,p);line(c,10,3,10,6,11,9,13,12,16,13,20,13);break;
            case PEN:line(c,4,15,16,3,21,8,9,20,3,21,4,15);line(c,13,6,18,11);line(c,13,21,21,21);break;
            case MASK:rect(c,3,5,21,19,2);fill(color);rect(c,6,9,18,15,1);break;
            case MERGE:rect(c,8,7,21,21,2);line(c,15,4,15,3,3,3,3,16,5,16);line(c,11,14,18,14);line(c,14.5f,10.5f,14.5f,17.5f);break;
            case EXTRACT:rect(c,3,4,15,20,2);line(c,11,12,22,12);line(c,18,8,22,12,18,16);break;
            case ROTATE:c.drawArc(3,3,21,21,-165,280,false,p);line(c,3,4,3,10,9,10);line(c,8,11,8,16,15,16,15,10,12,10);break;
            case IMAGE:rect(c,3,4,21,20,2);c.drawCircle(15.8f,9,1.7f,p);line(c,3,16,9,10,18,20);line(c,15,16,19,13,21,15);break;
            case TEXT:line(c,4,8,4,5,20,5,20,8);line(c,12,5,12,20);line(c,8,20,16,20);break;
            case OCR:line(c,3,8,3,4,7,4);line(c,17,4,21,4,21,8);line(c,3,16,3,20,7,20);line(c,17,20,21,20,21,16);
                line(c,8,9,16,9);line(c,4,12.5f,20,12.5f);line(c,8,16,13,16);break;
            case TABLE:rect(c,3,4,21,20,2);line(c,3,9,21,9);line(c,3,14.5f,21,14.5f);line(c,10,9,10,20);break;
            case SAMPLE:line(c,12,6,8,4,2,4,2,18,8,18,12,20,16,18,22,18,22,4,16,4,12,6,12,20);break;
            case INFO:c.drawCircle(12,12,9,p);line(c,11,11,12,11,12,17);fill(color);c.drawCircle(12,7.4f,1.2f,p);break;
            case BACK:line(c,10,5,3,12,10,19);line(c,3,12,21,12);break;
            case NEXT:line(c,9,5,16,12,9,19);break;
            case LEFT:line(c,15,5,8,12,15,19);break;
            case FOLDER:line(c,3,18,3,5,10,5,12,8,21,8,21,11);line(c,3,19,6,11,22,11,19,19,3,19);break;
            case CLOSE:line(c,6,6,18,18);line(c,6,18,18,6);break;
            case GRID:for(int y=3;y<=13;y+=10)for(int x=3;x<=13;x+=10) rect(c,x,y,x+7,y+7,1.6f);break;
            case UP:line(c,5,15,12,8,19,15);break;
            case DOWN:line(c,5,9,12,16,19,9);break;
            case MARK:fill(0xff113d39);rect(c,0,0,24,24,6);fill(Color.WHITE);line(c,5.5f,20,5.5f,4,14,4,18.5f,8,18.5f,20,5.5f,20);
                fill(0xff56dcab);line(c,14,4,14,8.5f,18.5f,8.5f);stroke(0xff007158,1.8f);line(c,9,10.5f,15,10.5f,9,17,15,17);break;
            case SAVE:line(c,12,3,12,15);line(c,7,10,12,15,17,10);line(c,3,15,3,20,21,20,21,15);break;
            case COPY:rect(c,8,8,20,21,2);line(c,5,16,3,16,3,3,15,3,15,5);break;
            case PLUS:line(c,4,12,20,12);line(c,12,4,12,20);break;
            case FILE:line(c,5,21,5,3,14,3,19,8,19,21,5,21);line(c,14,3,14,8,19,8);line(c,9,13,15,13);line(c,9,17,13,17);break;
            case LOCK:rect(c,5,10,19,21,3);c.drawArc(8,3,16,14,180,180,false,p);line(c,8,8,8,10);line(c,16,8,16,10);line(c,12,14,12,17);break;
        }
        c.restore();
    }
}
