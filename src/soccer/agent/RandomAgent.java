package soccer.agent;

import soccer.game.Action;
import soccer.game.GameState;

import java.util.SplittableRandom;

/** Случайная стратегия: каждое из 5 действий с вероятностью 1/5. */
public final class RandomAgent implements Agent {
    @Override
    public int act(GameState s, int player, SplittableRandom rnd, boolean training) {
        return rnd.nextInt(Action.COUNT);
    }

    @Override
    public String name() {
        return "Случайная";
    }
}
