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
 * <h2>Why views, not domain objects, cross the wire</h2>
 * None of {@code Player}, {@code Card} or {@code Dashboard} from
 * {@link it.polimi.ingsw.game.model} is ever serialised directly,
 * deliberately: {@code game.model} has no {@code Serializable}/JSON
 * annotations and no stable wire identity, so its internal shape can change
 * (a new field on {@code Player}, a renamed method on {@code BuildingCard})
 * without breaking the protocol. {@code CardViewBuilder} is the single,
 * server-side translation point — the only code that reads a model
 * {@code Card} and produces the flat, kind-tagged {@code CardView} the client
 * understands. The {@code extras} map on {@code CardView} exists for the same
 * reason as the {@code payload} map on {@code NetworkEvent}: a kind-specific
 * detail (e.g. an Inventor's icon, a building's discount) that not every card
 * has, expressed without a subclass per card kind on the wire.
 *
 * @see it.polimi.ingsw.shared.match.VirtualView
 * @see it.polimi.ingsw.server.db
 */
package it.polimi.ingsw.shared.match.view;
