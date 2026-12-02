package vakt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.UnknownHostException;

public class VaktClient {

    public static void main(String[] args) {
        String host = "localhost";
        int port = 9090;

        if (args != null && args.length >= 2) {
            host = args[0];
            port = Integer.parseInt(args[1]);
        }

        try (
            Socket connection = new Socket(host, port);
            BufferedReader serverIn = new BufferedReader(
                new InputStreamReader(connection.getInputStream())
            );
            PrintWriter serverOut = new PrintWriter(connection.getOutputStream(), true);
            BufferedReader userIn = new BufferedReader(new InputStreamReader(System.in))
        ) {
            boolean serverDisconnected = false;
            while (true) {
                System.out.print("vakt> ");
                System.out.flush();

                String command = userIn.readLine();
                if (command == null) break;
                if (command.isBlank()) continue;

                serverOut.println(command);

                String responseLine;
                while ((responseLine = serverIn.readLine()) != null) {
                    if ("END".equals(responseLine)) {
                        break;
                    }
                    System.out.println(responseLine);
                }

                if (responseLine == null) {
                    System.err.println("Server closed connection.");
                    break;
                }

                if (command.trim().equalsIgnoreCase("QUIT")) {
                    break;
                }
            }
        } catch (UnknownHostException e) {
            System.err.println("Connection error (" + host + ":" + port + "): " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Input/output error: " + e.getMessage());
        }
    }
}
