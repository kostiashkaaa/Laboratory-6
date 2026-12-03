package soccer.sim;

import soccer.agent.Agent;
import soccer.agent.Learner;
import soccer.agent.MinimaxQLearner;
import soccer.agent.QLearner;
import soccer.agent.RandomAgent;
import soccer.agent.StateEncoder;
import soccer.game.FieldConfig;
import soccer.game.SoccerGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.function.Consumer;

/**
 * Эксперимент для одного поля.
 * <ol>
 *   <li>MR и QR обучаются против случайной стратегии.</li>
 *   <li>Тест против случайной стратегии — то, что требует задание.</li>
 *   <li>Тест против «претендента» (как у Литтмана): Q-обучаемый агент учится обыгрывать именно эту,
 *       уже зафиксированную стратегию. Так проверяется худший случай.</li>
 *   <li>Очная встреча MR против QR.</li>
 * </ol>
 */
public final class Experiment {
    private Experiment() {
    }

    /** Строка итоговой таблицы. */
    public static final class Row {
        public final String test;
        public final String strategy;
        public final Match.Result result;

        Row(String test, String strategy, Match.Result result) {
            this.test = test;
            this.strategy = strategy;
            this.result = result;
        }
    }

    public static List<Row> run(FieldConfig cfg, long trainSteps, long testSteps, long seed, Consumer<String> log) {
        SoccerGame game = new SoccerGame(cfg);
        StateEncoder states = new StateEncoder(cfg);
        Agent random = new RandomAgent();
        List<Row> rows = new ArrayList<>();
        log.accept("=== " + cfg.name + ", состояний в таблице: " + states.numStates() + " ===");

        // 1. Обучение против случайной стратегии
        MinimaxQLearner mr = new MinimaxQLearner("MR", states, trainSteps);
        QLearner qr = new QLearner("QR", states, trainSteps);
        QLearner qrB = new QLearner("QR", states, trainSteps); // QR за команду B — для встречи MR против QR
        train(game, mr, random, FieldConfig.TEAM_A, trainSteps, rng(cfg, seed, 1), log);
        train(game, qr, random, FieldConfig.TEAM_A, trainSteps, rng(cfg, seed, 2), log);
        train(game, random, qrB, FieldConfig.TEAM_B, trainSteps, rng(cfg, seed, 4), log);

        // 2. Против случайной стратегии
        rows.add(new Row("против случайной", "MR", Match.play(game, mr, random, testSteps, rng(cfg, seed, 11))));
        rows.add(new Row("против случайной", "QR", Match.play(game, qr, random, testSteps, rng(cfg, seed, 12))));

        // 3. Против претендента: он обучается против зафиксированной MR (или QR)
        QLearner chMr = new QLearner("претендент", states, trainSteps);
        QLearner chQr = new QLearner("претендент", states, trainSteps);
        train(game, mr, chMr, FieldConfig.TEAM_B, trainSteps, rng(cfg, seed, 21), log);
        train(game, qr, chQr, FieldConfig.TEAM_B, trainSteps, rng(cfg, seed, 22), log);
        rows.add(new Row("против претендента", "MR", Match.play(game, mr, chMr, testSteps, rng(cfg, seed, 15))));
        rows.add(new Row("против претендента", "QR", Match.play(game, qr, chQr, testSteps, rng(cfg, seed, 16))));

        // 4. MR против QR
        rows.add(new Row("MR против QR", "MR", Match.play(game, mr, qrB, testSteps, rng(cfg, seed, 17))));

        for (Row r : rows) {
            log.accept(String.format(Locale.ROOT, "  %-20s %s: игр %6d, побед %6.2f%%",
                    r.test, r.strategy, r.result.games(), r.result.winPercent()));
        }
        return rows;
    }

    private static void train(SoccerGame game, Agent teamA, Agent teamB, int learnerTeam, long steps,
                              SplittableRandom rnd, Consumer<String> log) {
        long t0 = System.nanoTime();
        Learner learner = (Learner) (learnerTeam == FieldConfig.TEAM_A ? teamA : teamB);
        Agent other = learnerTeam == FieldConfig.TEAM_A ? teamB : teamA;
        Match.train(game, teamA, teamB, learnerTeam, steps, rnd);
        log.accept(String.format(Locale.ROOT, "  обучен %s (команда %s) против «%s»: %,d шагов, посещено состояний %,d, "
                        + "%.1f c", learner.name(), learnerTeam == FieldConfig.TEAM_A ? "A" : "B", other.name(), steps,
                learner.visitedStates(), (System.nanoTime() - t0) / 1e9));
    }

    /** Свой генератор случайных чисел для каждого этапа — результаты воспроизводимы. */
    private static SplittableRandom rng(FieldConfig cfg, long seed, int stream) {
        return new SplittableRandom(seed * 1_000_003L + stream * 7919L + cfg.name.hashCode());
    }
}
