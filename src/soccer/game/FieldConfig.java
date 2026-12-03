package soccer.game;

/**
 * Поле и состав игроков.
 * <p>
 * Клетки нумеруются построчно: cell = row * width + col, строка 0 — верхняя.
 * Ворота находятся за краем поля в строках goalTop..goalBottom: команда A забивает в левые ворота,
 * команда B — в правые.
 */
public final class FieldConfig {
    public static final int TEAM_A = 0;
    public static final int TEAM_B = 1;

    public final String name;
    public final int width;
    public final int height;
    public final int goalTop;
    public final int goalBottom;
    private final int[] team;       // команда каждого игрока
    private final int[] startCell;  // начальная клетка каждого игрока
    private final String[] names;   // A, B или A1, A2, B1, B2

    private FieldConfig(String name, int width, int height, int goalTop, int goalBottom,
                        int[] team, int[][] startRowCol, String[] names) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.goalTop = goalTop;
        this.goalBottom = goalBottom;
        this.team = team;
        this.names = names;
        this.startCell = new int[team.length];
        for (int i = 0; i < team.length; i++) startCell[i] = cell(startRowCol[i][0], startRowCol[i][1]);
    }

    /** Исходная постановка: поле 5x4, 1 на 1, расстановка как на рисунке 1. */
    public static FieldConfig classic5x4() {
        return new FieldConfig("Поле 5x4, 2 игрока (1 на 1)", 5, 4, 1, 2,
                new int[]{TEAM_A, TEAM_B},
                new int[][]{{1, 3}, {2, 1}},
                new String[]{"A", "B"});
    }

    /** Расширенное задание: поле 7x6, 4 игрока (2 на 2). Расстановка центрально-симметрична. */
    public static FieldConfig large7x6FourPlayers() {
        return new FieldConfig("Поле 7x6, 4 игрока (2 на 2)", 7, 6, 2, 3,
                new int[]{TEAM_A, TEAM_A, TEAM_B, TEAM_B},
                new int[][]{{1, 4}, {4, 4}, {4, 2}, {1, 2}},
                new String[]{"A1", "A2", "B1", "B2"});
    }

    public int numPlayers() {
        return team.length;
    }

    public int numCells() {
        return width * height;
    }

    public int teamOf(int player) {
        return team[player];
    }

    public int startCell(int player) {
        return startCell[player];
    }

    public String playerName(int player) {
        return names[player];
    }

    public int cell(int row, int col) {
        return row * width + col;
    }

    public int row(int cell) {
        return cell / width;
    }

    public int col(int cell) {
        return cell % width;
    }

    public boolean inside(int row, int col) {
        return row >= 0 && row < height && col >= 0 && col < width;
    }

    public boolean isGoalRow(int row) {
        return row >= goalTop && row <= goalBottom;
    }

    /** Столбец ворот, в которые забивает команда (за краем поля): -1 для A, width для B. */
    public int scoringCol(int team) {
        return team == TEAM_A ? -1 : width;
    }
}
