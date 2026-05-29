import javax.sound.sampled.*;
import java.util.*;

/**
 * 音效管理器 - 使用合成波形生成音效
 */
public class SoundManager {
    private static float sampleRate = 22050;
    private static boolean enabled = true;
    private static final Map<String, byte[]> cache = new HashMap<>();

    static {
        cache.put("shoot", generateTone(800, 0.08, 0.3));
        cache.put("explode", generateNoise(0.25, 0.5));
        cache.put("powerup", generateSweep(400, 1200, 0.2, 0.3));
        cache.put("hit", generateTone(200, 0.05, 0.4));
        cache.put("gameover", generateSweep(600, 100, 0.8, 0.4));
        cache.put("levelup", generateSweep(400, 1000, 0.4, 0.3));
    }

    public static void setEnabled(boolean e) { enabled = e; }
    public static boolean isEnabled() { return enabled; }

    public static void play(String name) {
        if (!enabled) return;
        byte[] data = cache.get(name);
        if (data == null) return;
        new Thread(() -> playBytes(data), "snd-" + name).start();
    }

    private static void playBytes(byte[] data) {
        try {
            AudioFormat fmt = new AudioFormat(sampleRate, 8, 1, true, false);
            SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
            line.open(fmt);
            line.start();
            line.write(data, 0, data.length);
            line.drain();
            line.close();
        } catch (Exception e) { /* 静默处理音效错误 */ }
    }

    private static byte[] generateTone(double freq, double duration, double volume) {
        int len = (int)(sampleRate * duration);
        byte[] buf = new byte[len];
        for (int i = 0; i < len; i++) {
            double t = i / sampleRate;
            double env = 1.0 - (double)i / len; // 衰减
            buf[i] = (byte)(Math.sin(2 * Math.PI * freq * t) * 127 * volume * env);
        }
        return buf;
    }

    private static byte[] generateNoise(double duration, double volume) {
        int len = (int)(sampleRate * duration);
        byte[] buf = new byte[len];
        Random r = new Random();
        for (int i = 0; i < len; i++) {
            double env = 1.0 - (double)i / len;
            buf[i] = (byte)(r.nextGaussian() * 127 * volume * env);
        }
        return buf;
    }

    private static byte[] generateSweep(double f1, double f2, double duration, double volume) {
        int len = (int)(sampleRate * duration);
        byte[] buf = new byte[len];
        for (int i = 0; i < len; i++) {
            double t = i / sampleRate;
            double freq = f1 + (f2 - f1) * (double)i / len;
            double env = 1.0 - (double)i / len;
            buf[i] = (byte)(Math.sin(2 * Math.PI * freq * t) * 127 * volume * env);
        }
        return buf;
    }
}
