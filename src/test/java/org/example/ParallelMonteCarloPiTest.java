package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


class ParallelMonteCarloPiTest {

    // Кількість точок у переборі потоків
    private static final long BENCH_ITERATIONS = 1_000_000_000L;

    // Часи виконання (мс) для кожної кількості потоків
    private static final Map<Integer, Double> TIMES = new TreeMap<>();

    // Допуск у 6σ для оцінки π при N точках
    private static double tolerance(long n) {
        return 6 * 1.64 / Math.sqrt(n);
    }

    @BeforeAll
    static void warmUp() throws Exception {
        // Прогрів JIT, щоб заміри були точніші
        ParallelMonteCarloPi.compute(1, 20_000_000L);
    }



    @Test
    void piIsCloseToMathPiForOneThread() throws Exception {
        long n = 10_000_000L;
        double pi = ParallelMonteCarloPi.compute(1, n).pi;
        assertEquals(Math.PI, pi, tolerance(n));
    }

    @Test
    void piIsCloseToMathPiForFourThreads() throws Exception {
        long n = 10_000_000L;
        double pi = ParallelMonteCarloPi.compute(4, n).pi;
        assertEquals(Math.PI, pi, tolerance(n));
    }

    @Test
    void sameSeedAndThreadsGiveSameResult() throws Exception {
        double a = ParallelMonteCarloPi.compute(4, 1_000_000L).pi;
        double b = ParallelMonteCarloPi.compute(4, 1_000_000L).pi;
        assertEquals(a, b);
    }

    @Test
    void iterationsNotDivisibleByThreadsAreNotLost() throws Exception {
        long n = 1_000_003L; // просте число, на 7 націло не ділиться
        ParallelMonteCarloPi.Result r = ParallelMonteCarloPi.compute(7, n);
        assertEquals(n, r.iterations);
        assertEquals(Math.PI, r.pi, tolerance(n));
    }

    @Test
    void zeroThreadsIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> ParallelMonteCarloPi.compute(0, 1000));
    }

    @Test
    void zeroIterationsIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> ParallelMonteCarloPi.compute(1, 0));
    }


    // Перебір 1, 2, 4, 8, 16 потоків
    @ParameterizedTest(name = "threads={0}")
    @ValueSource(ints = {1, 2, 4, 8, 16})
    void threadSweep(int threads) throws Exception {
        ParallelMonteCarloPi.Result r = ParallelMonteCarloPi.compute(threads, BENCH_ITERATIONS);
        TIMES.put(threads, r.timeMs);

        System.out.printf(Locale.US, "threads=%-2d pi=%.5f time=%.2f ms%n", threads, r.pi, r.timeMs);
        assertEquals(Math.PI, r.pi, tolerance(BENCH_ITERATIONS));
    }

    // Підсумкова таблиця
    @AfterAll
    static void printSummary() {
        Double base = TIMES.get(1);
        if (base == null) {
            return;
        }
        System.out.printf(Locale.US, "%nCPU cores: %d, iterations: %,d%n",
                Runtime.getRuntime().availableProcessors(), BENCH_ITERATIONS);
        System.out.printf("%-8s %-12s %-10s %-10s%n", "THREADS", "TIME, ms", "SPEEDUP", "EFFIC.");
        for (Map.Entry<Integer, Double> e : TIMES.entrySet()) {
            double speedup = base / e.getValue();
            System.out.printf(Locale.US, "%-8d %-12.2f %-10.2f %-10.2f%n",
                    e.getKey(), e.getValue(), speedup, speedup / e.getKey());
        }
    }
}