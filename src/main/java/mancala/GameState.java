package mancala;

public class GameState {

    public static final int P1_STORE = 6;
    public static final int P2_STORE = 13;

    private int[] board;
    private int currentPlayer; // 1 = bottom, 2 = top
    private boolean gameOver;
    private boolean lastMoveCapture;

    private final String player1Name;
    private final String player2Name;
    private final boolean vsAI;
    private final int startingStones;

    // -------------------------------------------------------------------------
    // Board layout (indices)
    //
    //  [P2 store=13] [12][11][10][9][8][7] [P1 store=6]
    //                [ 0][ 1][ 2][3][4][5]
    //
    // Stones always sow in increasing-index order (counter-clockwise):
    //   0→1→2→3→4→5→6→7→8→9→10→11→12→(skip 13)→0→...
    // P1 skips index 13 (P2 store); P2 skips index 6 (P1 store).
    // Opposite of pit i: 12 - i  (valid for pits 0-5 and 7-12)
    // -------------------------------------------------------------------------

    public GameState(String player1Name, String player2Name, boolean vsAI, int startingStones) {
        this.player1Name   = player1Name;
        this.player2Name   = player2Name;
        this.vsAI          = vsAI;
        this.startingStones = startingStones;
        reset();
    }

    public void reset() {
        board = new int[14];
        for (int i = 0; i <= 5; i++) board[i] = startingStones;
        board[P1_STORE] = 0;
        for (int i = 7; i <= 12; i++) board[i] = startingStones;
        board[P2_STORE] = 0;
        currentPlayer = (Math.random() < 0.5) ? 1 : 2;
        gameOver = false;
        lastMoveCapture = false;
    }

    /**
     * Returns true if extra turn was earned.
     */
    public boolean makeMove(int pit) {
        if (!isValidMove(pit)) return false;

        lastMoveCapture = false;
        int skipStore = (currentPlayer == 1) ? P2_STORE : P1_STORE;

        int stones = board[pit];
        board[pit] = 0;
        int pos = pit;

        // Sow stones
        while (stones > 0) {
            pos = (pos + 1) % 14;
            if (pos == skipStore) continue;
            board[pos]++;
            stones--;
        }

        // Extra-turn check
        boolean extraTurn = (pos == P1_STORE && currentPlayer == 1)
                         || (pos == P2_STORE && currentPlayer == 2);

        if (!extraTurn) {
            // Capture check: last stone landed in an empty pit on own side
            if (currentPlayer == 1 && pos >= 0 && pos <= 5 && board[pos] == 1) {
                int opposite = 12 - pos;
                if (board[opposite] > 0) {
                    board[P1_STORE] += board[opposite] + 1;
                    board[pos] = 0;
                    board[opposite] = 0;
                    lastMoveCapture = true;
                }
            } else if (currentPlayer == 2 && pos >= 7 && pos <= 12 && board[pos] == 1) {
                int opposite = 12 - pos;
                if (board[opposite] > 0) {
                    board[P2_STORE] += board[opposite] + 1;
                    board[pos] = 0;
                    board[opposite] = 0;
                    lastMoveCapture = true;
                }
            }
        }

        checkGameOver();

        if (!extraTurn && !gameOver) {
            currentPlayer = (currentPlayer == 1) ? 2 : 1;
        }

        return extraTurn;
    }

    private void checkGameOver() {
        boolean p1Empty = true, p2Empty = true;
        for (int i = 0; i <= 5; i++) if (board[i] > 0) { p1Empty = false; break; }
        for (int i = 7; i <= 12; i++) if (board[i] > 0) { p2Empty = false; break; }

        if (p1Empty || p2Empty) {
            // Each player collects their own remaining stones
            for (int i = 0; i <= 5; i++) { board[P1_STORE] += board[i]; board[i] = 0; }
            for (int i = 7; i <= 12; i++) { board[P2_STORE] += board[i]; board[i] = 0; }
            gameOver = true;
        }
    }

    public boolean isValidMove(int pit) {
        if (gameOver) return false;
        if (currentPlayer == 1 && pit >= 0 && pit <= 5 && board[pit] > 0) return true;
        if (currentPlayer == 2 && pit >= 7 && pit <= 12 && board[pit] > 0) return true;
        return false;
    }

    public int[] getValidMoves() {
        java.util.ArrayList<Integer> moves = new java.util.ArrayList<>();
        if (currentPlayer == 1) {
            for (int i = 0; i <= 5; i++) if (board[i] > 0) moves.add(i);
        } else {
            for (int i = 7; i <= 12; i++) if (board[i] > 0) moves.add(i);
        }
        return moves.stream().mapToInt(x -> x).toArray();
    }

    public GameState copy() {
        GameState c = new GameState(player1Name, player2Name, vsAI, startingStones);
        c.board = board.clone();
        c.currentPlayer = currentPlayer;
        c.gameOver = gameOver;
        c.lastMoveCapture = lastMoveCapture;
        return c;
    }

    // --- Getters ---
    public int[] getBoard()            { return board.clone(); }
    public int getCurrentPlayer()      { return currentPlayer; }
    public boolean isGameOver()        { return gameOver; }
    public boolean wasLastMoveCapture(){ return lastMoveCapture; }
    public String getPlayer1Name()     { return player1Name; }
    public String getPlayer2Name()     { return player2Name; }
    public boolean isVsAI()            { return vsAI; }

    public String getWinner() {
        if (!gameOver) return null;
        if (board[P1_STORE] > board[P2_STORE]) return player1Name;
        if (board[P2_STORE] > board[P1_STORE]) return player2Name;
        return "Draw";
    }

    /** True if one player mathematically cannot win (holds more than half the total stones). */
    public boolean hasMathematicalWinner() {
        int half = startingStones * 6;   // half of startingStones * 12 total pits
        return board[P1_STORE] > half || board[P2_STORE] > half;
    }
}
