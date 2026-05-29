import java.awt.*;

/**
 * 子弹
 */
public class Bullet {
    public float x, y;
    public Config.Dir dir;
    public float speed;
    public int power; // 1=普通, 2=可破钢墙
    public boolean wallBreak; // 穿墙弹
    public boolean active = true;
    public boolean fromPlayer;

    public Bullet(float x, float y, Config.Dir dir, int power, boolean wallBreak, boolean fromPlayer) {
        this.x = x; this.y = y;
        this.dir = dir;
        this.speed = Config.BULLET_SPEED;
        this.power = power;
        this.wallBreak = wallBreak;
        this.fromPlayer = fromPlayer;
    }

    public Rectangle getBounds() {
        return new Rectangle((int)x - 3, (int)y - 3, Config.BULLET_SIZE, Config.BULLET_SIZE);
    }

    public void update() {
        x += dir.dx * speed;
        y += dir.dy * speed;
        // 边界检测
        if (x < 0 || x > Config.PLAY_AREA || y < 0 || y > Config.PLAY_AREA) {
            active = false;
        }
    }

    public void draw(Graphics2D g) {
        g.setColor(fromPlayer ? new Color(255, 255, 200) : new Color(255, 150, 150));
        g.fillOval((int)x - 3, (int)y - 3, 6, 6);
        // 拖尾
        g.setColor(new Color(255, 200, 100, 100));
        g.fillOval((int)(x - dir.dx * 4) - 2, (int)(y - dir.dy * 4) - 2, 4, 4);
    }
}
