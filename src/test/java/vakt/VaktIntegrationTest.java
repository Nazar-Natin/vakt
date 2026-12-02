package vakt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class VaktIntegrationTest {

    private VaktServer server;
    private Thread serverThread;

    @BeforeEach
    void setUp(@TempDir Path tempDir) throws Exception {
        Path whitelist = tempDir.resolve("whitelist.txt");

        Files.writeString(whitelist, "java; java -version");

        server = new VaktServer(0, whitelist);

        serverThread = new Thread(server::start);
        serverThread.start();

        long deadline = System.currentTimeMillis() + 5000;

        while (server.getLocalPort() == 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }

        assertTrue(server.getLocalPort() > 0, "Server failed to start");
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }

        if (serverThread != null) {
            serverThread.join(5000);
            assertFalse(serverThread.isAlive(), "Server thread did not terminate");
        }
    }

    private List<String> sendCommand(
        PrintWriter out,
        BufferedReader in,
        String command
    ) throws IOException {
        out.println(command);

        List<String> response = new ArrayList<>();
        String line;

        while ((line = in.readLine()) != null) {
            if ("END".equals(line)) {
                return response;
            }

            response.add(line);
        }

        throw new IOException("Server disconnected before sending END for: " + command);
    }

    private Socket connect() throws IOException {
        return new Socket("localhost", server.getLocalPort());
    }

    @Test
    void ping_returnsPong() throws Exception {
        try (
            Socket socket = connect();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            List<String> response = sendCommand(out, in, "PING");

            assertEquals(List.of("PONG"), response);

            response = sendCommand(out, in, "QUIT");

            assertEquals(List.of("BYE"), response);
        }
    }

    @Test
    void runWhitelistedCommand_executesAndRecordsHistory() throws Exception {
        try (
            Socket socket = connect();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            List<String> runResponse = sendCommand(out, in, "RUN java");

            assertFalse(runResponse.isEmpty(), "RUN java should produce output");

            String output = String.join("\n", runResponse).toLowerCase();

            assertTrue(
                output.contains("25") || output.contains("openjdk"),
                "Expected Java version information, got: " + output
            );

            List<String> historyResponse = sendCommand(out, in, "HISTORY");

            assertTrue(
                historyResponse.stream().anyMatch(line -> line.toLowerCase().contains("java")),
                "History should contain the executed java command"
            );

            sendCommand(out, in, "QUIT");
        }
    }

    @Test
    void runUnlistedCommand_returnsErrorWithoutDisconnecting() throws Exception {
        try (
            Socket socket = connect();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            List<String> response = sendCommand(out, in, "RUN rm");

            assertFalse(response.isEmpty(), "Expected an error response");

            assertTrue(
                response.get(0).toLowerCase().startsWith("error:"),
                "Expected error response, got: " + response
            );

            response = sendCommand(out, in, "PING");

            assertEquals(List.of("PONG"), response);

            sendCommand(out, in, "QUIT");
        }
    }

    @Test
    void concurrentClients_handleLoadAndTrackAccurateStats() throws Exception {
        int clientCount = 10;

        CountDownLatch ready = new CountDownLatch(clientCount);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < clientCount; i++) {
                futures.add(
                    executor.submit(() -> {
                        ready.countDown();

                        if (!start.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                "Timed out waiting for concurrent start"
                            );
                        }

                        try (
                            Socket socket = connect();
                            BufferedReader in = new BufferedReader(
                                new InputStreamReader(socket.getInputStream())
                            );
                            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
                        ) {
                            List<String> pingResponse = sendCommand(out, in, "PING");

                            assertEquals(List.of("PONG"), pingResponse);

                            List<String> runResponse = sendCommand(out, in, "RUN java");

                            assertFalse(runResponse.isEmpty(), "RUN java should produce output");

                            List<String> quitResponse = sendCommand(out, in, "QUIT");

                            assertEquals(List.of("BYE"), quitResponse);
                        }

                        return null;
                    })
                );
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS), "Not all clients became ready");

            start.countDown();

            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }

            Thread.sleep(50);
        }

        try (
            Socket socket = connect();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            List<String> statsResponse = sendCommand(out, in, "STATS");

            String stats = String.join("\n", statsResponse);

            assertTrue(stats.contains("java=10"), "Expected 10 Java executions, got: " + stats);

            assertTrue(
                stats.contains("Active clients: 1"),
                "Expected one active inspector client, got: " + stats
            );

            sendCommand(out, in, "QUIT");
        }
    }
}
