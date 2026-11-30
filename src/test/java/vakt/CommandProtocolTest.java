package vakt;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class CommandProtocolTest {

    @Test
    void parse_validCommands_returnsExpectedRequest() {
        assertEquals(new Request(CommandType.PING, null), CommandProtocol.parse("PING"));
        assertEquals(new Request(CommandType.RUN, "java"), CommandProtocol.parse(" run   java "));
        assertEquals(new Request(CommandType.STATS, null), CommandProtocol.parse("stats"));
        assertEquals(new Request(CommandType.HISTORY, null), CommandProtocol.parse("HISTORY"));
        assertEquals(new Request(CommandType.QUIT, null), CommandProtocol.parse("QUIT"));
    }

    @Test
    void parse_malformedOrUnknownInput_throwsIllegalArgumentException() {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> CommandProtocol.parse(null)),
            () -> assertThrows(IllegalArgumentException.class, () -> CommandProtocol.parse("")),
            () ->
                assertThrows(IllegalArgumentException.class, () ->
                    CommandProtocol.parse("UNKNOWN")
                ),
            () ->
                assertThrows(IllegalArgumentException.class, () ->
                    CommandProtocol.parse("PING extra")
                ),
            () -> assertThrows(IllegalArgumentException.class, () -> CommandProtocol.parse("RUN")),
            () ->
                assertThrows(IllegalArgumentException.class, () -> CommandProtocol.parse("RUN a b"))
        );
    }

    @Test
    void formatResponse_singleAndMultiLine_appendsEndDelimiter() {
        assertEquals("END", CommandProtocol.formatResponse(null));
        assertEquals("END", CommandProtocol.formatResponse(""));
        assertEquals(
            "Response from server" + "\nEND",
            CommandProtocol.formatResponse("Response from server")
        );
        assertEquals("line1\nline2" + "\nEND", CommandProtocol.formatResponse("line1\nline2\n"));
    }
}
