#!/bin/bash
# Renders the curated PlantUML diagrams in deliverables/ into PNG.
#
# The diagrams are hand-curated (not auto-generated from source) so they
# show only the classes and relations that matter for each concern.
# To update them, edit the .puml files directly in deliverables/.
#
# Diagrams rendered:
#   model.png             — game.model.* (Player, Card hierarchy, Dashboard, enums)
#   controller.png        — game.controller.* + client.lobby + client.match
#   view.png              — CLI + JavaFX scene controllers + observer hooks
#   network.png           — shared.protocol + transport + middleware (client + server)
#   sequence_connect.png  — client connect + lobby load
#   sequence_turn.png     — pick card + end turn
#   sequence_event_push.png — server event fan-out to TCP + RMI clients

set -e
cd "$(dirname "$0")/../deliverables"

PUMLS=(
  uml_model.puml
  uml_controller.puml
  uml_view.puml
  uml_network.puml
  sequence_fase0_connessione.puml
  sequence_fase1_colore.puml
  sequence_fase2_totem.puml
  sequence_fase3_turno.puml
  sequence_fase4_eventi.puml
  sequence_fase5_fine_partita.puml
)

for puml in "${PUMLS[@]}"; do
  echo "-> rendering $puml"
  java -DPLANTUML_LIMIT_SIZE=48000 \
       -jar ../scripts/lib/plantuml.jar \
       -theme carbon-gray \
       -Sscale=1.8 \
       "$puml"
done

echo ""
echo "Done. Generated PNGs in deliverables/:"
ls -lh *.png
