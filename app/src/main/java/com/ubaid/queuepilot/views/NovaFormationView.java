
package com.ubaid.queuepilot.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

public class NovaFormationView extends View {

    private final Paint paint =
            new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path starPath = new Path();

    private final int indigo =
            getContext().getColor(com.ubaid.queuepilot.R.color.atelier_hero_action);

    private final int cyan =
            getContext().getColor(com.ubaid.queuepilot.R.color.atelier_hero_live);

    private float progress = 0f;

    public NovaFormationView(Context context) {
        super(context);
        initialize();
    }

    public NovaFormationView(Context context,
                             AttributeSet attrs) {
        super(context, attrs);
        initialize();
    }

    public NovaFormationView(Context context,
                             AttributeSet attrs,
                             int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initialize();
    }

    private void initialize() {

        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        starPath.moveTo(49, 2);
        starPath.quadTo(51, 11, 60, 13);
        starPath.quadTo(51, 15, 49, 24);
        starPath.quadTo(47, 15, 38, 13);
        starPath.quadTo(47, 11, 49, 2);
        starPath.close();
    }

    public void setProgress(float progress) {

        this.progress = Math.max(
                0f, Math.min(1f, progress)
        );

        invalidate();
    }

    private float animationPart(float start,
                                float end) {

        return Math.max(
                0f,
                Math.min(
                        1f,
                        (progress - start) / (end - start)
                )
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        float size = Math.min(
                getWidth(), getHeight()
        );

        float scale = size / 64f;

        canvas.save();

        canvas.translate(
                (getWidth() - size) / 2f,
                (getHeight() - size) / 2f
        );

        canvas.scale(scale, scale);

        // Keep the system splash mark visible underneath the progressive strokes.
        if (progress < 0.8f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(8f);
            paint.setColor(indigo);
            paint.setAlpha(96);
            canvas.drawCircle(27f, 31f, 18f, paint);
            canvas.drawLine(36f, 40f, 52f, 56f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(cyan);
            paint.setAlpha(96);
            canvas.drawPath(starPath, paint);
        }
        drawQRing(canvas);
        drawQTail(canvas);
        drawNovaStar(canvas);

        canvas.restore();
    }

    private void drawQRing(Canvas canvas) {

        float ringProgress =
                animationPart(0f, 0.44f);

        if (ringProgress <= 0f) {
            return;
        }

        paint.setColor(indigo);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(8f);

        canvas.drawArc(
                9f,
                13f,
                45f,
                49f,
                -90f,
                360f * ringProgress,
                false,
                paint
        );
    }

    private void drawQTail(Canvas canvas) {

        float tailProgress =
                animationPart(0.44f, 0.60f);

        if (tailProgress <= 0f) {
            return;
        }

        paint.setColor(indigo);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(8f);

        canvas.drawLine(36f, 40f, 36f + 16f * tailProgress,
                40f + 16f * tailProgress, paint);
    }

    private void drawNovaStar(Canvas canvas) {

        float starProgress =
                animationPart(0.56f, 0.80f);

        if (starProgress <= 0f) {
            return;
        }

        paint.setColor(cyan);
        paint.setStyle(Paint.Style.FILL);

        paint.setAlpha(
                (int) (255 * starProgress)
        );

        canvas.drawPath(starPath, paint);

        paint.setAlpha(255);
    }
}
