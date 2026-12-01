package vakt;

import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

public class ServerStats {

    private final AtomicInteger activeClients = new AtomicInteger(0);
    private final ConcurrentHashMap<String, LongAdder> keyCounter = new ConcurrentHashMap<>();
    private final LinkedList<String> history = new LinkedList<>();
    private final long startTimeNanos;

    public ServerStats() {
        this.startTimeNanos = System.nanoTime();
    }

    public int getActiveClients() {
        return activeClients.get();
    }

    public long getTotalCommands() {
        return keyCounter.values().stream().mapToLong(LongAdder::sum).sum();
    }

    public int getUniqueCommandCount() {
        return keyCounter.size();
    }

    public long getStartTimeNanos() {
        return startTimeNanos;
    }

    public void clientConnected() {
        activeClients.incrementAndGet();
    }

    public void clientDisconnected() {
        activeClients.updateAndGet(n -> Math.max(0, n - 1));
    }

    public void recordCommand(String alias, int exitCode) {
        if (alias == null || alias.isBlank()) {
            throw new IllegalArgumentException("Alias can not be null or empty.");
        }
        String log = "Alias: " + alias + " | Exit Code: " + exitCode;
        synchronized (history) {
            if (history.size() >= 10) {
                history.removeFirst();
            }
            history.addLast(log);
        }

        keyCounter.computeIfAbsent(alias, k -> new LongAdder()).increment();
    }

    public List<String> getHistory() {
        List<String> historyCopy;
        synchronized (history) {
            historyCopy = List.copyOf(history);
        }
        return historyCopy;
    }

    public String formatStats() {
        return (
            "Active clients: " +
            getActiveClients() +
            " | Commands per alias: " +
            keyCounter.entrySet() +
            " | Server uptime: " +
            TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - getStartTimeNanos())
        );
    }

    public String formatHistory() {
        List<String> snapshot = getHistory();

        String result;

        if (snapshot.isEmpty()) {
            result = "No commands executed yet.";
        } else {
            result = String.join("\n", snapshot);
        }

        return result;
    }
}
