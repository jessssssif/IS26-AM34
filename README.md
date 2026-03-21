# Mesos

Mesos is a JavaFX application designed to offer a digital implementation of the board game "Mesos", owned by "Cranio Creations". The project as of now is in its early stages, with the main focus on setting up the development environment and establishing a solid foundation for future development.

## Game Domain Summary (for development)

This project models a 10-round card-drafting game where players:
- place Totems on an Offer Track,
- resolve card/resource actions in Offer order,
- manage Food and Prestige Points (PP),
- build tribes (Character cards) and structures (Building cards),
- resolve Events at round end.

From an implementation perspective, core mechanics to keep in mind are:
- round/phase sequencing,
- turn-order updates through Totem placement,
- row management (Upper/Lower rows + refill),
- event resolution order (Sustenance last),
- end-game scoring from Characters and Buildings.


## Development Setup (Maven)

This repository is in active development. Keep the setup simple and use Maven commands directly from the project root.

### Prerequisites
- JDK 11+ installed
- Maven 3.8+ installed

### Common commands

```bash
# compile sources
mvn compile

# run tests
mvn test

# run the JavaFX app
mvn clean javafx:run

# build package
mvn package

# clean build outputs
mvn clean
```

Use `mvn test` frequently during development, and run `mvn package` before opening large PRs to catch integration/build issues early.

## Team Guidelines

Quick link to the development guides and workflow.

- [WORKFLOW.md](docs/WORKFLOW.md) for team process
- [Javadoc](docs/javadoc/index.html) (once generated)

## Team Notes
