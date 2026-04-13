package mancala;

import javax.sound.sampled.*;

/**
 * Synthesises percussion sounds using 16-bit PCM with proper ADSR envelopes
 * so there are no clicks or pop artefacts.
 *
 * All sounds run on daemon threads so they never block the EDT.
 */
public class SoundPlayer {

    private static final int RATE = 44100;

    /** Short woody "tock" – stone dropping into a pit. */
    public static void playDrop()      { async(() -> knock(310, 55, 0.40f, 28)); }

    /** Slightly deeper "thunk" – stone landing in the large store. */
    public static void playStore()     { async(() -> knock(240, 70, 0.38f, 22)); }

    /** Two rising notes – player earns an extra turn. */
    public static void playExtraTurn() {
        async(() -> {
            knock(440, 90, 0.42f, 18);
            sleep(70);
            knock(587, 110, 0.46f, 15);
        });
    }

    /** Satisfying double hit – capture move. */
    public static void playCapture() {
        async(() -> {
            knock(200, 80, 0.50f, 30);
            sleep(55);
            knock(370, 120, 0.48f, 20);
        });
    }

    /** Short ascending fanfare – game over. */
    public static void playGameOver() {
        async(() -> {
            int[] notes = {523, 659, 784, 1047};
            for (int hz : notes) {
                knock(hz, 145, 0.48f, 14);
                sleep(110);
            }
        });
    }

    // ------------------------------------------------------------------
    // Core synthesiser
    // ------------------------------------------------------------------

    /**
     * Generates a woody/ceramic percussion tone and plays it synchronously
     * on the calling thread.
     *
     * @param hz        fundamental frequency
     * @param ms        total duration in milliseconds
     * @param vol       peak volume 0..1
     * @param decayMult controls speed of exponential decay (higher = faster)
     */
    private static void knock(int hz, int ms, float vol, int decayMult) {
        try {
            int samples = ms * RATE / 1000;
            byte[] buf  = new byte[samples * 2]; // 16-bit LE stereo

            // Attack: 2 ms fade-in to remove the onset click
            int attackSamples = Math.min(RATE * 2 / 1000, samples);
            // Decay constant: samples * (decayMult / 1000) seconds to reach ~1/e
            double decayK = (double) decayMult / samples;

            for (int i = 0; i < samples; i++) {
                double t     = (double) i / RATE;
                double angle = 2 * Math.PI * hz * t;

                // Warm timbre: fundamental + 2nd harmonic (lower amplitude)
                double wave = Math.sin(angle) * 0.70
                            + Math.sin(2 * angle) * 0.20
                            + Math.sin(3 * angle) * 0.10;

                // Exponential decay envelope
                double env = Math.exp(-decayK * i);

                // Short linear attack at the very start (anti-pop)
                if (i < attackSamples) {
                    env *= (double) i / attackSamples;
                }

                short sample = (short) (wave * 32767 * vol * env);
                buf[i * 2]     = (byte) (sample & 0xff);
                buf[i * 2 + 1] = (byte) ((sample >> 8) & 0xff);
            }

            AudioFormat af = new AudioFormat(RATE, 16, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(af)) {
                line.open(af, buf.length + 512);
                line.start();
                line.write(buf, 0, buf.length);
                line.drain();
            }
        } catch (Exception ignored) {}
    }

    private static void async(Runnable r) {
        Thread t = new Thread(r);
        t.setDaemon(true);
        t.start();
    }

    private static void sleep(int ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
