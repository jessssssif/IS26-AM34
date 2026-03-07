#!/bin/bash
# Generating PlantUML file from source
java -jar ./lib/java2plantuml.jar ../src

# Converting PlantUML to image
java -jar ./lib/plantuml.jar ./output.puml

echo "Diagram generation complete!"

echo "Moving the generated diagram to the deliverable folder..."

mv ./output.png ../deliverables/uml_diagram.png
rm ./output.puml

echo "Generated UML diagram saved in ../deliverables/uml_diagram.png"

# The script currently lacks error handling, so if any of the commands fail, it will not be reported.
