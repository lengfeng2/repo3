import java.awt.*;
import java.io.*;
import java.util.*;
import java.util.List;

/**
 * 游戏地图 - 管理地形数据、碰撞检测、渲染
 */
public class GameMap {
    public Config.Terrain[][] grid;
    public boolean baseDestroyed = false;
    public boolean baseShielded = false;
    public int baseShieldTimer = 0;
    public int baseX, baseY; // 基地位置(格子坐标)

    public GameMap() {
        grid = new Config.Terrain[Config.GRID_SIZE][Config.GRID_SIZE];
        for (Config.Terrain[] row : grid) Arrays.fill(row, Config.Terrain.EMPTY);
    }

    public void loadLevel(int level) {
        baseDestroyed = false;
        baseShielded = false;
        baseShieldTimer = 0;
        for (Config.Terrain[] row : grid) Arrays.fill(row, Config.Terrain.EMPTY);

        // 基地位置
        baseX = 12; baseY = 24;
        grid[baseY][baseX] = Config.Terrain.BASE;
        grid[baseY][baseX+1] = Config.Terrain.BASE;
        grid[baseY+1][baseX] = Config.Terrain.BASE;
        grid[baseY+1][baseX+1] = Config.Terrain.BASE;

        // 基地周围砖墙保护
        for (int x = baseX-1; x <= baseX+2; x++) {
            if (x >= 0 && x < Config.GRID_SIZE)
                setSafe(baseY-1, x, Config.Terrain.BRICK);
        }
        setSafe(baseY, baseX-1, Config.Terrain.BRICK);
        setSafe(baseY+1, baseX-1, Config.Terrain.BRICK);
        setSafe(baseY, baseX+2, Config.Terrain.BRICK);
        setSafe(baseY+1, baseX+2, Config.Terrain.BRICK);

        // 根据关卡生成地图
        Random rng = new Random(level * 31);
        generateTerrain(level, rng);
    }

    private void setSafe(int y, int x, Config.Terrain t) {
        if (y >= 0 && y < Config.GRID_SIZE && x >= 0 && x < Config.GRID_SIZE)
            grid[y][x] = t;
    }

    private void generateTerrain(int level, Random rng) {
        // 砖墙区域
        int brickCount = 80 + level * 10;
        for (int i = 0; i < brickCount; i++) {
            int x = rng.nextInt(Config.GRID_SIZE);
            int y = rng.nextInt(Config.GRID_SIZE);
            if (isValidPlacement(x, y)) grid[y][x] = Config.Terrain.BRICK;
        }

        // 砖墙块(群组)
        int clusterCount = 6 + level;
        for (int c = 0; c < clusterCount; c++) {
            int cx = 2 + rng.nextInt(Config.GRID_SIZE - 4);
            int cy = 2 + rng.nextInt(Config.GRID_SIZE - 6);
            int w = 2 + rng.nextInt(3);
            int h = 2 + rng.nextInt(3);
            for (int dy = 0; dy < h; dy++)
                for (int dx = 0; dx < w; dx++)
                    if (isValidPlacement(cx+dx, cy+dy)) grid[cy+dy][cx+dx] = Config.Terrain.BRICK;
        }

        // 钢墙
        int steelCount = 5 + level * 2;
        for (int i = 0; i < steelCount; i++) {
            int x = rng.nextInt(Config.GRID_SIZE);
            int y = rng.nextInt(Config.GRID_SIZE);
            if (isValidPlacement(x, y)) grid[y][x] = Config.Terrain.STEEL;
        }

        // 草地
        for (int i = 0; i < 15 + level; i++) {
            int x = rng.nextInt(Config.GRID_SIZE);
            int y = rng.nextInt(Config.GRID_SIZE);
            if (isValidPlacement(x, y)) grid[y][x] = Config.Terrain.GRASS;
        }

        // 河流
        int riverX = 5 + rng.nextInt(16);
        for (int y = 4; y < 20; y++) {
            if (isValidPlacement(riverX, y)) grid[y][riverX] = Config.Terrain.WATER;
            if (rng.nextBoolean() && isValidPlacement(riverX+1, y)) grid[y][riverX+1] = Config.Terrain.WATER;
        }

        // 冰面
        for (int i = 0; i < 8; i++) {
            int x = rng.nextInt(Config.GRID_SIZE);
            int y = rng.nextInt(Config.GRID_SIZE);
            if (isValidPlacement(x, y)) grid[y][x] = Config.Terrain.ICE;
        }

        // 障碍物
        for (int i = 0; i < 5 + level; i++) {
            int x = rng.nextInt(Config.GRID_SIZE);
            int y = rng.nextInt(Config.GRID_SIZE);
            if (isValidPlacement(x, y)) grid[y][x] = Config.Terrain.OBSTACLE;
        }
    }

    private boolean isValidPlacement(int x, int y) {
        if (x < 0 || x >= Config.GRID_SIZE || y < 0 || y >= Config.GRID_SIZE) return false;
        if (grid[y][x] != Config.Terrain.EMPTY) return false;
        // 不在出生点和基地附近
        if (y <= 1 && (x <= 1 || (x >= 12 && x <= 13) || x >= 24)) return false;
        if (y >= 23 && x >= 10 && x <= 15) return false;
        return true;
    }

    /** 检测矩形区域是否与实体地形碰撞 */
    public boolean collidesWithTerrain(Rectangle rect, boolean canBreakWall) {
        int x1 = Math.max(0, rect.x / Config.TILE_SIZE);
        int y1 = Math.max(0, rect.y / Config.TILE_SIZE);
        int x2 = Math.min(Config.GRID_SIZE - 1, (rect.x + rect.width - 1) / Config.TILE_SIZE);
        int y2 = Math.min(Config.GRID_SIZE - 1, (rect.y + rect.height - 1) / Config.TILE_SIZE);

        for (int gy = y1; gy <= y2; gy++) {
            for (int gx = x1; gx <= x2; gx++) {
                Config.Terrain t = grid[gy][gx];
                if (t.solid && t != Config.Terrain.BASE) return true;
                if (t == Config.Terrain.BASE && !baseShielded) return true;
                if (t == Config.Terrain.WATER) return true;
            }
        }
        return false;
    }

    /** 检查某个中心坐标位置的坦克是否会与地形碰撞 */
    public boolean tankCollidesAt(float cx, float cy) {
        Rectangle rect = new Rectangle(
                (int)cx - Config.HALF_TANK, (int)cy - Config.HALF_TANK,
                Config.TANK_SIZE, Config.TANK_SIZE);
        int x1 = Math.max(0, rect.x / Config.TILE_SIZE);
        int y1 = Math.max(0, rect.y / Config.TILE_SIZE);
        int x2 = Math.min(Config.GRID_SIZE - 1, (rect.x + rect.width - 1) / Config.TILE_SIZE);
        int y2 = Math.min(Config.GRID_SIZE - 1, (rect.y + rect.height - 1) / Config.TILE_SIZE);

        for (int gy = y1; gy <= y2; gy++) {
            for (int gx = x1; gx <= x2; gx++) {
                Config.Terrain t = grid[gy][gx];
                if (t == Config.Terrain.EMPTY || t == Config.Terrain.GRASS || t == Config.Terrain.ICE) continue;
                if (t.solid || t == Config.Terrain.WATER) return true;
            }
        }
        return false;
    }

    /** 子弹碰撞地形 */
    public boolean bulletHitTerrain(Bullet bullet, List<Explosion> explosions) {
        Rectangle b = bullet.getBounds();
        int x1 = Math.max(0, b.x / Config.TILE_SIZE);
        int y1 = Math.max(0, b.y / Config.TILE_SIZE);
        int x2 = Math.min(Config.GRID_SIZE - 1, (b.x + b.width) / Config.TILE_SIZE);
        int y2 = Math.min(Config.GRID_SIZE - 1, (b.y + b.height) / Config.TILE_SIZE);

        boolean hit = false;
        for (int gy = y1; gy <= y2; gy++) {
            for (int gx = x1; gx <= x2; gx++) {
                Config.Terrain t = grid[gy][gx];
                if (t == Config.Terrain.BRICK) {
                    if (!bullet.wallBreak) {
                        grid[gy][gx] = Config.Terrain.EMPTY;
                        hit = true;
                    }
                } else if (t == Config.Terrain.STEEL) {
                    if (bullet.power >= 2 || bullet.wallBreak) {
                        grid[gy][gx] = Config.Terrain.EMPTY;
                    }
                    hit = true;
                } else if (t == Config.Terrain.BASE) {
                    if (!baseShielded) {
                        baseDestroyed = true;
                        grid[gy][gx] = Config.Terrain.EMPTY;
                        explosions.add(new Explosion(gx * Config.TILE_SIZE + Config.TILE_SIZE/2,
                                gy * Config.TILE_SIZE + Config.TILE_SIZE/2, true));
                    }
                    hit = true;
                } else if (t == Config.Terrain.OBSTACLE) {
                    if (bullet.wallBreak) {
                        grid[gy][gx] = Config.Terrain.EMPTY;
                    }
                    hit = true;
                }
            }
        }
        if (hit) SoundManager.play("hit");
        return hit;
    }

    /** 坦克与地形碰撞（返回修正后的位置） */
    public float[] resolveTankCollision(float x, float y) {
        Rectangle rect = new Rectangle((int)x - Config.HALF_TANK, (int)y - Config.HALF_TANK,
                Config.TANK_SIZE, Config.TANK_SIZE);
        int x1 = Math.max(0, rect.x / Config.TILE_SIZE);
        int y1 = Math.max(0, rect.y / Config.TILE_SIZE);
        int x2 = Math.min(Config.GRID_SIZE - 1, (rect.x + rect.width - 1) / Config.TILE_SIZE);
        int y2 = Math.min(Config.GRID_SIZE - 1, (rect.y + rect.height - 1) / Config.TILE_SIZE);

        for (int gy = y1; gy <= y2; gy++) {
            for (int gx = x1; gx <= x2; gx++) {
                Config.Terrain t = grid[gy][gx];
                if (t == Config.Terrain.EMPTY || t == Config.Terrain.GRASS || t == Config.Terrain.ICE) continue;
                if (t.solid || t == Config.Terrain.WATER) {
                    Rectangle tileRect = new Rectangle(gx * Config.TILE_SIZE, gy * Config.TILE_SIZE,
                            Config.TILE_SIZE, Config.TILE_SIZE);
                    if (rect.intersects(tileRect)) {
                        // 推出碰撞
                        return resolveOverlap(rect, tileRect, x, y);
                    }
                }
            }
        }
        return new float[]{x, y};
    }

    private float[] resolveOverlap(Rectangle a, Rectangle b, float origX, float origY) {
        int overlapX, overlapY;
        if (a.x < b.x) {
            overlapX = (a.x + a.width) - b.x;
            return new float[]{origX - overlapX, origY};
        } else {
            overlapX = (b.x + b.width) - a.x;
            return new float[]{origX + overlapX, origY};
        }
    }

    /** 检查冰面 */
    public boolean isOnIce(float x, float y) {
        int gx = (int)x / Config.TILE_SIZE;
        int gy = (int)y / Config.TILE_SIZE;
        if (gx >= 0 && gx < Config.GRID_SIZE && gy >= 0 && gy < Config.GRID_SIZE)
            return grid[gy][gx] == Config.Terrain.ICE;
        return false;
    }

    public void updateShield() {
        if (baseShielded) {
            baseShieldTimer--;
            if (baseShieldTimer <= 0) baseShielded = false;
        }
    }

    // ============ 渲染 ============

    public void draw(Graphics2D g) {
        int ts = Config.TILE_SIZE;
        for (int y = 0; y < Config.GRID_SIZE; y++) {
            for (int x = 0; x < Config.GRID_SIZE; x++) {
                Config.Terrain t = grid[y][x];
                if (t == Config.Terrain.EMPTY) continue;
                int px = x * ts, py = y * ts;
                drawTile(g, t, px, py, ts, x, y);
            }
        }
    }

    private void drawTile(Graphics2D g, Config.Terrain t, int px, int py, int ts, int gx, int gy) {
        switch (t) {
            case BRICK:
                g.setColor(Config.C_BRICK);
                g.fillRect(px, py, ts, ts);
                g.setColor(Config.C_BRICK.darker());
                // 砖纹
                for (int r = 0; r < 3; r++) {
                    int ry = py + r * (ts / 3);
                    g.drawLine(px, ry, px + ts, ry);
                    int offset = (r % 2 == 0) ? ts / 2 : 0;
                    g.drawLine(px + offset, ry, px + offset, ry + ts / 3);
                }
                break;
            case STEEL:
                g.setColor(Config.C_STEEL);
                g.fillRect(px, py, ts, ts);
                g.setColor(Color.WHITE);
                g.drawLine(px + 2, py + 2, px + ts - 2, py + 2);
                g.drawLine(px + 2, py + 2, px + 2, py + ts - 2);
                g.setColor(Config.C_STEEL.darker());
                g.drawLine(px + ts - 2, py + 2, px + ts - 2, py + ts - 2);
                g.drawLine(px + 2, py + ts - 2, px + ts - 2, py + ts - 2);
                // 铆钉
                g.setColor(Color.DARK_GRAY);
                g.fillOval(px + 3, py + 3, 3, 3);
                g.fillOval(px + ts - 6, py + 3, 3, 3);
                g.fillOval(px + 3, py + ts - 6, 3, 3);
                g.fillOval(px + ts - 6, py + ts - 6, 3, 3);
                break;
            case GRASS:
                g.setColor(Config.C_GRASS);
                g.fillRect(px, py, ts, ts);
                g.setColor(Config.C_GRASS.brighter());
                for (int i = 0; i < 5; i++) {
                    int gx2 = px + ((gx * 7 + i * 13) % ts);
                    int gy2 = py + ((gy * 11 + i * 7) % ts);
                    g.drawLine(gx2, gy2, gx2 + 2, gy2 - 4);
                    g.drawLine(gx2 + 1, gy2, gx2 + 3, gy2 - 3);
                }
                break;
            case WATER:
                g.setColor(Config.C_WATER);
                g.fillRect(px, py, ts, ts);
                g.setColor(new Color(80, 140, 255, 150));
                int waveOffset = (int)(System.currentTimeMillis() / 200) % ts;
                for (int i = 0; i < 3; i++) {
                    int wy = py + 4 + i * 8;
                    g.drawLine(px, wy + (waveOffset % 4), px + ts, wy + ((waveOffset + 4) % 4));
                }
                break;
            case ICE:
                g.setColor(Config.C_ICE);
                g.fillRect(px, py, ts, ts);
                g.setColor(new Color(255, 255, 255, 100));
                g.drawLine(px + 2, py + 2, px + ts/2, py + ts/2);
                g.drawLine(px + ts - 4, py + 4, px + ts/2 + 2, py + ts/2 + 2);
                break;
            case BASE:
                if (!baseDestroyed) {
                    // 鹰/旗标志
                    g.setColor(Config.C_BASE);
                    g.fillRect(px + 2, py + 2, ts - 4, ts - 4);
                    g.setColor(Color.BLACK);
                    g.setFont(new Font("Dialog", Font.BOLD, ts - 6));
                    g.drawString("☆", px + 3, py + ts - 4);
                }
                break;
            case OBSTACLE:
                g.setColor(Config.C_OBSTACLE);
                g.fillRect(px, py, ts, ts);
                g.setColor(Config.C_OBSTACLE.darker());
                g.fillRect(px + 2, py + 2, ts - 4, ts - 4);
                g.setColor(Config.C_OBSTACLE.brighter());
                g.fillRect(px + 4, py + 4, ts - 10, ts - 10);
                break;
        }
    }

    /** 绘制基地护盾 */
    public void drawBaseShield(Graphics2D g) {
        if (!baseShielded) return;
        int ts = Config.TILE_SIZE;
        int sx = (baseX - 1) * ts;
        int sy = (baseY - 1) * ts;
        int sw = 4 * ts;
        int sh = 4 * ts;
        int alpha = 100 + (int)(60 * Math.sin(System.currentTimeMillis() / 150.0));
        g.setColor(new Color(100, 200, 255, alpha));
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(sx, sy, sw, sh, 10, 10);
    }

    // ============ 保存/加载 ============

    public void saveToFile(String path) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            pw.println(Config.GRID_SIZE);
            for (int y = 0; y < Config.GRID_SIZE; y++) {
                StringBuilder sb = new StringBuilder();
                for (int x = 0; x < Config.GRID_SIZE; x++) {
                    sb.append(grid[y][x].ordinal());
                    if (x < Config.GRID_SIZE - 1) sb.append(',');
                }
                pw.println(sb.toString());
            }
        }
    }

    public void loadFromFile(String path) throws IOException {
        // 先重置所有状态
        baseDestroyed = false;
        baseShielded = false;
        baseShieldTimer = 0;
        baseX = 12; baseY = 24;
        for (Config.Terrain[] row : grid) Arrays.fill(row, Config.Terrain.EMPTY);

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            int size = Integer.parseInt(br.readLine().trim());
            for (int y = 0; y < Math.min(size, Config.GRID_SIZE); y++) {
                String line = br.readLine();
                if (line == null) break;
                String[] parts = line.trim().split(",");
                for (int x = 0; x < Math.min(parts.length, Config.GRID_SIZE); x++) {
                    int ord = Integer.parseInt(parts[x].trim());
                    Config.Terrain[] values = Config.Terrain.values();
                    grid[y][x] = (ord >= 0 && ord < values.length) ? values[ord] : Config.Terrain.EMPTY;
                }
            }
        }
        // 找到基地位置（扫描整个地图）
        boolean foundBase = false;
        for (int y = Config.GRID_SIZE - 1; y >= 0; y--) {
            for (int x = 0; x < Config.GRID_SIZE; x++) {
                if (grid[y][x] == Config.Terrain.BASE) {
                    baseX = x;
                    baseY = y;
                    foundBase = true;
                }
            }
            if (foundBase) break; // 取最下面一行找到的第一个
        }
        if (!foundBase) {
            // 没有基地，在底部中央放一个
            baseX = 12; baseY = 24;
            grid[baseY][baseX] = Config.Terrain.BASE;
            grid[baseY][baseX+1] = Config.Terrain.BASE;
            if (baseY+1 < Config.GRID_SIZE) {
                grid[baseY+1][baseX] = Config.Terrain.BASE;
                grid[baseY+1][baseX+1] = Config.Terrain.BASE;
            }
        }
    }
}
