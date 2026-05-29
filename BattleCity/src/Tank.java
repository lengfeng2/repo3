import java.awt.*;
import java.util.*;

/**
 * 坦克基类
 */
public class Tank {
    public float x, y; // 中心坐标
    public Config.Dir dir = Config.Dir.UP;
    public Config.TankType type;
    public float speed;
    public int hp, maxHp;
    public int firePower = 1; // 火力等级 1-3
    public boolean wallBreak = false; // 穿墙弹
    public boolean alive = true;
    public int shieldTimer = 0;
    public int spawnTimer = 0; // 出生无敌帧
    public int fireCooldown = 0;
    public int fireRate = 15; // 射击间隔(帧)
    public boolean frozen = false;
    public int frozenTimer = 0;
    public int speedBoostTimer = 0;
    public float baseSpeed;
    public boolean invincible = false;
    public int invincibleTimer = 0;

    // AI相关
    public int aiMoveTimer = 0;
    public int aiDirChangeTimer = 0;
    public Config.Dir aiTargetDir = Config.Dir.DOWN;
    public boolean aiShooting = false;
    public float targetX, targetY;
    public boolean hasTarget = false;

    public Tank(float x, float y, Config.TankType type) {
        this.x = x; this.y = y;
        this.type = type;
        switch (type) {
            case PLAYER:
                speed = Config.PLAYER_SPEED; hp = 3; maxHp = 3; break;
            case ALLY:
                speed = Config.PLAYER_SPEED; hp = 2; maxHp = 2; break;
            case ENEMY:
                speed = Config.ENEMY_SPEED; hp = 1; maxHp = 1; break;
            case ARMOR:
                speed = Config.ENEMY_SPEED * 0.8f; hp = 4; maxHp = 4; break;
            case BOSS:
                speed = Config.BOSS_SPEED; hp = 15; maxHp = 15; break;
        }
        baseSpeed = speed;
        spawnTimer = Config.SPAWN_SHIELD_FRAMES;
    }

    public Rectangle getBounds() {
        return new Rectangle((int)x - Config.HALF_TANK, (int)y - Config.HALF_TANK,
                Config.TANK_SIZE, Config.TANK_SIZE);
    }

    public Color getColor() {
        switch (type) {
            case PLAYER: return Config.C_PLAYER;
            case ALLY: return Config.C_ALLY;
            case ENEMY: return Config.C_ENEMY;
            case ARMOR: return Config.C_ARMOR;
            case BOSS: return Config.C_BOSS;
        }
        return Color.WHITE;
    }

    public void update() {
        if (spawnTimer > 0) spawnTimer--;
        if (shieldTimer > 0) shieldTimer--;
        if (frozenTimer > 0) { frozenTimer--; if (frozenTimer <= 0) frozen = false; }
        if (speedBoostTimer > 0) { speedBoostTimer--; speed = baseSpeed * 1.8f; }
        else { speed = baseSpeed; }
        if (invincibleTimer > 0) { invincibleTimer--; if (invincibleTimer <= 0) invincible = false; }
        if (fireCooldown > 0) fireCooldown--;
    }

    public boolean canMove() { return !frozen && alive; }

    public void move(Config.Dir d) {
        if (!canMove()) return;
        dir = d;
        float nx = x + d.dx * speed;
        float ny = y + d.dy * speed;
        // 边界限制
        int half = Config.HALF_TANK;
        nx = Math.max(half, Math.min(Config.PLAY_AREA - half, nx));
        ny = Math.max(half, Math.min(Config.PLAY_AREA - half, ny));
        x = nx; y = ny;
    }

    /** 尝试只沿X轴移动 */
    public void tryMoveX(float dx) {
        float nx = Math.max(Config.HALF_TANK, Math.min(Config.PLAY_AREA - Config.HALF_TANK, x + dx));
        x = nx;
    }

    /** 尝试只沿Y轴移动 */
    public void tryMoveY(float dy) {
        float ny = Math.max(Config.HALF_TANK, Math.min(Config.PLAY_AREA - Config.HALF_TANK, y + dy));
        y = ny;
    }

    public Bullet fire() {
        if (fireCooldown > 0 || frozen) return null;
        fireCooldown = fireRate;
        float bx = x + dir.dx * (Config.HALF_TANK + 4);
        float by = y + dir.dy * (Config.HALF_TANK + 4);
        SoundManager.play("shoot");
        return new Bullet(bx, by, dir, firePower, wallBreak,
                type == Config.TankType.PLAYER || type == Config.TankType.ALLY);
    }

    public void takeDamage(int dmg) {
        if (invincible || shieldTimer > 0 || spawnTimer > 0) return;
        hp -= dmg;
        if (hp <= 0) {
            alive = false;
            SoundManager.play("explode");
        } else {
            SoundManager.play("hit");
        }
    }

    public void draw(Graphics2D g) {
        if (!alive) return;
        int tx = (int)x - Config.HALF_TANK;
        int ty = (int)y - Config.HALF_TANK;
        int s = Config.TANK_SIZE;
        Color color = getColor();

        // 出生闪烁
        if (spawnTimer > 0 && spawnTimer % 8 < 4) {
            g.setColor(new Color(255, 255, 255, 150));
            g.drawOval(tx - 4, ty - 4, s + 8, s + 8);
        }

        g.setColor(color);

        // 绘制坦克主体
        switch (dir) {
            case UP: drawTank(g, tx, ty, s, 0); break;
            case DOWN: drawTank(g, tx, ty, s, 180); break;
            case LEFT: drawTank(g, tx, ty, s, 270); break;
            case RIGHT: drawTank(g, tx, ty, s, 90); break;
        }

        // Boss血条
        if (type == Config.TankType.BOSS) {
            int barW = s + 8;
            int barH = 4;
            int barX = tx - 4;
            int barY = ty - 10;
            g.setColor(Color.DARK_GRAY);
            g.fillRect(barX, barY, barW, barH);
            g.setColor(new Color(255, 50, 50));
            g.fillRect(barX, barY, (int)(barW * (float)hp / maxHp), barH);
            g.setColor(Color.WHITE);
            g.drawRect(barX, barY, barW, barH);
        }

        // 装甲坦克血条
        if (type == Config.TankType.ARMOR && hp < maxHp) {
            int barW = s;
            int barH = 3;
            g.setColor(Color.DARK_GRAY);
            g.fillRect(tx, ty - 6, barW, barH);
            g.setColor(new Color(100, 255, 100));
            g.fillRect(tx, ty - 6, (int)(barW * (float)hp / maxHp), barH);
        }

        // 护盾效果
        if (shieldTimer > 0 || invincible) {
            int alpha = 100 + (int)(80 * Math.sin(System.currentTimeMillis() / 100.0));
            Color sc = invincible ? new Color(255, 0, 255, alpha) : new Color(0, 200, 255, alpha);
            g.setColor(sc);
            g.setStroke(new BasicStroke(2));
            g.drawOval(tx - 4, ty - 4, s + 8, s + 8);
            g.drawOval(tx - 2, ty - 2, s + 4, s + 4);
        }

        // 冰冻效果
        if (frozen) {
            g.setColor(new Color(150, 220, 255, 100));
            g.fillRect(tx - 2, ty - 2, s + 4, s + 4);
        }
    }

    private void drawTank(Graphics2D g, int tx, int ty, int s, int rotation) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.rotate(Math.toRadians(rotation), tx + s/2.0, ty + s/2.0);
        // 统一按UP方向绘制，通过旋转实现其他方向

        int trackW = 6, trackH = s - 4;
        int bodyW = s - trackW * 2 - 2, bodyH = s - 6;
        int barrelW = 6, barrelH = s / 2 + 4;

        // 履带
        g2.setColor(getColor().darker());
        g2.fillRect(tx + 1, ty + 2, trackW, trackH);
        g2.fillRect(tx + s - trackW - 1, ty + 2, trackW, trackH);
        // 履带纹理
        g2.setColor(getColor().darker().darker());
        for (int i = 0; i < 5; i++) {
            int yy = ty + 4 + i * (trackH / 5);
            g2.fillRect(tx + 1, yy, trackW, 1);
            g2.fillRect(tx + s - trackW - 1, yy, trackW, 1);
        }

        // 车身
        g2.setColor(getColor());
        g2.fillRect(tx + trackW + 1, ty + 4, bodyW, bodyH);

        // 炮塔(圆)
        int turretR = 7;
        g2.setColor(getColor().brighter());
        g2.fillOval(tx + s/2 - turretR, ty + s/2 - turretR, turretR*2, turretR*2);

        // 炮管
        g2.setColor(getColor().brighter());
        g2.fillRect(tx + s/2 - barrelW/2, ty + 2, barrelW, barrelH);
        g2.setColor(getColor().darker());
        g2.drawRect(tx + s/2 - barrelW/2, ty + 2, barrelW, barrelH);

        g2.dispose();
    }
}
