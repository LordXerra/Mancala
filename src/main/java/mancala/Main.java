package mancala;

import javax.swing.*;
import java.awt.*;

public class Main {

    // =====================================================================
    // Entry point
    // =====================================================================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Mancala");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(false);

            if (ProfileManager.loadName() == null) {
                promptProfile(frame, () -> showIntro(frame));
            } else {
                showIntro(frame);
            }
        });
    }

    // =====================================================================
    // Screens
    // =====================================================================

    /** Replace frame content with the intro panel. */
    static void showIntro(JFrame frame) {
        IntroPanel intro = new IntroPanel(
                (diff, stones) -> launchGame(frame, diff, stones),
                ()             -> promptProfile(frame, null));
        swapContent(frame, intro);
    }

    /**
     * Replace frame content with a new game panel.
     *
     * @param difficulty    0 = Easy, 1 = Medium, 2 = Hard
     * @param startingStones  4, 5, or 6 stones per pit at start
     */
    static void launchGame(JFrame frame, int difficulty, int startingStones) {
        String name = ProfileManager.loadName();
        if (name == null) { promptProfile(frame, null); return; }

        String diffLabel = switch (difficulty) {
            case 0  -> "Easy";
            case 1  -> "Medium";
            default -> "Hard";
        };

        GamePanel game = new GamePanel(name, difficulty, startingStones,
                (p1Score, p2Score, elapsed) ->
                        HighScoreManager.addIfWin(name, p1Score, p2Score, elapsed, diffLabel));
        swapContent(frame, game);
    }

    // =====================================================================
    // Profile prompt
    // =====================================================================

    static void promptProfile(JFrame frame, Runnable onDone) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(new Color(22, 14, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JLabel lbl = new JLabel("Enter your name:");
        lbl.setFont(new Font("Georgia", Font.ITALIC, 14));
        lbl.setForeground(new Color(220, 175, 60));

        JTextField tf = new JTextField(20);
        tf.setFont(new Font("Georgia", Font.PLAIN, 16));
        tf.setBackground(new Color(40, 25, 10));
        tf.setForeground(new Color(240, 225, 195));
        tf.setCaretColor(new Color(240, 225, 195));
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(120, 85, 35)),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));

        String existing = ProfileManager.loadName();
        if (existing != null) tf.setText(existing);

        panel.add(lbl, BorderLayout.NORTH);
        panel.add(tf,  BorderLayout.CENTER);

        UIManager.put("OptionPane.background",        new Color(22, 14, 6));
        UIManager.put("Panel.background",             new Color(22, 14, 6));
        UIManager.put("OptionPane.messageForeground", new Color(240, 225, 195));
        UIManager.put("Button.background",            new Color(70, 48, 18));
        UIManager.put("Button.foreground",            new Color(255, 225, 140));
        UIManager.put("Button.font",                  new Font("Georgia", Font.BOLD, 13));

        int result = JOptionPane.showConfirmDialog(
                frame, panel, "Mancala — Profile",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            String name = tf.getText().strip();
            if (!name.isEmpty()) {
                ProfileManager.saveName(name);
                if (onDone != null) {
                    onDone.run();
                } else {
                    Component c = frame.getContentPane().getComponentCount() > 0
                                ? frame.getContentPane().getComponent(0) : null;
                    if (c instanceof IntroPanel ip) ip.refresh();
                    else showIntro(frame);
                }
            }
        } else if (onDone != null && ProfileManager.loadName() != null) {
            showIntro(frame);
        }
    }

    // =====================================================================
    // Helper
    // =====================================================================

    static void swapContent(JFrame frame, JPanel panel) {
        Component old = frame.getContentPane().getComponentCount() > 0
                      ? frame.getContentPane().getComponent(0) : null;
        if (old instanceof IntroPanel ip) ip.stopAnimation();
        if (old instanceof GamePanel  gp) gp.stopAnimation();

        frame.getContentPane().removeAll();
        frame.getContentPane().add(panel);
        frame.pack();
        if (!frame.isVisible()) frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        frame.repaint();
    }
}
