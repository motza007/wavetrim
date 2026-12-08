import com.pmdeveloper.wavetrim.WaveDspCore;
import java.io.ByteArrayOutputStream;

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

        // 3. Free <=30s vs Pro >30s or Normalize
        check(!WaveDspCore.requiresUnlock(28f, false, false), "28s no norm free");
        check(WaveDspCore.requiresUnlock(45f, false, false), "45s requires pro");
        check(WaveDspCore.requiresUnlock(15f, true, false), "normalize requires pro");
        check(!WaveDspCore.requiresUnlock(90f, true, true), "unlocked allows all");

        System.out.println("HostWaveTrimTest: ALL 3 TESTS PASSED");
    }
}
