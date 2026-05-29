import java.awt.*;
import java.util.Random;

/**
 * 爆炸效果
 */
public class Explosion {
    private float x, y;
    private int frame, maxFrame;
    private int maxRadius;
    private boolean done;
    private int[] particles; // 粒子效果
    private static final Random rng = new Random();

    public Explosion(float x, float y, boolean big) {
        this.x = x; this.y = y;
        this.frame = 0;
        this.maxFrame = big ? 25 : 15;
        this.maxRadius = big ? 40 : 22;
        this.done = false;
        // 生成粒子
        int count = big ? 16 : 8;
        particles = new int[count * 4]; // x, y, vx, vy
        for (int i = 0; i < count; i++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double speed = 1 + rng.nextDouble() * 3;
            particles[i*4] = 0;
            particles[i*4+1] = 0;
            particles[i*4+2] = (int)(Math.cos(angle) * speed * 10);
            particles[i*4+3] = (int)(Math.sin(angle) * speed * 10);
        }
    }

    public void update() {
        frame++;
        if (frame >= maxFrame) done = true;
    }

    public boolean isDone() { return done; }

    public void draw(Graphics2D g) {
        float progress = (float)frame / maxFrame;
        int radius = (int)(maxRadius * Math.sin(progress * Math.PI));
        int alpha = (int)(255 * (1 - progress));
        if (alpha < 0) alpha = 0;

        // 主爆炸圆 - 渐变效果
        for (int r = radius; r > 0; r -= 3) {
            float ratio = (float)r / Math.max(maxRadius, 1);
            int cr, cg, cb;
            if (ratio > 0.6f) {
                cr = 255; cg = (int)(100 * (1 - ratio) / 0.4f); cb = 0;
            } else if (ratio > 0.3f) {
                cr = 255; cg = (int)(200 * ratio / 0.6f); cb = 0;
            } else {
                cr = 255; cg = 255; cb = (int)(100 * (1 - ratio / 0.3f));
            }
            g.setColor(new Color(cr, cg, cb, alpha));
            g.fillOval((int)x - r, (int)y - r, r * 2, r * 2);
        }

        // 粒子效果
        int count = particles.length / 4;
        for (int i = 0; i < count; i++) {
            int px = particles[i*4] + particles[i*4+2] * frame / 10;
            int py = particles[i*4+1] + particles[i*4+3] * frame / 10;
            int pSize = Math.max(2, 5 - frame / 4);
            g.setColor(new Color(255, 200, 50, Math.max(0, alpha - 50)));
            g.fillOval((int)x + px - pSize/2, (int)y + py - pSize/2, pSize, pSize);
        }
    }
}
