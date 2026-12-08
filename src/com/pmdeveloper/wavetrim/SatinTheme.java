package com.pmdeveloper.wavetrim;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.*;

public final class SatinTheme {
    public final boolean dark;
    public final int surfaceBg, frostedCard, pillBg, rimColor, ink, muted;
    public final int accentStart, accentEnd, accentLip, neutralStart, neutralEnd, neutralLip;
    public final int orb1, orb2, orb3;

    public SatinTheme(boolean dark) {
        this.dark = dark;
        this.accentStart = 0xFFEA580C;
        this.accentEnd = 0xFFC2410C;
        this.accentLip = 0xFF7C2D12;
        this.orb1 = 0x4DEA580C;
        this.orb2 = 0x3DF59E0B;
        this.orb3 = 0x33F97316;
        if (dark) {
            surfaceBg = 0xFF14100C; frostedCard = 0xDC221A14; pillBg = 0xCC2E2219;
            rimColor = 0x33FDBA74; ink = 0xFFF7F7FA; muted = 0xFFB0B3C2;
            neutralStart = 0xFF2E2219; neutralEnd = 0xFF211812; neutralLip = 0xFF120C08;
        } else {
            surfaceBg = 0xFFFAF6F2; frostedCard = 0xE2FFFFFF; pillBg = 0xEDFFFFFF;
            rimColor = 0xFFFFFFFF; ink = 0xFF1A1B22; muted = 0xFF646674;
            neutralStart = 0xFFFFFFFF; neutralEnd = 0xFFF5EAE0; neutralLip = 0xFFDFCBB9;
        }
    }
    public static int dp(Context ctx, float dp) { return Math.round(dp * ctx.getResources().getDisplayMetrics().density); }
    public Drawable cardDrawable(Context ctx, float rDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE); d.setCornerRadius(dp(ctx, rDp));
        d.setColor(frostedCard); d.setStroke(dp(ctx, 1f), rimColor);
        return d;
    }
    public Drawable satinSlabDrawable(Context ctx, boolean primary, float rDp) {
        int r = dp(ctx, rDp); int lipPx = dp(ctx, 2f);
        GradientDrawable lip = new GradientDrawable();
        lip.setShape(GradientDrawable.RECTANGLE); lip.setCornerRadius(r); lip.setColor(primary ? accentLip : neutralLip);
        GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{primary ? accentStart : neutralStart, primary ? accentEnd : neutralEnd});
        face.setShape(GradientDrawable.RECTANGLE); face.setCornerRadius(r);
        face.setStroke(dp(ctx, 0.75f), primary ? 0x44FFFFFF : (dark ? 0x26FFFFFF : 0xCCFFFFFF));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{lip, face});
        ld.setLayerInset(1, 0, 0, 0, lipPx);
        return ld;
    }
    public Drawable pillDrawable(Context ctx, boolean active) {
        if (active) return satinSlabDrawable(ctx, true, 20f);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE); d.setCornerRadius(dp(ctx, 20f));
        d.setColor(pillBg); d.setStroke(dp(ctx, 0.75f), rimColor);
        return d;
    }
    public LinearLayout buildSatinButton(Context ctx, int iconRes, String label, boolean primary) {
        LinearLayout btn = new LinearLayout(ctx);
        btn.setOrientation(LinearLayout.HORIZONTAL); btn.setGravity(Gravity.CENTER);
        btn.setBackground(satinSlabDrawable(ctx, primary, 14f));
        int h = dp(ctx, 10f), v = dp(ctx, 9f);
        btn.setPadding(h, v, h, v + dp(ctx, 1.5f)); btn.setMinimumHeight(dp(ctx, 48f));
        btn.setClickable(true); btn.setFocusable(true);
        int fg = primary ? Color.WHITE : ink;
        if (iconRes != 0) {
            ImageView iv = new ImageView(ctx); iv.setImageResource(iconRes); iv.setColorFilter(fg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(ctx, 17f), dp(ctx, 17f));
            lp.rightMargin = dp(ctx, 6f); btn.addView(iv, lp);
        }
        TextView tv = new TextView(ctx); tv.setText(label); tv.setTextColor(fg); tv.setTextSize(13f); tv.setMaxLines(1);
        tv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        btn.addView(tv);
        return btn;
    }
}
