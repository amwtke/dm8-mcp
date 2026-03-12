# Repository Guidelines

## Project Structure & Module Organization
`src/main/java/com/example/dmmcp` contains the application entry point and the main packages: `config` for Spring properties and datasource wiring, `mcp` for MCP server bootstrap, `service` for JDBC and metadata access, and `util` for defensive helpers such as `SqlGuard`. Runtime configuration lives in `src/main/resources/application.yml`. `codex.mcp.json` provides a local MCP client launch example. `target/` is generated build output and should not be edited. Place tests under `src/test/java`, mirroring the production package structure.

## Build, Test, and Development Commands
- `mvn clean package -DskipTests`: builds the runnable Spring Boot jar in `target/`.
- `mvn test`: runs the JUnit/Spring Boot test suite.
- `java -jar target/dm-mcp-server-1.0.0.jar`: starts the STDIO MCP server locally.
- `mvn install:install-file -DgroupId=com.dameng -DartifactId=dm8-jdbc -Dversion=8.1.3 -Dpackaging=jar -Dfile=/path/to/DmJdbcDriver18.jar`: installs the DM8 JDBC driver before uncommenting the `com.dameng:dm8-jdbc` dependency in `pom.xml`.

## Coding Style & Naming Conventions
Use Java 17 and the existing Spring Boot 3 style: 4-space indentation, one top-level class per file, lowercase package names, `PascalCase` class names, `camelCase` members, and `UPPER_SNAKE_CASE` constants. Keep comments short and purposeful. Preserve the current separation of concerns: configuration in `config`, MCP tool wiring in `mcp`, database logic in `service`, and shared guards in `util`.

## Testing Guidelines
Use `spring-boot-starter-test` with JUnit 5. Name test classes `*Test.java` and place them under `src/test/java/com/example/dmmcp/...`. Prioritize focused tests around `SqlGuard`, schema allowlist handling, and metadata/query paths in `DatabaseExplorerService`. No coverage gate is configured now, but new behavior should ship with at least one targeted test.

## Commit & Pull Request Guidelines
This checkout does not include `.git` metadata, so no repository-specific commit format can be inferred from history. Use short imperative commit subjects such as `Add query timeout validation`. Keep pull requests small, describe behavior and configuration changes clearly, link issues when available, and attach sample MCP requests/responses or logs when tool behavior changes.

## Security & Configuration Tips
Do not commit real DM8 credentials. Keep `app.database.allowed-schemas` restrictive, run with a database account that only has `SELECT` privileges, and prefer externalized `application.yml` files when launching the jar from MCP client config.
