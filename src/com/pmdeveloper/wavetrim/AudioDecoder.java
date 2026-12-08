package com.pmdeveloper.wavetrim;

import android.content.ContentValues;
import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decodes audio/video URIs offline into mono 16-bit PCM samples via MediaExtractor + MediaCodec
 * (capped cleanly to 180s for fast phone waveform editing).
 */
public final class AudioDecoder {

    public static final class DecodedAudio {
        public short[] pcm;
        public int sampleRate;
        public float durationSec;
    }

    private AudioDecoder() {}

    public static DecodedAudio decodeToMonoPcm(Context ctx, Uri uri) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        ex.setDataSource(ctx, uri, null);
        int trackIdx = -1;
        MediaFormat fmt = null;
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) {
                trackIdx = i;
                fmt = f;
                break;
            }
        }
        if (trackIdx < 0 || fmt == null) throw new IllegalStateException("No audio track found");

        ex.selectTrack(trackIdx);
        String mime = fmt.getString(MediaFormat.KEY_MIME);
        int sr = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
        int ch = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
        int maxMonoSamples = sr * 180; // cap 3 min in RAM safely

        MediaCodec codec = MediaCodec.createDecoderByType(mime);
        codec.configure(fmt, null, null, 0);
        codec.start();

        ByteArrayOutputStream rawMono = new ByteArrayOutputStream();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean sawInputEos = false;
        boolean sawOutputEos = false;
        int writtenSamples = 0;

        try {
            while (!sawOutputEos && writtenSamples < maxMonoSamples) {
                if (!sawInputEos) {
                    int inIdx = codec.dequeueInputBuffer(8000);
                    if (inIdx >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(inIdx);
                        int sz = ex.readSampleData(ib, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            sawInputEos = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 8000);
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outFmt = codec.getOutputFormat();
                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else if (outIdx >= 0) {
                    ByteBuffer ob = codec.getOutputBuffer(outIdx);
                    if (ob != null && info.size > 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        byte[] chunk = new byte[info.size];
                        ob.get(chunk);
                        int frameCount = info.size / (2 * Math.max(1, ch));
                        ByteBuffer bb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN);
                        for (int f = 0; f < frameCount && writtenSamples < maxMonoSamples; f++) {
                            int sum = 0;
                            for (int c = 0; c < Math.max(1, ch); c++) sum += bb.getShort();
                            short m = (short) (sum / Math.max(1, ch));
                            rawMono.write(m & 0xFF);
                            rawMono.write((m >> 8) & 0xFF);
                            writtenSamples++;
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEos = true;
                }
            }
        } finally {
            try { codec.stop(); } catch (Throwable ignored) {}
            try { codec.release(); } catch (Throwable ignored) {}
            try { ex.release(); } catch (Throwable ignored) {}
        }

        byte[] allBytes = rawMono.toByteArray();
        short[] samples = new short[allBytes.length / 2];
        ByteBuffer.wrap(allBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);

        DecodedAudio res = new DecodedAudio();
        res.pcm = samples;
        res.sampleRate = sr;
        res.durationSec = (float) samples.length / Math.max(1, sr);
        return res;
    }

    public static DecodedAudio buildSampleTone() {
        int sr = 22050;
        int len = sr * 18;
        short[] pcm = new short[len];
        for (int i = 0; i < len; i++) {
            double t = (double) i / sr;
            double beat = 0.55 + 0.45 * Math.sin(2.0 * Math.PI * 1.8 * t);
            double sig = Math.sin(2.0 * Math.PI * 220.0 * t) * 0.5 + Math.sin(2.0 * Math.PI * 330.0 * t) * 0.35;
            pcm[i] = (short) Math.round(sig * beat * 19000.0);
        }
        DecodedAudio d = new DecodedAudio();
        d.pcm = pcm;
        d.sampleRate = sr;
        d.durationSec = 18f;
        return d;
    }

    public static Uri exportWav(Context ctx, short[] pcm, int sr) throws Exception {
        String name = "WaveTrim_" + System.currentTimeMillis() + ".wav";
        File outFile = new File(AppShareProvider.getExportsDir(ctx), name);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            WaveDspCore.writeWavStream(fos, pcm, sr);
        }
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Audio.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav");
            cv.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/WaveTrim");
            cv.put(MediaStore.Audio.Media.IS_RINGTONE, 1);
            cv.put(MediaStore.Audio.Media.IS_MUSIC, 1);
            cv.put(MediaStore.Audio.Media.IS_PENDING, 1);
            Uri u = ctx.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
            if (u != null) {
                try (InputStream in = new FileInputStream(outFile); OutputStream out = ctx.getContentResolver().openOutputStream(u)) {
                    if (out != null) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    }
                }
                cv.clear();
                cv.put(MediaStore.Audio.Media.IS_PENDING, 0);
                ctx.getContentResolver().update(u, cv, null, null);
            }
        } catch (Throwable ignored) {}
        return AppShareProvider.buildUri(name);
    }
}
