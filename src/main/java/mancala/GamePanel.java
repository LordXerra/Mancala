package mancala;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Main game panel — renders the board and handles interaction.
 *
 * Board layout:
 *   [P2 store=13]  [12][11][10][9][8][7]  [P1 store=6]
 *                  [ 0][ 1][ 2][3][4][5]
 *
 * The board is drawn PROGRAMMATICALLY — no image file — so hit areas and
 * visual circles are identical by construction and will always align.
 *
 * Layout (all pixel values for BOARD_DW=1330, BOARD_DH=400):
 *   Stores: cx=113 (left/P2) or cx=1287 (right/P1), cy=300, rx=55, ry=155
 *   Pits:   cx = 260, 436, 612, 788, 964, 1140  (evenly spaced)
 *           top-row cy=200, bottom-row cy=400
 *           rx = ry = 73 (perfect circles)
 */
public class GamePanel extends JPanel implements MouseListener, MouseMotionListener {

    // ── Layout ───────────────────────────────────────────────────────────
    private static final int PANEL_W  = 1400;
    private static final int HEADER_H = 100;
    private static final int BOARD_X  = 35;
    private static final int BOARD_DW = 1330;
    private static final int BOARD_DH = 400;   // fixed — no longer from image
    private static final int FOOTER_H = 150;

    // ── Board colours ────────────────────────────────────────────────────
    private static final Color WOOD_LT  = new Color(198, 132, 62);
    private static final Color WOOD_DK  = new Color(152, 94, 40);
    private static final Color HOLE_TOP = new Color(64, 37, 11);
    private static final Color HOLE_BOT = new Color(40, 22, 6);
    private static final Color BORDER   = new Color(82, 48, 14);

    // ── Animation ────────────────────────────────────────────────────────
    private static final int TIMER_MS       = 16;
    private static final int FLIGHT_FRAMES  = 10;
    private static final int CAPTURE_FRAMES = 22;

    private enum AnimPhase { IDLE, SOWING, CAPTURE_FLASH }
    private AnimPhase animPhase = AnimPhase.IDLE;

    private int[]   sowPath;
    private int     sowIdx, sourcePit, playerForMove;
    private int[]   preMoveBoard, displayBoard;
    private float   flyProgress;
    private int     flyFromX, flyFromY, flyToX, flyToY;
    private boolean showFlyingStone, flyingStoneIsP1;
    private int     capturePit, captureOppPit, captureFlashFrame;
    private Timer   animTimer;

    // ── Timing ───────────────────────────────────────────────────────────
    private long gameStartTime = -1;

    // ── Gem images only (board is drawn programmatically) ────────────────
    private BufferedImage gem1Img, gem2Img;

    // ── Pit geometry — set in calcPitPositions() ──────────────────────────
    // All positions are absolute panel coordinates.
    private final int[] pitCX = new int[14];
    private final int[] pitCY = new int[14];
    private int smallR;     // small-pit radius (circular)
    private int storeRx, storeRy;

    // ── Game state ───────────────────────────────────────────────────────
    private GameState state;
    private int  hoveredPit = -1;
    private boolean aiThinking = false;
    private String  statusMsg  = "";

    // ── Difficulty / starting stones ──────────────────────────────────────
    private final int difficulty;
    private final int startingStones;
    private static final String[] DIFF_LABEL = { "Easy", "Medium", "Hard" };

    // ── Buttons + hover ───────────────────────────────────────────────────
    private Rectangle newGameBtn, menuBtn;
    /** -1 = none, 0 = newGame, 1 = menu */
    private int hoveredBtnId = -1;

    // ── Result callback ───────────────────────────────────────────────────
    private final TriConsumer<Integer, Integer, Integer> onComplete;

    @FunctionalInterface
    interface TriConsumer<A,B,C> { void accept(A a, B b, C c); }

    // =====================================================================
    // Construction
    // =====================================================================

    public GamePanel(String playerName, int difficulty, int startingStones,
                     TriConsumer<Integer,Integer,Integer> onComplete) {
        this.difficulty     = difficulty;
        this.startingStones = startingStones;
        this.onComplete     = onComplete;

        setBackground(new Color(22, 14, 6));
        loadGems();
        calcPitPositions();
        setPreferredSize(new Dimension(PANEL_W, HEADER_H + BOARD_DH + FOOTER_H));

        state     = new GameState(playerName, "Computer", true, startingStones);
        statusMsg = buildStatus();

        animTimer = new Timer(TIMER_MS, e -> animTick());
        addMouseListener(this);
        addMouseMotionListener(this);

        if (state.getCurrentPlayer() == 2) scheduleAIMove();
    }

    // =====================================================================
    // Images — gems only
    // =====================================================================

    private void loadGems() {
        gem1Img = loadRes("/gem2.png");
        gem2Img = loadRes("/gem5.png");
    }

    private BufferedImage loadRes(String path) {
        try { return ImageIO.read(getClass().getResourceAsStream(path)); }
        catch (Exception e) { return null; }
    }

    // =====================================================================
    // Pit geometry — exact positions, no calibration needed
    // =====================================================================

    private void calcPitPositions() {
        // ── Small pits: evenly spaced between the two stores ─────────────
        // Store centres at absolute x = 113 and 1287.
        // Pit centres at even intervals: 260, 436, 612, 788, 964, 1140.
        //   Gap between store edge and nearest pit edge: ~19 px on each side.
        int[] px = { 260, 436, 612, 788, 964, 1140 };

        // P1 bottom pits (indices 0-5), left→right
        for (int col = 0; col < 6; col++) {
            pitCX[col] = px[col];
            pitCY[col] = HEADER_H + 300;    // 3/4 down the board
        }
        // P2 top pits (indices 7-12): col 0 → pit 12, col 5 → pit 7
        for (int col = 0; col < 6; col++) {
            pitCX[12 - col] = px[col];
            pitCY[12 - col] = HEADER_H + 100;  // 1/4 down the board
        }

        // ── Stores ───────────────────────────────────────────────────────
        pitCX[13] = 113;                      // P2 left store
        pitCY[13] = HEADER_H + 200;           // vertical centre
        pitCX[6]  = BOARD_X + BOARD_DW - 78; // P1 right store  (= 1287)
        pitCY[6]  = HEADER_H + 200;

        // ── Radii ────────────────────────────────────────────────────────
        smallR  = 73;    // perfect circles for small pits
        storeRx = 55;
        storeRy = 155;
    }

    // =====================================================================
    // Status
    // =====================================================================

    private String buildStatus() {
        if (state.isGameOver()) {
            String w = state.getWinner();
            return "Draw".equals(w) ? "It's a Draw!" : w + " wins!";
        }
        String name = state.getCurrentPlayer() == 1
                    ? state.getPlayer1Name() : state.getPlayer2Name();
        if (aiThinking) return name + " is thinking…";
        return name + "'s turn";
    }

    // =====================================================================
    // Landing-pit preview (Easy / Medium only)
    // =====================================================================

    private int computeLandingPit(int sourcePit) {
        int[] board  = state.getBoard();
        int   stones = board[sourcePit];
        if (stones <= 0) return -1;
        int pos = sourcePit;
        for (int i = 0; i < stones; i++) {
            do { pos = (pos + 1) % 14; } while (pos == GameState.P2_STORE);
        }
        return pos;
    }

    // =====================================================================
    // Animation
    // =====================================================================

    private void startMoveAnimation(int pit) {
        if (gameStartTime < 0) gameStartTime = System.currentTimeMillis();

        sourcePit     = pit;
        playerForMove = state.getCurrentPlayer();
        preMoveBoard  = state.getBoard().clone();

        int skipStore = (playerForMove == 1) ? GameState.P2_STORE : GameState.P1_STORE;
        int stones    = preMoveBoard[pit];

        sowPath = new int[stones];
        int pos = pit;
        for (int i = 0; i < stones; i++) {
            do { pos = (pos + 1) % 14; } while (pos == skipStore);
            sowPath[i] = pos;
        }

        displayBoard      = preMoveBoard.clone();
        displayBoard[pit] = 0;
        sowIdx          = 0;
        flyProgress     = 0f;
        animPhase       = AnimPhase.SOWING;
        flyingStoneIsP1 = (playerForMove == 1);
        showFlyingStone = true;
        flyFromX = pitCX[pit];        flyFromY = pitCY[pit];
        flyToX   = pitCX[sowPath[0]]; flyToY   = pitCY[sowPath[0]];

        animTimer.start();
        repaint();
    }

    private void animTick() {
        if (animPhase == AnimPhase.SOWING) {
            flyProgress += 1.0f / FLIGHT_FRAMES;
            if (flyProgress >= 1.0f) {
                int land    = sowPath[sowIdx];
                boolean isS = (land == GameState.P1_STORE || land == GameState.P2_STORE);
                displayBoard[land]++;
                if (isS) SoundPlayer.playStore(); else SoundPlayer.playDrop();

                sowIdx++;
                if (sowIdx < sowPath.length) {
                    flyFromX = pitCX[land];            flyFromY = pitCY[land];
                    flyToX   = pitCX[sowPath[sowIdx]]; flyToY   = pitCY[sowPath[sowIdx]];
                    flyProgress = 0f;
                } else {
                    showFlyingStone = false;
                    onSowComplete();
                    return;
                }
            }
        } else if (animPhase == AnimPhase.CAPTURE_FLASH) {
            captureFlashFrame++;
            if (captureFlashFrame >= CAPTURE_FRAMES) {
                int store = (playerForMove == 1) ? GameState.P1_STORE : GameState.P2_STORE;
                displayBoard[store] += displayBoard[capturePit] + displayBoard[captureOppPit];
                displayBoard[capturePit]    = 0;
                displayBoard[captureOppPit] = 0;
                SoundPlayer.playCapture();
                onAnimationComplete();
                return;
            }
        }
        repaint();
    }

    private void onSowComplete() {
        int  last      = sowPath[sowPath.length - 1];
        boolean isStore   = (last == GameState.P1_STORE || last == GameState.P2_STORE);
        boolean extraTurn = (last == GameState.P1_STORE && playerForMove == 1)
                         || (last == GameState.P2_STORE && playerForMove == 2);

        if (!isStore && !extraTurn) {
            boolean ownSide  = (playerForMove == 1 && last >= 0 && last <= 5)
                            || (playerForMove == 2 && last >= 7 && last <= 12);
            boolean wasEmpty = (preMoveBoard[last] == 0);
            int     opp      = 12 - last;
            boolean oppFull  = (displayBoard[opp] > 0);
            if (ownSide && wasEmpty && oppFull) {
                capturePit        = last;
                captureOppPit     = opp;
                captureFlashFrame = 0;
                animPhase         = AnimPhase.CAPTURE_FLASH;
                repaint();
                return;
            }
        }
        if (extraTurn) SoundPlayer.playExtraTurn();
        onAnimationComplete();
    }

    private void onAnimationComplete() {
        animTimer.stop();
        state.makeMove(sourcePit);
        displayBoard = null;
        animPhase    = AnimPhase.IDLE;
        aiThinking   = false;
        statusMsg    = buildStatus();

        if (state.isGameOver()) {
            int[] b     = state.getBoard();
            int elapsed = gameStartTime > 0
                        ? (int)((System.currentTimeMillis() - gameStartTime) / 1000L) : 0;
            SoundPlayer.playGameOver();
            repaint();
            if (onComplete != null) onComplete.accept(b[GameState.P1_STORE],
                                                       b[GameState.P2_STORE], elapsed);
            return;
        }
        repaint();
        if (state.getCurrentPlayer() == 2) scheduleAIMove();
    }

    // =====================================================================
    // Painting
    // =====================================================================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,  RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING,     RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        int[] board = (displayBoard != null) ? displayBoard : state.getBoard();
        drawHeader(g2, board);
        drawBoard(g2);          // board background + pit holes
        drawPits(g2, board);    // indicators + gems
        if (showFlyingStone && animPhase == AnimPhase.SOWING) drawFlyingStone(g2);
        drawFooter(g2, board);
    }

    // ── Header ───────────────────────────────────────────────────────────

    private void drawHeader(Graphics2D g2, int[] board) {
        g2.setColor(new Color(15, 8, 2));
        g2.fillRect(0, 0, PANEL_W, HEADER_H);

        // Computer (P2) — left
        g2.setFont(new Font("Georgia", Font.BOLD, 18));
        g2.setColor(new Color(210, 160, 255));
        g2.drawString(state.getPlayer2Name(), 40, 34);
        g2.setFont(new Font("Georgia", Font.BOLD, 34));
        g2.setColor(Color.WHITE);
        g2.drawString(String.valueOf(board[GameState.P2_STORE]), 40, 78);

        // Difficulty badge — top centre
        g2.setFont(new Font("Georgia", Font.ITALIC, 13));
        g2.setColor(new Color(180, 150, 100));
        String badge = DIFF_LABEL[difficulty];
        FontMetrics bf = g2.getFontMetrics();
        g2.drawString(badge, (PANEL_W - bf.stringWidth(badge)) / 2, 22);

        // Status — centre
        g2.setFont(new Font("Georgia", Font.BOLD, 20));
        g2.setColor(new Color(255, 215, 80));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(statusMsg, (PANEL_W - fm.stringWidth(statusMsg)) / 2, 56);

        // Player (P1) — right
        g2.setFont(new Font("Georgia", Font.BOLD, 18));
        g2.setColor(new Color(140, 230, 140));
        FontMetrics lm = g2.getFontMetrics();
        g2.drawString(state.getPlayer1Name(),
                PANEL_W - 40 - lm.stringWidth(state.getPlayer1Name()), 34);
        g2.setFont(new Font("Georgia", Font.BOLD, 34));
        g2.setColor(Color.WHITE);
        FontMetrics sm = g2.getFontMetrics();
        String p1s = String.valueOf(board[GameState.P1_STORE]);
        g2.drawString(p1s, PANEL_W - 40 - sm.stringWidth(p1s), 78);
    }

    // ── Board background + holes ─────────────────────────────────────────

    private void drawBoard(Graphics2D g2) {
        int bx = BOARD_X, by = HEADER_H, bw = BOARD_DW, bh = BOARD_DH;

        // Board surface
        g2.setPaint(new GradientPaint(bx, by, WOOD_LT, bx + bw, by + bh, WOOD_DK));
        g2.fillRoundRect(bx, by, bw, bh, 26, 26);

        // Wood grain — subtle diagonal lines
        g2.setColor(new Color(165, 102, 42, 22));
        for (int y = by + 5; y < by + bh - 5; y += 17)
            g2.drawLine(bx + 5, y, bx + bw - 5, y + 6);
        g2.setColor(new Color(140, 85, 33, 14));
        for (int y = by + 12; y < by + bh - 5; y += 23)
            g2.drawLine(bx + 5, y, bx + bw - 5, y - 4);

        // Centre-divider stripe
        int midY = by + bh / 2;
        g2.setColor(new Color(88, 52, 16, 70));
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawLine(pitCX[13] + storeRx + 12, midY,
                    pitCX[6]  - storeRx - 12, midY);
        g2.setStroke(new BasicStroke(1f));

        // Board border
        g2.setColor(BORDER);
        g2.setStroke(new BasicStroke(6f));
        g2.drawRoundRect(bx, by, bw, bh, 26, 26);
        g2.setColor(new Color(220, 152, 68, 50));  // inner bright edge
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(bx + 3, by + 3, bw - 6, bh - 6, 22, 22);
        g2.setStroke(new BasicStroke(1f));

        // Pit holes — drawn before gems so gems appear on top
        for (int i = 0; i < 14; i++) {
            boolean store = (i == 6 || i == 13);
            int rx = store ? storeRx : smallR;
            int ry = store ? storeRy : smallR;
            drawHole(g2, pitCX[i], pitCY[i], rx, ry);
        }
    }

    /** Draws a concave pit hole with shadow and rim highlight. */
    private void drawHole(Graphics2D g2, int cx, int cy, int rx, int ry) {
        // Drop shadow (shifted down-right)
        g2.setColor(new Color(30, 14, 4, 110));
        g2.fillOval(cx - rx + 4, cy - ry + 6, rx * 2, ry * 2);

        // Main pit — dark gradient top-to-bottom
        g2.setPaint(new GradientPaint(cx, cy - ry, HOLE_TOP, cx, cy + ry, HOLE_BOT));
        g2.fillOval(cx - rx, cy - ry, rx * 2, ry * 2);

        // Inner rim highlight (top half arc — simulates concave edge)
        g2.setColor(new Color(178, 118, 52, 68));
        g2.setStroke(new BasicStroke(3f));
        g2.drawArc(cx - rx + 5, cy - ry + 5, (rx - 5) * 2, (ry - 5) * 2, 20, 160);
        g2.setStroke(new BasicStroke(1f));

        // Outer rim (visible edge against board surface)
        g2.setColor(new Color(62, 36, 10, 180));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawOval(cx - rx, cy - ry, rx * 2, ry * 2);
        g2.setStroke(new BasicStroke(1f));
    }

    // ── Pits: indicators + gems ───────────────────────────────────────────

    private void drawPits(Graphics2D g2, int[] board) {
        boolean canInteract = animPhase == AnimPhase.IDLE && !aiThinking && !state.isGameOver();

        // Landing pit preview (Easy / Medium, player's turn only)
        int landingPit = -1;
        if (difficulty < 2 && canInteract && hoveredPit >= 0
                && hoveredPit <= 5 && state.isValidMove(hoveredPit)) {
            landingPit = computeLandingPit(hoveredPit);
        }

        for (int i = 0; i < 14; i++) {
            boolean isStore = (i == 6 || i == 13);
            int rx = isStore ? storeRx : smallR;
            int ry = isStore ? storeRy  : smallR;
            int cx = pitCX[i], cy = pitCY[i];

            // Capture flash
            if (animPhase == AnimPhase.CAPTURE_FLASH
                    && (i == capturePit || i == captureOppPit)) {
                float flash = (float) Math.abs(Math.sin(captureFlashFrame * 0.45));
                g2.setColor(new Color(1f, 0.8f, 0f, flash * 0.65f));
                g2.fillOval(cx - rx - 8, cy - ry - 8, (rx + 8) * 2, (ry + 8) * 2);
                g2.setColor(new Color(1f, 0.55f, 0f, flash));
                g2.setStroke(new BasicStroke(3.5f));
                g2.drawOval(cx - rx - 8, cy - ry - 8, (rx + 8) * 2, (ry + 8) * 2);
                g2.setStroke(new BasicStroke(1f));
            }

            boolean valid   = canInteract && state.isValidMove(i);
            boolean hovered = valid && (i == hoveredPit);

            // Landing preview
            if (i == landingPit && i != hoveredPit) {
                if (isStore) {
                    // Ring only inside store (avoid huge flood-fill)
                    int inset = storeRx / 3;
                    g2.setColor(new Color(255, 60, 60, 230));
                    g2.setStroke(new BasicStroke(4f));
                    g2.drawOval(cx - storeRx + inset, cy - storeRy + inset,
                                (storeRx - inset) * 2, (storeRy - inset) * 2);
                    g2.setStroke(new BasicStroke(1f));
                } else {
                    g2.setColor(new Color(255, 60, 60, 90));
                    g2.fillOval(cx - rx - 5, cy - ry - 5, (rx + 5) * 2, (ry + 5) * 2);
                    g2.setColor(new Color(255, 60, 60, 220));
                    g2.setStroke(new BasicStroke(3f));
                    g2.drawOval(cx - rx - 5, cy - ry - 5, (rx + 5) * 2, (ry + 5) * 2);
                    g2.setStroke(new BasicStroke(1f));
                }
            }

            // Hover / valid-move highlight
            if (hovered) {
                g2.setColor(new Color(255, 245, 100, 90));
                g2.fillOval(cx - rx - 5, cy - ry - 5, (rx + 5) * 2, (ry + 5) * 2);
                g2.setColor(new Color(255, 220, 0));
                g2.setStroke(new BasicStroke(3f));
                g2.drawOval(cx - rx - 5, cy - ry - 5, (rx + 5) * 2, (ry + 5) * 2);
                g2.setStroke(new BasicStroke(1f));
            } else if (valid) {
                g2.setColor(new Color(220, 210, 80, 38));
                g2.fillOval(cx - rx, cy - ry, rx * 2, ry * 2);
            }

            drawGems(g2, board[i], cx, cy, rx, ry, i <= 6, isStore);
            if (board[i] > 0) drawCount(g2, board[i], cx, cy, ry, isStore);
        }
    }

    /** Golden-angle sunflower spiral, strictly clipped to the pit ellipse. */
    private void drawGems(Graphics2D g2, int count, int cx, int cy,
                          int rx, int ry, boolean p1side, boolean isStore) {
        if (count == 0) return;

        BufferedImage img  = p1side ? gem1Img : gem2Img;
        int           show = Math.min(count, isStore ? 24 : 14);

        Shape prevClip = g2.getClip();
        g2.setClip(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2.0, ry * 2.0));

        int gs;
        if (isStore) gs = show <= 6 ? 22 : show <= 12 ? 17 : 13;
        else         gs = show <= 3 ? 24 : show <= 6 ? 20 : show <= 9 ? 16 : 13;

        double irx    = rx * 0.74 - gs * 0.5;
        double iry    = ry * 0.74 - gs * 0.5;
        if (irx < 1) irx = 1;
        if (iry < 1) iry = 1;

        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < show; i++) {
            double r     = (show == 1) ? 0 : Math.sqrt((i + 0.5) / show);
            double theta = i * golden;
            int gx = cx + (int)(r * irx * Math.cos(theta)) - gs / 2;
            int gy = cy + (int)(r * iry * Math.sin(theta)) - gs / 2;
            if (img != null) g2.drawImage(img, gx, gy, gs, gs, null);
            else {
                g2.setColor(p1side ? new Color(60, 200, 60) : new Color(200, 60, 200));
                g2.fillOval(gx, gy, gs, gs);
            }
        }
        g2.setClip(prevClip);
    }

    private void drawCount(Graphics2D g2, int count, int cx, int cy, int ry, boolean isStore) {
        g2.setFont(new Font("Arial", Font.BOLD, isStore ? 16 : 13));
        FontMetrics fm = g2.getFontMetrics();
        String s  = String.valueOf(count);
        int    tx = cx - fm.stringWidth(s) / 2;
        int    ty = cy + ry + fm.getAscent() + 2;
        if (ty + fm.getDescent() > HEADER_H + BOARD_DH + 8) ty = cy + ry - 2;

        g2.setColor(new Color(0, 0, 0, 170));
        g2.drawString(s, tx + 1, ty + 1);
        g2.setColor(Color.WHITE);
        g2.drawString(s, tx, ty);
    }

    private void drawFlyingStone(Graphics2D g2) {
        float t = flyProgress, t1 = 1 - t;
        int midX  = (flyFromX + flyToX) / 2;
        int ctrlY = Math.min(flyFromY, flyToY) - 70;
        int fx = (int)(t1 * t1 * flyFromX + 2 * t1 * t * midX  + t * t * flyToX);
        int fy = (int)(t1 * t1 * flyFromY + 2 * t1 * t * ctrlY + t * t * flyToY);

        int gs = 28;
        g2.setColor(new Color(0, 0, 0, 65));
        g2.fillOval(fx - gs / 2 + 2, fy - gs / 2 + 5, gs, gs);
        BufferedImage img = flyingStoneIsP1 ? gem1Img : gem2Img;
        if (img != null) g2.drawImage(img, fx - gs / 2, fy - gs / 2, gs, gs, null);
        else {
            g2.setColor(flyingStoneIsP1 ? new Color(80, 220, 80) : new Color(220, 80, 220));
            g2.fillOval(fx - gs / 2, fy - gs / 2, gs, gs);
        }
    }

    // ── Footer ────────────────────────────────────────────────────────────

    private void drawFooter(Graphics2D g2, int[] board) {
        int fy   = HEADER_H + BOARD_DH + 12;
        int midX = PANEL_W / 2;

        g2.setFont(new Font("Arial", Font.PLAIN, 14));
        g2.setColor(new Color(160, 140, 110));
        String hint = "Computer (top)  ←  stones flow counter-clockwise  →  "
                    + state.getPlayer1Name() + " (bottom)";
        FontMetrics hm = g2.getFontMetrics();
        g2.drawString(hint, (PANEL_W - hm.stringWidth(hint)) / 2, fy + 18);

        if (difficulty < 2) {
            g2.setFont(new Font("Arial", Font.ITALIC, 12));
            g2.setColor(new Color(220, 90, 90, 200));
            String leg = "● = where your last stone will land";
            FontMetrics lm = g2.getFontMetrics();
            g2.drawString(leg, (PANEL_W - lm.stringWidth(leg)) / 2, fy + 38);
        }

        int btnW = 160, btnH = 44;
        newGameBtn = new Rectangle(midX - btnW - 14, fy + 52, btnW, btnH);
        menuBtn    = new Rectangle(midX + 14,        fy + 52, btnW, btnH);
        drawButton(g2, "New Game",     newGameBtn, 0);
        drawButton(g2, "Back to Menu", menuBtn,    1);

        if (!state.isGameOver() && state.hasMathematicalWinner()) {
            String leader = board[GameState.P1_STORE] > board[GameState.P2_STORE]
                          ? state.getPlayer1Name() : "Computer";
            g2.setFont(new Font("Arial", Font.ITALIC, 13));
            g2.setColor(new Color(255, 200, 80));
            String mh = leader + " cannot lose — concede early?";
            g2.drawString(mh, (PANEL_W - g2.getFontMetrics().stringWidth(mh)) / 2, fy + 108);
        }
    }

    /** Draw a button with hover highlight. btnId must match hoveredBtnId. */
    private void drawButton(Graphics2D g2, String text, Rectangle r, int btnId) {
        boolean hov = (btnId == hoveredBtnId);
        Color bg     = hov ? new Color(100, 68, 28) : new Color(60, 42, 20);
        Color border = hov ? new Color(255, 200, 80) : new Color(160, 115, 55);
        Color label  = hov ? new Color(255, 235, 150) : new Color(245, 210, 130);

        g2.setColor(bg);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(hov ? 2.5f : 1.5f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g2.setStroke(new BasicStroke(1f));

        g2.setFont(new Font("Georgia", Font.BOLD, 15));
        g2.setColor(label);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text,
                r.x + (r.width  - fm.stringWidth(text)) / 2,
                r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2 - 1);
    }

    // =====================================================================
    // AI
    // =====================================================================

    private void scheduleAIMove() {
        aiThinking = true;
        statusMsg  = buildStatus();
        repaint();
        new SwingWorker<Integer, Void>() {
            @Override protected Integer doInBackground() throws Exception {
                Thread.sleep(480);
                return new AIPlayer().getBestMove(state, difficulty);
            }
            @Override protected void done() {
                try {
                    int move = get();
                    if (move >= 0 && !state.isGameOver()) {
                        aiThinking = false;
                        startMoveAnimation(move);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    aiThinking = false;
                    repaint();
                }
            }
        }.execute();
    }

    // =====================================================================
    // Public control
    // =====================================================================

    public void startNewGame() {
        animTimer.stop();
        animPhase       = AnimPhase.IDLE;
        displayBoard    = null;
        showFlyingStone = false;
        aiThinking      = false;
        gameStartTime   = -1;
        state.reset();
        hoveredPit = -1;
        statusMsg  = buildStatus();
        repaint();
        if (state.getCurrentPlayer() == 2) scheduleAIMove();
    }

    public void stopAnimation() { animTimer.stop(); }

    // =====================================================================
    // Hit-testing  — ellipse test with the exact pit radii
    // =====================================================================

    private int pitAt(int x, int y) {
        for (int i = 0; i < 14; i++) {
            boolean store = (i == 6 || i == 13);
            int rx = store ? storeRx : smallR;
            int ry = store ? storeRy  : smallR;
            double dx = x - pitCX[i], dy = y - pitCY[i];
            if (dx * dx / ((double) rx * rx) + dy * dy / ((double) ry * ry) <= 1.0)
                return i;
        }
        return -1;
    }

    // =====================================================================
    // Mouse  — use mousePressed for instant, trackpad-friendly response
    // =====================================================================

    @Override
    public void mousePressed(MouseEvent e) {
        int x = e.getX(), y = e.getY();

        // Buttons first (anywhere on button rectangle)
        if (newGameBtn != null && newGameBtn.contains(x, y)) { startNewGame(); return; }
        if (menuBtn    != null && menuBtn.contains(x, y))    { goToMenu();     return; }

        // Pit click
        if (state.isGameOver() || aiThinking || animPhase != AnimPhase.IDLE) return;
        if (state.getCurrentPlayer() == 2) return;
        int pit = pitAt(x, y);
        if (pit >= 0 && state.isValidMove(pit)) startMoveAnimation(pit);
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        int x = e.getX(), y = e.getY();

        // Pit hover
        int pit = pitAt(x, y);
        if (pit != hoveredPit) { hoveredPit = pit; repaint(); }

        // Button hover
        int newBtnId = -1;
        if (newGameBtn != null && newGameBtn.contains(x, y)) newBtnId = 0;
        if (menuBtn    != null && menuBtn.contains(x, y))    newBtnId = 1;
        if (newBtnId != hoveredBtnId) { hoveredBtnId = newBtnId; repaint(); }

        // Cursor
        boolean hand = newBtnId >= 0
                    || (pit >= 0 && state.isValidMove(pit)
                        && animPhase == AnimPhase.IDLE && !aiThinking);
        setCursor(hand ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                       : Cursor.getDefaultCursor());
    }

    @Override public void mouseExited(MouseEvent e) {
        hoveredPit   = -1;
        hoveredBtnId = -1;
        repaint();
    }
    @Override public void mouseClicked(MouseEvent e)  {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e)  {}
    @Override public void mouseDragged(MouseEvent e)  {}

    private void goToMenu() {
        animTimer.stop();
        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(this);
        if (frame != null) Main.showIntro(frame);
    }
}
