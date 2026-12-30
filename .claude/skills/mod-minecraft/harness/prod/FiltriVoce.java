import de.maxhenkel.opus4j.OpusDecoder;
import de.maxhenkel.opus4j.OpusEncoder;
import de.maxhenkel.rnnoise4j.Denoiser;
import de.maxhenkel.speex4j.AutomaticGainControl;

/**
 * What Simple Voice Chat (2.6.27, default settings) does to a microphone before the server gets it: noise suppression, automatic
 * gain, voice activation, Opus. To measure or train something that listens to voices on what it will really hear.
 * Compile and run with the jar of Simple Voice Chat in the class path (the native libraries are inside):
 *   javac -cp voicechat-fabric-....jar FiltriVoce.java ; java --enable-native-access=ALL-UNNAMED -cp .:voicechat-fabric-....jar ...
 */
public class FiltriVoce {
    /** 16 kHz to 48 kHz. */
    static float[] up(short[] a) {
        int t = 48;
        float[] h = new float[2 * t + 1];
        double c = 7600.0 / 48000.0;
        for (int i = -t; i <= t; i++) {
            double s = i == 0 ? 2.0 * c : Math.sin(2.0 * Math.PI * c * i) / (Math.PI * i);
            h[i + t] = (float) (3.0 * s * (0.42 + 0.5 * Math.cos(Math.PI * i / t) + 0.08 * Math.cos(2.0 * Math.PI * i / t)));
        }
        float[] o = new float[a.length * 3];
        for (int n = 0; n < o.length; n++) {
            float s = 0.0F;
            for (int k = Math.floorMod(-(n - t), 3); k <= 2 * t; k += 3) {
                int j = (n - t + k) / 3;
                if (j >= 0 && j < a.length) {
                    s += h[k] * a[j];
                }
            }
            o[n] = s;
        }
        return o;
    }

    /**
     * @param pcm 16 kHz
     * @param prime play it once before (the gain and the noise suppression get used to this voice, as in a real game)
     * @return 20 ms pieces at 48 kHz as the server decodes them; null where nothing is sent
     */
    static short[][] filters(short[] pcm, boolean prime) throws Exception {
        float[] u = up(pcm);
        int n = u.length / 960;
        short[][] out = new short[n][];
        try (Denoiser denoiser = new Denoiser(); AutomaticGainControl gain = new AutomaticGainControl(960, 48000);
             OpusEncoder encoder = new OpusEncoder(48000, 1, OpusEncoder.Application.VOIP); OpusDecoder decoder = new OpusDecoder(48000, 1)) {
            gain.setTarget((int) (Short.MAX_VALUE * Math.pow(10.0, -5.0 / 20.0)));
            decoder.setFrameSize(960);
            int hold = 0;
            for (int round = prime ? 0 : 1; round < 2; round++) {
                for (int i = 0; i < n; i++) {
                    short[] f = new short[960];
                    for (int k = 0; k < 960; k++) {
                        f[k] = (short) Math.max(-32768, Math.min(32767, Math.round(u[i * 960 + k])));
                    }
                    float speech = denoiser.denoiseInPlace(f);
                    // the gain only grows when it is sure that somebody speaks
                    gain.setIncrement(speech >= 0.95F ? 12 : 0);
                    gain.agc(f);
                    // voice activation, and half a second more
                    if (speech >= 0.5F) {
                        hold = 26;
                    }
                    if (hold-- <= 0) {
                        hold = 0;
                        continue;
                    }
                    short[] heard = decoder.decode(encoder.encode(f));
                    if (round == 1) {
                        out[i] = heard;
                    }
                }
            }
        }
        return out;
    }
}
