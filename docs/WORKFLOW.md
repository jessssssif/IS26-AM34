# Project Workflow
This is just an initial workflow idea for our project. We can adjust it as needed. 

## Branching Strategy
- `main` → stable code
- `feature/<name>` → new features

## Pull Requests
yet to be defined.

## Coding Style
- Javadoc for all public methods

## Testing
- Every new feature must include unit tests
- Run `mvn test` before pushing

## Maven Usage (General Dev Instructions)

Use Maven from the repository root for all routine development tasks.

### Daily commands
- `mvn compile` to quickly verify code compiles
- `mvn test` before each push
- `mvn clean javafx:run` to run the JavaFX application locally

### When to run a fuller check
- Run `mvn package` before opening or updating larger pull requests
- Run `mvn clean` when you suspect stale build artifacts

