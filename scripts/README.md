# Scripts

Development helpers, not for end users.

## Diagram generation

The project ships **10 curated PlantUML diagrams** in `deliverables/`:

### Class diagrams (UML)

| File | Concern |
|---|---|
| `uml_model.puml` → `model.png` | `game.model.*` — Player, Card hierarchy, Dashboard, enums |
| `uml_controller.puml` → `controller.png` | `game.controller.*` + `client.lobby` + `client.match` |
| `uml_view.puml` → `view.png` | CLI view + JavaFX scene controllers + Observer hooks |
| `uml_network.puml` → `network.png` | `shared.protocol` + transport + middleware (client + server) |

### Sequence diagrams (per game phase)

| File | Game phase |
|---|---|
| `sequence_fase0_connessione.puml` → `sequence_fase0_connessione.png` | Connessione + Lobby (pre-game) |
| `sequence_fase1_colore.puml` → `sequence_fase1_colore.png` | Scelta colore del totem |
| `sequence_fase2_totem.puml` → `sequence_fase2_totem.png` | Posizionamento totem sul tracciato offerta |
| `sequence_fase3_turno.puml` → `sequence_fase3_turno.png` | Turno del giocatore (pick card + end turn) |
| `sequence_fase4_eventi.puml` → `sequence_fase4_eventi.png` | Risoluzione eventi fine round (Hunt → Ritual → Paintings → Sustentance) |
| `sequence_fase5_fine_partita.puml` → `sequence_fase5_fine_partita.png` | Scoring finale + leaderboard |

The `.puml` sources are **hand-curated**, not auto-generated from the
source code. The earlier attempt to auto-generate via `java2plantuml`
was abandoned: that tool only supports Java up to ~12 (it can't parse
records, switch expressions, or pattern matching), and even when it
worked it produced a single 1274-line mega-diagram that was unreadable.

To update a diagram, edit the corresponding `.puml` file in
`deliverables/` and re-run the generation script:

### UNIX (Linux / macOS)
```bash
./generate_uml.sh
```

### Windows
```batch
.\generate_uml.bat
```

Both scripts shell out to `lib/plantuml.jar` (GPL, vendored).
