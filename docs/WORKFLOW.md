# Development Workflow & Contribution Guidelines

This document outlines the standard operating procedures for the MESOS project. Adhering to these guidelines ensures code quality, maintainability, and smooth collaboration across the development team.

---

## 1. Branching Strategy

We employ a structured branching model to manage features and releases:

- **`main`**: The stable branch. It contains production-ready code. Direct commits are discouraged; all changes should arrive via verified Pull Requests.
- **`feature/<feature-name>`**: Used for developing new functionality. Branches should be short-lived and focused on a single logical change.
- **`fix/<issue-name>`**: Dedicated branches for bug fixes and urgent patches.

---

## 2. Coding Standards & Documentation

To maintain high readability and professional standards:

- **Naming Conventions**: Follow standard Java CamelCase conventions.
- **Documentation**: All public classes and methods **must** include Javadoc. Explain the "why" and "how" of the implementation, not just the "what."
- **Clean Code**: Prioritize readability over cleverness. Keep methods focused (Single Responsibility Principle).

---

## 3. Testing Requirements

A feature is not considered complete until it is fully verified.

- **Unit Testing**: Every new component must be accompanied by relevant unit tests using JUnit 5 and Mockito.
- **Pre-Push Check**: Always run `mvn test` locally before pushing to the repository.
- **Integrational Stability**: For major networking or logic changes, ensure that the project compiles and builds successfully using `mvn package`.

---

## 4. Maven Lifecycle Management

Use Maven from the project root for consistent build environments.

### Daily Development
- `mvn compile`: Quick syntax and dependency check.
- `mvn test`: Execute the test suite.
- `mvn javafx:run`: Launch the graphical interface for manual verification.

### Pre-Release & CI
- `mvn clean install`: Perform a full clean build and install artifacts to the local repository.
- `mvn jacoco:report`: Generate code coverage reports (found in `target/site/jacoco/index.html`).

---

## 5. Pull Request Process

When a feature is ready for integration:
1. Ensure your branch is up-to-date with `main`.
2. Verify all tests pass locally.
3. Open a Pull Request with a clear description of the changes, any new dependencies, and the testing performed.
4. Await peer review and address any feedback before merging.


