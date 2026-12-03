package soccer.agent;

import soccer.game.FieldConfig;
import soccer.game.GameState;

/**
 * Номер состояния в таблице с точки зрения игрока.
 * <p>
 * Состояние = (своя клетка, клетка соперника, у кого мяч). «Соперник» — тот, против кого ведётся
 * минимаксная игра: владелец мяча, если мяч у чужой команды, иначе ближайший соперник.
 * <ul>
 *   <li>1 на 1: соперник один, мяч у меня или у него — 20 * 20 * 2 = 800 номеров на поле 5x4
 *       (из них 760 возможных: два игрока не стоят в одной клетке), как у Литтмана;</li>
 *   <li>2 на 2: мяч у меня, у соперника или у партнёра — 42 * 42 * 3 = 5 292 номера на поле 7x6.
 *       Точное состояние 2 на 2 (≈10,7 млн вариантов) за разумное время не обучить, поэтому остальные
 *       игроки в номер состояния не входят.</li>
 * </ul>
 */
public final class StateEncoder {
    private final FieldConfig cfg;
    private final int cells;
    private final int ballSlots;

    public StateEncoder(FieldConfig cfg) {
        this.cfg = cfg;
        this.cells = cfg.numCells();
        this.ballSlots = cfg.numPlayers() == 2 ? 2 : 3;
    }

    public int numStates() {
        return cells * cells * ballSlots;
    }

    public int encode(GameState s, int player) {
        int opp = opponent(s, player);
        int ball = s.ballOwner == player ? 0 : (s.ballOwner == opp ? 1 : 2);
        return (s.pos[player] * cells + s.pos[opp]) * ballSlots + ball;
    }

    /** Соперник для минимакса: владелец мяча из чужой команды, иначе ближайший соперник. */
    public int opponent(GameState s, int player) {
        int myTeam = cfg.teamOf(player);
        if (cfg.teamOf(s.ballOwner) != myTeam) return s.ballOwner;
        int r = cfg.row(s.pos[player]), c = cfg.col(s.pos[player]);
        int best = -1, bestDist = Integer.MAX_VALUE;
        for (int j = 0; j < s.pos.length; j++) {
            if (cfg.teamOf(j) == myTeam) continue;
            int d = Math.abs(cfg.row(s.pos[j]) - r) + Math.abs(cfg.col(s.pos[j]) - c);
            if (d < bestDist) {
                bestDist = d;
                best = j;
            }
        }
        return best;
    }
}
