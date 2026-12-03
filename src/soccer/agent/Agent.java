package soccer.agent;

import soccer.game.GameState;

import java.util.SplittableRandom;

/**
 * Стратегия, управляющая одним или несколькими игроками одной команды.
 */
public interface Agent {
    /**
     * Выбор действия для игрока {@code player}.
     *
     * @param training true — режим обучения (с исследованием), false — режим тестирования
     * @return индекс действия {@link soccer.game.Action}
     */
    int act(GameState s, int player, SplittableRandom rnd, boolean training);

    String name();
}
