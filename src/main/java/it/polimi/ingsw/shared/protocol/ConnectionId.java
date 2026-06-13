package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import java.io.Serial;
/**
 * Opaque identifier for a connected client endpoint.
 *
 * <p>Assigned by the server transport when a connection is established
 * (one TCP socket, or one RMI client registration) and used as the key
 * for {@code ServerConnectionRegistry}'s per-connection lookups. Unlike
 * {@code nickname}, a {@code ConnectionId} is never normalised or
 * compared case-insensitively — it is an opaque token with no
 * user-visible meaning.
 *
 * <p>Because the same nickname may be registered from several
 * connections at once (see {@code docs/NETWORK_ARCHITECTURE.md}
 * &sect;6.2), {@code ConnectionId} is what disambiguates them:
 * {@code ServerConnectionRegistry.getSink(ConnectionId)} resolves the
 * sink for one specific connection, regardless of how many other
 * connections share the same nickname.
 *
 * @param value the opaque connection token
 */
public record ConnectionId(String value) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
