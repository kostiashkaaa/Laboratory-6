package soccer.gui;

import soccer.agent.Agent;
import soccer.game.Action;
import soccer.game.FieldConfig;
import soccer.game.GameState;
import soccer.game.SoccerGame;
import soccer.sim.Match;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

/**
 * Графическое окно: выбор поля и стратегий, обучение с графиком, анимированная партия,
 * тест на 100 000 шагов (как в задании).
 * Запуск: {@code java -jar dist/laba6.jar --gui}.
 */
public final class SoccerApp {
    private static final FieldConfig[] FIELDS = {FieldConfig.classic5x4(), FieldConfig.large7x6FourPlayers()};
    private static final String[] FIELD_NAMES = {"5×4, 1 на 1", "7×6, 2 на 2 (4 игрока)"};
    private static final long[] DEFAULT_STEPS = {1_000_000, 10_000_000};
    private static final long TEST_STEPS = 100_000;

    private final Trainer trainer = new Trainer();
    private final JFrame frame = new JFrame("Футбол: minimax-Q (MR) и Q-обучение (QR)");

    // настройка и кнопки (слева)
    private final JComboBox<String> fieldBox = new JComboBox<>(FIELD_NAMES);
    private final JComboBox<Strategy> teamABox = new JComboBox<>(Strategy.values());
    private final JComboBox<Strategy> teamBBox = new JComboBox<>(Strategy.values());
    private final JSpinner stepsSpinner = new JSpinner(new SpinnerNumberModel(
            Long.valueOf(1_000_000), Long.valueOf(10_000), Long.valueOf(100_000_000), Long.valueOf(100_000)));
    private final JButton trainButton = new JButton("Обучить");
    private final JButton playButton = new JButton("▶ Играть");
    private final JButton stepButton = new JButton("Шаг");
    private final JButton testButton = new JButton("Тест: 100 000 шагов");
    private final JSlider speed = new JSlider(1, 20, 4);
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JTextArea status = textArea(5);

    // поле и график (в центре)
    private final JTabbedPane centerTabs = new JTabbedPane();
    private final FieldPanel field = new FieldPanel();
    private final LearningChart chart = new LearningChart();
    private final JLabel scoreLabel = new JLabel(" ", JLabel.CENTER);

    // журнал и результаты тестов (внизу)
    private final JTextArea log = new JTextArea();
    private final DefaultTableModel results = new DefaultTableModel(
            new Object[]{"Поле", "Команда A", "Команда B", "Игр", "% побед A", "Победы A", "Победы B", "Ничьи"}, 0);
    private final JTabbedPane bottomTabs = new JTabbedPane();

    // текущая партия
    private SoccerGame game;           // null — партия ещё не начата
    private Agent[] agents;
    private GameState state;
    private final SplittableRandom rnd = new SplittableRandom(1);
    private boolean gameOver;          // был гол или ничья: следующий шаг — начальная расстановка
    private GameState lastBefore;      // позиция перед последним ходом
    private int[] lastActions;         // действия последнего хода (null после расстановки)
    private int goalsA, goalsB, draws, steps;

    private boolean playing, busy, animating;
    private long animStart, animMs = 300, nextStepAt;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // остаётся стандартное оформление
            }
            new SoccerApp().frame.setVisible(true);
        });
    }

    SoccerApp() {
        buildUi();
        fieldBox.addActionListener(e -> {
            stepsSpinner.setValue(DEFAULT_STEPS[fieldBox.getSelectedIndex()]);
            setupChanged();
        });
        teamABox.addActionListener(e -> setupChanged());
        teamBBox.addActionListener(e -> setupChanged());
        stepsSpinner.addChangeListener(e -> setupChanged());
        trainButton.addActionListener(e -> trainIfNeeded(null));
        playButton.addActionListener(e -> {
            if (playing) {
                setPlaying(false);
            } else {
                trainIfNeeded(() -> setPlaying(true));
            }
        });
        stepButton.addActionListener(e -> trainIfNeeded(() -> {
            setPlaying(false);
            doStep();
        }));
        testButton.addActionListener(e -> trainIfNeeded(this::runTest));
        new Timer(15, e -> tick()).start();
        setupChanged();
    }

    JFrame frame() {
        return frame;
    }

    // ---------------------------------------------------------------- построение окна

    private void buildUi() {
        teamABox.setSelectedItem(Strategy.MR);
        teamBBox.setSelectedItem(Strategy.RANDOM);
        stepsSpinner.setEditor(new JSpinner.NumberEditor(stepsSpinner, "#,##0"));

        JPanel setup = new JPanel(new GridLayout(0, 2, 6, 4));
        setup.add(new JLabel("Поле"));
        setup.add(fieldBox);
        setup.add(new JLabel("Команда A (красные)"));
        setup.add(teamABox);
        setup.add(new JLabel("Команда B (синие)"));
        setup.add(teamBBox);
        setup.add(new JLabel("Шагов обучения"));
        setup.add(stepsSpinner);
        JPanel gameButtons = new JPanel(new GridLayout(1, 2, 4, 0));
        gameButtons.add(playButton);
        gameButtons.add(stepButton);
        JPanel left = column(
                titled("Настройка", setup),
                titled("Обучение против случайной", column(trainButton, progress, status)),
                titled("Партия", column(gameButtons, new JLabel("Скорость, шагов в секунду"), speed)),
                titled("Тестирование", column(testButton,
                        new JLabel("<html>Как в задании: ничья с вероятностью 0.1 на шаг.</html>"))));
        left.setPreferredSize(new Dimension(340, 10));

        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 20f));
        JPanel fieldTab = new JPanel(new BorderLayout());
        fieldTab.add(scoreLabel, BorderLayout.NORTH);
        fieldTab.add(field, BorderLayout.CENTER);
        JTextArea chartHint = textArea(3);
        chartHint.setText("Во время обучения стратегия 50 раз проходит контрольный тест против случайной "
                + "(20 000 шагов). Точка на графике — процент побед в этом тесте. До обучения стратегия играет "
                + "как случайная (около 50%).");
        JPanel chartTab = new JPanel(new BorderLayout());
        chartTab.add(chartHint, BorderLayout.NORTH);
        chartTab.add(chart, BorderLayout.CENTER);
        centerTabs.addTab("Поле", fieldTab);
        centerTabs.addTab("График обучения", chartTab);

        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        bottomTabs.addTab("Ход партии", new JScrollPane(log));
        bottomTabs.addTab("Результаты тестов", new JScrollPane(new JTable(results)));

        JPanel top = new JPanel(new BorderLayout());
        top.add(left, BorderLayout.WEST);
        top.add(centerTabs, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottomTabs);
        split.setResizeWeight(0.8);
        frame.setContentPane(split);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1340, 860);
        frame.setLocationRelativeTo(null);
    }

    /** Компоненты друг под другом, прижатые к верху. */
    private static JPanel column(JComponent... items) {
        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (JComponent c : items) {
            c.setAlignmentX(0f);
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
            list.add(c);
        }
        JPanel p = new JPanel(new BorderLayout());
        p.add(list, BorderLayout.NORTH);
        return p;
    }

    private static JPanel titled(String title, JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6),
                BorderFactory.createTitledBorder(title)));
        p.add(content, BorderLayout.CENTER);
        return p;
    }

    /** Многострочный текст с переносом слов (высота — {@code rows} строк). */
    private static JTextArea textArea(int rows) {
        JTextArea t = new JTextArea(rows, 20);
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setFont(new JLabel().getFont().deriveFont(12f));
        t.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        return t;
    }

    // ---------------------------------------------------------------- настройка

    private FieldConfig cfg() {
        return FIELDS[fieldBox.getSelectedIndex()];
    }

    private Strategy strategy(int team) {
        return (Strategy) (team == FieldConfig.TEAM_A ? teamABox : teamBBox).getSelectedItem();
    }

    private long trainSteps() {
        return ((Number) stepsSpinner.getValue()).longValue();
    }

    /** Любое изменение настройки: партия сбрасывается, показывается начальная расстановка. */
    private void setupChanged() {
        setPlaying(false);
        game = null;
        lastActions = null;
        FieldConfig cfg = cfg();
        GameState start = new GameState(cfg.numPlayers());
        for (int p = 0; p < cfg.numPlayers(); p++) start.pos[p] = cfg.startCell(p);
        start.ballOwner = -1; // мяч появится в начале партии
        field.show(cfg, start, playerLabels());
        chart.setCurves(trainer.curves(cfg, trainSteps()));
        log.setText("");
        updateScore();
        boolean ready = trainer.isReady(cfg, strategy(0), 0, trainSteps())
                && trainer.isReady(cfg, strategy(1), 1, trainSteps());
        status.setText(ready ? "Стратегии готовы, можно играть." : "MR и QR нужно обучить: нажмите "
                + "«Обучить» (или обучение начнётся само при старте партии).");
        progress.setValue(ready ? 100 : 0);
    }

    private String[] playerLabels() {
        FieldConfig cfg = cfg();
        String[] l = new String[cfg.numPlayers()];
        for (int p = 0; p < l.length; p++) l[p] = strategy(cfg.teamOf(p)).shortName;
        return l;
    }

    // ---------------------------------------------------------------- обучение и тест

    /** Обучает необученные MR/QR в фоне (на экране — график), затем выполняет {@code then}. */
    private void trainIfNeeded(Runnable then) {
        if (busy) return;
        FieldConfig cfg = cfg();
        long trainSteps = trainSteps();
        List<Integer> teams = new ArrayList<>();
        for (int team = 0; team < 2; team++) {
            if (!trainer.isReady(cfg, strategy(team), team, trainSteps)) teams.add(team);
        }
        if (teams.isEmpty()) {
            if (then != null) then.run();
            return;
        }
        setPlaying(false);
        setBusy(true);
        centerTabs.setSelectedIndex(1);
        Strategy[] chosen = {strategy(0), strategy(1)};
        int totalPoints = teams.size() * (Trainer.POINTS + 1);
        new SwingWorker<Void, String>() {
            private int points;

            @Override
            protected Void doInBackground() {
                for (int team : teams) {
                    trainer.train(cfg, chosen[team], team, trainSteps, text -> {
                        publish(text);
                        setProgress(Math.min(100, 100 * ++points / totalPoints));
                        try {
                            Thread.sleep(30); // небольшая пауза, чтобы рост графика был виден
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    });
                }
                return null;
            }

            @Override
            protected void process(List<String> texts) {
                status.setText(texts.get(texts.size() - 1));
                progress.setValue(getProgress());
                chart.setCurves(trainer.curves(cfg, trainSteps));
            }

            @Override
            protected void done() {
                setBusy(false);
                chart.setCurves(trainer.curves(cfg, trainSteps));
                progress.setValue(100);
                try {
                    get();
                    status.setText("Обучение завершено, можно играть.");
                    if (then != null) then.run();
                } catch (Exception e) {
                    status.setText("Ошибка обучения: " + e.getCause());
                }
            }
        }.execute();
    }

    private void runTest() {
        setPlaying(false);
        setBusy(true);
        FieldConfig cfg = cfg();
        Strategy a = strategy(0), b = strategy(1);
        Agent agentA = trainer.agent(cfg, a, 0, trainSteps()), agentB = trainer.agent(cfg, b, 1, trainSteps());
        status.setText("Тест: 100 000 шагов…");
        new SwingWorker<Match.Result, Void>() {
            @Override
            protected Match.Result doInBackground() {
                return Match.play(new SoccerGame(cfg), agentA, agentB, TEST_STEPS, new SplittableRandom(77));
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    Match.Result r = get();
                    results.addRow(new Object[]{FIELD_NAMES[fieldBox.getSelectedIndex()], a.shortName, b.shortName,
                            r.games(), String.format(Locale.ROOT, "%.1f", r.winPercent()), r.wins, r.losses, r.draws});
                    bottomTabs.setSelectedIndex(1);
                    status.setText(String.format(Locale.ROOT, "Тест: %s против %s — побед A %.1f%% в %d играх.",
                            a.shortName, b.shortName, r.winPercent(), r.games()));
                } catch (Exception e) {
                    status.setText("Ошибка теста: " + e.getCause());
                }
            }
        }.execute();
    }

    private void setBusy(boolean b) {
        busy = b;
        for (JComponent c : new JComponent[]{fieldBox, teamABox, teamBBox, stepsSpinner,
                trainButton, playButton, stepButton, testButton}) {
            c.setEnabled(!b);
        }
    }

    // ---------------------------------------------------------------- партия

    private void setPlaying(boolean p) {
        playing = p;
        playButton.setText(p ? "❚❚ Пауза" : "▶ Играть");
        nextStepAt = System.currentTimeMillis();
    }

    /** Таймер окна: плавное движение фишек и шаги партии с выбранной скоростью. */
    private void tick() {
        long now = System.currentTimeMillis();
        if (animating) {
            double t = (now - animStart) / (double) animMs;
            field.setProgress(t);
            animating = t < 1;
        }
        if (playing && !animating && now >= nextStepAt) doStep();
    }

    private void startGame() {
        FieldConfig cfg = cfg();
        game = new SoccerGame(cfg);
        agents = new Agent[]{trainer.agent(cfg, strategy(0), 0, trainSteps()),
                trainer.agent(cfg, strategy(1), 1, trainSteps())};
        state = game.newState(rnd);
        gameOver = false;
        lastActions = null;
        goalsA = goalsB = draws = steps = 0;
        field.show(cfg, state, playerLabels());
        log.setText("Новая партия: A — " + strategy(0).label + ", B — " + strategy(1).label
                + ". Мяч у " + cfg.playerName(state.ballOwner) + ".\n");
    }

    /** Один шаг игры (или начальная расстановка после гола / ничьей). */
    private void doStep() {
        if (game == null) startGame();
        centerTabs.setSelectedIndex(0);
        FieldConfig cfg = game.config();
        GameState before = state.copy();
        String banner = null;
        Color bannerColor = Color.DARK_GRAY;
        int scorerPlayer = -1;
        long interval = 1000 / speed.getValue();

        if (gameOver) {
            game.reset(state, rnd);
            gameOver = false;
            lastActions = null;
            log.append("Начальная расстановка, мяч у " + cfg.playerName(state.ballOwner) + ".\n");
        } else {
            int[] actions = new int[cfg.numPlayers()];
            for (int p = 0; p < actions.length; p++) actions[p] = agents[cfg.teamOf(p)].act(state, p, rnd, false);
            int scorer = game.step(state, actions, rnd);
            steps++;
            lastBefore = before;
            lastActions = actions;
            StringBuilder line = new StringBuilder(String.format("Шаг %4d:", steps));
            for (int p = 0; p < actions.length; p++) {
                line.append(' ').append(cfg.playerName(p)).append("→").append(Action.of(actions[p]).label);
            }
            if (scorer != SoccerGame.NO_GOAL) {
                boolean a = scorer == FieldConfig.TEAM_A;
                if (a) goalsA++; else goalsB++;
                gameOver = true;
                scorerPlayer = state.ballOwner; // игрок с мячом вошёл в ворота
                banner = "ГОЛ! Забила команда " + (a ? "A" : "B") + " (" + strategy(scorer).shortName + ")";
                bannerColor = a ? FieldPanel.TEAM_A : FieldPanel.TEAM_B;
                line.append("  →  ГОЛ команды ").append(a ? "A" : "B");
            } else if (rnd.nextDouble() < Match.DRAW_PROBABILITY) {
                draws++;
                gameOver = true;
                banner = "Ничья";
                line.append("  →  ничья (вероятность 0.1)");
            } else if (before.ballOwner != state.ballOwner) {
                line.append("  (мяч перешёл к ").append(cfg.playerName(state.ballOwner)).append(')');
            }
            log.append(line + "\n");
        }
        log.setCaretPosition(log.getDocument().getLength());

        animMs = Math.max(80, Math.min(400, interval * 7 / 10));
        animStart = System.currentTimeMillis();
        animating = true;
        field.animate(before, state, scorerPlayer, banner, bannerColor);
        nextStepAt = animStart + interval + (gameOver ? 800 : 0);
        updateScore();
    }

    private void updateScore() {
        String a = strategy(0).shortName, b = strategy(1).shortName;
        scoreLabel.setText(String.format("<html><font color='#D83A3A'>A (%s)</font> &nbsp;%d : %d&nbsp; "
                        + "<font color='#2F6FD6'>B (%s)</font><font size='-1' color='gray'> &nbsp; ничьих %d, шагов %d"
                        + "</font></html>", a, goalsA, goalsB, b, draws, steps));
    }
}
