package fr.cinechoix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import java.util.Locale;

final class RatingGauge extends View {
    private static final int GOLD=0xffefcb85, TRACK=0xff3c485b, WHITE=0xfff4f1eb;
    private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG),text=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private double score=Double.NaN;

    RatingGauge(Context context){
        super(context);
        float density=getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);ring.setStrokeWidth(5*density);ring.setStrokeCap(Paint.Cap.ROUND);
        text.setColor(WHITE);text.setTextAlign(Paint.Align.CENTER);text.setTypeface(Typeface.DEFAULT_BOLD);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void setScore(double value){score=value;invalidate();}

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float inset=ring.getStrokeWidth()/2f+1,bottom=getHeight()-inset;
        bounds.set(inset,inset,getWidth()-inset,bottom);
        ring.setColor(TRACK);canvas.drawOval(bounds,ring);
        if(!Double.isNaN(score)){ring.setColor(GOLD);canvas.drawArc(bounds,-90,(float)(score*36),false,ring);}
        text.setTextSize(Math.min(getWidth(),getHeight())*.34f);
        Paint.FontMetrics fm=text.getFontMetrics();
        canvas.drawText(Double.isNaN(score)?"—":String.format(Locale.FRENCH,"%.1f",score),getWidth()/2f,getHeight()/2f-(fm.ascent+fm.descent)/2f,text);
    }
}
