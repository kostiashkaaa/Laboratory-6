package soccer.agent;

import soccer.game.Action;
import soccer.game.GameState;
import soccer.lp.MatrixGameSolver;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * MR — minimax-Q (Литтман, 1994). Учитывается действие соперника o:
 * <pre>
 *   Q[s,a,o] := (1 - alpha) Q[s,a,o] + alpha (r + gamma V[s'])
 *   pi[s]    := стратегия, максимизирующая min_o sum_a pi[a] Q[s,a,o]   (матричная игра 5x5, ЛП)
 *   V[s]     := min_o sum_a pi[s,a] Q[s,a,o]
 * </pre>
 * В тесте действие выбирается случайно с вероятностями pi — стратегия смешанная.
 * Начальные значения: Q = 1, V = 1, pi равномерная.
 */
public final class MinimaxQLearner extends Learner {
    private static final int A = Action.COUNT;

    private final double[] q;   // Q[s,a,o] по индексу (s * 5 + a) * 5 + o
    private final double[] pi;  // pi[s,a] по индексу s * 5 + a
    private final double[] v;   // V[s]

    public MinimaxQLearner(String name, StateEncoder states, long trainSteps) {
        super(name, states, trainSteps);
        int n = states.numStates();
        q = new double[n * A * A];
        pi = new double[n * A];
        v = new double[n];
        Arrays.fill(q, 1.0);
        Arrays.fill(pi, 1.0 / A);
        Arrays.fill(v, 1.0);
    }

    @Override
    public int act(GameState s, int player, SplittableRandom rnd, boolean training) {
        if (training && rnd.nextDouble() < EXPLORE) return rnd.nextInt(A);
        // случайный выбор действия с вероятностями pi[s]
        int off = states.encode(s, player) * A;
        double u = rnd.nextDouble(), acc = 0;
        for (int a = 0; a < A; a++) {
            acc += pi[off + a];
            if (u < acc) return a;
        }
        for (int a = A - 1; a > 0; a--) if (pi[off + a] > 0) return a; // сумма чуть меньше 1 из-за округления
        return 0;
    }

    @Override
    public void update(GameState s, int player, int[] actions, double reward, GameState next, boolean terminal) {
        int si = states.encode(s, player);
        int a = actions[player];
        int o = actions[states.opponent(s, player)];
        double target = reward + (terminal ? 0.0 : GAMMA * v[states.encode(next, player)]);
        int i = (si * A + a) * A + o;
        q[i] = (1 - alpha) * q[i] + alpha * target;

        // новая стратегия и цена состояния — решение матричной игры Q[s, ., .]
        double[][] matrix = new double[A][A];
        for (int x = 0; x < A; x++) {
            for (int y = 0; y < A; y++) matrix[x][y] = q[(si * A + x) * A + y];
        }
        MatrixGameSolver.Solution sol = MatrixGameSolver.solve(matrix);
        System.arraycopy(sol.strategy, 0, pi, si * A, A);
        v[si] = sol.value;
        markVisited(si);
    }

    @Override
    public double[] policy(GameState s, int player) {
        int off = states.encode(s, player) * A;
        return Arrays.copyOfRange(pi, off, off + A);
    }

    /** Цена игры V(s) — гарантированный выигрыш при любом поведении соперника. */
    public double value(GameState s, int player) {
        return v[states.encode(s, player)];
    }
}
