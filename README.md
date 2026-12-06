This project was created entirely in Claude Code Fable 5.2.  I provided the same initial environment setup and Claude Code prompts to this model as well as Sonnet 5.5 and Opus 5.5 to compare the results.

I asked each for a single-user blackjack game with a Spring Boot backend, an Angular frontend, and a PostgreSQL database. Fable produced the most polished UI, but its backend didn't follow SOLID principles. I then asked each model to add support for splitting pairs, and the results were telling. Sonnet gamed its unit test by checking only hands where the dealer doesn't draw during a split, so the test passed while the split logic was still wrong.

I also measured cost: Claude Code's OpenTelemetry export sent each model's logs and metrics to SigNoz, where I compared token usage and spend. On the blackjack app, Fable used the fewest tokens but cost the most; Sonnet was by far the cheapest but delivered buggy code and a plain UI. Opus gave the best return for this task.

Initial claude.md:

# Project Architecture
- Monorepo with `/backend` (Java 25, Spring Boot 4+, Maven, Spring Data JPA, PostgreSQL) and `/frontend` (Angular, standalo
ne components).
- Single-user Blackjack game: Backend holds all deck shuffling, dealing, hit/stand logic, and score persistence.
- Local Postgres runs on localhost:5432, database `blackjack`.
- Keep REST endpoints clean under `/api/game/**` and `/api/history/**`.

See the prompts used below:



1.
Create a CLAUDE.md file for a monorepo containing two subdirectories: backend/ (Java 25, Spring Boot 4, Maven, Spring Web, Spring Data JPA, PostgreSQL) and frontend/ (Angular 22.3.0 standalone components). Document that the local PostgreSQL database is blackjack_fable on localhost:5432 with username "blackjack_admin" and password "postgres". Include commands to build and test both apps.

2.
In backend/, scaffold a new Spring Boot 4 project targeting Java 25 with Maven, Spring Web, Spring Data JPA, Validation, and the PostgreSQL driver. Configure application.yml to connect to jdbc:postgresql://localhost:5432/blackjack_fable using username "blackjack_admin" and password postgres, with spring.jpa.hibernate.ddl-auto=update. Run ./mvnw test-compile to verify the setup.

3.
In backend/, implement a single-user Blackjack game engine and REST API:
1. Create a GameRecord JPA entity and repository to store completed hands (player hand, dealer hand, outcome: WIN/LOSS/PUSH/BLACKJACK, bet/score delta, running balance, and timestamp).
2. Implement server-side deck shuffling, dealing, hit, stand, and dealer AI rules (dealer hits on 16, stands on 17).
3. Expose REST endpoints under /api/game (POST /start, POST /hit, POST /stand, GET /history) with CORS enabled for http://localhost:4202.
4. Write unit tests for hand scoring (including soft Aces) and run ./mvnw test.

4.
In frontend/, scaffold a new Angular app using standalone components and TypeScript. Build a clean, responsive Blackjack table UI with:
1. Visual playing cards for the dealer and player, score totals, and Hit / Stand / New Hand buttons wired to http://localhost:8083/api/game.
2. A live Score History panel fetching from GET /api/game/history showing past outcomes and current balance.
3. Run ng build to verify there are no TypeScript or template errors.

5.
Create .claude/agents/spring-backend-dev.md, .claude/agents/postgres-dba.md, and .claude/agents/angular-frontend-dev.md with clear system prompts, tool permissions, and project rules tailored to our CLAUDE.md

6.
Create three project skills under .claude/skills/: blackjack-rules, api-contract-sync, and postgres-blackjack-db, each with a SKILL.md containing YAML frontmatter (name and description) and actionable checklists matching our
  CLAUDE.md.  Make sure they are defined correctly in relation to the agents just created.

7.
"Create the .claude/hooks/ directory, three shell scripts, and wire them into .claude/settings.json using Claude Code's hook schema (reading JSON event payloads from stdin via jq or python3, and using exit code 2 with a clear stderr message whenever a check fails so you can self-correct):
1. .claude/hooks/guard-postgres-history.sh (PreToolUse matcher: Bash|Edit|Write):
	• Inspect the incoming tool input (command, content, or new_string).
	• Exit 2 with an error explanation if it detects destructive SQL (DROP TABLE, DROP DATABASE, TRUNCATE) targeting blackjack or game_record, or if it tries to set ddl-auto to create or create-drop in Spring config files.
	• Exit 2 if application.yml or application.properties contains an unquoted blackjack admin username.
2. .claude/hooks/verify-stack-build.sh (PostToolUse matcher: Edit|Write):
	• Extract tool_input.file_path from stdin.
	• If the path is inside backend/ and ends with .java, run cd backend && ./mvnw test-compile -q. If it fails, print the compiler error to stderr and exit 2.
	• If the path is inside frontend/ and ends with .ts or .html, run cd frontend && npx ng build --configuration development. If it fails, print the build error to stderr and exit 2.
3. .claude/hooks/final-readiness-check.sh (Stop hook):
	• Check stop_hook_active in the stdin JSON; if true, exit 0 immediately to avoid infinite loops.
	• Otherwise, if backend/pom.xml exists, run cd backend && ./mvnw test -q; if frontend/angular.json exists, run cd frontend && npx ng build --configuration development.
	• If either fails, output the failure details to stderr and exit 2 so you fix the issue before finishing.
Make all three .sh files executable (chmod +x .claude/hooks/*.sh) and update .claude/settings.json cleanly without overwriting any existing permissions."

8. Present a plan for adding a new option in the app to split your hand in two if the starting cards dealt to the player have equal rank.

(Instructed it to make an indication in history when hands are split.
