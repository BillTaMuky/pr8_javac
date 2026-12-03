package org.example;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ParallelMonteCarloPi {

    // Загальна кількість точок.
    static final long ITERATIONS = 1_000_000_000L;

    // Базовий сід для всіх.
    static final long BASE_SEED = 69L;

    // Результат одного обчислення.
    static final class Result {
        final double pi;
        final int threads;
        final long iterations;
        final double timeMs;

        Result(double pi, int threads, long iterations, double timeMs) {
            this.pi = pi;
            this.threads = threads;
            this.iterations = iterations;
            this.timeMs = timeMs;
        }
    }

    private static final class Worker implements Callable<Long> {
        private final long iterations;
        private final long seed;

        Worker(long iterations, long seed) {
            this.iterations = iterations;
            this.seed = seed;
        }

        @Override
        public Long call() {
            // Власний генератор на потік
            SplittableRandom rnd = new SplittableRandom(seed);
            long inside = 0;
            for (long i = 0; i < iterations; i++) {
                double x = rnd.nextDouble();
                double y = rnd.nextDouble();
                if (x * x + y * y <= 1.0) {
                    inside++;
                }
            }
            return inside; // локальний лічильник, без атомарних операцій
        }
    }

    // Паралельне обчислення пі
    static Result compute(int threads, long iterations) throws Exception {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be >= 1");
        }
        if (iterations < 1) {
            throw new IllegalArgumentException("iterations must be >= 1");
        }

        long start = System.nanoTime();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long inside = 0;
        try {
            List<Future<Long>> futures = new ArrayList<>(threads);
            long base = iterations / threads;
            long remainder = iterations % threads;
            for (int t = 0; t < threads; t++) {
                long share = base + (t < remainder ? 1 : 0);
                futures.add(pool.submit(new Worker(share, BASE_SEED + t)));
            }
            for (Future<Long> f : futures) {
                inside += f.get();
            }
        } finally {
            pool.shutdown();
        }

        double ms = (System.nanoTime() - start) / 1_000_000.0;
        return new Result(4.0 * inside / iterations, threads, iterations, ms);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: java ParallelMonteCarloPi <threads>");
            System.exit(1);
        }

        int threads;
        try {
            threads = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            System.err.println("Threads must be an integer, got: " + args[0]);
            System.exit(1);
            return;
        }
        if (threads < 1) {
            System.err.println("Number of threads must be >= 1");
            System.exit(1);
        }

        Result r = compute(threads, ITERATIONS);

        System.out.printf(Locale.US, "PI is %.5f%n", r.pi);
        System.out.printf(Locale.US, "THREADS %d%n", r.threads);
        System.out.printf(Locale.US, "ITERATIONS %,d%n", r.iterations);
        System.out.printf(Locale.US, "TIME %.2fms%n", r.timeMs);
    }
}