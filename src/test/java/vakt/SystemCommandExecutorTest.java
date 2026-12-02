package vakt;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class SystemCommandExecutorTest {

    private SystemCommandExecutor sce;
    private Path whitelistPath;

    @BeforeEach
    public void setUp() {
        whitelistPath = Path.of("whitelist.txt");
        sce = new SystemCommandExecutor(whitelistPath);
    }

    @Test
    void parseConfig_malformedOrUnknownInput_throwsIllegalArgumentException() {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> sce.parseConfig(null)),
            () ->
                assertThrows(IllegalArgumentException.class, () ->
                    sce.parseConfig(Path.of("whitlistnonexistent.txt"))
                )
        );
    }

    @Test
    void parseConfig_returnsMap() {
        Map<String, List<String>> commands;

        commands = sce.parseConfig(whitelistPath);

        assertTrue(commands.containsKey("java"));
        assertTrue(commands.containsKey("echo"));
        assertTrue(commands.containsKey("whoami"));
    }

    @Test
    void execute_returnsExecutionResult() {
        ExecutionResult result = sce.execute("java");

        assertEquals(0, result.exitCode());
        assertFalse(result.timedOut());
        assertTrue(
            result.output().contains("25") || result.output().toLowerCase().contains("openjdk")
        );
    }

    @Test
    void execute_unknownAlias_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> sce.execute("not_in_whitelist"));
    }

    @Test
    void execute_whenCommandExceedsTimeout_returnsTimedOutResult(
        @TempDir Path tempDir
    ) throws Exception {
        Path whitelist = tempDir.resolve("whitelist.txt");
        Files.writeString(whitelist, "ping; ping -n 4 127.0.0.1");

        sce = new SystemCommandExecutor(whitelist, 1);

        ExecutionResult result = sce.execute("ping");
        assertEquals(-1, result.exitCode());
        assertTrue(result.timedOut());
    }
}
