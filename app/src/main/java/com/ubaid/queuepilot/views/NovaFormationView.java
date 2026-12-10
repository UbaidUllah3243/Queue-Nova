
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
            Color.parseColor("#6366F1");

    private final int cyan =
            Color.parseColor("#22D3EE");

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

        starPath.moveTo(59, 8);
        starPath.lineTo(63, 20);
        starPath.lineTo(75, 24);
        starPath.lineTo(63, 28);
        starPath.lineTo(59, 40);
        starPath.lineTo(55, 28);
        starPath.lineTo(43, 24);
        starPath.lineTo(55, 20);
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

        float scale = size / 108f;

        canvas.save();

        canvas.translate(
                (getWidth() - size) / 2f,
                (getHeight() - size) / 2f
        );

        canvas.scale(scale, scale);

        // Preserve the official Nova Spark geometry.
        canvas.translate(19.15f, 23.66f);
        canvas.scale(0.82f, 0.82f);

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
                14f,
                15f,
                58f,
                59f,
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

        float endX = 44f +
                (61f - 44f) * tailProgress;

        float endY = 46f +
                (62f - 46f) * tailProgress;

        canvas.drawLine(
                44f,
                46f,
                endX,
                endY,
                paint
        );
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
