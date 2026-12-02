package vakt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

record ExecutionResult(int exitCode, String output, boolean timedOut) {}

public class SystemCommandExecutor {

    private final Map<String, List<String>> commands;
    private final long timeout;

    public SystemCommandExecutor(Path whitelistPath, long timeout) {
        this.commands = parseConfig(whitelistPath);
        this.timeout = timeout;
    }

    public SystemCommandExecutor(Path whitelistPath) {
        this.commands = parseConfig(whitelistPath);
        this.timeout = 60;
    }

    public Map<String, List<String>> parseConfig(Path whitelistPath) {
        if (whitelistPath == null || !Files.isReadable(whitelistPath)) {
            throw new IllegalArgumentException("Whitelist is either missing or not readable.");
        }

        Map<String, List<String>> commands = new HashMap<>();

        try (BufferedReader br = Files.newBufferedReader(whitelistPath)) {
            String line;

            while ((line = br.readLine()) != null) {
                if (!line.isBlank() && !line.trim().startsWith("#")) {
                    String[] parts = line.split(";");

                    if (parts.length < 2) {
                        throw new IllegalArgumentException("Invalid config line: " + line);
                    }

                    String alias = parts[0].trim();
                    if (alias.isEmpty()) {
                        throw new IllegalArgumentException("Alias field can not be empty.");
                    }

                    String rawCommand = parts[1].trim();
                    if (rawCommand.isEmpty()) {
                        throw new IllegalArgumentException("Command field can not be empty.");
                    }
                    List<String> command = List.of(rawCommand.trim().split("\\s+"));

                    commands.put(alias, command);
                }
            }
        } catch (IOException e) {
            System.err.println("Input/output error.");
            throw new IllegalStateException("Failed to read whitelist", e);
        }

        return Collections.unmodifiableMap(commands);
    }

    public ExecutionResult execute(String alias) {
        List<String> cmd = commands.get(alias);

        if (cmd == null) {
            throw new IllegalArgumentException("Invalid alias");
        }

        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);

        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to execute command: " + alias, e);
        }

        StringBuffer output = new StringBuffer();

        Thread readerThread = Thread.ofVirtual().start(() -> {
            try (
                BufferedReader br = new BufferedReader(
                    new InputStreamReader(process.getInputStream())
                );
            ) {
                String line;
                while ((line = br.readLine()) != null) {
                    output.append(line).append("\n");
                }
            } catch (IOException e) {
                System.err.println("Input/output error: " + e.getMessage());
            }
        });

        boolean processResult;
        try {
            processResult = process.waitFor(timeout, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new IllegalStateException("Command execution interrupted: " + e);
        }
        int exitValue = 1;
        boolean timedOut = false;

        if (processResult) {
            exitValue = process.exitValue();
        } else {
            exitValue = -1;
            timedOut = true;
            process.destroyForcibly();
        }

        try {
            readerThread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Command execution interrupted: " + e);
        }
        return new ExecutionResult(exitValue, output.toString(), timedOut);
    }
}
