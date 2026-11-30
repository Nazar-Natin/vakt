package vakt;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SystemCommandExecutor {

    private final Map<String, List<String>> commands;

    public SystemCommandExecutor(Path whitelistPath) {
        this.commands = parseConfig(whitelistPath);
    }

    Map<String, List<String>> parseConfig(Path whitelistPath) {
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
                        throw new IllegalArgumentException("");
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
}
