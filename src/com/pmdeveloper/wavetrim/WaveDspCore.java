package com.pmdeveloper.wavetrim;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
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

    public static float[] computeWaveformPeaks(short[] monoPcm, int barCount) {
        int n = Math.max(8, barCount);
        float[] bars = new float[n];
        if (monoPcm == null || monoPcm.length == 0) return bars;
        int step = Math.max(1, monoPcm.length / n);
        for (int b = 0; b < n; b++) {
            int s = b * step;
            int e = Math.min(monoPcm.length, s + step);
            int maxA = 0;
            for (int i = s; i < e; i++) maxA = Math.max(maxA, Math.abs(monoPcm[i]));
            bars[b] = Math.min(1f, maxA / 32767f);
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
        if (hasPro) return false;
        return clipDurationSec > 30.5f || normalize;
    }

    public static String formatSec(float sec) {
        int total = Math.max(0, Math.round(sec));
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60);
    }
}
