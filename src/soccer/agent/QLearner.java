package soccer.agent;

import soccer.game.Action;
import soccer.game.GameState;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * QR — обычное Q-обучение. Действие соперника считается частью среды:
 * <pre>  Q[s,a] := (1 - alpha) Q[s,a] + alpha (r + gamma max_a' Q[s',a'])</pre>
 * В тесте выбирается действие с наибольшим Q — стратегия детерминированная.
 */
public final class QLearner extends Learner {
    private static final int A = Action.COUNT;

    private final double[] q;

    public QLearner(String name, StateEncoder states, long trainSteps) {
        super(name, states, trainSteps);
        q = new double[states.numStates() * A];
        Arrays.fill(q, 1.0);
    }

    @Override
    public int act(GameState s, int player, SplittableRandom rnd, boolean training) {
        if (training && rnd.nextDouble() < EXPLORE) return rnd.nextInt(A);
        // лучшее действие; если несколько равных (состояние ещё не изучено) — случайное из них
        int off = states.encode(s, player) * A;
        int best = 0, ties = 0;
        for (int a = 0; a < A; a++) {
            if (ties == 0 || q[off + a] > q[off + best] + 1e-12) {
                best = a;
                ties = 1;
            } else if (Math.abs(q[off + a] - q[off + best]) <= 1e-12 && rnd.nextInt(++ties) == 0) {
                best = a;
            }
        }
        return best;
    }

    @Override
    public void update(GameState s, int player, int[] actions, double reward, GameState next, boolean terminal) {
        int si = states.encode(s, player);
        double target = reward + (terminal ? 0.0 : GAMMA * maxQ(states.encode(next, player)));
        int i = si * A + actions[player];
        q[i] = (1 - alpha) * q[i] + alpha * target;
        markVisited(si);
    }

    private double maxQ(int state) {
        double m = q[state * A];
        for (int a = 1; a < A; a++) m = Math.max(m, q[state * A + a]);
        return m;
    }

    /** Жадная стратегия: вероятность 1 у лучшего действия (поровну между равными лучшими). */
    @Override
    public double[] policy(GameState s, int player) {
        int si = states.encode(s, player);
        double m = maxQ(si);
        double[] p = new double[A];
        int count = 0;
        for (int a = 0; a < A; a++) if (Math.abs(q[si * A + a] - m) <= 1e-12) count++;
        for (int a = 0; a < A; a++) if (Math.abs(q[si * A + a] - m) <= 1e-12) p[a] = 1.0 / count;
        return p;
    }

    public double q(GameState s, int player, int action) {
        return q[states.encode(s, player) * A + action];
    }
}
