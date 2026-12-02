# AGENTS.md

## Product
- Liima (AMW - Automated Middleware) is a Java EE application for managing configurations of Java EE applications across multiple environments with automated deployment capabilities.

## Approach
- Think before acting. Read existing files before writing code.
- Be concise in output but thorough in reasoning.
- Prefer editing over rewriting whole files.
- Do not re-read files you have already read unless the file may have changed.
- Test your code before declaring done.
- Update `release-changelog.md` under `# Unreleased` for code changes that affect user-visible behavior or fix a user-facing bug.
- No sycophantic openers or closing fluff.
- Keep solutions simple and direct. No over-engineering.
- If unsure: say so. Never guess or invent file paths.
- User instructions always override this file.

## Database migrations
- After adding or changing Liquibase changesets, update the tracked H2 test database from the repository root with `(cd AMW_db_scripts && ./update_h2_test_db.sh)`.
- Include the updated `AMW_business/src/test/resources/integration-test/testdb/amwFileDbIntegrationEmpty.mv.db` fixture with the migration changes.
- Verify with `mvn -pl AMW_business -am -Dtest=LiquibaseChangeSetTest -Dsurefire.failIfNoSpecifiedTests=false test`. If `shouldNotHaveAnyOpenChangeSets` reports pending changesets, update the fixture rather than weakening the test.

## Efficiency
- Read before writing. Understand the problem before coding.
- No redundant file reads. Read each file once.
- One focused coding pass. Avoid write-delete-rewrite cycles.
- Test once, fix if needed, verify once. No unnecessary iterations.
- Budget: 50 tool calls maximum. Work efficiently.