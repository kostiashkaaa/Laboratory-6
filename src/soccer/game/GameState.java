package soccer.game;

/** Состояние игры: клетки всех игроков и номер игрока, у которого мяч. */
public final class GameState {
    public final int[] pos;
    public int ballOwner;

    public GameState(int numPlayers) {
        this.pos = new int[numPlayers];
    }

    public GameState copy() {
        GameState s = new GameState(pos.length);
        s.copyFrom(this);
        return s;
    }

    public void copyFrom(GameState other) {
        System.arraycopy(other.pos, 0, pos, 0, pos.length);
        ballOwner = other.ballOwner;
    }

    /** Номер игрока в клетке или -1, если клетка свободна. */
    public int occupant(int cell) {
        for (int i = 0; i < pos.length; i++) {
            if (pos[i] == cell) return i;
        }
        return -1;
    }
}
