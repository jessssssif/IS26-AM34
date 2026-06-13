/**
 * Small, immutable DTOs ("views") carried by
 * {@link it.polimi.ingsw.shared.match.VirtualView} notifications and by
 * {@link it.polimi.ingsw.shared.match.view.PlayerSnapshotView} reconnection
 * snapshots. All are {@code record}s implementing
 * {@link java.io.Serializable} for RMI transport.
 *
 * <p><b>Card views.</b> {@link it.polimi.ingsw.shared.match.view.CardView}
 * is the wire snapshot of a card (name, kind &mdash;
 * {@code CHARACTER}/{@code BUILDING}/{@code EVENT} &mdash;, era, food,
 * prestige, and a kind-specific {@code extras} map);
 * {@link it.polimi.ingsw.shared.match.view.CardViewBuilder} is the single
 * place on the server that builds a {@code CardView} from a model
 * {@code Card}.
 *
 * <p><b>Per-event result views.</b>
 * {@link it.polimi.ingsw.shared.match.view.HuntResultView},
 * {@link it.polimi.ingsw.shared.match.view.SustentanceResultView}, and
 * {@link it.polimi.ingsw.shared.match.view.PaintingsChangeView} carry the
 * per-player food/prestige deltas produced when the corresponding event
 * card is resolved at the end of an era.
 * {@link it.polimi.ingsw.shared.match.view.OfferTileView} describes one
 * offer-track tile during the totem-placement phase (free/occupied,
 * pick counts, food action).
 *
 * <p><b>Player/turn/game views.</b>
 * {@link it.polimi.ingsw.shared.match.view.PlayerResourceView} is a minimal
 * food/prestige snapshot used in setup and turn notifications;
 * {@link it.polimi.ingsw.shared.match.view.PlayerSnapshotView} is the full
 * per-player state (color, resources, collected characters/buildings) sent
 * to a reconnecting client; {@link it.polimi.ingsw.shared.match.view.TurnOrderEntryView}
 * describes one seat in the turn order;
 * {@link it.polimi.ingsw.shared.match.view.EndGameScoreView} and
 * {@link it.polimi.ingsw.shared.match.view.LeaderboardEntryView} carry,
 * respectively, the final per-player score at game end and one row of the
 * all-time leaderboard returned by {@code ResultRepository}.
 *
 * @see it.polimi.ingsw.shared.match.VirtualView
 * @see it.polimi.ingsw.server.db
 */
package it.polimi.ingsw.shared.match.view;
