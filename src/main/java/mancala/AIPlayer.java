package mancala;

import java.util.Random;

/**
 * AI player using minimax with alpha-beta pruning.
 *
 * Difficulty levels:
 *   0 = Easy   – depth 3, 65 % chance of a fully random move
 *   1 = Medium – depth 5, 20 % chance of a fully random move
 *   2 = Hard   – depth 9, always plays the optimal move
 */
public class AIPlayer {

    private static final Random RANDOM = new Random();

    /**
     * Returns the best pit index for the current player (assumed to be P2).
     *
     * @param state      current game state
     * @param difficulty 0 = Easy, 1 = Medium, 2 = Hard
     */
    public int getBestMove(GameState state, int difficulty) {
        int[] moves = state.getValidMoves();
        if (moves.length == 0) return -1;

        // Probability of picking a completely random move
        double randomChance = switch (difficulty) {
            case 0  -> 0.80;   // Easy   – almost always random, rarely thinks
            case 1  -> 0.45;   // Medium – picks a good move about half the time
            default -> 0.0;    // Hard   – always optimal
        };

        if (randomChance > 0 && RANDOM.nextDouble() < randomChance) {
            return moves[RANDOM.nextInt(moves.length)];
        }

        int maxDepth = switch (difficulty) {
            case 0  -> 1;    // Easy:   1-ply look-ahead when not random
            case 1  -> 3;    // Medium: 3-ply when not random
            default -> 9;    // Hard:   full search
        };

        int bestMove  = moves[0];
        int bestScore = Integer.MIN_VALUE;

        for (int move : moves) {
            GameState copy = state.copy();
            copy.makeMove(move);
            int score = minimax(copy, maxDepth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
            if (score > bestScore) {
                bestScore = score;
                bestMove  = move;
            }
        }
        return bestMove;
    }

    /**
     * Minimax with alpha-beta pruning.
     * Score = P2_STORE - P1_STORE (positive favours AI/P2).
     * currentPlayer in the copied state drives maximising vs minimising.
     */
    private int minimax(GameState state, int depth, int alpha, int beta) {
        if (state.isGameOver() || depth == 0) {
            int[] board = state.getBoard();
            return board[GameState.P2_STORE] - board[GameState.P1_STORE];
        }

        int[] moves = state.getValidMoves();
        if (moves.length == 0) {
            int[] board = state.getBoard();
            return board[GameState.P2_STORE] - board[GameState.P1_STORE];
        }

        if (state.getCurrentPlayer() == 2) {   // Maximising (AI)
            int max = Integer.MIN_VALUE;
            for (int move : moves) {
                GameState copy = state.copy();
                copy.makeMove(move);
                int val = minimax(copy, depth - 1, alpha, beta);
                max   = Math.max(max, val);
                alpha = Math.max(alpha, val);
                if (beta <= alpha) break;
            }
            return max;
        } else {                                 // Minimising (human)
            int min = Integer.MAX_VALUE;
            for (int move : moves) {
                GameState copy = state.copy();
                copy.makeMove(move);
                int val = minimax(copy, depth - 1, alpha, beta);
                min  = Math.min(min, val);
                beta = Math.min(beta, val);
                if (beta <= alpha) break;
            }
            return min;
        }
    }
}
