package com.pmdeveloper.wavetrim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.pmdeveloper.wavetrim.AudioDecoder.DecodedAudio;
import com.pmdeveloper.wavetrim.WaveViews.AuroraBackdropView;
import com.pmdeveloper.wavetrim.WaveViews.WaveformCanvasView;

public class MainActivity extends Activity {

    private static final int REQ_PICK_MEDIA = 721;

    private SatinTheme theme;
    private boolean isThai;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adManager;

    private DecodedAudio decoded = AudioDecoder.buildSampleTone();
    private float[] peaks = new float[72];
    private float startFrac = 0.05f;
    private float endFrac = 0.85f;
    private boolean fadeInOut = true;
    private boolean normalize = false;
    private boolean hasUserFile = false;
    private Uri lastShareUri;

    private volatile boolean previewing = false;
    private Thread playThread;

    private WaveformCanvasView waveView;
    private TextView statusPill;
    private AlertDialog unlockDialog;
    private long lastUnlockMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        peaks = WaveDspCore.computeWaveformPeaks(decoded.pcm, 72);

        adManager = new AdMobRewardedManager(this);
        proManager = new ProEntitlementManager(this, (isPro, p, msg) -> {
            if (msg != null) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            refreshTopPill();
        });
        adManager.initAndRequestConsent(this);

        if (getIntent() != null && Intent.ACTION_SEND.equals(getIntent().getAction())) {
            Uri u = getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) decodeUriAsync(u);
        }
        rebuildUi();
    }

    private void rebuildUi() {
        isThai = AppLang.isThai(this);
        boolean dark = AppLang.isDark(this);
        theme = new SatinTheme(dark);

        Window w = getWindow();
        w.setStatusBarColor(theme.surfaceBg);
        w.setNavigationBarColor(theme.surfaceBg);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        decor.setSystemUiVisibility(flags);

        FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraBackdropView(this, theme),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        int pad = SatinTheme.dp(this, 14f);
        outer.setPadding(pad, SatinTheme.dp(this, 36f), pad, SatinTheme.dp(this, 22f));

        outer.addView(buildTopBar());
        outer.addView(buildWaveCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(buildTrimCard());
        outer.addView(buildDock());

        root.addView(outer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        refreshTopPill();
        refreshWaveform();
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = SatinTheme.dp(this, 8f);
        bar.setLayoutParams(lp);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_app_logo_3d);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(SatinTheme.dp(this, 36f), SatinTheme.dp(this, 36f));
        lLp.rightMargin = SatinTheme.dp(this, 9f);
        bar.addView(logo, lLp);

        TextView title = new TextView(this);
        title.setText("WaveTrim");
        title.setTextColor(theme.ink);
        title.setTextSize(19f);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusPill = new TextView(this);
        statusPill.setTextColor(theme.ink);
        statusPill.setTextSize(11.5f);
        statusPill.setBackground(theme.pillDrawable(this, false));
        statusPill.setPadding(SatinTheme.dp(this, 10f), SatinTheme.dp(this, 5f), SatinTheme.dp(this, 10f), SatinTheme.dp(this, 5f));
        statusPill.setOnClickListener(v -> showUnlockDialog());
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.rightMargin = SatinTheme.dp(this, 8f);
        bar.addView(statusPill, sLp);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(theme.pillDrawable(this, false));
        int sz = SatinTheme.dp(this, 42f);
        ImageView mIc = new ImageView(this);
        mIc.setImageResource(R.drawable.ic_menu);
        mIc.setColorFilter(theme.ink);
        menuBtn.addView(mIc, new FrameLayout.LayoutParams(SatinTheme.dp(this, 22f), SatinTheme.dp(this, 22f), Gravity.CENTER));
        menuBtn.setOnClickListener(this::openOverflowMenu);
        bar.addView(menuBtn, new LinearLayout.LayoutParams(sz, sz));
        return bar;
    }

    private LinearLayout buildWaveCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(theme.cardDrawable(this, 18f));
        int p = SatinTheme.dp(this, 10f);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.bottomMargin = SatinTheme.dp(this, 8f);
        card.setLayoutParams(lp);

        waveView = new WaveformCanvasView(this, theme);
        waveView.setOnClickListener(v -> togglePreview());
        card.addView(waveView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return card;
    }

    private LinearLayout buildTrimCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(theme.cardDrawable(this, 16f));
        int p = SatinTheme.dp(this, 10f);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = SatinTheme.dp(this, 8f);
        card.setLayoutParams(lp);

        TextView sLbl = new TextView(this);
        sLbl.setText(AppLang.t(isThai, "จุดเริ่มตัด: ", "Trim Start: ") + WaveDspCore.formatSec(startFrac * decoded.durationSec));
        sLbl.setTextColor(theme.ink);
        sLbl.setTextSize(12f);
        card.addView(sLbl);

        SeekBar sBar = new SeekBar(this);
        sBar.setMax(90);
        sBar.setProgress(Math.round(startFrac * 100f));
        sBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pr, boolean u) {
                if (!u) return;
                startFrac = Math.min(endFrac - 0.05f, pr / 100f);
                sLbl.setText(AppLang.t(isThai, "จุดเริ่มตัด: ", "Trim Start: ") + WaveDspCore.formatSec(startFrac * decoded.durationSec));
                refreshWaveform();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(sBar);

        TextView eLbl = new TextView(this);
        eLbl.setText(AppLang.t(isThai, "จุดสิ้นสุด: ", "Trim End: ") + WaveDspCore.formatSec(endFrac * decoded.durationSec));
        eLbl.setTextColor(theme.ink);
        eLbl.setTextSize(12f);
        card.addView(eLbl);

        SeekBar eBar = new SeekBar(this);
        eBar.setMax(100);
        eBar.setProgress(Math.round(endFrac * 100f));
        eBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pr, boolean u) {
                if (!u) return;
                endFrac = Math.max(startFrac + 0.05f, pr / 100f);
                eLbl.setText(AppLang.t(isThai, "จุดสิ้นสุด: ", "Trim End: ") + WaveDspCore.formatSec(endFrac * decoded.durationSec));
                refreshWaveform();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(eBar);

        LinearLayout opts = new LinearLayout(this);
        opts.setOrientation(LinearLayout.HORIZONTAL);
        TextView fChip = makeChip((fadeInOut ? "ON  " : "OFF ") + AppLang.t(isThai, "เฟดเข้า-ออก 0.6วิ", "Fade In/Out"), fadeInOut);
        fChip.setOnClickListener(v -> { fadeInOut = !fadeInOut; rebuildUi(); });
        opts.addView(fChip);

        TextView nChip = makeChip((normalize ? "ON  " : "OFF ") + AppLang.t(isThai, "เร่งเสียงชัด [PRO]", "Normalize [PRO]"), normalize);
        nChip.setOnClickListener(v -> { normalize = !normalize; rebuildUi(); });
        opts.addView(nChip);
        card.addView(opts);
        return card;
    }

    private TextView makeChip(String txt, boolean sel) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextSize(12f);
        tv.setTextColor(sel ? 0xFFFFFFFF : theme.ink);
        tv.setBackground(theme.pillDrawable(this, sel));
        tv.setPadding(SatinTheme.dp(this, 12f), SatinTheme.dp(this, 7f), SatinTheme.dp(this, 12f), SatinTheme.dp(this, 7f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = SatinTheme.dp(this, 6f);
        lp.topMargin = SatinTheme.dp(this, 4f);
        tv.setLayoutParams(lp);
        return tv;
    }

    private LinearLayout buildDock() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout pickBtn = theme.buildSatinButton(this, R.drawable.ic_mic,
                AppLang.t(isThai, "เสียง/คลิป", "Pick Media"), false);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        lp1.rightMargin = SatinTheme.dp(this, 6f);
        pickBtn.setOnClickListener(v -> pickAudioOrVideo());
        row.addView(pickBtn, lp1);

        LinearLayout playBtn = theme.buildSatinButton(this, previewing ? R.drawable.ic_pause : R.drawable.ic_play,
                previewing ? AppLang.t(isThai, "หยุด", "Stop") : AppLang.t(isThai, "ฟังช่วงตัด", "Preview"), false);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        lp2.rightMargin = SatinTheme.dp(this, 6f);
        playBtn.setOnClickListener(v -> togglePreview());
        row.addView(playBtn, lp2);

        LinearLayout saveBtn = theme.buildSatinButton(this, R.drawable.ic_save,
                AppLang.t(isThai, "ส่งออก WAV", "Export WAV"), true);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f);
        saveBtn.setOnClickListener(v -> exportClip());
        row.addView(saveBtn, lp3);
        return row;
    }

    private void pickAudioOrVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/*"});
        startActivityForResult(i, REQ_PICK_MEDIA);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK_MEDIA && res == RESULT_OK && data != null && data.getData() != null) {
            decodeUriAsync(data.getData());
        }
    }

    private void decodeUriAsync(Uri u) {
        stopPreview();
        Toast.makeText(this, AppLang.t(isThai, "กำลังถอดรหัสเสียง...", "Decoding waveform..."), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                DecodedAudio d = AudioDecoder.decodeToMonoPcm(this, u);
                float[] p = WaveDspCore.computeWaveformPeaks(d.pcm, 72);
                runOnUiThread(() -> {
                    decoded = d;
                    peaks = p;
                    startFrac = 0.0f;
                    endFrac = 1.0f;
                    hasUserFile = true;
                    lastShareUri = null;
                    rebuildUi();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> Toast.makeText(this, "Decode error: " + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        }, "WaveDecode").start();
    }

    private void togglePreview() {
        if (previewing) {
            stopPreview();
            rebuildUi();
            return;
        }
        previewing = true;
        rebuildUi();
        final short[] pcm = WaveDspCore.trimAndProcessPcm(decoded.pcm, decoded.sampleRate,
                startFrac, endFrac, fadeInOut ? 600 : 0, fadeInOut ? 600 : 0, normalize);
        playThread = new Thread(() -> {
            AudioTrack track = null;
            try {
                int minB = AudioTrack.getMinBufferSize(decoded.sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(decoded.sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(Math.max(minB, 4096))
                        .setTransferMode(AudioTrack.MODE_STREAM).build();
                track.play();
                int idx = 0;
                while (previewing && idx < pcm.length) {
                    int chunk = Math.min(2048, pcm.length - idx);
                    track.write(pcm, idx, chunk);
                    idx += chunk;
                }
            } catch (Throwable ignored) {
            } finally {
                if (track != null) { try { track.stop(); track.release(); } catch (Throwable ignored) {} }
                previewing = false;
                runOnUiThread(this::rebuildUi);
            }
        }, "WavePreview");
        playThread.start();
    }

    private void stopPreview() {
        previewing = false;
        if (playThread != null) {
            try { playThread.join(250); } catch (InterruptedException ignored) {}
            playThread = null;
        }
    }

    private void exportClip() {
        float clipDur = Math.max(0.5f, (endFrac - startFrac) * decoded.durationSec);
        if (WaveDspCore.requiresUnlock(clipDur, normalize, proManager.hasProAccess())) {
            showUnlockDialog();
            return;
        }
        new Thread(() -> {
            try {
                short[] outPcm = WaveDspCore.trimAndProcessPcm(decoded.pcm, decoded.sampleRate,
                        startFrac, endFrac, fadeInOut ? 600 : 0, fadeInOut ? 600 : 0, normalize);
                Uri share = AudioDecoder.exportWav(this, outPcm, decoded.sampleRate);
                runOnUiThread(() -> {
                    lastShareUri = share;
                    Toast.makeText(this,
                            AppLang.t(isThai, "บันทึก WAV ลง Music/WaveTrim แล้ว", "Saved WAV to Music/WaveTrim"),
                            Toast.LENGTH_LONG).show();
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("audio/wav");
                    s.putExtra(Intent.EXTRA_STREAM, share);
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, "Share WaveTrim WAV"));
                });
            } catch (Throwable t) {
                runOnUiThread(() -> Toast.makeText(this, "Export error: " + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        }, "WaveExport").start();
    }

    private void refreshWaveform() {
        if (waveView == null) return;
        float sSec = startFrac * decoded.durationSec;
        float eSec = endFrac * decoded.durationSec;
        String prefix = hasUserFile ? "" : AppLang.t(isThai, "ตัวอย่าง • ", "Sample • ");
        waveView.update(peaks, startFrac, endFrac,
                prefix + WaveDspCore.formatSec(sSec) + " -> " + WaveDspCore.formatSec(eSec)
                        + " (" + Math.round(eSec - sSec) + "s)");
    }

    private void openOverflowMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, AppLang.t(isThai, "เปลี่ยนภาษา: ไทย / EN", "Language: EN / ไทย"));
        pm.getMenu().add(0, 2, 1, AppLang.t(isThai, "สลับธีม: กลางคืน / สว่าง", "Toggle Dark / Light"));
        pm.getMenu().add(0, 3, 2, AppLang.t(isThai, "ปลดล็อก WaveTrim Pro (" + proManager.getPriceLabel(true) + ")",
                "Unlock WaveTrim Pro (" + proManager.getPriceLabel(false) + ")"));
        pm.getMenu().add(0, 4, 3, AppLang.t(isThai, "กู้คืนการซื้อ (Restore)", "Restore Purchase"));
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: AppLang.toggleLang(this); rebuildUi(); return true;
                case 2: AppLang.toggleDark(this); rebuildUi(); return true;
                case 3: showUnlockDialog(); return true;
                case 4: proManager.restorePurchases(true); return true;
                default: return false;
            }
        });
        pm.show();
    }

    private void showUnlockDialog() {
        if (proManager.isPro()) { Toast.makeText(this, "WaveTrim Pro active", Toast.LENGTH_SHORT).show(); return; }
        if (unlockDialog != null && unlockDialog.isShowing()) return;
        long now = System.currentTimeMillis();
        if (now - lastUnlockMs < 600L) return;
        lastUnlockMs = now;
        String price = proManager.getPriceLabel(isThai);
        unlockDialog = new AlertDialog.Builder(this)
                .setTitle(AppLang.t(isThai, "ปลดล็อกตัดเกิน 30 วิ & เร่งเสียง Normalize", "Unlock >30s Trim & Peak Normalize"))
                .setMessage(AppLang.t(isThai,
                        "ฟรีตัดริงโทนสูงสุด 30 วิ • ดูโฆษณาสั้นเพื่อใช้ Pro 24 ชม. หรือซื้อถาวร " + price,
                        "Free includes up to 30s ringtones • Watch 1 short ad for 24h Pro or unlock forever " + price))
                .setNegativeButton(AppLang.t(isThai, "ซื้อถาวร " + price, "Unlock Pro " + price), (d, w) -> {
                    d.dismiss();
                    proManager.launchPurchaseFlow(this, isThai);
                })
                .setPositiveButton(AppLang.t(isThai, "ดูโฆษณา 24 ชม.", "Watch Ad (24h)"), (d, w) -> {
                    d.dismiss();
                    adManager.showRewarded(this, new AdMobRewardedManager.RewardCallback() {
                        @Override public void onRewardGranted() {
                            runOnUiThread(() -> {
                                if (unlockDialog != null && unlockDialog.isShowing()) unlockDialog.dismiss();
                                proManager.grant24hPass();
                                Toast.makeText(MainActivity.this, AppLang.t(isThai, "ปลดล็อก Pro 24 ชม. แล้ว", "Pro 24h Pass Active"), Toast.LENGTH_SHORT).show();
                                rebuildUi();
                            });
                        }
                        @Override public void onAdUnavailable() {
                            runOnUiThread(() -> {
                                if (unlockDialog != null && unlockDialog.isShowing()) unlockDialog.dismiss();
                                Toast.makeText(MainActivity.this, AppLang.t(isThai, "โฆษณากำลังโหลด โปรดลองอีกครั้ง", "Ad loading"), Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
                })
                .create();
        unlockDialog.setOnDismissListener(d -> unlockDialog = null);
        unlockDialog.show();
    }

    private void refreshTopPill() {
        if (statusPill == null) return;
        if (proManager.isPro()) statusPill.setText("PRO");
        else if (proManager.hasProAccess()) statusPill.setText("24H PRO");
        else statusPill.setText(AppLang.t(isThai, "ออฟไลน์ DSP", "Offline DSP"));
    }

    @Override
    protected void onDestroy() {
        stopPreview();
        if (proManager != null) proManager.destroy();
        super.onDestroy();
    }
}
