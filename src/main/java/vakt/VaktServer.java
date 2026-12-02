package vakt;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VaktServer {

    private int port;
    private ServerStats stats;
    private SystemCommandExecutor executor;
    private ExecutorService es;
    private ServerSocket serverSocket;
    volatile boolean running;

    public VaktServer(int port, Path whitelist) {
        this.port = port;
        this.stats = new ServerStats();
        this.executor = new SystemCommandExecutor(whitelist);
        this.es = Executors.newVirtualThreadPerTaskExecutor();
    }

    public int getLocalPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(port);
            running = true;

            while (running) {
                Socket client = serverSocket.accept();
                es.submit(new ClientHandler(client, stats, executor));
            }
        } catch (SocketException e) {
            if (running) {
                System.err.println("Socket error: " + e);
            }
        } catch (IOException e) {
            System.err.println("Input/output error: " + e);
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                System.err.println("Input/output error: " + e);
            }
        }
        es.shutdown();
    }

    public static void main(String[] args) {
        VaktServer server = new VaktServer(9090, Path.of("whitelist.txt"));

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}
