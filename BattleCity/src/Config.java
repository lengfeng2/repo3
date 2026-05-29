import java.awt.Color;

/**
 * 坦克大战无敌版 - 全局配置与常量
 */
public class Config {
    public static final int GRID_SIZE = 26;
    public static final int TILE_SIZE = 24;
    public static final int PLAY_AREA = GRID_SIZE * TILE_SIZE; // 624
    public static final int SIDEBAR_W = 176;
    public static final int WIN_W = PLAY_AREA + SIDEBAR_W; // 800
    public static final int WIN_H = PLAY_AREA; // 624
    public static final int TANK_SIZE = 32;
    public static final int HALF_TANK = TANK_SIZE / 2;
    public static final float PLAYER_SPEED = 2.5f;
    public static final float ENEMY_SPEED = 1.5f;
    public static final float BOSS_SPEED = 1.0f;
    public static final float BULLET_SPEED = 5.0f;
    public static final int MAX_ENEMIES_ON_SCREEN = 4;
    public static final int TOTAL_ENEMIES_PER_LEVEL = 20;
    public static final int POWERUP_FRAMES = 300;
    public static final int FREEZE_FRAMES = 300;
    public static final int SHIELD_FRAMES = 180;
    public static final int SPAWN_SHIELD_FRAMES = 180;
    public static final int BULLET_SIZE = 6;
    public static final int POWERUP_SIZE = 28;

    public static final Color C_BG = Color.BLACK;
    public static final Color C_PLAYER = new Color(255, 220, 0);
    public static final Color C_ALLY = new Color(80, 180, 255);
    public static final Color C_ENEMY = new Color(180, 180, 180);
    public static final Color C_ARMOR = new Color(80, 200, 80);
    public static final Color C_BOSS = new Color(220, 50, 50);
    public static final Color C_BRICK = new Color(178, 89, 0);
    public static final Color C_STEEL = new Color(170, 170, 170);
    public static final Color C_GRASS = new Color(0, 140, 0);
    public static final Color C_WATER = new Color(30, 90, 200);
    public static final Color C_ICE = new Color(200, 225, 255);
    public static final Color C_BASE = new Color(255, 200, 0);
    public static final Color C_OBSTACLE = new Color(110, 110, 110);
    public static final Color C_HUD_BG = new Color(40, 40, 40);
    public static final Color C_HUD_TEXT = Color.WHITE;

    public enum GameState { MENU, PLAYING, PAUSED, GAME_OVER, LEVEL_COMPLETE, SETTINGS, LEVEL_SELECT, MAP_EDITOR }

    public enum Terrain {
        EMPTY("空", false, false), BRICK("砖墙", true, true), STEEL("钢墙", true, true),
        GRASS("草地", false, false), WATER("河流", true, false), ICE("冰面", false, false),
        BASE("基地", true, true), OBSTACLE("障碍", true, true);
        public final String name; public final boolean solid; public final boolean destroyable;
        Terrain(String n, boolean s, boolean d) { name = n; solid = s; destroyable = d; }
    }

    public enum TankType { PLAYER, ALLY, ENEMY, ARMOR, BOSS }
    public enum Dir { UP(0,-1), DOWN(0,1), LEFT(-1,0), RIGHT(1,0);
        public final int dx, dy; Dir(int dx,int dy){this.dx=dx;this.dy=dy;} }

    public enum PowerType {
        STAR("火力强化","★",new Color(255,255,0)),
        SHIELD("护盾","S",new Color(0,200,255)),
        FREEZE("冰冻敌人","❄",new Color(150,220,255)),
        BOMB("全屏清怪","✹",new Color(255,50,50)),
        LIFE("额外生命","♥",new Color(255,100,100)),
        BASE_SHIELD("基地护盾","⛊",new Color(255,200,100)),
        SPEED("加速","»",new Color(0,255,100)),
        HEAL("回血","+",new Color(100,255,100)),
        WALL_BREAK("穿墙弹","W",new Color(255,150,0)),
        INVINCIBLE("无敌","★",new Color(255,0,255));
        public final String name, symbol; public final Color color;
        PowerType(String n,String s,Color c){name=n;symbol=s;color=c;}
    }

    public enum Difficulty { EASY("简单"), NORMAL("普通"), HARD("困难");
        public final String label; Difficulty(String l){label=l;} }

    public static final int KEY_UP = java.awt.event.KeyEvent.VK_W;
    public static final int KEY_DOWN = java.awt.event.KeyEvent.VK_S;
    public static final int KEY_LEFT = java.awt.event.KeyEvent.VK_A;
    public static final int KEY_RIGHT = java.awt.event.KeyEvent.VK_D;
    public static final int KEY_FIRE = java.awt.event.KeyEvent.VK_SPACE;
    public static final int KEY_PAUSE = java.awt.event.KeyEvent.VK_P;
}
