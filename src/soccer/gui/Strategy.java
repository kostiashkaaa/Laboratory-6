package soccer.gui;

/** Стратегии, которые можно выбрать для команды в окне. */
enum Strategy {
    MR("MR (minimax-Q)", "MR"),
    QR("QR (Q-обучение)", "QR"),
    RANDOM("Случайная", "Случайная");

    final String label;
    final String shortName;

    Strategy(String label, String shortName) {
        this.label = label;
        this.shortName = shortName;
    }

    /** MR и QR перед игрой нужно обучить. */
    boolean needsTraining() {
        return this != RANDOM;
    }

    @Override
    public String toString() {
        return label;
    }
}
