package soccer.game;

/**
 * Пять действий игрока: С, Ю, В, З и «остановиться».
 * Строка 0 — верхняя, поэтому «север» уменьшает номер строки.
 */
public enum Action {
    NORTH(-1, 0, "С"),
    SOUTH(1, 0, "Ю"),
    EAST(0, 1, "В"),
    WEST(0, -1, "З"),
    STAND(0, 0, "Стоп");

    /** Число действий одного игрока. */
    public static final int COUNT = 5;
    private static final Action[] VALUES = values();

    public final int dRow;
    public final int dCol;
    public final String label;

    Action(int dRow, int dCol, String label) {
        this.dRow = dRow;
        this.dCol = dCol;
        this.label = label;
    }

    public static Action of(int index) {
        return VALUES[index];
    }
}
