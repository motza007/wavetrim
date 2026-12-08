package com.pmdeveloper.wavetrim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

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
        private final SatinTheme theme;
        private float[] peaks = new float[64];
        private float startFrac = 0.0f;
        private float endFrac = 1.0f;
        private String timeLabel = "00:00 -> 00:18";
        private final Paint activeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dimP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bandP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bar = new RectF();

        public WaveformCanvasView(Context ctx, SatinTheme theme) {
            super(ctx);
            this.theme = theme;
            activeP.setColor(theme.accentStart);
            dimP.setColor(theme.dark ? 0x38FFFFFF : 0x26000000);
            bandP.setColor(0x1FEA580C);
            txtP.setColor(theme.ink);
            txtP.setTextSize(SatinTheme.dp(ctx, 12f));
            txtP.setTextAlign(Paint.Align.CENTER);
        }

        public void update(float[] peaks, float startFrac, float endFrac, String timeLabel) {
            if (peaks != null && peaks.length > 0) this.peaks = peaks;
            this.startFrac = startFrac;
            this.endFrac = endFrac;
            this.timeLabel = timeLabel != null ? timeLabel : "";
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float padX = SatinTheme.dp(getContext(), 10f);
            float usableW = Math.max(1f, w - padX * 2f);
            float x1 = padX + startFrac * usableW;
            float x2 = padX + endFrac * usableW;
            c.drawRect(x1, 0f, x2, h - SatinTheme.dp(getContext(), 22f), bandP);

            int n = peaks.length;
            float step = usableW / Math.max(1, n);
            float bw = Math.max(2f, step * 0.62f);
            float midY = (h - SatinTheme.dp(getContext(), 24f)) * 0.5f;
            for (int i = 0; i < n; i++) {
                float frac = (float) i / Math.max(1, n);
                float bh = Math.max(6f, peaks[i] * (h - SatinTheme.dp(getContext(), 34f)));
                float cx = padX + i * step;
                bar.set(cx, midY - bh * 0.5f, cx + bw, midY + bh * 0.5f);
                c.drawRoundRect(bar, 4f, 4f, (frac >= startFrac && frac <= endFrac) ? activeP : dimP);
            }
            c.drawText(timeLabel, w * 0.5f, h - SatinTheme.dp(getContext(), 6f), txtP);
        }
    }
}
