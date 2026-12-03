package soccer.gui;

import soccer.agent.Agent;
import soccer.agent.Learner;
import soccer.agent.MinimaxQLearner;
import soccer.agent.QLearner;
import soccer.agent.RandomAgent;
import soccer.agent.StateEncoder;
import soccer.game.FieldConfig;
import soccer.game.SoccerGame;
import soccer.sim.Match;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Consumer;

/**
 * Обучение MR и QR для окна. Стратегия обучается против случайной (как в задании) за свою команду
 * и запоминается. Во время обучения 50 раз делается контрольный тест против случайной стратегии
 * (20 000 шагов) — эти точки и есть график обучения.
 */
final class Trainer {
    static final int POINTS = 50;
    static final long CHECK_STEPS = 20_000;
    private static final long SEED = 2026;

    /** Кривая обучения: пары (шагов обучения, % побед в контрольном тесте). */
    static final class Curve {
        final String label;
        final Color color;
        final long steps;
        private final List<double[]> points = new ArrayList<>();

        Curve(String label, Color color, long steps) {
            this.label = label;
            this.color = color;
            this.steps = steps;
        }

        synchronized void add(long step, double winPercent) {
            points.add(new double[]{step, winPercent});
        }

        /** Копия: точки добавляются в потоке обучения, а рисуются в потоке окна. */
        synchronized List<double[]> points() {
            return new ArrayList<>(points);
        }
    }

    private final Map<String, Learner> learners = new HashMap<>();
    private final Map<String, Curve> curves = new LinkedHashMap<>();

    private static String key(FieldConfig cfg, Strategy s, int team, long steps) {
        return cfg.name + '|' + steps + '|' + s + '|' + team;
    }

    synchronized boolean isReady(FieldConfig cfg, Strategy s, int team, long steps) {
        return !s.needsTraining() || learners.containsKey(key(cfg, s, team, steps));
    }

    /** Агент для команды (MR и QR должны быть обучены). */
    synchronized Agent agent(FieldConfig cfg, Strategy s, int team, long steps) {
        return s.needsTraining() ? learners.get(key(cfg, s, team, steps)) : new RandomAgent();
    }

    /** Кривые обучения для поля и числа шагов. */
    synchronized List<Curve> curves(FieldConfig cfg, long steps) {
        List<Curve> list = new ArrayList<>();
        String prefix = cfg.name + '|' + steps + '|';
        curves.forEach((k, c) -> {
            if (k.startsWith(prefix)) list.add(c);
        });
        return list;
    }

    /**
     * Обучает стратегию за команду {@code team} против случайной. После каждой точки графика
     * {@code onPoint} получает строку для показа (вызывается в потоке обучения).
     */
    void train(FieldConfig cfg, Strategy s, int team, long steps, Consumer<String> onPoint) {
        StateEncoder states = new StateEncoder(cfg);
        Learner learner = s == Strategy.MR
                ? new MinimaxQLearner("MR", states, steps)
                : new QLearner("QR", states, steps);
        String who = s.shortName + " за команду " + (team == FieldConfig.TEAM_A ? "A" : "B");
        Curve curve = new Curve(who, color(s, team), steps);
        String key = key(cfg, s, team, steps);
        synchronized (this) {
            curves.put(key, curve);
        }

        SoccerGame game = new SoccerGame(cfg);
        Agent random = new RandomAgent();
        Agent teamA = team == FieldConfig.TEAM_A ? learner : random;
        Agent teamB = team == FieldConfig.TEAM_A ? random : learner;
        Consumer<Long> point = done -> {
            // контрольный тест: только игра, таблица не меняется
            Match.Result r = Match.play(new SoccerGame(cfg), teamA, teamB, CHECK_STEPS, new SplittableRandom(SEED));
            double win = team == FieldConfig.TEAM_A ? r.winPercent() : 100 - r.winPercent();
            curve.add(done, win);
            onPoint.accept(String.format(Locale.forLanguageTag("ru"),
                    "Обучение %s: %,d из %,d шагов\nконтрольный тест: побед %.1f%%\n"
                            + "α = %.3f, посещено состояний %,d из %,d",
                    who, done, steps, win, learner.alpha(), learner.visitedStates(), learner.numStates()));
        };
        point.accept(0L); // до обучения
        Match.train(game, teamA, teamB, team, steps, new SplittableRandom(SEED + 31L * team + s.ordinal()),
                Math.max(1, steps / POINTS), point::accept);
        synchronized (this) {
            learners.put(key, learner);
        }
    }

    static Color color(Strategy s, int team) {
        boolean a = team == FieldConfig.TEAM_A;
        if (s == Strategy.MR) return a ? new Color(0xD8, 0x3A, 0x3A) : new Color(0x2F, 0x6F, 0xD6);
        return a ? new Color(0xE8, 0x90, 0x1C) : new Color(0x1A, 0x9E, 0x8F);
    }
}
