# Upload and submission

## Included files

The submission contains the supplied production source, all five test classes, both CSV resources, `pom.xml`, both Maven wrapper scripts, `.mvn/wrapper/maven-wrapper.properties`, the original license and assignment PDF, and the documentation.
Build output (`target/`), compiled classes/JARs, local mutation copies, caches, and machine-specific Java paths are excluded from the source archive.
The shared VS Code settings do not contain a local JDK path.

## Verify before upload

Use JDK 26 and run from the project root:

```powershell
java -version
javac -version
.\mvnw.cmd -version
.\mvnw.cmd verify
```

Expected test total: 127, with zero failures/errors/skipped cases and `BUILD SUCCESS`.
The first build on another machine needs Internet access for the wrapper and Maven dependencies.

## GitHub repository

Create a private GitHub repository. Keep it private through the end of 1405/08/09, then make it public according to the assignment's instructions. Check the course announcement for any changed deadline or visibility instructions.
The assignment is submitted as the repository URL plus the final commit hash in the course LMS; a ZIP alone is a handoff copy, not a replacement for those required items.

If the local folder is not already a Git repository, initialize it after creating the empty private remote repository:

```powershell
git init
git add .
git commit -m "Complete controller tests, AutoDriver review, and parameterized tests"
git branch -M main
```

Add the actual repository URL as the origin remote, then push `main`.
The remote URL depends on your GitHub account/repository and is intentionally not embedded here.
Include hidden files such as `.mvn/` and `.gitignore`; `git add .` includes them.
Check `git status` to confirm `target/` is ignored and all source/resources/docs were included.

After the final commit:

```powershell
git status
git rev-parse HEAD
```

Submit that full commit hash with the repository URL. The assignment requires the final commit to be before its submission deadline.
Ensure both team members understand the test choices and can explain the five parameter sources during the oral review.

## Quick review checklist

- Four controller test classes are present in the matching package.
- AutoDriverTest preserves and improves the original five scenarios.
- All five source annotations have examples on distinct production methods (see TESTING.md).
- Both CSV resources are committed, with their header rows skipped by CsvFileSource.
- No dedicated constructor/getter/setter tests were added.
- Tests are independent, descriptive, and check explicit expected behavior.
- Source archive or repository builds with Java 26 using the included wrapper.
- Repository visibility and URL/commit-hash submission follow the assignment instructions.
