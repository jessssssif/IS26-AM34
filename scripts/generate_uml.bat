@echo off
REM Renders the curated PlantUML diagrams in deliverables/ into PNG.
REM The diagrams are hand-curated (not auto-generated from source).
REM To update them, edit the .puml files directly in deliverables/.

cd /d "%~dp0..\deliverables"

for %%P in (uml_model.puml uml_controller.puml uml_view.puml uml_network.puml sequence_fase0_connessione.puml sequence_fase1_colore.puml sequence_fase2_totem.puml sequence_fase3_turno.puml sequence_fase4_eventi.puml sequence_fase5_fine_partita.puml) do (
    echo Rendering %%P
    java -DPLANTUML_LIMIT_SIZE=48000 -jar ..\scripts\lib\plantuml.jar -theme carbon-gray -Sscale=1.8 "%%P"
)

echo.
echo Done. Generated PNGs:
dir /b *.png

pause
