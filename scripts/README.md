# Scripts
This section is used for scripts used during development (e.g. testing). These scripts are not intended to be used by end-users of the package.

## UML generation
You can generate the UML diagrams for the project using the provided scripts. The UML diagrams are generated from the source code and can help you understand the structure and relationships between different classes and components in the project.

This script uses the plantuml (GPL) and the mirajp1/java2plantuml (GPL v3.0) tools to create UML diagrams from the source code. The tools .jar files are already inside the `scripts/lib/` directory so you don't need to install them separately.

To run the script, navigate to the `scripts` directory and execute the following command:

### UNIX (Linux/macOS)
If you are on a UNIX system (e.g. Linux or macOS), you can run the script using the terminal:
```bash
./generate_uml.sh
```
You may need to give the script execute permissions before running it:
```bash
chmod +x generate_uml.sh
```

### Windows
If you are on a Windows system, you can run the script using the Command Prompt:
```batch
.\generate_uml.bat
```

---
After running the script, you will find the generated UML diagram in the `deliverables/` directory.
