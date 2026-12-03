package soccer.agent;

import soccer.game.GameState;

/**
 * Общая часть MR и QR. Параметры из статьи Литтмана:
 * gamma = 0.9, при обучении с вероятностью explor = 0.2 действие случайное,
 * скорость обучения alpha убывает экспоненциально от 1 до 0.01 к концу обучения.
 * Один агент управляет всеми игроками своей команды (в игре 2 на 2 таблица общая).
 */
public abstract class Learner implements Agent {
    public static final double GAMMA = 0.9;
    public static final double EXPLORE = 0.2;

    protected final StateEncoder states;
    private final String name;
    protected double alpha = 1.0;
    private final double decay;
    private final boolean[] visited;
    private int visitedCount;

    protected Learner(String name, StateEncoder states, long trainSteps) {
        this.name = name;
        this.states = states;
        this.decay = Math.pow(10.0, Math.log10(0.01) / trainSteps); // за trainSteps шагов alpha: 1 -> 0.01
        this.visited = new boolean[states.numStates()];
    }

    /** Обновление таблицы по переходу s -> next. terminal = на этом шаге был гол (тогда V(next) = 0). */
    public abstract void update(GameState s, int player, int[] actions, double reward, GameState next,
                                boolean terminal);

    /** Вероятности пяти действий, с которыми агент играет в тесте. */
    public abstract double[] policy(GameState s, int player);

    /** Вызывается один раз за шаг игры: уменьшает скорость обучения. */
    public void endStep() {
        alpha *= decay;
    }

    protected void markVisited(int state) {
        if (!visited[state]) {
            visited[state] = true;
            visitedCount++;
        }
    }

    public double alpha() {
        return alpha;
    }

    public int visitedStates() {
        return visitedCount;
    }

    public int numStates() {
        return states.numStates();
    }

    @Override
    public String name() {
        return name;
    }
}
