package soccer.sim;

import soccer.agent.Agent;
import soccer.agent.Learner;
import soccer.game.FieldConfig;
import soccer.game.GameState;
import soccer.game.SoccerGame;

import java.util.SplittableRandom;
import java.util.function.LongConsumer;

/** Обучение и тестирование: команда A против команды B. Один агент управляет всеми игроками команды. */
public final class Match {
    /** Вероятность ничьей на каждом шаге теста (имитирует дисконтирование gamma = 0.9). */
    public static final double DRAW_PROBABILITY = 0.1;

    private Match() {
    }

    /**
     * Обучение: {@code steps} шагов игры, обновляется только команда {@code learnerTeam}
     * (вторая команда играет своей стратегией без изменений). После гола — начальная расстановка.
     * Если {@code callback} не null, он вызывается каждые {@code every} шагов (точки графика обучения).
     */
    public static void train(SoccerGame game, Agent teamA, Agent teamB, int learnerTeam, long steps,
                             SplittableRandom rnd, long every, LongConsumer callback) {
        FieldConfig cfg = game.config();
        Agent[] agents = {teamA, teamB};
        Learner learner = (Learner) agents[learnerTeam];
        GameState s = game.newState(rnd);
        GameState prev = new GameState(cfg.numPlayers());
        int[] actions = new int[cfg.numPlayers()];

        for (long step = 1; step <= steps; step++) {
            for (int p = 0; p < actions.length; p++) {
                int team = cfg.teamOf(p);
                actions[p] = agents[team].act(s, p, rnd, team == learnerTeam);
            }
            prev.copyFrom(s);
            int scorer = game.step(s, actions, rnd);
            boolean goal = scorer != SoccerGame.NO_GOAL;
            double reward = !goal ? 0.0 : (scorer == learnerTeam ? 1.0 : -1.0);
            for (int p = 0; p < actions.length; p++) {
                if (cfg.teamOf(p) == learnerTeam) learner.update(prev, p, actions, reward, s, goal);
            }
            learner.endStep();
            if (goal) game.reset(s, rnd);
            if (callback != null && step % every == 0) callback.accept(step);
        }
    }

    public static void train(SoccerGame game, Agent teamA, Agent teamB, int learnerTeam, long steps,
                             SplittableRandom rnd) {
        train(game, teamA, teamB, learnerTeam, steps, rnd, 1, null);
    }

    /**
     * Тестирование, как в задании: {@code steps} шагов; на каждом шаге без гола партия с вероятностью
     * 0.1 объявляется ничьей. После гола или ничьей — начальная расстановка.
     */
    public static Result play(SoccerGame game, Agent teamA, Agent teamB, long steps, SplittableRandom rnd) {
        FieldConfig cfg = game.config();
        Agent[] agents = {teamA, teamB};
        GameState s = game.newState(rnd);
        int[] actions = new int[cfg.numPlayers()];
        long winsA = 0, winsB = 0, draws = 0;
        for (long step = 0; step < steps; step++) {
            for (int p = 0; p < actions.length; p++) actions[p] = agents[cfg.teamOf(p)].act(s, p, rnd, false);
            int scorer = game.step(s, actions, rnd);
            if (scorer == FieldConfig.TEAM_A) {
                winsA++;
                game.reset(s, rnd);
            } else if (scorer == FieldConfig.TEAM_B) {
                winsB++;
                game.reset(s, rnd);
            } else if (rnd.nextDouble() < DRAW_PROBABILITY) {
                draws++;
                game.reset(s, rnd);
            }
        }
        return new Result(winsA, winsB, draws);
    }

    /** Итог теста с точки зрения команды A. */
    public static final class Result {
        public final long wins;
        public final long losses;
        public final long draws;

        public Result(long wins, long losses, long draws) {
            this.wins = wins;
            this.losses = losses;
            this.draws = draws;
        }

        /** «Игры» — партии, закончившиеся голом (как в таблице у Литтмана). */
        public long games() {
            return wins + losses;
        }

        public double winPercent() {
            return games() == 0 ? 0.0 : 100.0 * wins / games();
        }
    }
}
