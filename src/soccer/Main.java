package soccer;

import soccer.game.FieldConfig;
import soccer.gui.SoccerApp;
import soccer.sim.Experiment;
import soccer.sim.Match;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;


public final class Main {
    static final long SEED = 2026;
    static final long TEST_STEPS = 100_000;

    private Main() {
    }

    public static void main(String[] args) throws IOException {
        boolean quick = false;
        for (String arg : args) {
            if (arg.equals("--gui")) {
                SoccerApp.main(args);
                return;
            } else if (arg.equals("--quick")) {
                quick = true;
            } else {
                System.err.println("Неизвестный параметр: " + arg + ". Допустимо: --quick, --gui");
                System.exit(2);
            }
        }
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);

        // Шаги обучения: на 5x4 — 1 млн, как у Литтмана; на 7x6 состояний больше, поэтому 10 млн.
        long train5 = quick ? 200_000 : 1_000_000;
        long train7 = quick ? 1_000_000 : 10_000_000;
        long test = quick ? 20_000 : TEST_STEPS;

        long t0 = System.nanoTime();
        FieldConfig small = FieldConfig.classic5x4();
        FieldConfig large = FieldConfig.large7x6FourPlayers();
        List<Experiment.Row> rows5 = Experiment.run(small, train5, test, SEED, out::println);
        List<Experiment.Row> rows7 = Experiment.run(large, train7, test, SEED, out::println);
        double seconds = (System.nanoTime() - t0) / 1e9;

        StringBuilder md = new StringBuilder("# Результаты: футбол, minimax-Q (MR) и Q-обучение (QR)\n\n");
        md.append(String.format(Locale.ROOT, "Время расчёта %.0f с, зерно генератора %d.%n%n", seconds, SEED));
        md.append("Обучение против случайной стратегии: γ = 0.9, explor = 0.2, α убывает от 1 до 0.01.\n");
        md.append(String.format(Locale.ROOT, "Тест: %s шагов, на каждом шаге ничья с вероятностью %.1f. ",
                withSpaces(test), Match.DRAW_PROBABILITY));
        md.append("«Игры» — партии, закончившиеся голом; «% побед» — доля побед среди них.\n\n");
        appendTable(md, small, train5, rows5);
        appendTable(md, large, train7, rows7);

        out.println();
        out.println(md);
        Path file = Path.of("results", "RESULTS.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, md.toString(), StandardCharsets.UTF_8);
        out.println("Отчёт записан в " + file.toAbsolutePath());
    }

    private static void appendTable(StringBuilder md, FieldConfig cfg, long trainSteps, List<Experiment.Row> rows) {
        md.append("## ").append(cfg.name).append("\n\n");
        md.append("Обучение: ").append(withSpaces(trainSteps)).append(" шагов.\n\n");
        md.append("| Тест | Стратегия | Игры | % побед | Победы | Поражения | Ничьи |\n");
        md.append("|---|---|---:|---:|---:|---:|---:|\n");
        for (Experiment.Row r : rows) {
            Match.Result x = r.result;
            md.append(String.format(Locale.ROOT, "| %s | %s | %d | %.1f | %d | %d | %d |%n",
                    r.test, r.strategy, x.games(), x.winPercent(), x.wins, x.losses, x.draws));
        }
        md.append('\n');
    }

    /** 1000000 -> «1 000 000». */
    private static String withSpaces(long n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', ' ');
    }
}
