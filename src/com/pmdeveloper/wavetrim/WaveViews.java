package com.pmdeveloper.wavetrim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import java.util.Collections;
import java.util.List;

public final class WaveViews {

    private WaveViews() {}

    public static final class AuroraBackdropView extends View {
        private final SatinTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public AuroraBackdropView(Context ctx, SatinTheme theme) { super(ctx); this.theme = theme; }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(theme.surfaceBg);
            paint.setShader(new RadialGradient(w * 0.16f, h * 0.14f, Math.max(1f, w * 0.72f), theme.orb1, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.16f, h * 0.14f, w * 0.72f, paint);
            paint.setShader(new RadialGradient(w * 0.85f, h * 0.35f, Math.max(1f, w * 0.65f), theme.orb2, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.85f, h * 0.35f, w * 0.65f, paint);
            paint.setShader(new RadialGradient(w * 0.45f, h * 0.88f, Math.max(1f, w * 0.72f), theme.orb3, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.45f, h * 0.88f, w * 0.72f, paint);
            paint.setShader(null);
        }
    }

    public static final class WaveformCanvasView extends View {
        public interface OnRangeChangedListener {
            void onRangeChanged(float startFrac, float endFrac);
        }

        private final SatinTheme theme;
        private float[] peaks = new float[72];
        private float startFrac = 0.0f;
        private float endFrac = 1.0f;
        private List<float[]> savedCuts = Collections.emptyList();
        private String timeLabel = "00:00 -> 00:18";
        private OnRangeChangedListener rangeListener;

        private final Paint activeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint savedP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dimP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bandP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint savedBandP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handleLineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handleKnobP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handleRimP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bar = new RectF();

        private int draggingHandle = 0; // 0=none, 1=start, 2=end
        private float downX = 0f;
        private boolean moved = false;

        public WaveformCanvasView(Context ctx, SatinTheme theme) {
            super(ctx);
            this.theme = theme;
            activeP.setColor(theme.accentStart);
            savedP.setColor(0xFF14B8A6);
            dimP.setColor(theme.dark ? 0x42FFFFFF : 0x2C000000);
            bandP.setColor((theme.accentStart & 0x00FFFFFF) | 0x24000000);
            savedBandP.setColor(0x2814B8A6);
            handleLineP.setColor(theme.accentStart);
            handleLineP.setStrokeWidth(SatinTheme.dp(ctx, 2.5f));
            handleKnobP.setColor(theme.accentStart);
            handleRimP.setColor(0xFFFFFFFF);
            handleRimP.setStyle(Paint.Style.STROKE);
            handleRimP.setStrokeWidth(SatinTheme.dp(ctx, 2f));
            txtP.setColor(theme.ink);
            txtP.setTextSize(SatinTheme.dp(ctx, 12f));
            txtP.setTextAlign(Paint.Align.CENTER);
        }

        public void setOnRangeChangedListener(OnRangeChangedListener l) {
            this.rangeListener = l;
        }

        public void update(float[] peaks, float startFrac, float endFrac, String timeLabel) {
            updateMulti(peaks, startFrac, endFrac, Collections.emptyList(), timeLabel);
        }

        public void updateMulti(float[] peaks, float startFrac, float endFrac,
                                List<float[]> savedCuts, String timeLabel) {
            if (peaks != null && peaks.length > 0) this.peaks = peaks;
            this.startFrac = startFrac;
            this.endFrac = endFrac;
            this.savedCuts = savedCuts != null ? savedCuts : Collections.emptyList();
            this.timeLabel = timeLabel != null ? timeLabel : "";
            invalidate();
        }

        private float padX() { return SatinTheme.dp(getContext(), 14f); }

        private float usableW() { return Math.max(1f, getWidth() - padX() * 2f); }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            float px = padX();
            float uw = usableW();
            float x1 = px + startFrac * uw;
            float x2 = px + endFrac * uw;
            float slop = SatinTheme.dp(getContext(), 6f);

            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    ViewParent vp = getParent();
                    if (vp != null) vp.requestDisallowInterceptTouchEvent(true);
                    downX = ev.getX();
                    moved = false;
                    float d1 = Math.abs(downX - x1);
                    float d2 = Math.abs(downX - x2);
                    draggingHandle = (d1 <= d2) ? 1 : 2;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(ev.getX() - downX) > slop) moved = true;
                    float f = Math.max(0f, Math.min(1f, (ev.getX() - px) / uw));
                    if (draggingHandle == 1) {
                        startFrac = Math.min(endFrac - 0.03f, Math.max(0f, f));
                    } else if (draggingHandle == 2) {
                        endFrac = Math.max(startFrac + 0.03f, Math.min(1f, f));
                    }
                    if (rangeListener != null) rangeListener.onRangeChanged(startFrac, endFrac);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!moved) performClick();
                    draggingHandle = 0;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    draggingHandle = 0;
                    return true;
                default:
                    return super.onTouchEvent(ev);
            }
        }

        @Override public boolean performClick() {
            return super.performClick();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float px = padX();
            float uw = usableW();
            float bottomLabelH = SatinTheme.dp(getContext(), 24f);
            float trackH = Math.max(40f, h - bottomLabelH);

            for (float[] seg : savedCuts) {
                if (seg != null && seg.length >= 2) {
                    float sx1 = px + seg[0] * uw;
                    float sx2 = px + seg[1] * uw;
                    c.drawRect(sx1, 0f, sx2, trackH, savedBandP);
                }
            }

            float x1 = px + startFrac * uw;
            float x2 = px + endFrac * uw;
            c.drawRect(x1, 0f, x2, trackH, bandP);

            int n = peaks.length;
            float step = uw / Math.max(1, n);
            float bw = Math.max(3f, step * 0.64f);
            float midY = trackH * 0.5f;
            float maxBarH = Math.max(16f, trackH - SatinTheme.dp(getContext(), 22f));
            for (int i = 0; i < n; i++) {
                float frac = (float) i / Math.max(1, n);
                float bh = Math.max(SatinTheme.dp(getContext(), 5f), peaks[i] * maxBarH);
                float cx = px + i * step;
                bar.set(cx, midY - bh * 0.5f, cx + bw, midY + bh * 0.5f);
                Paint p = dimP;
                if (frac >= startFrac && frac <= endFrac) {
                    p = activeP;
                } else {
                    for (float[] seg : savedCuts) {
                        if (seg != null && seg.length >= 2 && frac >= seg[0] && frac <= seg[1]) {
                            p = savedP;
                            break;
                        }
                    }
                }
                c.drawRoundRect(bar, 5f, 5f, p);
            }

            float knobR = SatinTheme.dp(getContext(), 9.5f);
            float knobY1 = SatinTheme.dp(getContext(), 14f);
            float knobY2 = Math.max(knobY1 + knobR, trackH - SatinTheme.dp(getContext(), 14f));
            c.drawLine(x1, 0f, x1, trackH, handleLineP);
            c.drawLine(x2, 0f, x2, trackH, handleLineP);
            c.drawCircle(x1, knobY1, knobR, handleKnobP);
            c.drawCircle(x1, knobY1, knobR, handleRimP);
            c.drawCircle(x2, knobY2, knobR, handleKnobP);
            c.drawCircle(x2, knobY2, knobR, handleRimP);

            c.drawText(timeLabel, w * 0.5f, h - SatinTheme.dp(getContext(), 6f), txtP);
        }
    }
}
