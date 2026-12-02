# Vakt - TCP Remote Task Execution Server

Vakt is a Java 25 multi-client TCP server that executes whitelisted OS commands over a line-oriented network protocol, handles concurrent sessions on Virtual Threads, drains output streams asynchronously to prevent pipe deadlocks, and enforces per-command execution timeouts.

## Features

- **Whitelisted Command Execution:** Map safe command aliases in a `;`-delimited `whitelist.txt` file with `#` comment support, launching processes directly via `ProcessBuilder` without invoking a system shell.
- **Process Management & Deadlock Prevention:** Merges `stdout`/`stderr` (`redirectErrorStream(true)`) and drains process output concurrently on Java Virtual Threads (`Thread.ofVirtual()`) to prevent OS pipe-buffer deadlocks.
- **Timeout Enforcement:** Enforces per-command execution timeouts and forcibly terminates hung processes (`destroyForcibly()`).
- **Virtual-Thread Session Concurrency:** Dispatches each incoming TCP client connection on a lightweight virtual thread (`Executors.newVirtualThreadPerTaskExecutor()`) with guaranteed session cleanup.
- **Live Telemetry & Execution History:** Tracks server uptime, active client count, per-alias execution counts, and a bounded ring buffer of recent command runs (`STATS` and `HISTORY`).

## Project Structure

```text
├── pom.xml
├── whitelist.txt
└── src/
    ├── main/java/vakt/
    │   ├── VaktServer.java
    │   ├── ClientHandler.java
    │   ├── VaktClient.java
    │   ├── CommandProtocol.java
    │   ├── SystemCommandExecutor.java
    │   └── ServerStats.java
    └── test/java/vakt/
        ├── CommandProtocolTest.java
        ├── ServerStatsTest.java
        ├── SystemCommandExecutorTest.java
        └── VaktIntegrationTest.java
```

## **Requirements**

- **Java 25+**
- **Maven 3.9+**

## **Configuration Format**

Create a plain-text whitelist file (`whitelist.txt`) in the project root using the format:

```text
<Alias>; <Command and Arguments>
```

**Example whitelist.txt:**

```text
# Lines starting with # and blank lines are ignored
java; java -version
uptime; uptime
echo; java --version
```

## **Usage**

### **1. Compile**

```bash
mvn compile
```

### **2. Start the Server**

```bash
java -cp target/classes vakt.VaktServer
```

_(Listens on port `9090` by default and loads `whitelist.txt` from the project root.)_

### **3. Connect with the Interactive Client**

In a second terminal:

```bash
java -cp target/classes vakt.VaktClient
```

### **Client Arguments**

| Argument | Description                               | Default     |
| -------- | ----------------------------------------- | ----------- |
| `<host>` | Hostname or IP address of the Vakt server | `localhost` |
| `<port>` | TCP port the Vakt server is listening on  | `9090`      |

**Example:**

```bash
java -cp target/classes vakt.VaktClient localhost 9090
```

### **Supported Protocol Commands**

| Command       | Description                                          | Example Response                                                         |
| ------------- | ---------------------------------------------------- | ------------------------------------------------------------------------ |
| `PING`        | Check server connectivity                            | `PONG`                                                                   |
| `RUN <alias>` | Execute a whitelisted command by alias               | `<command output>`                                                       |
| `STATS`       | Display uptime, active clients, and execution counts | `Active clients: 1 \| Commands per alias: [java=1] \| Server uptime: 35` |
| `HISTORY`     | Display recent command executions and exit codes     | `Alias: java \| Exit Code: 0`                                            |
| `QUIT`        | Close the client session cleanly                     | `BYE`                                                                    |

### **Example Session**

```text
vakt> PING
PONG
vakt> RUN java
Exit Code: 0
openjdk version "25.0.5.1" 2026-11-17 LTS
OpenJDK Runtime Environment Temurin-25.0.5.1+2 (build 25.0.5.1+2-LTS)
OpenJDK 64-Bit Server VM Temurin-25.0.5.1+2 (build 25.0.5.1+2-LTS, mixed mode, sharing)
vakt> STATS
Active clients: 1 | Commands per alias: [java=1] | Server uptime: 35
vakt> HISTORY
Alias: java | Exit Code: 0
vakt> QUIT
BYE
```

## **Running Tests**

Unit and end-to-end TCP integration tests are written with **JUnit 5** and run via Maven:

```bash
mvn test
```
