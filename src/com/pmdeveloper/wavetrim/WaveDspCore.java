package com.pmdeveloper.wavetrim;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java 16-bit PCM waveform trimmer, fade-in/out ramp, peak normalizer,
 * and standard RIFF WAV writer (zero Android dependencies for host unit testing).
 */
public final class WaveDspCore {

    private WaveDspCore() {}

    public static short[] trimAndProcessPcm(short[] monoPcm, int sampleRate,
                                            float startFrac, float endFrac,
                                            int fadeInMs, int fadeOutMs, boolean normalize) {
        if (monoPcm == null || monoPcm.length == 0 || sampleRate <= 0) return new short[0];
        float sF = Math.max(0f, Math.min(0.95f, startFrac));
        float eF = Math.max(sF + 0.02f, Math.min(1f, endFrac));
        int sIdx = Math.max(0, Math.min(monoPcm.length - 1, Math.round(sF * monoPcm.length)));
        int eIdx = Math.max(sIdx + 1, Math.min(monoPcm.length, Math.round(eF * monoPcm.length)));
        int len = eIdx - sIdx;
        short[] out = new short[len];

        double gain = 1.0;
        if (normalize) {
            int peak = 1;
            for (int i = sIdx; i < eIdx; i++) peak = Math.max(peak, Math.abs(monoPcm[i]));
            if (peak > 120) gain = Math.min(8.0, 29500.0 / peak);
        }

        int fadeInSamples = Math.min(len / 2, Math.max(0, Math.round((fadeInMs / 1000f) * sampleRate)));
        int fadeOutSamples = Math.min(len / 2, Math.max(0, Math.round((fadeOutMs / 1000f) * sampleRate)));

        for (int i = 0; i < len; i++) {
            double v = monoPcm[sIdx + i] * gain;
            if (fadeInSamples > 0 && i < fadeInSamples) {
                v *= (double) i / fadeInSamples;
            }
            if (fadeOutSamples > 0 && i >= len - fadeOutSamples) {
                v *= (double) (len - 1 - i) / fadeOutSamples;
            }
            out[i] = (short) Math.max(-32767, Math.min(32767, Math.round(v)));
        }
        return out;
    }

    public static short[] trimMultiSegmentsPcm(short[] monoPcm, int sampleRate,
                                                 List<float[]> segments,
                                                 int fadeInMs, int fadeOutMs, boolean normalize) {
        if (monoPcm == null || monoPcm.length == 0 || sampleRate <= 0
                || segments == null || segments.isEmpty()) {
            return new short[0];
        }
        int segCount = segments.size();
        int[] starts = new int[segCount];
        int[] ends = new int[segCount];
        int totalLen = 0;
        int globalPeak = 1;
        for (int k = 0; k < segCount; k++) {
            float[] seg = segments.get(k);
            float rawS = (seg != null && seg.length >= 2) ? seg[0] : 0f;
            float rawE = (seg != null && seg.length >= 2) ? seg[1] : 1f;
            float sF = Math.max(0f, Math.min(0.98f, rawS));
            float eF = Math.max(sF + 0.01f, Math.min(1f, rawE));
            int sIdx = Math.max(0, Math.min(monoPcm.length - 1, Math.round(sF * monoPcm.length)));
            int eIdx = Math.max(sIdx + 1, Math.min(monoPcm.length, Math.round(eF * monoPcm.length)));
            starts[k] = sIdx;
            ends[k] = eIdx;
            totalLen += (eIdx - sIdx);
            if (normalize) {
                for (int i = sIdx; i < eIdx; i++) globalPeak = Math.max(globalPeak, Math.abs(monoPcm[i]));
            }
        }
        if (totalLen <= 0) return new short[0];

        double gain = 1.0;
        if (normalize && globalPeak > 120) {
            gain = Math.min(8.0, 29500.0 / globalPeak);
        }

        short[] out = new short[totalLen];
        int joinFade = Math.max(0, Math.round(0.015f * sampleRate));
        int outerIn = Math.max(0, Math.round((fadeInMs / 1000f) * sampleRate));
        int outerOut = Math.max(0, Math.round((fadeOutMs / 1000f) * sampleRate));

        int dst = 0;
        for (int k = 0; k < segCount; k++) {
            int sIdx = starts[k];
            int len = ends[k] - sIdx;
            int inSamples = Math.min(len / 2, k == 0 ? outerIn : joinFade);
            int outSamples = Math.max(0, Math.min(len / 2, k == segCount - 1 ? outerOut : joinFade));
            for (int i = 0; i < len; i++) {
                double v = monoPcm[sIdx + i] * gain;
                if (inSamples > 0 && i < inSamples) {
                    v *= (double) i / inSamples;
                }
                if (outSamples > 0 && i >= len - outSamples) {
                    v *= (double) (len - 1 - i) / outSamples;
                }
                out[dst++] = (short) Math.max(-32767, Math.min(32767, Math.round(v)));
            }
        }
        return out;
    }

    public static float[] computeWaveformPeaks(short[] monoPcm, int barCount) {
        int n = Math.max(8, barCount);
        float[] bars = new float[n];
        if (monoPcm == null || monoPcm.length == 0) return bars;
        int globalMax = 0;
        for (short s : monoPcm) globalMax = Math.max(globalMax, Math.abs(s));
        float denom = Math.max(450f, (float) globalMax);
        int step = Math.max(1, monoPcm.length / n);
        for (int b = 0; b < n; b++) {
            int s = b * step;
            int e = (b == n - 1) ? monoPcm.length : Math.min(monoPcm.length, s + step);
            int maxA = 0;
            for (int i = s; i < e; i++) maxA = Math.max(maxA, Math.abs(monoPcm[i]));
            float ratio = Math.min(1f, maxA / denom);
            bars[b] = maxA > 120 ? Math.max(0.06f, ratio) : ratio;
        }
        return bars;
    }

    public static void writeWavStream(OutputStream out, short[] pcm, int sampleRate) throws IOException {
        int dataBytes = pcm.length * 2;
        byte[] hdr = new byte[44];
        // RIFF
        hdr[0]='R'; hdr[1]='I'; hdr[2]='F'; hdr[3]='F';
        putIntLE(hdr, 4, 36 + dataBytes);
        hdr[8]='W'; hdr[9]='A'; hdr[10]='V'; hdr[11]='E';
        hdr[12]='f'; hdr[13]='m'; hdr[14]='t'; hdr[15]=' ';
        putIntLE(hdr, 16, 16);
        putShortLE(hdr, 20, (short) 1);
        putShortLE(hdr, 22, (short) 1); // mono
        putIntLE(hdr, 24, sampleRate);
        putIntLE(hdr, 28, sampleRate * 2);
        putShortLE(hdr, 32, (short) 2);
        putShortLE(hdr, 34, (short) 16);
        hdr[36]='d'; hdr[37]='a'; hdr[38]='t'; hdr[39]='a';
        putIntLE(hdr, 40, dataBytes);
        out.write(hdr);

        byte[] buf = new byte[Math.min(16384, Math.max(512, dataBytes))];
        int bi = 0;
        for (short s : pcm) {
            buf[bi++] = (byte) (s & 0xFF);
            buf[bi++] = (byte) ((s >> 8) & 0xFF);
            if (bi >= buf.length - 1) {
                out.write(buf, 0, bi);
                bi = 0;
            }
        }
        if (bi > 0) out.write(buf, 0, bi);
    }

    private static void putIntLE(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
        b[off + 2] = (byte) ((v >> 16) & 0xFF);
        b[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    private static void putShortLE(byte[] b, int off, short v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
    }

    public static boolean requiresUnlock(float clipDurationSec, boolean normalize, boolean hasPro) {
        return requiresUnlock(clipDurationSec, 1, normalize, hasPro);
    }

    public static boolean requiresUnlock(float clipDurationSec, int segmentCount, boolean normalize, boolean hasPro) {
        if (hasPro) return false;
        return clipDurationSec > 30.5f || normalize || segmentCount > 3;
    }

    public static String formatSec(float sec) {
        int total = Math.max(0, Math.round(sec));
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60);
    }
}
