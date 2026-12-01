package vakt;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ServerStatsTest {

    private ServerStats stats;

    @BeforeEach
    public void setUp() {
        stats = new ServerStats();
    }

    @Test
    void clientConnected_incrementsActiveClients() {
        stats.clientConnected();
        stats.clientConnected();

        assertEquals(2, stats.getActiveClients());
    }

    @Test
    void clientDisconnected_decrementsActiveClients() {
        stats.clientConnected();
        stats.clientConnected();

        stats.clientDisconnected();

        assertEquals(1, stats.getActiveClients());
    }

    @Test
    void clientDisconnected_neverGoesBelowZero() {
        stats.clientDisconnected();
        stats.clientDisconnected();

        assertEquals(0, stats.getActiveClients());
    }

    @Test
    void recordCommand_updatesCounters() {
        stats.recordCommand("PING", 0);
        stats.recordCommand("PING", 0);
        stats.recordCommand("QUIT", 1);

        assertEquals(3, stats.getTotalCommands());
        assertEquals(2, stats.getUniqueCommandCount());
    }

    @Test
    void recordCommand_rejectsNullorBlankAlias() {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> stats.recordCommand(null, 0)),
            () -> assertThrows(IllegalArgumentException.class, () -> stats.recordCommand("   ", 0))
        );
    }

    @Test
    void getHistory_returnsRecordedCommands() {
        stats.recordCommand("PING", 0);
        stats.recordCommand("QUIT", 1);

        List<String> history = stats.getHistory();

        assertEquals(2, history.size());
        assertTrue(history.get(0).contains("PING"));
        assertTrue(history.get(1).contains("QUIT"));
    }

    @Test
    void history_keepsOnlyLastTenCommands() {
        for (int i = 1; i <= 15; i++) {
            stats.recordCommand("COMMAND_" + i, 0);
        }

        List<String> history = stats.getHistory();

        assertEquals(10, history.size());
        assertFalse(history.get(0).contains("COMMAND_1"));
        assertTrue(history.get(0).contains("COMMAND_6"));
        assertTrue(history.get(9).contains("COMMAND_15"));
    }

    @Test
    void getHistory_returnsImmutableSnapshot() {
        stats.recordCommand("PING", 0);

        List<String> history = stats.getHistory();

        assertThrows(UnsupportedOperationException.class, () -> history.add("NEW COMMAND"));
    }

    @Test
    void formatHistory_returnsFormattedHistory() {
        stats.recordCommand("PING", 0);
        stats.recordCommand("QUIT", 1);

        String result = stats.formatHistory();

        assertTrue(result.contains("Alias: PING | Exit Code: 0"));
        assertTrue(result.contains("Alias: QUIT | Exit Code: 1"));
        assertTrue(result.contains("\n"));
    }

    @Test
    void formatHistory_whenEmpty_returnsNoCommands() {
        assertEquals("No commands executed yet.", stats.formatHistory());
    }

    @Test
    void formatStats_containExpectedInformation() {
        stats.clientConnected();
        stats.recordCommand("PING", 0);

        String result = stats.formatStats();

        assertTrue(result.contains("Active clients: 1"));
        assertTrue(result.contains("Commands per alias:"));
        assertTrue(result.contains("Server uptime:"));
    }

    @Test
    void concurrentCommands_recordedCorrectly() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(10);

        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(10);

        try {
            for (int i = 0; i < 10; i++) {
                final int threadId = i;

                pool.submit(() -> {
                    try {
                        startGate.await();

                        for (int j = 0; j < 100; j++) {
                            stats.recordCommand("CLIENT_" + threadId, 0);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneGate.countDown();
                    }
                });
            }

            startGate.countDown();

            assertTrue(
                doneGate.await(5, TimeUnit.SECONDS),
                "Workers did not finish within 5 seconds"
            );

            assertEquals(1000, stats.getTotalCommands());
            assertEquals(10, stats.getUniqueCommandCount());
            assertEquals(10, stats.getHistory().size());
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }
    }
}
