package mancala;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.net.URI;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Introductory title screen — 1 400 × 792 px.
 *
 * Layout (top-to-bottom):
 *   Stone-border title box  y =  14 – 214
 *   High-score table        y = 228 – 476
 *   Profile badge           y = 494 – 552
 *   Difficulty selector     y = 574 – 622
 *   Starting stones         y = 640 – 688
 *   Action buttons          y = 700 – 746
 */
public class IntroPanel extends JPanel {

    // ── Dimensions ───────────────────────────────────────────────────────
    static final int W = 1400;
    static final int H = 792;

    private static final String VERSION = "v1.0";

    // ── Palette ───────────────────────────────────────────────────────────
    private static final Color BG_TOP     = new Color(18,  9,  2);
    private static final Color BG_BOT     = new Color(35, 18,  5);
    private static final Color GOLD       = new Color(220, 175,  60);
    private static final Color GOLD_DIM   = new Color(160, 120,  40);
    private static final Color CREAM      = new Color(240, 225, 195);
    private static final Color TABLE_BG   = new Color(28, 15,  4, 210);
    private static final Color TABLE_LINE = new Color(120, 85, 35);
    private static final Color GREEN_GEM  = new Color(70, 210, 90);
    private static final Color PURPLE_GEM = new Color(200, 80, 210);

    private static final Color[] DIFF_COL = {
        new Color(60, 200, 80),   // Easy   – green
        new Color(230, 175, 40),  // Medium – amber
        new Color(220, 60, 60)    // Hard   – red
    };
    private static final String[] DIFF_LABELS   = { "Easy", "Medium", "Hard" };
    private static final int[]    STONE_OPTIONS = { 4, 5, 6 };

    // ── Title-box geometry ────────────────────────────────────────────────
    // FRAME_H increased to 200 to accommodate version label and website link
    private static final int FRAME_W    = 620;
    private static final int FRAME_H    = 200;
    private static final int FRAME_X    = (W - FRAME_W) / 2;   // 390
    private static final int FRAME_Y    = 14;
    private static final int STONE_STEP = 40;
    private static final int STONE_R    = 9;

    /**
     * Pre-computed stone positions [x, y] around the frame perimeter.
     */
    private static final int[][] STONE_POS;
    static {
        java.util.ArrayList<int[]> pts = new java.util.ArrayList<>();

        int x0 = FRAME_X + STONE_R + 4;
        int x1 = FRAME_X + FRAME_W - STONE_R - 4;
        int y0 = FRAME_Y + STONE_R + 4;
        int y1 = FRAME_Y + FRAME_H - STONE_R - 4;
        int topW  = x1 - x0;
        int sideH = y1 - y0;

        int Nh = (int) Math.round((double) topW  / STONE_STEP) + 1;
        int Nv = (int) Math.round((double) sideH / STONE_STEP) - 1;

        for (int i = 0; i < Nh; i++) {
            int x = x0 + Math.round(i * (float) topW / (Nh - 1));
            pts.add(new int[]{x, y0});
        }
        for (int i = 1; i <= Nv; i++) {
            int y = y0 + Math.round(i * (float) sideH / (Nv + 1));
            pts.add(new int[]{x1, y});
        }
        for (int i = Nh - 1; i >= 0; i--) {
            int x = x0 + Math.round(i * (float) topW / (Nh - 1));
            pts.add(new int[]{x, y1});
        }
        for (int i = Nv; i >= 1; i--) {
            int y = y0 + Math.round(i * (float) sideH / (Nv + 1));
            pts.add(new int[]{x0, y});
        }

        STONE_POS = pts.toArray(new int[0][]);
    }

    // ── Callbacks ─────────────────────────────────────────────────────────
    private final BiConsumer<Integer, Integer> onStart;
    private final Runnable onCreateProfile;

    // ── Button hit-rects ─────────────────────────────────────────────────
    private Rectangle startBtn, howToBtn, profileBtn;
    private final Rectangle[] diffBtn   = new Rectangle[3];
    private final Rectangle[] stonesBtn = new Rectangle[3];
    private Rectangle websiteLink;

    // ── State ─────────────────────────────────────────────────────────────
    private String profileName;
    private List<HighScoreManager.Entry> scores;
    private int selectedDifficulty;
    private int selectedStonesIdx;

    // ── Scrollable score rows ─────────────────────────────────────────────
    private JScrollPane scoreScroll;
    private JPanel      scoreRowsPanel;

    // ── Hover tracking ────────────────────────────────────────────────────
    private Rectangle hoveredRect   = null;
    private boolean   websiteHovered = false;

    // ── Stone animation ───────────────────────────────────────────────────
    private float stonePulse = 0f;
    private final Timer pulseTimer;

    // =====================================================================

    public IntroPanel(BiConsumer<Integer, Integer> onStart, Runnable onCreateProfile) {
        this.onStart         = onStart;
        this.onCreateProfile = onCreateProfile;
        setPreferredSize(new Dimension(W, H));
        setBackground(BG_TOP);
        setLayout(null);

        // Load saved difficulty and stone settings
        SettingsManager.Settings saved = SettingsManager.load();
        selectedDifficulty = saved.difficulty();
        selectedStonesIdx  = saved.stonesIdx();

        refresh();
        setupScoreTable();

        pulseTimer = new Timer(50, e -> { stonePulse += 0.07f; repaint(); });
        pulseTimer.start();

        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { handleClick(e.getX(), e.getY()); }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) { handleHover(e.getX(), e.getY()); }
        });
    }

    // =====================================================================
    // Events
    // =====================================================================

    private void handleClick(int x, int y) {
        for (int d = 0; d < 3; d++) {
            if (diffBtn[d] != null && diffBtn[d].contains(x, y)) {
                selectedDifficulty = d;
                SettingsManager.save(selectedDifficulty, selectedStonesIdx);
                repaint();
                return;
            }
        }
        for (int s = 0; s < 3; s++) {
            if (stonesBtn[s] != null && stonesBtn[s].contains(x, y)) {
                selectedStonesIdx = s;
                SettingsManager.save(selectedDifficulty, selectedStonesIdx);
                repaint();
                return;
            }
        }
        if (startBtn   != null && startBtn.contains(x, y)   && profileName != null)
            onStart.accept(selectedDifficulty, STONE_OPTIONS[selectedStonesIdx]);
        if (howToBtn   != null && howToBtn.contains(x, y))
            showHowToPlay();
        if (profileBtn != null && profileBtn.contains(x, y))
            onCreateProfile.run();
        if (websiteLink != null && websiteLink.contains(x, y))
            openWebsite();
    }

    private void handleHover(int x, int y) {
        Rectangle prev    = hoveredRect;
        boolean   prevWH  = websiteHovered;
        hoveredRect    = null;
        websiteHovered = websiteLink != null && websiteLink.contains(x, y);

        for (Rectangle r : diffBtn)   { if (r != null && r.contains(x, y)) { hoveredRect = r; break; } }
        if (hoveredRect == null)
            for (Rectangle r : stonesBtn) { if (r != null && r.contains(x, y)) { hoveredRect = r; break; } }
        if (hoveredRect == null && startBtn   != null && startBtn.contains(x, y))   hoveredRect = startBtn;
        if (hoveredRect == null && howToBtn   != null && howToBtn.contains(x, y))   hoveredRect = howToBtn;
        if (hoveredRect == null && profileBtn != null && profileBtn.contains(x, y)) hoveredRect = profileBtn;

        setCursor((hoveredRect != null || websiteHovered)
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : Cursor.getDefaultCursor());
        if (hoveredRect != prev || websiteHovered != prevWH) repaint();
    }

    public void refresh() {
        profileName = ProfileManager.loadName();
        scores      = HighScoreManager.load();
        if (scoreRowsPanel != null) {
            scoreRowsPanel.revalidate();
            scoreRowsPanel.repaint();
        }
        repaint();
    }

    public void stopAnimation() { pulseTimer.stop(); }

    // =====================================================================
    // Scrollable score rows
    // =====================================================================

    private void setupScoreTable() {
        // Table area: tx=80, ty=228, tw=1240, th=248
        // Column-header separator sits at ty+58; rows panel starts just below that.
        int tx = 80, ty = 228, tw = W - 160;
        int rowsY  = ty + 60;          // just below the column-header separator
        int rowsH  = ty + 248 - rowsY; // remaining height inside the table box (=416)
        int rowH   = 24;

        // Columns relative to the panel's own x origin (panel starts at tx+1)
        int c1 = 19, c2 = 64, c3 = 559, c4 = 739, c5 = 949;

        scoreRowsPanel = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(tw - 2, Math.max(rowsH, scores.size() * rowH));
            }
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                if (scores.isEmpty()) {
                    g2.setFont(new Font("Georgia", Font.ITALIC, 14));
                    g2.setColor(new Color(180, 155, 115));
                    String none = "No scores yet — play a game to get on the board!";
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(none, (getWidth() - fm.stringWidth(none)) / 2, rowsH / 2);
                    return;
                }

                for (int i = 0; i < scores.size(); i++) {
                    HighScoreManager.Entry e = scores.get(i);
                    int ry = 16 + i * rowH;

                    if (i % 2 == 0) {
                        g2.setColor(new Color(255, 255, 255, 12));
                        g2.fillRoundRect(8, ry - 15, getWidth() - 16, rowH - 2, 6, 6);
                    }

                    g2.setFont(new Font("Arial", Font.PLAIN, 12));
                    g2.setColor(i == 0 ? GOLD : CREAM);
                    g2.drawString(String.valueOf(i + 1),   c1, ry);
                    g2.drawString(truncate(e.name(), 34),  c2, ry);
                    g2.drawString(e.scoreDisplay(),         c3, ry);

                    String diff = e.diffDisplay();
                    g2.setColor(switch (diff) {
                        case "Easy"   -> new Color(60, 210, 80);
                        case "Medium" -> new Color(230, 180, 40);
                        default       -> new Color(220, 60, 60);
                    });
                    g2.drawString(diff, c4, ry);

                    g2.setColor(i == 0 ? GOLD : CREAM);
                    g2.drawString(e.timeDisplay(), c5, ry);
                }
            }
        };
        scoreRowsPanel.setOpaque(false);

        scoreScroll = new JScrollPane(scoreRowsPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scoreScroll.setOpaque(false);
        scoreScroll.getViewport().setOpaque(false);
        scoreScroll.setBorder(null);
        scoreScroll.getViewport().setBorder(null);
        scoreScroll.setBounds(tx + 1, rowsY, tw - 2, rowsH);
        styleScrollBar(scoreScroll.getVerticalScrollBar());
        add(scoreScroll);
    }

    private void styleScrollBar(JScrollBar sb) {
        sb.setPreferredSize(new Dimension(8, 0));
        sb.setUI(new BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = new Color(160, 120, 40);
                trackColor = new Color(28, 15, 4);
            }
            @Override protected JButton createDecreaseButton(int o) { return zeroButton(); }
            @Override protected JButton createIncreaseButton(int o) { return zeroButton(); }
            private JButton zeroButton() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
    }

    // =====================================================================
    // How To Play dialog
    // =====================================================================

    private void showHowToPlay() {
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "How to Play — Mancala", true);
        dialog.setResizable(false);

        JPanel content = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOT));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        content.setLayout(new BorderLayout());
        content.setPreferredSize(new Dimension(580, 600));

        // ── Text area ─────────────────────────────────────────────────────
        JPanel textPanel = new JPanel();
        textPanel.setOpaque(false);
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setBorder(BorderFactory.createEmptyBorder(24, 32, 8, 32));

        String[][] sections = {
            { "OBJECTIVE",
              "Collect more stones than your opponent in your store (right side)." },
            { "THE BOARD",
              "Each player has 6 pits and 1 store. Your pits are on the bottom row;",
              "your store is on the right. The computer's pits are on the top row;",
              "its store is on the left." },
            { "YOUR TURN",
              "Click any of your pits that contain stones. Those stones are picked",
              "up and distributed counter-clockwise, one stone per pit. Your",
              "opponent's store is always skipped." },
            { "EXTRA TURN",
              "If the last stone lands in your store, you take another turn",
              "immediately." },
            { "CAPTURE",
              "If the last stone lands in an empty pit on your side, and the pit",
              "directly opposite has stones, you capture all of those stones plus",
              "your last stone — they all go into your store." },
            { "GAME OVER",
              "The game ends when all pits on one side are empty. Any remaining",
              "stones go to their owner's store. The player with the most stones wins." },
            { "DIFFICULTY",
              "Easy    — plays mostly random moves.",
              "Medium — uses moderate strategy.",
              "Hard     — plays optimally (minimax with alpha-beta pruning)." }
        };

        for (String[] section : sections) {
            JLabel heading = new JLabel(section[0]);
            heading.setFont(new Font("Georgia", Font.BOLD, 13));
            heading.setForeground(GOLD);
            heading.setAlignmentX(Component.LEFT_ALIGNMENT);
            textPanel.add(heading);
            textPanel.add(Box.createVerticalStrut(5));

            for (int i = 1; i < section.length; i++) {
                JLabel body = new JLabel(section[i]);
                body.setFont(new Font("Arial", Font.PLAIN, 13));
                body.setForeground(CREAM);
                body.setAlignmentX(Component.LEFT_ALIGNMENT);
                textPanel.add(body);
            }
            textPanel.add(Box.createVerticalStrut(16));
        }

        content.add(textPanel, BorderLayout.CENTER);

        // ── Close button ──────────────────────────────────────────────────
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        btnPanel.setOpaque(false);
        btnPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));

        JButton closeBtn = new JButton("Close") {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean hov = getModel().isRollover();
                g2.setColor(hov ? new Color(110, 76, 28) : new Color(72, 50, 18));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(hov ? new Color(255, 215, 80) : GOLD);
                g2.setStroke(new BasicStroke(hov ? 2f : 1.5f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                super.paintComponent(g);
            }
        };
        closeBtn.setPreferredSize(new Dimension(140, 42));
        closeBtn.setFont(new Font("Georgia", Font.BOLD, 14));
        closeBtn.setForeground(new Color(255, 228, 140));
        closeBtn.setContentAreaFilled(false);
        closeBtn.setBorderPainted(false);
        closeBtn.setFocusPainted(false);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(closeBtn);
        content.add(btnPanel, BorderLayout.SOUTH);

        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private void openWebsite() {
        try {
            Desktop.getDesktop().browse(new URI("https://xerra.co.uk/"));
        } catch (Exception ex) {
            // Silently ignore if the browser cannot be opened
        }
    }

    // =====================================================================
    // Painting
    // =====================================================================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING,         RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        drawBackground(g2);
        drawTitleBox(g2);
        drawScoreTable(g2);
        drawProfileSection(g2);
        drawDifficultySection(g2);
        drawStonesSection(g2);
        drawButtons(g2);
    }

    // ── Background ────────────────────────────────────────────────────────

    private void drawBackground(Graphics2D g2) {
        g2.setPaint(new GradientPaint(0, 0, BG_TOP, 0, H, BG_BOT));
        g2.fillRect(0, 0, W, H);
        g2.setColor(new Color(255, 255, 255, 5));
        for (int y = 0; y < H; y += 14) g2.drawLine(0, y, W, y + 8);
    }

    // ── Title box: MANCALA + version + credits + website link ─────────────

    private void drawTitleBox(Graphics2D g2) {
        // Subtle frame background
        g2.setColor(new Color(30, 14, 4, 80));
        g2.fillRoundRect(FRAME_X, FRAME_Y, FRAME_W, FRAME_H, 18, 18);

        // MANCALA title
        Font titleFont = new Font("Georgia", Font.BOLD, 82);
        g2.setFont(titleFont);
        FontMetrics fm = g2.getFontMetrics();
        String title = "MANCALA";
        int tx = (W - fm.stringWidth(title)) / 2;
        int ty = FRAME_Y + 100;

        // Shadow
        g2.setColor(new Color(0, 0, 0, 150));
        g2.drawString(title, tx + 4, ty + 4);

        // Gold gradient fill
        g2.setPaint(new GradientPaint(0, ty - 70, new Color(255, 228, 110),
                                      0, ty + 12,  GOLD_DIM));
        g2.drawString(title, tx, ty);

        // Thin separator
        g2.setColor(GOLD_DIM);
        g2.setStroke(new BasicStroke(1.5f));
        int sepX1 = FRAME_X + 24, sepX2 = FRAME_X + FRAME_W - 24;
        g2.drawLine(sepX1, ty + 12, sepX2, ty + 12);
        g2.setStroke(new BasicStroke(1f));

        // Credits line (centred)
        int credY = ty + 33;
        g2.setFont(new Font("Georgia", Font.ITALIC, 15));
        g2.setColor(CREAM);
        String cred = "Developed by Tony Brice";
        FontMetrics cfm = g2.getFontMetrics();
        g2.drawString(cred, (W - cfm.stringWidth(cred)) / 2, credY);

        // Version — right-aligned within the frame
        g2.setFont(new Font("Arial", Font.PLAIN, 12));
        g2.setColor(GOLD_DIM);
        FontMetrics vfm = g2.getFontMetrics();
        g2.drawString(VERSION, FRAME_X + FRAME_W - vfm.stringWidth(VERSION) - 40, credY);

        // Website link — centred, one line below credits
        int linkY = credY + 20;
        g2.setFont(new Font("Arial", Font.PLAIN, 12));
        FontMetrics lfm = g2.getFontMetrics();
        String linkText = "Tony's Website";
        int lw = lfm.stringWidth(linkText);
        int lx = (W - lw) / 2;
        Color linkColor = websiteHovered ? new Color(160, 210, 255) : new Color(110, 170, 235);
        g2.setColor(linkColor);
        g2.drawString(linkText, lx, linkY);
        g2.drawLine(lx, linkY + 2, lx + lw, linkY + 2);
        // Store hit-rect (updated each paint cycle)
        websiteLink = new Rectangle(lx - 4, linkY - lfm.getAscent() - 2, lw + 8, lfm.getHeight() + 6);

        // Frame border
        g2.setColor(new Color(120, 80, 30, 110));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(FRAME_X, FRAME_Y, FRAME_W, FRAME_H, 18, 18);
        g2.setStroke(new BasicStroke(1f));

        // Pulsing stones around the frame perimeter
        Color[] gemCols = { GREEN_GEM, PURPLE_GEM };
        for (int i = 0; i < STONE_POS.length; i++) {
            int sx = STONE_POS[i][0], sy = STONE_POS[i][1];
            float phase  = stonePulse + i * (2f * (float) Math.PI / STONE_POS.length);
            float bright = 0.55f + 0.45f * (float) Math.sin(phase);
            int   pulse  = (int)(2.5f * (float) Math.sin(phase));
            Color base   = gemCols[i % 2];
            int   r      = STONE_R + pulse;
            if (r < 2) r = 2;

            // Glow halo
            g2.setColor(new Color(
                    Math.min(255, (int)(base.getRed()   * bright * 0.6f)),
                    Math.min(255, (int)(base.getGreen() * bright * 0.6f)),
                    Math.min(255, (int)(base.getBlue()  * bright * 0.6f)), 60));
            g2.fillOval(sx - r - 3, sy - r - 3, (r + 3) * 2, (r + 3) * 2);

            // Main gem
            g2.setColor(new Color(
                    Math.min(255, (int)(base.getRed()   * bright)),
                    Math.min(255, (int)(base.getGreen() * bright)),
                    Math.min(255, (int)(base.getBlue()  * bright)), 220));
            g2.fillOval(sx - r, sy - r, r * 2, r * 2);

            // Specular highlight
            g2.setColor(new Color(255, 255, 255, (int)(bright * 80)));
            g2.fillOval(sx - r / 2, sy - r + 1, r / 2, r / 3);
        }
    }

    // ── High-score table ──────────────────────────────────────────────────

    private void drawScoreTable(Graphics2D g2) {
        int tx = 80, ty = 228, tw = W - 160, th = 248;

        g2.setColor(TABLE_BG);
        g2.fill(new RoundRectangle2D.Float(tx, ty, tw, th, 16, 16));
        g2.setColor(TABLE_LINE);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new RoundRectangle2D.Float(tx, ty, tw, th, 16, 16));

        g2.setFont(new Font("Georgia", Font.BOLD, 14));
        g2.setColor(GOLD);
        String hdr = "HIGH  SCORES";
        g2.drawString(hdr, tx + (tw - g2.getFontMetrics().stringWidth(hdr)) / 2, ty + 24);

        g2.setColor(TABLE_LINE);
        g2.drawLine(tx + 16, ty + 32, tx + tw - 16, ty + 32);

        int col1 = tx + 20;
        int col2 = tx + 65;
        int col3 = tx + 560;
        int col4 = tx + 740;
        int col5 = tx + 950;

        g2.setFont(new Font("Arial", Font.BOLD, 12));
        g2.setColor(GOLD_DIM);
        int headerY = ty + 52;
        g2.drawString("#",     col1, headerY);
        g2.drawString("Name",  col2, headerY);
        g2.drawString("Score", col3, headerY);
        g2.drawString("Mode",  col4, headerY);
        g2.drawString("Time",  col5, headerY);

        g2.setColor(TABLE_LINE);
        g2.drawLine(tx + 16, headerY + 6, tx + tw - 16, headerY + 6);
        // Rows are rendered by the scrollable scoreRowsPanel child component
    }

    // ── Profile section ───────────────────────────────────────────────────

    private void drawProfileSection(Graphics2D g2) {
        int sectionTop = 494;

        if (profileName == null) {
            g2.setFont(new Font("Georgia", Font.ITALIC, 15));
            g2.setColor(new Color(200, 170, 120));
            FontMetrics fm = g2.getFontMetrics();
            String msg = "Create a profile to start playing!";
            g2.drawString(msg, (W - fm.stringWidth(msg)) / 2, sectionTop + 28);
        } else {
            g2.setFont(new Font("Arial", Font.PLAIN, 12));
            g2.setColor(GOLD_DIM);
            FontMetrics lfm = g2.getFontMetrics();
            String lbl = "Current profile";
            g2.drawString(lbl, (W - lfm.stringWidth(lbl)) / 2, sectionTop + 16);

            g2.setFont(new Font("Georgia", Font.BOLD, 17));
            FontMetrics fm = g2.getFontMetrics();
            int bw = fm.stringWidth(profileName) + 44, bh = 34;
            int bx = (W - bw) / 2, by = sectionTop + 28;

            g2.setColor(new Color(55, 35, 12));
            g2.fillRoundRect(bx, by, bw, bh, 12, 12);
            g2.setColor(GOLD);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(bx, by, bw, bh, 12, 12);
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(CREAM);
            g2.drawString(profileName,
                    bx + (bw - fm.stringWidth(profileName)) / 2,
                    by + (bh + fm.getAscent() - fm.getDescent()) / 2 - 1);
        }
    }

    // ── Difficulty selector ───────────────────────────────────────────────

    private void drawDifficultySection(Graphics2D g2) {
        drawToggleRow(g2, "Difficulty", 574, DIFF_LABELS, DIFF_COL,
                      selectedDifficulty, diffBtn, 115, 38);
    }

    // ── Starting stones selector ──────────────────────────────────────────

    private void drawStonesSection(Graphics2D g2) {
        String[] labels = { "4 Stones", "5 Stones", "6 Stones" };
        Color[]  cols   = { new Color(100, 160, 240),
                            new Color(100, 160, 240),
                            new Color(100, 160, 240) };
        drawToggleRow(g2, "Starting stones per pit", 640, labels, cols,
                      selectedStonesIdx, stonesBtn, 115, 38);
    }

    /**
     * Generic toggle-button row: centred label above N buttons.
     */
    private void drawToggleRow(Graphics2D g2, String title, int sy,
                               String[] labels, Color[] colors, int selected,
                               Rectangle[] rects, int btnW, int btnH) {
        g2.setFont(new Font("Georgia", Font.ITALIC, 13));
        g2.setColor(GOLD_DIM);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(title, (W - fm.stringWidth(title)) / 2, sy);

        int gap    = 18;
        int totalW = labels.length * btnW + (labels.length - 1) * gap;
        int bx0    = (W - totalW) / 2;
        int by     = sy + 10;

        for (int d = 0; d < labels.length; d++) {
            int bx   = bx0 + d * (btnW + gap);
            rects[d] = new Rectangle(bx, by, btnW, btnH);
            boolean sel = (d == selected);
            boolean hov = (rects[d] == hoveredRect && !sel);
            Color dc = colors[d];

            g2.setColor(sel ? dc.darker() : hov ? new Color(55, 35, 12) : new Color(30, 18, 6));
            g2.fillRoundRect(bx, by, btnW, btnH, 10, 10);
            g2.setColor(sel ? dc : hov ? dc : dc.darker());
            g2.setStroke(new BasicStroke((sel || hov) ? 2f : 1.2f));
            g2.drawRoundRect(bx, by, btnW, btnH, 10, 10);
            g2.setStroke(new BasicStroke(1f));

            g2.setFont(new Font("Georgia", Font.BOLD, 14));
            FontMetrics lm = g2.getFontMetrics();
            g2.setColor(sel ? Color.WHITE : hov ? dc.brighter() : dc);
            g2.drawString(labels[d],
                    bx + (btnW - lm.stringWidth(labels[d])) / 2,
                    by + (btnH + lm.getAscent() - lm.getDescent()) / 2 - 1);
        }
    }

    // ── Action buttons ────────────────────────────────────────────────────

    private void drawButtons(Graphics2D g2) {
        int btnW = 200, btnH = 46, gap = 22;
        int totalW = btnW * 3 + gap * 2;
        int bx1 = (W - totalW) / 2;
        int bx2 = bx1 + btnW + gap;
        int bx3 = bx2 + btnW + gap;
        int by  = 700;

        startBtn   = new Rectangle(bx1, by, btnW, btnH);
        howToBtn   = new Rectangle(bx2, by, btnW, btnH);
        profileBtn = new Rectangle(bx3, by, btnW, btnH);

        drawActionButton(g2, "Start Game",
                         startBtn, profileName != null);
        drawActionButton(g2, "How to Play",
                         howToBtn, true);
        drawActionButton(g2, profileName == null ? "Create Profile" : "Change Profile",
                         profileBtn, true);
    }

    private void drawActionButton(Graphics2D g2, String text, Rectangle r, boolean active) {
        boolean hov = (r == hoveredRect) && active;
        Color bg     = hov ? new Color(110, 76, 28) : active ? new Color(72, 50, 18) : new Color(40, 28, 10);
        Color border = hov ? new Color(255, 215, 80) : active ? GOLD : GOLD_DIM;
        Color label  = hov ? Color.WHITE : active ? new Color(255, 228, 140) : new Color(130, 105, 60);

        g2.setColor(bg);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(hov ? 2.5f : active ? 2f : 1f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g2.setStroke(new BasicStroke(1f));

        g2.setFont(new Font("Georgia", Font.BOLD, 15));
        g2.setColor(label);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text,
                r.x + (r.width  - fm.stringWidth(text)) / 2,
                r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2 - 1);
    }

    // ── Helper ────────────────────────────────────────────────────────────

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
