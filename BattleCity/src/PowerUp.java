import java.awt.*;

/**
 * 道具 - 可见度高，带脉冲动画
 */
public class PowerUp {
    public float x, y;
    public Config.PowerType type;
    public int timer = 600; // 存活帧数(10秒)
    public boolean active = true;
    private int blinkTimer = 0;
    private static final int SIZE = 32;

    public PowerUp(float x, float y, Config.PowerType type) {
        this.x = x; this.y = y;
        this.type = type;
    }

    public Rectangle getBounds() {
        // 碰撞框稍大，方便拾取
        return new Rectangle((int)x - 2, (int)y - 2, SIZE + 4, SIZE + 4);
    }

    public void update() {
        timer--;
        blinkTimer++;
        if (timer <= 0) active = false;
    }

    public void draw(Graphics2D g) {
        // 快消失时闪烁
        if (timer < 120 && blinkTimer % 12 < 6) return;

        int px = (int)x, py = (int)y;
        int s = SIZE;

        // 脉冲动画
        double pulse = Math.sin(blinkTimer * 0.1) * 0.15 + 1.0;
        int ps = (int)(s * pulse);
        int offset = (s - ps) / 2;

        // 外发光效果
        int glowAlpha = 60 + (int)(40 * Math.sin(blinkTimer * 0.08));
        g.setColor(new Color(type.color.getRed(), type.color.getGreen(),
                type.color.getBlue(), glowAlpha));
        g.fillRoundRect(px + offset - 3, py + offset - 3, ps + 6, ps + 6, 10, 10);

        // 背景
        g.setColor(new Color(20, 20, 40, 220));
        g.fillRoundRect(px + offset, py + offset, ps, ps, 8, 8);

        // 彩色边框
        g.setColor(type.color);
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(px + offset, py + offset, ps, ps, 8, 8);

        // 符号
        g.setColor(type.color);
        g.setFont(new Font("Dialog", Font.BOLD, 18));
        FontMetrics fm = g.getFontMetrics();
        int tw = fm.stringWidth(type.symbol);
        int th = fm.getAscent();
        g.drawString(type.symbol, px + offset + (ps - tw) / 2,
                py + offset + (ps + th) / 2 - 2);

        // 底部名称小字
        g.setFont(new Font("Dialog", Font.PLAIN, 8));
        g.setColor(new Color(255, 255, 255, 180));
        FontMetrics fm2 = g.getFontMetrics();
        String name = type.name;
        if (name.length() > 4) name = name.substring(0, 4);
        int nw = fm2.stringWidth(name);
        g.drawString(name, px + offset + (ps - nw) / 2, py + offset + ps - 2);
    }
}
