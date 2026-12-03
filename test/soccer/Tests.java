package soccer;

import soccer.agent.Agent;
import soccer.agent.MinimaxQLearner;
import soccer.agent.QLearner;
import soccer.agent.RandomAgent;
import soccer.agent.StateEncoder;
import soccer.game.Action;
import soccer.game.FieldConfig;
import soccer.game.GameState;
import soccer.game.SoccerGame;
import soccer.lp.MatrixGameSolver;
import soccer.sim.Match;

import java.util.HashSet;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Основные проверки: правила игры, решение матричной игры, формулы обучения, тестирование.
 * Запуск: java -cp ... soccer.Tests (код возврата 1, если есть ошибки).
 */
public final class Tests {
    private static final int N = Action.NORTH.ordinal(), S = Action.SOUTH.ordinal(), W = Action.WEST.ordinal(),
            E = Action.EAST.ordinal(), STAND = Action.STAND.ordinal();
    private static final FieldConfig CFG = FieldConfig.classic5x4();
    private static final SoccerGame GAME = new SoccerGame(CFG);
    private static int failed;

    public static void main(String[] args) {
        test("Правила: ходы, стенки, столкновение (мяч переходит к стоящему игроку)", () -> {
            GameState s = state(0, 1, 2, 1, 1); // A в (1,2) с мячом, B в (1,1)
            GAME.stepInOrder(s, new int[]{N, STAND}, new int[]{0, 1});
            check(s.pos[0] == CFG.cell(0, 2), "A сходил на север");
            GAME.stepInOrder(s, new int[]{N, STAND}, new int[]{0, 1});
            check(s.pos[0] == CFG.cell(0, 2), "стенка сверху: A остался на месте");
            s = state(0, 1, 2, 1, 1);
            GAME.stepInOrder(s, new int[]{W, STAND}, new int[]{0, 1});
            check(s.pos[0] == CFG.cell(1, 2) && s.ballOwner == 1, "A врезался в B: остался на месте, мяч у B");
        });

        test("Правила: гол только с мячом, в ворота соперника и в строках ворот; после гола ходы не выполняются", () -> {
            check(GAME.stepInOrder(state(0, 1, 0, 3, 4), new int[]{W, STAND}, new int[]{0, 1}) == FieldConfig.TEAM_A,
                    "A с мячом в левые ворота (ворота B) — гол");
            check(GAME.stepInOrder(state(0, 0, 0, 3, 4), new int[]{W, STAND}, new int[]{0, 1}) == SoccerGame.NO_GOAL,
                    "строка 0 — не ворота");
            check(GAME.stepInOrder(state(1, 1, 0, 3, 4), new int[]{W, STAND}, new int[]{0, 1}) == SoccerGame.NO_GOAL,
                    "без мяча — не гол");
            check(GAME.stepInOrder(state(0, 1, 4, 3, 0), new int[]{E, STAND}, new int[]{0, 1}) == SoccerGame.NO_GOAL,
                    "A в правые (свои) ворота — не гол");
            GameState s = state(0, 1, 0, 2, 1);
            GAME.stepInOrder(s, new int[]{W, N}, new int[]{0, 1});
            check(s.pos[1] == CFG.cell(2, 1), "после гола ход B не выполнен");
        });

        test("Правила: начальная расстановка как на рисунке 1, мяч у случайного игрока", () -> {
            SplittableRandom rnd = new SplittableRandom(1);
            int ballA = 0;
            for (int i = 0; i < 10_000; i++) {
                GameState s = GAME.newState(rnd);
                check(s.pos[0] == CFG.cell(1, 3) && s.pos[1] == CFG.cell(2, 1), "начальные клетки");
                if (s.ballOwner == 0) ballA++;
            }
            check(Math.abs(ballA - 5000) < 300, "мяч у A примерно в половине случаев: " + ballA);
        });

        test("Матричная игра: «орлянка», «камень-ножницы-бумага», игра 2x2, седловая точка", () -> {
            MatrixGameSolver.Solution s = MatrixGameSolver.solve(new double[][]{{1, -1}, {-1, 1}});
            check(near(s.value, 0) && near(s.strategy[0], 0.5), "орлянка: цена 0, стратегия (1/2, 1/2)");
            s = MatrixGameSolver.solve(new double[][]{{0, -1, 1}, {1, 0, -1}, {-1, 1, 0}});
            check(near(s.value, 0) && near(s.strategy[0], 1 / 3.0) && near(s.strategy[2], 1 / 3.0),
                    "камень-ножницы-бумага: стратегия (1/3, 1/3, 1/3)");
            s = MatrixGameSolver.solve(new double[][]{{2, -1}, {-1, 1}});
            check(near(s.value, 0.2) && near(s.strategy[0], 0.4), "игра 2x2: цена 1/5, стратегия (2/5, 3/5)");
            s = MatrixGameSolver.solve(new double[][]{{3, 1}, {4, 2}});
            check(near(s.value, 2) && near(s.strategy[1], 1), "седловая точка: всегда вторая строка, цена 2");
        });

        test("Состояния: на поле 5x4 ровно 760 различных состояний, как у Литтмана", () -> {
            StateEncoder enc = new StateEncoder(CFG);
            Set<Integer> seen = new HashSet<>();
            for (int a = 0; a < 20; a++) {
                for (int b = 0; b < 20; b++) {
                    if (a == b) continue;
                    for (int ball = 0; ball < 2; ball++) seen.add(enc.encode(state(ball, a / 5, a % 5, b / 5, b % 5), 0));
                }
            }
            check(seen.size() == 760, "различных номеров: " + seen.size());
        });

        test("Q-обучение: Q[s,a] := (1 - alpha) Q[s,a] + alpha (r + gamma max Q[s',.])", () -> {
            QLearner q = new QLearner("QR", new StateEncoder(CFG), 1000);
            GameState s = state(0, 1, 2, 2, 2), next = state(0, 1, 1, 2, 2);
            q.update(s, 0, new int[]{W, STAND}, 0.0, next, false); // alpha = 1: Q = 0 + 0.9 * 1
            check(near(q.q(s, 0, W), 0.9), "после обновления Q = 0.9");
            q.update(next, 0, new int[]{W, STAND}, 1.0, next, true); // гол: Q = 1
            check(near(q.q(next, 0, W), 1.0), "терминальный переход: Q = r");
        });

        test("Minimax-Q: после обновления V(s) равна цене матричной игры Q[s,.,.]", () -> {
            MinimaxQLearner mr = new MinimaxQLearner("MR", new StateEncoder(CFG), 1000);
            GameState s = state(0, 1, 2, 2, 2);
            mr.update(s, 0, new int[]{W, E}, -1.0, s, true); // Q[s,W,E] = -1, остальные = 1
            // строке W соперник отвечает E и получает -1, поэтому W не выбирается, цена = 1
            check(near(mr.value(s, 0), 1.0) && near(mr.policy(s, 0)[W], 0), "цена 1, действие W не выбирается");
            double sum = 0;
            for (double p : mr.policy(s, 0)) sum += p;
            check(near(sum, 1), "сумма вероятностей = 1");
        });

        test("Тест: ничья с вероятностью 0.1, случайная против случайной ≈ 50%", () -> {
            Agent stand = new Agent() {
                public int act(GameState s, int p, SplittableRandom r, boolean t) {
                    return STAND;
                }

                public String name() {
                    return "стоит";
                }
            };
            Match.Result r = Match.play(GAME, stand, stand, 100_000, new SplittableRandom(1));
            check(r.games() == 0 && Math.abs(r.draws - 10_000) < 500, "≈10 000 ничьих за 100 000 шагов: " + r.draws);
            r = Match.play(GAME, new RandomAgent(), new RandomAgent(), 1_000_000, new SplittableRandom(2));
            check(Math.abs(r.winPercent() - 50) < 5, "случайная против случайной: " + r.winPercent());
        });

        test("Обучение 5x4 (1 млн шагов): MR и QR обыгрывают случайную, претендент обыгрывает QR", () -> {
            StateEncoder enc = new StateEncoder(CFG);
            Agent random = new RandomAgent();
            MinimaxQLearner mr = new MinimaxQLearner("MR", enc, 1_000_000);
            QLearner qr = new QLearner("QR", enc, 1_000_000);
            Match.train(GAME, mr, random, FieldConfig.TEAM_A, 1_000_000, new SplittableRandom(10));
            Match.train(GAME, qr, random, FieldConfig.TEAM_A, 1_000_000, new SplittableRandom(11));
            double mrWin = Match.play(GAME, mr, random, 50_000, new SplittableRandom(12)).winPercent();
            double qrWin = Match.play(GAME, qr, random, 50_000, new SplittableRandom(13)).winPercent();
            check(mrWin > 95 && qrWin > 95, "против случайной: MR " + mrWin + "%, QR " + qrWin + "%");

            QLearner chQr = new QLearner("претендент", enc, 1_000_000);
            Match.train(GAME, qr, chQr, FieldConfig.TEAM_B, 1_000_000, new SplittableRandom(14));
            double qrVsCh = Match.play(GAME, qr, chQr, 50_000, new SplittableRandom(15)).winPercent();
            QLearner chMr = new QLearner("претендент", enc, 1_000_000);
            Match.train(GAME, mr, chMr, FieldConfig.TEAM_B, 1_000_000, new SplittableRandom(16));
            double mrVsCh = Match.play(GAME, mr, chMr, 50_000, new SplittableRandom(17)).winPercent();
            check(qrVsCh < 5, "QR против претендента: " + qrVsCh + "%");
            check(mrVsCh > qrVsCh + 10, "MR устойчивее к претенденту: " + mrVsCh + "%");
        });

        test("Поле 7x6, 2 на 2: случайная против случайной ≈ 50% (расстановка симметрична)", () -> {
            SoccerGame g = new SoccerGame(FieldConfig.large7x6FourPlayers());
            Match.Result r = Match.play(g, new RandomAgent(), new RandomAgent(), 3_000_000, new SplittableRandom(3));
            check(r.games() > 1000 && Math.abs(r.winPercent() - 50) < 6, "побед A: " + r.winPercent() + "%");
        });

        System.out.println(failed == 0 ? "\nВсе тесты пройдены." : "\nОшибок: " + failed);
        if (failed > 0) System.exit(1);
    }

    /** Поле 5x4: мяч у игрока ball, A в (ar, ac), B в (br, bc). */
    private static GameState state(int ball, int ar, int ac, int br, int bc) {
        GameState s = new GameState(2);
        s.pos[0] = CFG.cell(ar, ac);
        s.pos[1] = CFG.cell(br, bc);
        s.ballOwner = ball;
        return s;
    }

    private interface Body {
        void run();
    }

    private static void test(String name, Body body) {
        try {
            body.run();
            System.out.println("  OK    " + name);
        } catch (RuntimeException e) {
            failed++;
            System.out.println("  FAIL  " + name + "\n        " + e.getMessage());
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }
}
