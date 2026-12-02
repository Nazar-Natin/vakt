package vakt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientHandler implements Runnable {

    private final Socket clientSocket;
    private final ServerStats stats;
    private final SystemCommandExecutor executor;

    public ClientHandler(Socket clientSocket, ServerStats stats, SystemCommandExecutor executor) {
        this.clientSocket = clientSocket;
        this.stats = stats;
        this.executor = executor;
    }

    @Override
    public void run() {
        try {
            stats.clientConnected();

            try (
                BufferedReader in = new BufferedReader(
                    new InputStreamReader(clientSocket.getInputStream())
                );
                PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true)
            ) {
                String line;
                boolean running = true;
                while (running && (line = in.readLine()) != null) {
                    Request request = null;
                    try {
                        request = CommandProtocol.parse(line);
                    } catch (IllegalArgumentException e) {
                        out.println(CommandProtocol.formatResponse("Error: " + e.getMessage()));
                        continue;
                    }

                    switch (request.type()) {
                        case CommandType.PING:
                            out.println(CommandProtocol.formatResponse("PONG"));
                            break;
                        case CommandType.STATS:
                            out.println(CommandProtocol.formatResponse(stats.formatStats()));
                            break;
                        case CommandType.RUN:
                            ExecutionResult executionResult = null;
                            try {
                                executionResult = executor.execute(request.argument());
                            } catch (IllegalArgumentException | IllegalStateException e) {
                                out.println(
                                    CommandProtocol.formatResponse("Error: " + e.getMessage())
                                );
                                break;
                            }
                            stats.recordCommand(request.argument(), executionResult.exitCode());
                            String response =
                                "Exit Code: " +
                                executionResult.exitCode() +
                                (executionResult.timedOut() ? " (TIMED OUT)" : "") +
                                (executionResult.output().isEmpty()
                                    ? ""
                                    : "\n" + executionResult.output());
                            out.println(CommandProtocol.formatResponse(response));
                            break;
                        case CommandType.HISTORY:
                            out.println(CommandProtocol.formatResponse(stats.formatHistory()));
                            break;
                        case CommandType.QUIT:
                            out.println(CommandProtocol.formatResponse("BYE"));
                            running = false;
                            break;
                        default:
                            break;
                    }
                }
            } catch (IOException e) {
                System.err.println("Input/output error: " + e);
            }
        } finally {
            stats.clientDisconnected();
            try {
                clientSocket.close();
            } catch (IOException e) {
                System.err.println("Input/output error: " + e);
            }
        }
    }
}
