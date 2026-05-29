import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferStrategy;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 游戏主面板 - 核心游戏循环与逻辑
 */
public class GamePanel extends Canvas implements Runnable {
    private Config.GameState state = Config.GameState.MENU;
    private GameMap gameMap;
    private Tank player;
    private List<Tank> enemies = new CopyOnWriteArrayList<>();
    private List<Tank> allies = new CopyOnWriteArrayList<>();
    private List<Bullet> bullets = new CopyOnWriteArrayList<>();
    private List<PowerUp> powerUps = new CopyOnWriteArrayList<>();
    private List<Explosion> explosions = new CopyOnWriteArrayList<>();
    private List<int[]> spawnPoints = new ArrayList<>(); // 敌人出生点

    private Set<Integer> keys = new HashSet<>();
    private Thread gameThread;
    private boolean running = false;
    private BufferStrategy bs;
    private Runnable fullscreenCallback;

    // 游戏状态
    private int score = 0;
    private int level = 1;
    private int lives = 999; // 无敌版无限生命
    private int enemiesRemaining = 0;
    private int enemiesSpawned = 0;
    private int spawnTimer = 0;
    private int freezeTimer = 0; // 冰冻敌人计时
    private int frameCount = 0;
    private String message = "";
    private int messageTimer = 0;
    private boolean godMode = true; // 无敌模式
    private boolean customMapMode = false; // 是否使用自定义地图
    private int screenFlashTimer = 0; // 屏幕闪光效果
    private Color screenFlashColor = null;

    // 暂停菜单
    private int pauseMenuIdx = 0;
    private String[] pauseMenuItems = {"继续游戏", "重新开始", "返回主菜单"};

    // 设置
    private Config.Difficulty difficulty = Config.Difficulty.NORMAL;
    private int currentLevel = 1;

    // 菜单
    private int menuSelection = 0;
    private String[] menuItems = {"开始游戏", "继续游戏", "重新开始", "关卡选择", "自定义地图", "地图编辑", "设置", "退出"};

    // 关卡选择
    private int levelSelectIdx = 0;

    // 设置面板
    private int settingsIdx = 0;

    // 地图编辑器
    private MapEditor mapEditor;

    public void setFullscreenToggle(Runnable callback) {
        this.fullscreenCallback = callback;
    }

    public GamePanel() {
        setPreferredSize(new Dimension(Config.WIN_W, Config.WIN_H));
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                int key = e.getKeyCode();
                // 全屏切换：F11 或 Alt+F（全局响应，不存入 keys）
                if (key == KeyEvent.VK_F11 || (key == KeyEvent.VK_F && e.isAltDown())) {
                    if (fullscreenCallback != null) fullscreenCallback.run();
                    return;
                }
                keys.add(key);
                handleKeyPress(key);
            }
            public void keyReleased(KeyEvent e) { keys.remove(e.getKeyCode()); }
        });
        setFocusable(true);
        gameMap = new GameMap();
        mapEditor = new MapEditor();

        // 鼠标事件(地图编辑器)
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { mapEditor.handleMousePressed(e.getX(), e.getY()); }
            public void mouseReleased(MouseEvent e) { mapEditor.handleMouseReleased(); }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) { mapEditor.handleMouseMoved(e.getX(), e.getY()); }
            public void mouseDragged(MouseEvent e) { mapEditor.handleMouseMoved(e.getX(), e.getY()); }
        });
    }

    public void start() {
        if (running) return;
        running = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    public void stop() {
        running = false;
        if (gameThread != null) {
            try { gameThread.join(); } catch (InterruptedException e) {}
        }
    }

    @Override
    public void run() {
        long lastTime = System.nanoTime();
        double nsPerFrame = 1000000000.0 / 60.0;
        double delta = 0;

        while (running) {
            long now = System.nanoTime();
            delta += (now - lastTime) / nsPerFrame;
            lastTime = now;

            while (delta >= 1) {
                update();
                delta--;
            }
            render();
        }
    }

    // ============ 输入处理 ============

    private void handleKeyPress(int key) {
        switch (state) {
            case MENU: handleMenuInput(key); break;
            case PLAYING: handleGameInput(key); break;
            case PAUSED: handlePauseInput(key); break;
            case GAME_OVER:
                if (key == KeyEvent.VK_R) {
                    startLevel(level);
                } else if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_ESCAPE) {
                    state = Config.GameState.MENU;
                }
                break;
            case LEVEL_COMPLETE:
                if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
                    level++;
                    startLevel(level);
                } else if (key == KeyEvent.VK_ESCAPE) {
                    state = Config.GameState.MENU;
                }
                break;
            case LEVEL_SELECT: handleLevelSelectInput(key); break;
            case SETTINGS: handleSettingsInput(key); break;
            case MAP_EDITOR:
                if (key == KeyEvent.VK_ESCAPE) { mapEditor.deactivate(); state = Config.GameState.MENU; }
                else mapEditor.handleKeyPress(key);
                break;
        }
    }

    private void handleMenuInput(int key) {
        if (key == KeyEvent.VK_W || key == KeyEvent.VK_UP) {
            menuSelection = (menuSelection - 1 + menuItems.length) % menuItems.length;
        } else if (key == KeyEvent.VK_S || key == KeyEvent.VK_DOWN) {
            menuSelection = (menuSelection + 1) % menuItems.length;
        } else if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
            switch (menuSelection) {
                case 0: // 开始游戏
                    customMapMode = false;
                    startLevel(level);
                    break;
                case 1: // 继续游戏（仅在已游玩时可点击进入）
                    if (player != null && player.alive) {
                        state = Config.GameState.PLAYING;
                    }
                    break;
                case 2: // 重新开始
                    customMapMode = false;
                    startLevel(level);
                    break;
                case 3: // 关卡选择
                    levelSelectIdx = 0;
                    state = Config.GameState.LEVEL_SELECT;
                    break;
                case 4: // 自定义地图
                    startCustomMap();
                    break;
                case 5: // 地图编辑
                    mapEditor.activate();
                    state = Config.GameState.MAP_EDITOR;
                    break;
                case 6: // 设置
                    settingsIdx = 0;
                    state = Config.GameState.SETTINGS;
                    break;
                case 7: // 退出
                    System.exit(0);
                    break;
            }
        }
    }

    private void handleGameInput(int key) {
        if (key == Config.KEY_PAUSE || key == KeyEvent.VK_ESCAPE) {
            state = Config.GameState.PAUSED;
            pauseMenuIdx = 0;
        }
    }

    private void handlePauseInput(int key) {
        if (key == Config.KEY_PAUSE) {
            // P键直接继续
            state = Config.GameState.PLAYING;
        } else if (key == KeyEvent.VK_W || key == KeyEvent.VK_UP) {
            pauseMenuIdx = (pauseMenuIdx - 1 + pauseMenuItems.length) % pauseMenuItems.length;
        } else if (key == KeyEvent.VK_S || key == KeyEvent.VK_DOWN) {
            pauseMenuIdx = (pauseMenuIdx + 1) % pauseMenuItems.length;
        } else if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
            switch (pauseMenuIdx) {
                case 0: // 继续游戏
                    state = Config.GameState.PLAYING;
                    break;
                case 1: // 重新开始
                    startLevel(level);
                    break;
                case 2: // 返回主菜单
                    state = Config.GameState.MENU;
                    break;
            }
        } else if (key == KeyEvent.VK_ESCAPE) {
            state = Config.GameState.PLAYING;
        }
    }

    private void handleLevelSelectInput(int key) {
        if (key == KeyEvent.VK_W || key == KeyEvent.VK_UP) {
            levelSelectIdx = Math.max(0, levelSelectIdx - 5);
        } else if (key == KeyEvent.VK_S || key == KeyEvent.VK_DOWN) {
            levelSelectIdx = Math.min(34, levelSelectIdx + 5);
        } else if (key == KeyEvent.VK_A || key == KeyEvent.VK_LEFT) {
            levelSelectIdx = Math.max(0, levelSelectIdx - 1);
        } else if (key == KeyEvent.VK_D || key == KeyEvent.VK_RIGHT) {
            levelSelectIdx = Math.min(34, levelSelectIdx + 1);
        } else if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
            level = levelSelectIdx + 1;
            customMapMode = false;
            startLevel(level);
        } else if (key == KeyEvent.VK_ESCAPE) {
            state = Config.GameState.MENU;
        }
    }

    private void handleSettingsInput(int key) {
        if (key == KeyEvent.VK_W || key == KeyEvent.VK_UP) {
            settingsIdx = (settingsIdx - 1 + 3) % 3;
        } else if (key == KeyEvent.VK_S || key == KeyEvent.VK_DOWN) {
            settingsIdx = (settingsIdx + 1) % 3;
        } else if (key == KeyEvent.VK_A || key == KeyEvent.VK_D || key == KeyEvent.VK_ENTER) {
            switch (settingsIdx) {
                case 0: // 难度
                    Config.Difficulty[] diffs = Config.Difficulty.values();
                    int di = difficulty.ordinal();
                    di = (key == KeyEvent.VK_A) ? (di - 1 + diffs.length) % diffs.length : (di + 1) % diffs.length;
                    difficulty = diffs[di];
                    break;
                case 1: // 音效
                    SoundManager.setEnabled(!SoundManager.isEnabled());
                    break;
                case 2: // 无敌模式
                    godMode = !godMode;
                    break;
            }
        } else if (key == KeyEvent.VK_ESCAPE) {
            state = Config.GameState.MENU;
        }
    }

    // ============ 游戏逻辑 ============

    private void startLevel(int lvl) {
        state = Config.GameState.PLAYING;
        gameMap = new GameMap();

        if (customMapMode) {
            // 加载自定义地图
            try {
                gameMap.loadFromFile("custom_map.dat");
                showMessage("自定义地图");
            } catch (Exception e) {
                // 加载失败则回退到随机地图
                gameMap.loadLevel(lvl);
                customMapMode = false;
                showMessage("地图加载失败,使用随机地图");
            }
        } else {
            gameMap.loadLevel(lvl);
        }

        enemies.clear();
        allies.clear();
        bullets.clear();
        powerUps.clear();
        explosions.clear();
        enemiesSpawned = 0;
        enemiesRemaining = Config.TOTAL_ENEMIES_PER_LEVEL;
        spawnTimer = 60;
        score = 0;
        lives = 999;
        freezeTimer = 0;
        screenFlashTimer = 0;

        // 创建玩家（自动搜索基地附近无碰撞的安全出生点）
        float[] spawn = findSafeSpawnPos();
        player = new Tank(spawn[0], spawn[1], Config.TankType.PLAYER);
        if (godMode) {
            player.hp = 999;
            player.maxHp = 999;
            player.firePower = 2;
            player.invincible = true;
            player.invincibleTimer = 99999;
        }

        // 敌人出生点（左上、中上、右上）
        spawnPoints.clear();
        spawnPoints.add(new int[]{0, 0});
        spawnPoints.add(new int[]{12, 0});
        spawnPoints.add(new int[]{24, 0});

        if (!customMapMode) {
            showMessage("第 " + lvl + " 关");
        }
        SoundManager.play("levelup");
    }

    /**
     * 从基地位置向外螺旋搜索，找到第一个不与地形/其他坦克碰撞的像素坐标。
     * 返回 float[]{centerX, centerY}。
     */
    private float[] findSafeSpawnPos() {
        int half = Config.HALF_TANK;
        int limit = Config.PLAY_AREA - half;
        int baseCx = gameMap.baseX;
        int baseCy = gameMap.baseY;

        // 从基地附近开始向外螺旋搜索（最大半径覆盖整个地图）
        for (int radius = 2; radius < Config.GRID_SIZE; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    // 只搜外圈
                    if (Math.abs(dx) != radius && Math.abs(dy) != radius) continue;
                    int gx = baseCx + dx;
                    int gy = baseCy + dy;
                    if (gx < 1 || gx >= Config.GRID_SIZE - 1) continue;
                    if (gy < 1 || gy >= Config.GRID_SIZE - 1) continue;

                    float cx = gx * Config.TILE_SIZE + Config.TILE_SIZE / 2f;
                    float cy = gy * Config.TILE_SIZE + Config.TILE_SIZE / 2f;

                    // 边界检查
                    if (cx - half < 0 || cx + half > Config.PLAY_AREA) continue;
                    if (cy - half < 0 || cy + half > Config.PLAY_AREA) continue;

                    // 地形检查
                    if (gameMap.tankCollidesAt(cx, cy)) continue;

                    // 其他坦克检查
                    Rectangle r = new Rectangle((int)cx - half, (int)cy - half,
                            Config.TANK_SIZE, Config.TANK_SIZE);
                    boolean blocked = false;
                    for (Tank t : getAllTanks()) {
                        if (t.alive && r.intersects(t.getBounds())) {
                            blocked = true;
                            break;
                        }
                    }
                    if (!blocked) return new float[]{cx, cy};
                }
            }
        }
        // 彻底找不到就放左上角
        return new float[]{half + 2, half + 2};
    }

    private void startCustomMap() {
        File f = new File("custom_map.dat");
        if (!f.exists()) {
            showMessage("无自定义地图,请先编辑保存");
            // 仍然尝试加载
        }
        customMapMode = true;
        level = 1;
        startLevel(1);
    }

    private void showMessage(String msg) {
        message = msg;
        messageTimer = 120;
    }

    private void update() {
        frameCount++;
        if (messageTimer > 0) messageTimer--;
        if (screenFlashTimer > 0) screenFlashTimer--;

        if (state != Config.GameState.PLAYING) return;

        // 更新玩家
        updatePlayer();
        player.update();

        // 更新敌人
        for (Tank e : enemies) {
            if (freezeTimer <= 0) updateEnemyAI(e);
            e.update();
        }

        // 更新友军
        for (Tank a : allies) {
            updateAllyAI(a);
            a.update();
        }

        // 更新子弹
        for (Bullet b : bullets) b.update();

        // 更新道具
        for (PowerUp p : powerUps) p.update();

        // 更新爆炸
        for (Explosion e : explosions) e.update();

        // 碰撞检测
        checkCollisions();

        // 生成敌人
        spawnEnemies();

        // 冰冻计时
        if (freezeTimer > 0) freezeTimer--;

        // 基地护盾
        gameMap.updateShield();

        // 清理
        bullets.removeIf(b -> !b.active);
        enemies.removeIf(e -> !e.alive);
        allies.removeIf(a -> !a.alive);
        powerUps.removeIf(p -> !p.active);
        explosions.removeIf(Explosion::isDone);

        // 检查游戏结束
        if (gameMap.baseDestroyed) {
            state = Config.GameState.GAME_OVER;
            showMessage("基地被摧毁!");
            SoundManager.play("gameover");
        }
        if (!player.alive && !godMode) {
            lives--;
            if (lives <= 0) {
                state = Config.GameState.GAME_OVER;
                showMessage("游戏结束");
                SoundManager.play("gameover");
            } else {
                respawnPlayer();
            }
        }
        // 无敌版：玩家死亡后立即复活
        if (!player.alive && godMode) {
            respawnPlayer();
        }

        // 检查过关
        if (enemiesRemaining <= 0 && enemies.isEmpty()) {
            state = Config.GameState.LEVEL_COMPLETE;
            showMessage("恭喜过关!");
            SoundManager.play("levelup");
        }
    }

    private void updatePlayer() {
        if (!player.alive || player.frozen) return;

        // 分轴移动 - 先X后Y，每轴单独碰撞检测
        if (keys.contains(Config.KEY_UP)) {
            player.dir = Config.Dir.UP;
            float ny = player.y - player.speed;
            ny = Math.max(Config.HALF_TANK, ny);
            if (!gameMap.tankCollidesAt(player.x, ny)) player.y = ny;
        } else if (keys.contains(Config.KEY_DOWN)) {
            player.dir = Config.Dir.DOWN;
            float ny = player.y + player.speed;
            ny = Math.min(Config.PLAY_AREA - Config.HALF_TANK, ny);
            if (!gameMap.tankCollidesAt(player.x, ny)) player.y = ny;
        } else if (keys.contains(Config.KEY_LEFT)) {
            player.dir = Config.Dir.LEFT;
            float nx = player.x - player.speed;
            nx = Math.max(Config.HALF_TANK, nx);
            if (!gameMap.tankCollidesAt(nx, player.y)) player.x = nx;
        } else if (keys.contains(Config.KEY_RIGHT)) {
            player.dir = Config.Dir.RIGHT;
            float nx = player.x + player.speed;
            nx = Math.min(Config.PLAY_AREA - Config.HALF_TANK, nx);
            if (!gameMap.tankCollidesAt(nx, player.y)) player.x = nx;
        }

        // 坦克间碰撞（玩家 vs 每个其他坦克）
        List<Tank> all = getAllTanks();
        for (Tank other : all) {
            if (other != player) resolveTankVsTank(player, other);
        }

        // 射击
        if (keys.contains(Config.KEY_FIRE)) {
            Bullet b = player.fire();
            if (b != null) bullets.add(b);
        }
    }

    private List<Tank> getAllTanks() {
        List<Tank> all = new ArrayList<>();
        if (player.alive) all.add(player);
        all.addAll(enemies);
        all.addAll(allies);
        return all;
    }

    /**
     * 坦克间碰撞解决：
     * - 计算重叠量，沿最小重叠轴将两辆坦克互相推开
     * - 每辆坦克推后检查：是否在界内 & 是否不与地形碰撞
     * - 若一侧被墙/边界挡住，则全部推给另一侧
     */
    private void resolveTankVsTank(Tank a, Tank b) {
        if (!a.alive || !b.alive) return;

        int half = Config.HALF_TANK;
        int limit = Config.PLAY_AREA - half;

        // 计算两坦克矩形重叠区域
        int ax1 = (int)a.x - half, ay1 = (int)a.y - half;
        int ax2 = (int)a.x + half, ay2 = (int)a.y + half;
        int bx1 = (int)b.x - half, by1 = (int)b.y - half;
        int bx2 = (int)b.x + half, by2 = (int)b.y + half;

        // 没有重叠则跳过
        int overlapX = Math.min(ax2, bx2) - Math.max(ax1, bx1);
        int overlapY = Math.min(ay2, by2) - Math.max(ay1, by1);
        if (overlapX <= 0 || overlapY <= 0) return;

        int halfOX = overlapX / 2 + 1;
        int halfOY = overlapY / 2 + 1;

        float newAx, newAy, newBx, newBy;
        boolean xPushA, xPushB, yPushA, yPushB;

        if (overlapX <= overlapY) {
            // 沿 X 轴分离
            if (a.x <= b.x) {
                newAx = a.x - halfOX; newBx = b.x + halfOX;
            } else {
                newAx = a.x + halfOX; newBx = b.x - halfOX;
            }
            newAy = a.y; newBy = b.y;

            // 边界夹持
            newAx = Math.max(half, Math.min(limit, newAx));
            newBx = Math.max(half, Math.min(limit, newBx));

            // 检查地形：a 能去吗？
            xPushA = !gameMap.tankCollidesAt(newAx, a.y);
            // 检查地形：b 能去吗？
            xPushB = !gameMap.tankCollidesAt(newBx, b.y);

            if (xPushA && xPushB) {
                a.x = newAx; b.x = newBx;
            } else if (xPushA) {
                // b 被墙/边界挡住，全部推给 a
                int full = overlapX + 1;
                float tryA = (a.x <= b.x) ? a.x - full : a.x + full;
                tryA = Math.max(half, Math.min(limit, tryA));
                if (!gameMap.tankCollidesAt(tryA, a.y)) a.x = tryA;
            } else if (xPushB) {
                // a 被墙/边界挡住，全部推给 b
                int full = overlapX + 1;
                float tryB = (a.x <= b.x) ? b.x + full : b.x - full;
                tryB = Math.max(half, Math.min(limit, tryB));
                if (!gameMap.tankCollidesAt(tryB, b.y)) b.x = tryB;
            }
            // 双方都被墙挡住：都不动，自然卡住（符合经典坦克大战行为）
        } else {
            // 沿 Y 轴分离
            if (a.y <= b.y) {
                newAy = a.y - halfOY; newBy = b.y + halfOY;
            } else {
                newAy = a.y + halfOY; newBy = b.y - halfOY;
            }
            newAx = a.x; newBx = b.x;

            newAy = Math.max(half, Math.min(limit, newAy));
            newBy = Math.max(half, Math.min(limit, newBy));

            yPushA = !gameMap.tankCollidesAt(a.x, newAy);
            yPushB = !gameMap.tankCollidesAt(b.x, newBy);

            if (yPushA && yPushB) {
                a.y = newAy; b.y = newBy;
            } else if (yPushA) {
                int full = overlapY + 1;
                float tryA = (a.y <= b.y) ? a.y - full : a.y + full;
                tryA = Math.max(half, Math.min(limit, tryA));
                if (!gameMap.tankCollidesAt(a.x, tryA)) a.y = tryA;
            } else if (yPushB) {
                int full = overlapY + 1;
                float tryB = (a.y <= b.y) ? b.y + full : b.y - full;
                tryB = Math.max(half, Math.min(limit, tryB));
                if (!gameMap.tankCollidesAt(b.x, tryB)) b.y = tryB;
            }
        }
    }

    private void updateEnemyAI(Tank e) {
        if (!e.alive || e.frozen) return;

        e.aiMoveTimer++;
        e.aiDirChangeTimer++;

        // 方向变化
        if (e.aiDirChangeTimer > 60 + (int)(Math.random() * 120)) {
            e.aiDirChangeTimer = 0;
            if (Math.random() < 0.3 && player.alive) {
                e.dir = getDirectionToward(e, player.x, player.y);
            } else if (Math.random() < 0.3) {
                e.dir = getDirectionToward(e,
                        gameMap.baseX * Config.TILE_SIZE, gameMap.baseY * Config.TILE_SIZE);
            } else {
                Config.Dir[] dirs = Config.Dir.values();
                e.dir = dirs[(int)(Math.random() * dirs.length)];
            }
        }

        // 分轴移动
        boolean moved = false;
        if (e.dir == Config.Dir.UP) {
            float ny = Math.max(Config.HALF_TANK, e.y - e.speed);
            if (!gameMap.tankCollidesAt(e.x, ny)) { e.y = ny; moved = true; }
        } else if (e.dir == Config.Dir.DOWN) {
            float ny = Math.min(Config.PLAY_AREA - Config.HALF_TANK, e.y + e.speed);
            if (!gameMap.tankCollidesAt(e.x, ny)) { e.y = ny; moved = true; }
        } else if (e.dir == Config.Dir.LEFT) {
            float nx = Math.max(Config.HALF_TANK, e.x - e.speed);
            if (!gameMap.tankCollidesAt(nx, e.y)) { e.x = nx; moved = true; }
        } else if (e.dir == Config.Dir.RIGHT) {
            float nx = Math.min(Config.PLAY_AREA - Config.HALF_TANK, e.x + e.speed);
            if (!gameMap.tankCollidesAt(nx, e.y)) { e.x = nx; moved = true; }
        }

        // 撞墙换方向
        if (!moved) e.aiDirChangeTimer = 999;

        // 与其他所有坦克的碰撞
        List<Tank> all = getAllTanks();
        for (Tank other : all) {
            if (other != e) resolveTankVsTank(e, other);
        }

        // 随机射击
        if (Math.random() < 0.02 + (difficulty == Config.Difficulty.HARD ? 0.03 : 0)) {
            Bullet b = e.fire();
            if (b != null) bullets.add(b);
        }
    }

    private void updateAllyAI(Tank a) {
        if (!a.alive) return;
        a.aiMoveTimer++;

        Tank nearest = null;
        float minDist = Float.MAX_VALUE;
        for (Tank e : enemies) {
            if (!e.alive) continue;
            float dist = (float)Math.hypot(e.x - a.x, e.y - a.y);
            if (dist < minDist) { minDist = dist; nearest = e; }
        }

        if (nearest != null && minDist < 300) {
            a.dir = getDirectionToward(a, nearest.x, nearest.y);
        } else if (player.alive) {
            a.dir = getDirectionToward(a, player.x, player.y);
        }

        // 分轴移动
        if (a.dir == Config.Dir.UP) {
            float ny = Math.max(Config.HALF_TANK, a.y - a.speed);
            if (!gameMap.tankCollidesAt(a.x, ny)) a.y = ny;
        } else if (a.dir == Config.Dir.DOWN) {
            float ny = Math.min(Config.PLAY_AREA - Config.HALF_TANK, a.y + a.speed);
            if (!gameMap.tankCollidesAt(a.x, ny)) a.y = ny;
        } else if (a.dir == Config.Dir.LEFT) {
            float nx = Math.max(Config.HALF_TANK, a.x - a.speed);
            if (!gameMap.tankCollidesAt(nx, a.y)) a.x = nx;
        } else if (a.dir == Config.Dir.RIGHT) {
            float nx = Math.min(Config.PLAY_AREA - Config.HALF_TANK, a.x + a.speed);
            if (!gameMap.tankCollidesAt(nx, a.y)) a.x = nx;
        }

        // 与其他所有坦克的碰撞
        List<Tank> allAlly = getAllTanks();
        for (Tank other : allAlly) {
            if (other != a) resolveTankVsTank(a, other);
        }

        if (Math.random() < 0.04) {
            Bullet b = a.fire();
            if (b != null) bullets.add(b);
        }
    }

    private Config.Dir getDirectionToward(Tank from, float tx, float ty) {
        float dx = tx - from.x;
        float dy = ty - from.y;
        if (Math.abs(dx) > Math.abs(dy)) {
            return dx > 0 ? Config.Dir.RIGHT : Config.Dir.LEFT;
        } else {
            return dy > 0 ? Config.Dir.DOWN : Config.Dir.UP;
        }
    }

    private void spawnEnemies() {
        if (enemiesRemaining <= 0) return;
        if (enemies.size() >= Config.MAX_ENEMIES_ON_SCREEN) return;

        spawnTimer--;
        if (spawnTimer > 0) return;
        spawnTimer = 120; // 生成间隔

        int spIdx = enemiesSpawned % spawnPoints.size();
        int[] sp = spawnPoints.get(spIdx);
        float sx = sp[0] * Config.TILE_SIZE + Config.TILE_SIZE / 2;
        float sy = sp[1] * Config.TILE_SIZE + Config.TILE_SIZE / 2;

        // 检查出生点是否被地形阻挡
        if (gameMap.tankCollidesAt(sx, sy)) {
            // 尝试其他出生点
            boolean found = false;
            for (int i = 0; i < spawnPoints.size(); i++) {
                if (i == spIdx) continue;
                int[] alt = spawnPoints.get(i);
                float ax = alt[0] * Config.TILE_SIZE + Config.TILE_SIZE / 2;
                float ay = alt[1] * Config.TILE_SIZE + Config.TILE_SIZE / 2;
                if (!gameMap.tankCollidesAt(ax, ay)) {
                    sx = ax; sy = ay;
                    found = true;
                    break;
                }
            }
            if (!found) return; // 全部被挡，本帧不生成
        }

        // 检查出生点是否被其他坦克占据
        Rectangle spawnRect = new Rectangle((int)sx - Config.HALF_TANK, (int)sy - Config.HALF_TANK,
                Config.TANK_SIZE, Config.TANK_SIZE);
        for (Tank t : getAllTanks()) {
            if (t.alive && t.getBounds().intersects(spawnRect)) return;
        }

        // 决定敌人类型
        Config.TankType type;
        int roll = (int)(Math.random() * 10);
        if (enemiesSpawned > 0 && enemiesSpawned % 10 == 0) {
            type = Config.TankType.BOSS;
        } else if (roll < 3) {
            type = Config.TankType.ARMOR;
        } else {
            type = Config.TankType.ENEMY;
        }

        Tank enemy = new Tank(sx, sy, type);
        if (difficulty == Config.Difficulty.HARD) {
            enemy.speed *= 1.3f;
            enemy.fireRate = Math.max(8, enemy.fireRate - 5);
        } else if (difficulty == Config.Difficulty.EASY) {
            enemy.speed *= 0.7f;
        }
        enemies.add(enemy);
        enemiesSpawned++;
        enemiesRemaining--;
    }

    private void respawnPlayer() {
        float[] spawn = findSafeSpawnPos();
        player = new Tank(spawn[0], spawn[1], Config.TankType.PLAYER);
        if (godMode) {
            player.hp = 999; player.maxHp = 999;
            player.firePower = 2;
            player.invincible = true;
            player.invincibleTimer = 99999;
        }
    }

    private void checkCollisions() {
        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            if (!b.active) continue;

            // 子弹 vs 地形
            if (gameMap.bulletHitTerrain(b, explosions)) {
                if (!b.wallBreak) {
                    b.active = false;
                    explosions.add(new Explosion(b.x, b.y, false));
                    continue;
                }
            }

            // 玩家子弹 vs 敌人
            if (b.fromPlayer) {
                for (Tank e : enemies) {
                    if (!e.alive) continue;
                    if (e.getBounds().contains(b.x, b.y)) {
                        e.takeDamage(b.power);
                        b.active = false;
                        if (!e.alive) {
                            explosions.add(new Explosion(e.x, e.y, true));
                            score += (e.type == Config.TankType.BOSS) ? 500 :
                                     (e.type == Config.TankType.ARMOR) ? 200 : 100;
                            // 随机掉落道具(60%几率)
                            if (Math.random() < 0.6) spawnPowerUp(e.x, e.y);
                        } else {
                            explosions.add(new Explosion(b.x, b.y, false));
                        }
                        break;
                    }
                }
            } else {
                // 敌人子弹 vs 玩家
                if (player.alive && player.getBounds().contains(b.x, b.y)) {
                    player.takeDamage(b.power);
                    b.active = false;
                    explosions.add(new Explosion(b.x, b.y, false));
                }
                // 敌人子弹 vs 友军
                for (Tank a : allies) {
                    if (!a.alive) continue;
                    if (a.getBounds().contains(b.x, b.y)) {
                        a.takeDamage(b.power);
                        b.active = false;
                        break;
                    }
                }
            }

            // 子弹 vs 子弹
            for (Bullet other : bullets) {
                if (other == b || !other.active || !b.active) continue;
                if (b.getBounds().intersects(other.getBounds())) {
                    b.active = false;
                    other.active = false;
                }
            }
        }

        // 玩家 vs 道具
        if (player.alive) {
            for (PowerUp p : powerUps) {
                if (!p.active) continue;
                if (player.getBounds().intersects(p.getBounds())) {
                    applyPowerUp(p);
                    p.active = false;
                    SoundManager.play("powerup");
                }
            }
        }
    }

    private void spawnPowerUp(float x, float y) {
        Config.PowerType[] types = Config.PowerType.values();
        Config.PowerType type = types[(int)(Math.random() * types.length)];
        powerUps.add(new PowerUp(x - Config.POWERUP_SIZE/2, y - Config.POWERUP_SIZE/2, type));
    }

    private void applyPowerUp(PowerUp p) {
        showMessage(p.type.name);
        switch (p.type) {
            case STAR:
                player.firePower = Math.min(3, player.firePower + 1);
                player.fireRate = Math.max(5, player.fireRate - 3);
                screenFlash(Color.YELLOW, 10);
                break;
            case SHIELD:
                player.shieldTimer = Config.SHIELD_FRAMES;
                screenFlash(new Color(0, 200, 255), 10);
                break;
            case FREEZE:
                freezeTimer = Config.FREEZE_FRAMES;
                for (Tank e : enemies) {
                    e.frozen = true;
                    e.frozenTimer = Config.FREEZE_FRAMES;
                }
                screenFlash(new Color(150, 220, 255), 20);
                break;
            case BOMB:
                for (Tank e : enemies) {
                    explosions.add(new Explosion(e.x, e.y, true));
                    score += 100;
                    e.alive = false;
                }
                screenFlash(new Color(255, 100, 0), 25);
                SoundManager.play("explode");
                break;
            case LIFE:
                lives += 5;
                screenFlash(new Color(255, 100, 100), 10);
                break;
            case BASE_SHIELD:
                gameMap.baseShielded = true;
                gameMap.baseShieldTimer = 600;
                screenFlash(new Color(255, 200, 100), 15);
                break;
            case SPEED:
                player.speedBoostTimer = Config.POWERUP_FRAMES;
                player.baseSpeed = Config.PLAYER_SPEED;
                screenFlash(new Color(0, 255, 100), 10);
                break;
            case HEAL:
                player.hp = Math.min(player.maxHp, player.hp + 3);
                screenFlash(new Color(100, 255, 100), 10);
                break;
            case WALL_BREAK:
                player.wallBreak = true;
                screenFlash(new Color(255, 150, 0), 15);
                break;
            case INVINCIBLE:
                player.invincible = true;
                player.invincibleTimer = Config.POWERUP_FRAMES;
                screenFlash(new Color(255, 0, 255), 15);
                break;
        }
    }

    private void screenFlash(Color color, int frames) {
        screenFlashColor = color;
        screenFlashTimer = frames;
    }

    // ============ 渲染 ============

    private void render() {
        try {
            if (getBufferStrategy() == null) {
                createBufferStrategy(2);
            }
            bs = getBufferStrategy();
            Graphics2D g = (Graphics2D) bs.getDrawGraphics();

            // 清屏
            g.setColor(Config.C_BG);
            g.fillRect(0, 0, getWidth(), getHeight());

            switch (state) {
                case MENU: drawMenu(g); break;
                case PLAYING:
                case PAUSED:
                    drawGame(g);
                    if (state == Config.GameState.PAUSED) drawPauseOverlay(g);
                    break;
                case GAME_OVER:
                    drawGame(g);
                    drawGameOverOverlay(g);
                    break;
                case LEVEL_COMPLETE:
                    drawGame(g);
                    drawLevelCompleteOverlay(g);
                    break;
                case LEVEL_SELECT: drawLevelSelect(g); break;
                case SETTINGS: drawSettings(g); break;
                case MAP_EDITOR: mapEditor.draw(g); break;
            }

            g.dispose();
            bs.show();
        } catch (Exception e) { /* 渲染错误静默处理 */ }
    }

    private void drawMenu(Graphics2D g) {
        // 背景
        g.setColor(new Color(10, 10, 30));
        g.fillRect(0, 0, Config.WIN_W, Config.WIN_H);

        // 标题
        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 44));
        drawCentered(g, "坦 克 大 战", 100);

        g.setColor(new Color(255, 100, 100));
        g.setFont(new Font("Dialog", Font.BOLD, 22));
        drawCentered(g, "★ 无 敌 版 ★", 135);

        // 菜单项
        g.setFont(new Font("Dialog", Font.BOLD, 20));
        int startY = 190;
        int lineH = 38;
        for (int i = 0; i < menuItems.length; i++) {
            int y = startY + i * lineH;
            boolean disabled = (i == 1 && (player == null || !player.alive)); // 继续游戏：无存档时灰显
            if (i == menuSelection && !disabled) {
                g.setColor(new Color(255, 255, 0));
                g.drawString("> " + menuItems[i] + " <", Config.WIN_W / 2 - 90, y);
            } else {
                g.setColor(disabled ? new Color(80, 80, 80) : new Color(200, 200, 200));
                g.drawString("  " + menuItems[i], Config.WIN_W / 2 - 90, y);
            }
        }

        // 底部操作提示
        g.setColor(new Color(120, 120, 120));
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        drawCentered(g, "W/S 选择  Enter 确认  F11 全屏", Config.WIN_H - 30);
    }

    private void drawGame(Graphics2D g) {
        // 游戏区域背景
        g.setColor(new Color(20, 20, 20));
        g.fillRect(0, 0, Config.PLAY_AREA, Config.PLAY_AREA);

        // 绘制地图（底层：冰面、空地）
        gameMap.draw(g);

        // 绘制道具（在坦克下面，但加大尺寸和脉冲动画以便可见）
        for (PowerUp p : powerUps) if (p.active) p.draw(g);

        // 绘制坦克
        for (Tank a : allies) a.draw(g);
        for (Tank e : enemies) e.draw(g);
        if (player.alive) player.draw(g);

        // 绘制子弹
        for (Bullet b : bullets) if (b.active) b.draw(g);

        // 绘制草地（覆盖在坦克上方）
        drawGrassOverlay(g);

        // 绘制爆炸
        for (Explosion e : explosions) e.draw(g);

        // 基地护盾
        gameMap.drawBaseShield(g);

        // 屏幕闪光效果(道具拾取时)
        if (screenFlashTimer > 0 && screenFlashColor != null) {
            int alpha = (int)(120 * ((float)screenFlashTimer / 25));
            if (alpha > 200) alpha = 200;
            g.setColor(new Color(screenFlashColor.getRed(), screenFlashColor.getGreen(),
                    screenFlashColor.getBlue(), alpha));
            g.fillRect(0, 0, Config.PLAY_AREA, Config.PLAY_AREA);
        }

        // HUD侧边栏
        drawHUD(g);

        // 消息
        if (messageTimer > 0) {
            int alpha = Math.min(255, messageTimer * 4);
            g.setColor(new Color(0, 0, 0, alpha / 2));
            g.fillRect(Config.PLAY_AREA / 4, Config.PLAY_AREA / 2 - 40, Config.PLAY_AREA / 2, 50);
            g.setColor(new Color(255, 255, 255, alpha));
            g.setFont(new Font("Dialog", Font.BOLD, 28));
            drawCenteredGame(g, message, Config.PLAY_AREA / 2);
        }
    }

    private void drawGrassOverlay(Graphics2D g) {
        int ts = Config.TILE_SIZE;
        for (int y = 0; y < Config.GRID_SIZE; y++) {
            for (int x = 0; x < Config.GRID_SIZE; x++) {
                if (gameMap.grid[y][x] == Config.Terrain.GRASS) {
                    g.setColor(new Color(0, 140, 0, 180));
                    g.fillRect(x * ts, y * ts, ts, ts);
                }
            }
        }
    }

    private void drawHUD(Graphics2D g) {
        int sx = Config.PLAY_AREA + 8;
        int sy = 10;
        int sw = Config.SIDEBAR_W - 16;

        // 背景
        g.setColor(Config.C_HUD_BG);
        g.fillRect(Config.PLAY_AREA, 0, Config.SIDEBAR_W, Config.WIN_H);

        g.setColor(Config.C_HUD_TEXT);
        g.setFont(new Font("Dialog", Font.BOLD, 16));

        // 关卡
        g.drawString("关卡: " + level, sx, sy += 25);

        // 分数
        g.setColor(new Color(255, 255, 100));
        g.drawString("分数: " + score, sx, sy += 25);

        // 生命
        g.setColor(new Color(255, 100, 100));
        g.drawString("生命: " + (godMode ? "∞" : lives), sx, sy += 25);

        // 火力
        g.setColor(new Color(255, 200, 50));
        String fireStr = "";
        for (int i = 0; i < player.firePower; i++) fireStr += "★";
        g.drawString("火力: " + fireStr, sx, sy += 25);

        // 剩余敌人
        g.setColor(new Color(200, 200, 200));
        g.drawString("剩余敌人:", sx, sy += 30);
        int remaining = enemiesRemaining + enemies.size();
        int cols = 5;
        for (int i = 0; i < remaining; i++) {
            int ex = sx + (i % cols) * 28;
            int ey = sy + 5 + (i / cols) * 28;
            g.setColor(Config.C_ENEMY);
            g.fillRect(ex, ey, 20, 20);
            g.setColor(Config.C_ENEMY.darker());
            g.drawRect(ex, ey, 20, 20);
        }
        sy += ((remaining + cols - 1) / cols) * 28 + 15;

        // 状态效果
        g.setFont(new Font("Dialog", Font.PLAIN, 13));
        if (player.shieldTimer > 0) {
            g.setColor(new Color(0, 200, 255));
            g.drawString("🛡 护盾: " + (player.shieldTimer / 60 + 1) + "s", sx, sy += 20);
        }
        if (player.invincible) {
            g.setColor(new Color(255, 0, 255));
            g.drawString("★ 无敌", sx, sy += 20);
        }
        if (player.wallBreak) {
            g.setColor(new Color(255, 150, 0));
            g.drawString("W 穿墙弹", sx, sy += 20);
        }
        if (player.speedBoostTimer > 0) {
            g.setColor(new Color(0, 255, 100));
            g.drawString("» 加速: " + (player.speedBoostTimer / 60 + 1) + "s", sx, sy += 20);
        }
        if (freezeTimer > 0) {
            g.setColor(new Color(150, 220, 255));
            g.drawString("❄ 冰冻: " + (freezeTimer / 60 + 1) + "s", sx, sy += 20);
        }
        if (gameMap.baseShielded) {
            g.setColor(new Color(255, 200, 100));
            g.drawString("⛊ 基地护盾", sx, sy += 20);
        }
        if (godMode) {
            g.setColor(new Color(255, 100, 255));
            g.drawString("★ 无敌模式", sx, sy += 25);
        }

        // 操作提示
        g.setColor(new Color(100, 100, 100));
        g.setFont(new Font("Dialog", Font.PLAIN, 11));
        int bottom = Config.WIN_H - 80;
        g.drawString("WSAD 移动", sx, bottom);
        g.drawString("空格 射击", sx, bottom + 15);
        g.drawString("P 暂停", sx, bottom + 30);
        g.drawString("ESC 菜单", sx, bottom + 45);
    }

    private void drawPauseOverlay(Graphics2D g) {
        // 半透明遮罩
        g.setColor(new Color(0, 0, 0, 160));
        g.fillRect(0, 0, Config.PLAY_AREA, Config.PLAY_AREA);

        // 标题
        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 40));
        drawCenteredGame(g, "- 暂 停 -", Config.PLAY_AREA / 2 - 80);

        // 菜单选项
        g.setFont(new Font("Dialog", Font.BOLD, 22));
        int startY = Config.PLAY_AREA / 2 - 10;
        for (int i = 0; i < pauseMenuItems.length; i++) {
            int y = startY + i * 42;
            if (i == pauseMenuIdx) {
                g.setColor(new Color(255, 255, 0));
                g.drawString("> " + pauseMenuItems[i] + " <", Config.PLAY_AREA / 2 - 80, y);
            } else {
                g.setColor(new Color(200, 200, 200));
                g.drawString("  " + pauseMenuItems[i], Config.PLAY_AREA / 2 - 80, y);
            }
        }

        // 提示
        g.setColor(new Color(130, 130, 130));
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        drawCenteredGame(g, "W/S 选择  Enter 确认  P 直接继续", Config.PLAY_AREA - 30);
    }

    private void drawGameOverOverlay(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 180));
        g.fillRect(0, 0, Config.PLAY_AREA, Config.PLAY_AREA);
        g.setColor(new Color(255, 50, 50));
        g.setFont(new Font("Dialog", Font.BOLD, 42));
        drawCenteredGame(g, "游 戏 结 束", Config.PLAY_AREA / 2 - 50);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.PLAIN, 22));
        drawCenteredGame(g, "得分: " + score, Config.PLAY_AREA / 2);
        g.setColor(new Color(200, 200, 200));
        g.setFont(new Font("Dialog", Font.PLAIN, 18));
        drawCenteredGame(g, "R 重新开始  Enter 返回菜单", Config.PLAY_AREA / 2 + 40);
    }

    private void drawLevelCompleteOverlay(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(0, 0, Config.PLAY_AREA, Config.PLAY_AREA);
        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 40));
        drawCenteredGame(g, "恭 喜 过 关 !", Config.PLAY_AREA / 2 - 50);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.PLAIN, 22));
        drawCenteredGame(g, "得分: " + score, Config.PLAY_AREA / 2);
        g.setColor(new Color(200, 200, 200));
        g.setFont(new Font("Dialog", Font.PLAIN, 18));
        drawCenteredGame(g, "Enter 下一关  ESC 返回菜单", Config.PLAY_AREA / 2 + 40);
    }

    private void drawLevelSelect(Graphics2D g) {
        g.setColor(new Color(10, 10, 30));
        g.fillRect(0, 0, Config.WIN_W, Config.WIN_H);

        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 30));
        drawCentered(g, "关 卡 选 择", 50);

        // 网格: 7列 × 5行 = 35关
        g.setFont(new Font("Dialog", Font.BOLD, 17));
        int cols = 7, cellW = 85, cellH = 55;
        int startX = (Config.WIN_W - cols * cellW) / 2;
        int startY = 90;

        for (int i = 0; i < 35; i++) {
            int col = i % cols, row = i / cols;
            int x = startX + col * cellW;
            int y = startY + row * cellH;

            if (i == levelSelectIdx) {
                // 选中项：黄色高亮框
                g.setColor(new Color(255, 220, 0));
                g.fillRoundRect(x + 2, y + 2, cellW - 14, cellH - 14, 8, 8);
                g.setColor(Color.BLACK);
            } else {
                g.setColor(new Color(50, 50, 70));
                g.fillRoundRect(x + 4, y + 4, cellW - 18, cellH - 18, 8, 8);
                g.setColor(new Color(220, 220, 220));
            }
            // 关卡文字
            String label = "第 " + (i + 1) + " 关";
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(label);
            g.drawString(label, x + (cellW - 10 - tw) / 2, y + cellH / 2 + 4);
        }

        // 操作说明
        g.setColor(new Color(150, 150, 150));
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        drawCentered(g, "A/D 左右(+1)  W/S 上下(+5)  Enter 确认  ESC 返回", Config.WIN_H - 30);
    }

    private void drawSettings(Graphics2D g) {
        g.setColor(new Color(10, 10, 30));
        g.fillRect(0, 0, Config.WIN_W, Config.WIN_H);

        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 32));
        drawCentered(g, "设 置", 80);

        g.setFont(new Font("Dialog", Font.BOLD, 22));
        int y = 200;
        int lineH = 60;

        // 难度
        g.setColor(settingsIdx == 0 ? new Color(255, 255, 0) : Color.WHITE);
        String diffStr = (settingsIdx == 0 ? "► " : "  ") + "难度: " + difficulty.label +
                         (settingsIdx == 0 ? " ◄    ← A/D 切换 →" : "");
        g.drawString(diffStr, 200, y);

        // 音效
        y += lineH;
        g.setColor(settingsIdx == 1 ? new Color(255, 255, 0) : Color.WHITE);
        String sndStr = (settingsIdx == 1 ? "► " : "  ") + "音效: " +
                        (SoundManager.isEnabled() ? "开" : "关") +
                        (settingsIdx == 1 ? " ◄    ← Enter 切换 →" : "");
        g.drawString(sndStr, 200, y);

        // 无敌模式
        y += lineH;
        g.setColor(settingsIdx == 2 ? new Color(255, 255, 0) : Color.WHITE);
        String godStr = (settingsIdx == 2 ? "► " : "  ") + "无敌模式: " +
                        (godMode ? "开" : "关") +
                        (settingsIdx == 2 ? " ◄    ← Enter 切换 →" : "");
        g.drawString(godStr, 200, y);

        g.setColor(new Color(150, 150, 150));
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        drawCentered(g, "W/S 选择  A/D 或 Enter 切换  ESC 返回", Config.WIN_H - 30);
    }

    private void drawCentered(Graphics2D g, String text, int y) {
        FontMetrics fm = g.getFontMetrics();
        int x = (Config.WIN_W - fm.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    private void drawCenteredGame(Graphics2D g, String text, int y) {
        FontMetrics fm = g.getFontMetrics();
        int x = (Config.PLAY_AREA - fm.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    public Config.GameState getState() { return state; }
}
