@echo off
REM Generating PlantUML file from source
java -jar .\lib\java2plantuml.jar ..\src

REM Converting PlantUML to image
java -jar .\lib\plantuml.jar .\output.puml

echo Diagram generation complete!
echo Moving the generated diagram to the deliverable folder...

move .\output.png ..\deliverables\uml_diagram.png
del .\output.puml

echo Generated UML diagram saved in ..\deliverables\uml_diagram.png
pause
