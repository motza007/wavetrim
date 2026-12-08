import com.pmdeveloper.wavetrim.WaveDspCore;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.List;

public class HostWaveTrimTest {
    private static void check(boolean c, String m) { if (!c) throw new AssertionError("FAILED: " + m); }
    public static void main(String[] args) throws Exception {
        // 1. Trim + fade-in/out produces exact slice with silent endpoints
        short[] src = new short[22050 * 4];
        for (int i = 0; i < src.length; i++) src[i] = 4000;
        short[] out = WaveDspCore.trimAndProcessPcm(src, 22050, 0.25f, 0.75f, 200, 200, true);
        check(out.length == 22050 * 2, "trimmed to exact 2s length");
        check(out[0] == 0 && out[out.length - 1] == 0, "fade in/out hits zero at edges");
        check(out[out.length / 2] > 28000, "peak normalization boosts quiet audio");

        // 2. RIFF WAV header validity
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        WaveDspCore.writeWavStream(baos, out, 22050);
        byte[] wav = baos.toByteArray();
        check(wav.length == 44 + out.length * 2, "exact WAV byte count");
        check(wav[0] == 'R' && wav[1] == 'I' && wav[8] == 'W' && wav[9] == 'A', "RIFF/WAVE header");

        // 3. Free <=30s vs Pro >30s or Normalize or >3 segments
        check(!WaveDspCore.requiresUnlock(28f, false, false), "28s no norm free");
        check(WaveDspCore.requiresUnlock(45f, false, false), "45s requires pro");
        check(WaveDspCore.requiresUnlock(15f, true, false), "normalize requires pro");
        check(WaveDspCore.requiresUnlock(12f, 4, false, false), ">3 segments requires pro");
        check(!WaveDspCore.requiresUnlock(90f, 5, true, true), "unlocked allows all");

        // 4. Peak-normalized waveform bars visibility on quiet audio
        short[] quiet = new short[4096];
        for (int i = 0; i < quiet.length; i++) quiet[i] = (short) (Math.sin(i * 0.2) * 600);
        float[] qPeaks = WaveDspCore.computeWaveformPeaks(quiet, 32);
        check(qPeaks.length == 32 && qPeaks[0] > 0.75f, "quiet track normalized bars clearly visible");

        // 5. Multi-segment stitch
        List<float[]> segs = Arrays.asList(new float[]{0.0f, 0.25f}, new float[]{0.50f, 0.75f});
        short[] stitched = WaveDspCore.trimMultiSegmentsPcm(src, 22050, segs, 100, 100, false);
        check(stitched.length == 22050 * 2, "stitched 2 segments exact 2s length");
        check(stitched[0] == 0 && stitched[stitched.length - 1] == 0, "multi-cut fade edges hit zero");

        System.out.println("HostWaveTrimTest: ALL 5 TESTS PASSED");
    }
}
