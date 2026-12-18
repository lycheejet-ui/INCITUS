package com.incitus.benchmark;

import com.incitus.domain.Exercise;
import com.incitus.domain.Workout;
import com.incitus.domain.WorkoutEngine;
import com.incitus.domain.WorkoutTiming;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import jdk.jfr.Recording;

/** Opt-in host measurements: ./gradlew benchmarkWorkout -PbenchmarkOutputDir=/tmp/baseline */
public final class WorkoutPerformanceBenchmark {
    private static volatile int sink;

    private interface Operation {
        int run(int index);
    }

    public static void main(String[] args) throws Exception {
        Path output = Path.of(System.getProperty("benchmark.outputDir"));
        Files.createDirectories(output);
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        if (!bean.isThreadAllocatedMemorySupported()) {
            throw new IllegalStateException("Thread allocation measurements unavailable on this JVM");
        }
        bean.setThreadAllocatedMemoryEnabled(true);
        List<String> results = new ArrayList<>();
        try (Recording recording = new Recording()) {
            recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
            recording.enable("jdk.ObjectAllocationSample").withStackTrace();
            recording.enable("jdk.GarbageCollection");
            recording.start();
            List<Exercise> defaults = Workout.INSTANCE.getDEFAULT_EXERCISES();
            List<Exercise> large = new ArrayList<>();
            for (int i = 0; i < 1700; i++) large.add(defaults.get(i % defaults.size()));
            WorkoutEngine engine = new WorkoutEngine(defaults, () -> 0L);
            results.add(measure(bean, "scheduled_duration_17", 100_000,
                i -> scheduledDuration(defaults)));
            results.add(measure(bean, "duration_17", 100_000,
                i -> WorkoutTiming.INSTANCE.totalDurationSec(defaults)));
            results.add(measure(bean, "scheduled_duration_1700", 1_000,
                i -> scheduledDuration(large)));
            results.add(measure(bean, "duration_1700", 1_000,
                i -> WorkoutTiming.INSTANCE.totalDurationSec(large)));
            results.add(measure(bean, "lookup_17", 500_000,
                i -> engine.lookup(i % engine.getTotalDurationSec()).getCurrentExercise().getId()));
            recording.stop();
            recording.dump(output.resolve("profile.jfr"));
        }
        String metadata = "\"java\":\"" + System.getProperty("java.version") + "\","
            + "\"os\":\"" + System.getProperty("os.name") + " " + System.getProperty("os.arch") + "\"";
        Files.writeString(output.resolve("results.json"),
            "{" + metadata + ",\"results\":[" + String.join(",", results) + "]}\n");
        System.out.println("Benchmark reports: " + output + " (sink=" + sink + ")");
    }

    // Retain the old duration-through-schedule algorithm for reproducible paired comparisons.
    private static int scheduledDuration(List<Exercise> exercises) {
        var schedule = WorkoutTiming.INSTANCE.buildSchedule(exercises);
        return schedule.get(schedule.size() - 1).getEndSec();
    }

    private static String measure(ThreadMXBean bean, String name, int iterations, Operation operation) {
        for (int i = 0; i < 5; i++) runBatch(iterations, operation);
        List<Double> nanos = new ArrayList<>();
        List<Double> bytes = new ArrayList<>();
        long thread = Thread.currentThread().getId();
        for (int sample = 0; sample < 9; sample++) {
            long allocated = bean.getThreadAllocatedBytes(thread);
            long start = System.nanoTime();
            runBatch(iterations, operation);
            long elapsed = System.nanoTime() - start;
            long allocation = bean.getThreadAllocatedBytes(thread) - allocated;
            nanos.add((double) elapsed / iterations);
            bytes.add((double) allocation / iterations);
        }
        double medianNs = nanos.stream().sorted().skip(nanos.size() / 2).findFirst().orElseThrow();
        double medianBytes = bytes.stream().sorted().skip(bytes.size() / 2).findFirst().orElseThrow();
        System.out.println(name + ": median " + medianNs + " ns/op, " + medianBytes + " B/op");
        return "{\"name\":\"" + name + "\",\"iterations\":" + iterations
            + ",\"medianNs\":" + medianNs + ",\"medianBytes\":" + medianBytes
            + ",\"samplesNs\":" + nanos + ",\"samplesBytes\":" + bytes + "}";
    }

    private static void runBatch(int iterations, Operation operation) {
        int result = 0;
        for (int i = 0; i < iterations; i++) result += operation.run(i);
        sink = result;
    }
}
