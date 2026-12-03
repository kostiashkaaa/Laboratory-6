package soccer.game;

import java.util.SplittableRandom;

/**
 * Правила игры «футбол» (марковская игра Литтмана).
 * <ul>
 *   <li>Все игроки выбирают действия одновременно, затем ходы выполняются по одному в случайном порядке.</li>
 *   <li>Ход в клетку, занятую другим игроком, не выполняется; если ходящий владел мячом, мяч переходит
 *       к неподвижному игроку (тому, в кого он врезался). Если мяч был у неподвижного, он у него и остаётся.</li>
 *   <li>Ход за пределы поля не выполняется — кроме случая, когда игрок с мячом входит в ворота соперника
 *       (A — в левые ворота B, B — в правые ворота A) в строках ворот. Тогда его команда получает очко, партия заканчивается.</li>
 *   <li>Попытка войти в свои ворота или в ворота без мяча считается ударом о стенку (игрок стоит на месте).</li>
 *   <li>После гола поле возвращается в начальную конфигурацию, мяч получает случайный игрок.</li>
 * </ul>
 */
public final class SoccerGame {
    /** Возвращается из {@link #step}, если гола не было. */
    public static final int NO_GOAL = -1;

    private final FieldConfig cfg;
    private final int[] order;

    public SoccerGame(FieldConfig cfg) {
        this.cfg = cfg;
        this.order = new int[cfg.numPlayers()];
    }

    public FieldConfig config() {
        return cfg;
    }

    public GameState newState(SplittableRandom rnd) {
        GameState s = new GameState(cfg.numPlayers());
        reset(s, rnd);
        return s;
    }

    /** Начальная расстановка, мяч у случайного игрока. */
    public void reset(GameState s, SplittableRandom rnd) {
        for (int i = 0; i < cfg.numPlayers(); i++) {
            s.pos[i] = cfg.startCell(i);
        }
        s.ballOwner = rnd.nextInt(cfg.numPlayers());
    }

    /**
     * Выполняет один шаг игры: действия всех игроков в случайном порядке.
     *
     * @return номер забившей команды или {@link #NO_GOAL}
     */
    public int step(GameState s, int[] actions, SplittableRandom rnd) {
        int n = cfg.numPlayers();
        for (int i = 0; i < n; i++) order[i] = i;
        for (int i = n - 1; i > 0; i--) { // тасование Фишера — Йетса
            int j = rnd.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        return stepInOrder(s, actions, order);
    }

    /** Шаг с заданным порядком ходов (детерминированно, используется в тестах). */
    public int stepInOrder(GameState s, int[] actions, int[] moveOrder) {
        for (int p : moveOrder) {
            int goal = move(s, p, Action.of(actions[p]));
            if (goal != NO_GOAL) {
                return goal; // партия окончена, оставшиеся ходы не выполняются
            }
        }
        return NO_GOAL;
    }

    private int move(GameState s, int p, Action a) {
        if (a == Action.STAND) return NO_GOAL;
        int r = cfg.row(s.pos[p]) + a.dRow;
        int c = cfg.col(s.pos[p]) + a.dCol;
        if (!cfg.inside(r, c)) {
            int team = cfg.teamOf(p);
            if (s.ballOwner == p && cfg.isGoalRow(r) && c == cfg.scoringCol(team)) {
                return team;
            }
            return NO_GOAL; // стенка
        }
        int target = cfg.cell(r, c);
        int other = s.occupant(target);
        if (other >= 0) {
            if (s.ballOwner == p) {
                s.ballOwner = other; // мяч переходит к неподвижному игроку
            }
            return NO_GOAL;
        }
        s.pos[p] = target;
        return NO_GOAL;
    }
}
