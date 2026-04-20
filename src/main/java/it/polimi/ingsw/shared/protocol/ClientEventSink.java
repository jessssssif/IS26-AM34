package it.polimi.ingsw.shared.protocol;

/**
 * Sink for server-side outbound events directed to one client endpoint.
 */
public interface ClientEventSink {

    void pushEvent(NetworkEvent event);
}
