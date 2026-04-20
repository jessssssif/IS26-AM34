package it.polimi.ingsw.server.handler.tcp;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.handler.tcp.TcpMessageCodec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Server-side TCP session skeleton for one connected client.
 */
public class TcpClientSession implements ClientEventSink {

    private final ConnectionId connectionId;
    private final TcpMessageCodec codec;
    private final Socket socket;
    private final BufferedReader input;
    private final PrintWriter output;
    private final Consumer<String> incomingLineConsumer;
    private final Runnable closeHook;

    private Thread readThread;
    private volatile boolean running;

    public TcpClientSession(
            ConnectionId connectionId,
            TcpMessageCodec codec
    ) {
        this(connectionId, null, codec, null, null);
    }

    public TcpClientSession(
            ConnectionId connectionId,
            Socket socket,
            TcpMessageCodec codec,
            Consumer<String> incomingLineConsumer,
            Runnable closeHook
    ) {
        this.connectionId = Objects.requireNonNull(connectionId, "connectionId cannot be null");
        this.codec = Objects.requireNonNull(codec, "codec cannot be null");
        this.socket = socket;
        this.incomingLineConsumer = incomingLineConsumer;
        this.closeHook = closeHook;
        try {
            this.input = socket == null
                    ? null
                    : new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)
            );
            this.output = socket == null
                    ? null
                    : new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to open TCP session streams", ex);
        }
    }

    public ConnectionId getConnectionId() {
        return connectionId;
    }

    public void startReadLoop() {
        if (input == null || incomingLineConsumer == null || readThread != null) {
            return;
        }
        running = true;
        readThread = new Thread(this::runLoop, "tcp-session-" + connectionId.value());
        readThread.setDaemon(true);
        readThread.start();
    }

    public void close() {
        running = false;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // noop
            }
        }
    }

    @Override
    public void pushEvent(NetworkEvent event) {
        if (output == null) {
            throw new IllegalStateException("TCP session is not bound to a socket");
        }
        output.println(codec.encodeEvent(event));
        output.flush();
    }

    private void runLoop() {
        try {
            String line;
            while (running && (line = input.readLine()) != null) {
                incomingLineConsumer.accept(line);
            }
        } catch (IOException ignored) {
            // socket closure is expected on disconnect
        } finally {
            close();
            if (closeHook != null) {
                closeHook.run();
            }
        }
    }
}
