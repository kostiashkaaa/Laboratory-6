package soccer.lp;

/**
 * Решение матричной игры (игра двух лиц с нулевой суммой) симплекс-методом.
 * <p>
 * Задача: найти смешанную стратегию x строчного игрока, максимизирующую гарантированный выигрыш
 * <pre>  v = max_x min_o sum_a x[a] * M[a][o].</pre>
 * Сведение к линейному программированию (стандартный приём):
 * <ol>
 *   <li>Прибавляем ко всем элементам константу, чтобы они стали &ge; 1 (цена игры станет положительной).</li>
 *   <li>Решаем задачу столбцового игрока: max sum_o y[o] при M y &le; 1, y &ge; 0.</li>
 *   <li>Стратегия x строчного игрока — двойственные переменные этой задачи (числа в строке цели
 *       под балансовыми переменными в последней симплекс-таблице), нормированные к сумме 1.</li>
 * </ol>
 * Q-значения часто почти равны, поэтому ведущий элемент выбирается так, чтобы он не был слишком мал
 * (иначе накапливается ошибка округления).
 */
public final class MatrixGameSolver {
    private static final double EPS = 1e-12;

    private MatrixGameSolver() {
    }

    /** Цена игры и оптимальная смешанная стратегия строчного игрока. */
    public static final class Solution {
        public final double value;
        public final double[] strategy;

        Solution(double value, double[] strategy) {
            this.value = value;
            this.strategy = strategy;
        }
    }

    public static Solution solve(double[][] m) {
        int n = m.length, k = m[0].length;

        // 1. Сдвиг: все элементы становятся >= 1.
        double min = Double.POSITIVE_INFINITY;
        for (double[] row : m) for (double v : row) min = Math.min(min, v);
        double shift = 1.0 - min;

        // 2. Симплекс-таблица: n строк ограничений, столбцы y[0..k-1], балансовые s[0..n-1], правая часть.
        int rhs = k + n;
        double[][] t = new double[n + 1][rhs + 1];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < k; j++) t[i][j] = m[i][j] + shift;
            t[i][k + i] = 1.0;
            t[i][rhs] = 1.0;
        }
        for (int j = 0; j < k; j++) t[n][j] = -1.0; // строка цели: max sum y

        // 3. Итерации симплекс-метода.
        for (int iter = 0; iter < 1000; iter++) {
            // входящий столбец: самая отрицательная оценка (правило Данцига)
            int enter = -1;
            for (int j = 0; j < rhs; j++) {
                if (t[n][j] < -EPS && (enter < 0 || t[n][j] < t[n][enter])) enter = j;
            }
            if (enter < 0) break; // оптимум найден

            // уходящая строка: минимальное отношение; среди равных — наибольший ведущий элемент
            double maxCol = 0;
            for (int i = 0; i < n; i++) maxCol = Math.max(maxCol, t[i][enter]);
            double minPivot = 1e-6 * maxCol; // слишком малые элементы — шум от почти равных Q
            int leave = -1;
            double best = Double.POSITIVE_INFINITY;
            for (int i = 0; i < n; i++) {
                if (t[i][enter] <= minPivot) continue;
                double ratio = t[i][rhs] / t[i][enter];
                if (ratio < best - 1e-11 || (ratio < best + 1e-11 && t[i][enter] > t[leave][enter])) {
                    best = Math.min(best, ratio);
                    leave = i;
                }
            }

            // шаг Жордана — Гаусса
            double p = t[leave][enter];
            for (int j = 0; j <= rhs; j++) t[leave][j] /= p;
            for (int i = 0; i <= n; i++) {
                if (i == leave || t[i][enter] == 0) continue;
                double f = t[i][enter];
                for (int j = 0; j <= rhs; j++) t[i][j] -= f * t[leave][j];
            }
        }

        // 4. Стратегия строчного игрока — двойственные переменные; цена — её гарантированный выигрыш.
        double[] x = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            x[i] = Math.max(0, t[n][k + i]);
            sum += x[i];
        }
        for (int i = 0; i < n; i++) x[i] /= sum;
        double value = Double.POSITIVE_INFINITY;
        for (int j = 0; j < k; j++) {
            double s = 0;
            for (int i = 0; i < n; i++) s += x[i] * m[i][j];
            value = Math.min(value, s);
        }
        return new Solution(value, x);
    }
}
