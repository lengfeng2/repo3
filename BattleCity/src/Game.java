import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * 坦克大战无敌版 - 主入口
 * 全屏采用双窗口方案：预建 windowedFrame + fullscreenFrame，
 * 切换时只转移 GamePanel，不销毁/重建任何窗口，Canvas peer 始终存活。
 */
public class Game {
    private static JFrame windowedFrame;
    private static JFrame fullscreenFrame;
    private static GamePanel gamePanel;
    private static boolean isFullscreen = false;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> createAndShowGUI());
    }

    private static void createAndShowGUI() {
        gamePanel = new GamePanel();
        gamePanel.setFullscreenToggle(() -> toggleFullscreen());

        // ===== 窗口化窗口 =====
        windowedFrame = new JFrame("坦克大战 - 无敌版");
        windowedFrame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        windowedFrame.setResizable(false);
        windowedFrame.add(gamePanel);
        windowedFrame.pack();
        windowedFrame.setLocationRelativeTo(null);
        setupFrameListeners(windowedFrame);

        // ===== 全屏窗口 =====
        fullscreenFrame = new JFrame();
        fullscreenFrame.setUndecorated(true);
        fullscreenFrame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        fullscreenFrame.setSize(screen.width, screen.height);
        fullscreenFrame.setLocation(0, 0);
        // 不在此时 add gamePanel，也不 setVisible

        windowedFrame.setVisible(true);
        gamePanel.requestFocusInWindow();
        gamePanel.start();

        System.out.println("=================================");
        System.out.println("  坦克大战 - 无敌版");
        System.out.println("  操作: WASD移动 空格射击 P暂停");
        System.out.println("  F11 切换全屏");
        System.out.println("=================================");
    }

    private static void setupFrameListeners(JFrame f) {
        f.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                gamePanel.stop();
                System.exit(0);
            }
        });
        // 窗口获得焦点时自动让 GamePanel 获取键盘焦点
        f.addWindowFocusListener(new WindowFocusListener() {
            public void windowGainedFocus(WindowEvent e) {
                SwingUtilities.invokeLater(() -> gamePanel.requestFocusInWindow());
            }
            public void windowLostFocus(WindowEvent e) {}
        });
    }

    private static void toggleFullscreen() {
        if (!isFullscreen) {
            // 进入全屏：从窗口化窗口移到全屏窗口
            windowedFrame.remove(gamePanel);
            fullscreenFrame.add(gamePanel);
            windowedFrame.setVisible(false);
            fullscreenFrame.setVisible(true);
        } else {
            // 退出全屏：从全屏窗口移回窗口化窗口
            fullscreenFrame.remove(gamePanel);
            windowedFrame.add(gamePanel);
            fullscreenFrame.setVisible(false);
            windowedFrame.setVisible(true);
        }
        isFullscreen = !isFullscreen;
        // 重新请求键盘焦点
        SwingUtilities.invokeLater(() -> gamePanel.requestFocusInWindow());
    }
}
