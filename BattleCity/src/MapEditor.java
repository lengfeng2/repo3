import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;

/**
 * 地图编辑器
 */
public class MapEditor {
    private Config.Terrain[][] grid;
    private boolean active = false;
    private int cursorX = 0, cursorY = 0;
    private int selectedTerrain = 1; // 当前选择的地形索引
    private boolean mouseDown = false;
    private String statusMsg = "编辑器就绪 - 点击放置地形";
    private String savePath = "custom_map.dat";

    // 可编辑的地形（不含基地、空）
    private static final Config.Terrain[] EDITABLE = {
        Config.Terrain.EMPTY, Config.Terrain.BRICK, Config.Terrain.STEEL,
        Config.Terrain.GRASS, Config.Terrain.WATER, Config.Terrain.ICE,
        Config.Terrain.OBSTACLE, Config.Terrain.BASE
    };

    public MapEditor() {
        grid = new Config.Terrain[Config.GRID_SIZE][Config.GRID_SIZE];
        clear();
    }

    public void activate() {
        active = true;
        clear();
    }

    public void deactivate() {
        active = false;
    }

    public boolean isActive() { return active; }

    private void clear() {
        for (Config.Terrain[] row : grid) Arrays.fill(row, Config.Terrain.EMPTY);
        // 预设基地
        grid[24][12] = Config.Terrain.BASE;
        grid[24][13] = Config.Terrain.BASE;
        grid[25][12] = Config.Terrain.BASE;
        grid[25][13] = Config.Terrain.BASE;
    }

    public void handleMousePressed(int mx, int my) {
        if (!active) return;
        mouseDown = true;
        paintAt(mx, my);
    }

    public void handleMouseReleased() { mouseDown = false; }

    public void handleMouseMoved(int mx, int my) {
        if (!active) return;
        cursorX = mx / Config.TILE_SIZE;
        cursorY = my / Config.TILE_SIZE;
        if (cursorX >= Config.GRID_SIZE) cursorX = Config.GRID_SIZE - 1;
        if (cursorY >= Config.GRID_SIZE) cursorY = Config.GRID_SIZE - 1;
        if (mouseDown) paintAt(mx, my);
    }

    private void paintAt(int mx, int my) {
        int gx = mx / Config.TILE_SIZE;
        int gy = my / Config.TILE_SIZE;
        if (gx >= 0 && gx < Config.GRID_SIZE && gy >= 0 && gy < Config.GRID_SIZE) {
            grid[gy][gx] = EDITABLE[selectedTerrain];
        }
    }

    public void handleKeyPress(int key) {
        if (!active) return;
        // 数字键1-8选择地形
        if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_8) {
            selectedTerrain = key - KeyEvent.VK_1;
            if (selectedTerrain < EDITABLE.length) {
                statusMsg = "选择: " + EDITABLE[selectedTerrain].name;
            }
        }
        // Ctrl+S 保存
        if (key == KeyEvent.VK_S) {
            try {
                saveToFile(savePath);
                statusMsg = "地图已保存: " + savePath;
            } catch (IOException e) {
                statusMsg = "保存失败: " + e.getMessage();
            }
        }
        // Ctrl+L 加载
        if (key == KeyEvent.VK_L) {
            try {
                loadFromFile(savePath);
                statusMsg = "地图已加载: " + savePath;
            } catch (IOException e) {
                statusMsg = "加载失败: " + e.getMessage();
            }
        }
        // C 清空
        if (key == KeyEvent.VK_C) {
            clear();
            statusMsg = "地图已清空";
        }
    }

    private void saveToFile(String path) throws IOException {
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

    private void loadFromFile(String path) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            int size = Integer.parseInt(br.readLine().trim());
            for (int y = 0; y < Math.min(size, Config.GRID_SIZE); y++) {
                String[] parts = br.readLine().trim().split(",");
                for (int x = 0; x < Math.min(parts.length, Config.GRID_SIZE); x++) {
                    int ord = Integer.parseInt(parts[x].trim());
                    Config.Terrain[] values = Config.Terrain.values();
                    grid[y][x] = (ord >= 0 && ord < values.length) ? values[ord] : Config.Terrain.EMPTY;
                }
            }
        }
    }

    public void draw(Graphics2D g) {
        if (!active) return;
        int ts = Config.TILE_SIZE;

        // 背景
        g.setColor(new Color(20, 20, 30));
        g.fillRect(0, 0, Config.WIN_W, Config.WIN_H);

        // 标题
        g.setColor(new Color(255, 220, 0));
        g.setFont(new Font("Dialog", Font.BOLD, 18));
        g.drawString("地 图 编 辑 器", 10, 22);

        // 绘制网格
        for (int y = 0; y < Config.GRID_SIZE; y++) {
            for (int x = 0; x < Config.GRID_SIZE; x++) {
                int px = x * ts, py = y * ts;
                Config.Terrain t = grid[y][x];

                // 网格线
                g.setColor(new Color(40, 40, 50));
                g.drawRect(px, py, ts, ts);

                if (t == Config.Terrain.EMPTY) continue;

                switch (t) {
                    case BRICK:
                        g.setColor(Config.C_BRICK);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    case STEEL:
                        g.setColor(Config.C_STEEL);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    case GRASS:
                        g.setColor(Config.C_GRASS);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    case WATER:
                        g.setColor(Config.C_WATER);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    case ICE:
                        g.setColor(Config.C_ICE);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    case BASE:
                        g.setColor(Config.C_BASE);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        g.setColor(Color.BLACK);
                        g.setFont(new Font("Dialog", Font.BOLD, 12));
                        g.drawString("☆", px + 4, py + ts - 4);
                        break;
                    case OBSTACLE:
                        g.setColor(Config.C_OBSTACLE);
                        g.fillRect(px + 1, py + 1, ts - 2, ts - 2);
                        break;
                    default:
                        break;
                }
            }
        }

        // 光标
        g.setColor(new Color(255, 255, 0, 150));
        g.setStroke(new BasicStroke(2));
        g.drawRect(cursorX * ts, cursorY * ts, ts, ts);

        // 右侧工具栏
        int toolX = Config.PLAY_AREA + 10;
        int toolY = 30;
        g.setColor(new Color(60, 60, 80));
        g.fillRect(Config.PLAY_AREA, 0, Config.SIDEBAR_W, Config.WIN_H);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.BOLD, 14));
        g.drawString("地形选择:", toolX, toolY);
        toolY += 25;

        g.setFont(new Font("Dialog", Font.PLAIN, 13));
        for (int i = 0; i < EDITABLE.length; i++) {
            int bx = toolX, by = toolY + i * 32;
            if (i == selectedTerrain) {
                g.setColor(new Color(255, 220, 0));
                g.fillRect(bx - 4, by - 14, 150, 26);
                g.setColor(Color.BLACK);
            } else {
                g.setColor(Color.WHITE);
            }
            // 小色块
            g.setColor(getTerrainColor(EDITABLE[i]));
            g.fillRect(bx, by - 10, 16, 16);
            g.setColor(i == selectedTerrain ? Color.BLACK : Color.WHITE);
            g.drawString((i + 1) + ". " + EDITABLE[i].name, bx + 22, by + 3);
        }

        // 操作说明
        toolY += EDITABLE.length * 32 + 20;
        g.setColor(new Color(180, 180, 180));
        g.setFont(new Font("Dialog", Font.PLAIN, 12));
        String[] help = {
            "1-8: 选择地形",
            "鼠标: 点击/拖拽绘制",
            "S: 保存地图",
            "L: 加载地图",
            "C: 清空地图",
            "ESC: 返回菜单"
        };
        for (String h : help) {
            g.drawString(h, toolX, toolY);
            toolY += 18;
        }

        // 状态栏
        g.setColor(new Color(100, 200, 100));
        g.setFont(new Font("Dialog", Font.PLAIN, 13));
        g.drawString(statusMsg, toolX, Config.WIN_H - 20);
    }

    private Color getTerrainColor(Config.Terrain t) {
        switch (t) {
            case EMPTY: return new Color(40, 40, 40);
            case BRICK: return Config.C_BRICK;
            case STEEL: return Config.C_STEEL;
            case GRASS: return Config.C_GRASS;
            case WATER: return Config.C_WATER;
            case ICE: return Config.C_ICE;
            case BASE: return Config.C_BASE;
            case OBSTACLE: return Config.C_OBSTACLE;
            default: return Color.WHITE;
        }
    }
}
