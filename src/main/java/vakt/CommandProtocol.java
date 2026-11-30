package vakt;

enum CommandType {
    PING,
    STATS,
    RUN,
    HISTORY,
    QUIT,
}

record Request(CommandType type, String argument) {
    public Request {
        if (type == null) {
            throw new IllegalArgumentException("Type cannot be null.");
        }
        if (type == CommandType.RUN) {
            if (argument == null || argument.isBlank()) {
                throw new IllegalArgumentException("Argument cannot be null or blank.");
            }
        } else {
            if (argument != null) {
                throw new IllegalArgumentException("Argument must be null.");
            }
        }
    }
}

public class CommandProtocol {

    public static Request parse(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Command can't be null or blank.");
        }

        String[] parts = line.trim().split("\\s+");
        String command = parts[0].toUpperCase();
        CommandType type = CommandType.valueOf(command);
        String argument = null;
        if (type != CommandType.RUN) {
            if (parts.length > 1) {
                throw new IllegalArgumentException("This command does not accept arguments.");
            }
        }
        if (type == CommandType.RUN) {
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid argument for this command.");
            }
            argument = parts[1].trim();
        }

        return new Request(type, argument);
    }

    public static String formatResponse(String response) {
        if (response == null || response.isBlank()) {
            return "END";
        }
        return response.stripTrailing() + "\nEND";
    }
}
