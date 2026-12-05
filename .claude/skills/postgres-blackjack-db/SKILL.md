---
name: postgres-blackjack-db
description: How to connect to, inspect, audit, and safely change the local PostgreSQL database blackjack_fable and its game_records table. Use for psql access, connection or startup failures, checking the schema against the GameRecord entity, querying or auditing game history and balance, resetting history, and any entity change that Hibernate's ddl-auto=update will not apply.
---

# PostgreSQL: blackjack_fable

## Connection

| Setting | Value |
|---|---|
| Host / port | `localhost:5432` |
| Database | `blackjack_fable` |
| Username / password | `blackjack_admin` / `postgres` (local development only) |
| JDBC URL | `jdbc:postgresql://localhost:5432/blackjack_fable` |

```sh
PGPASSWORD=postgres psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U blackjack_admin -d blackjack_fable -c "..."
```

Always pass `-c` or `-f`; an interactive session will hang. `CLAUDE.md` is the source of truth for these values, and `backend/src/main/resources/application.yml` must match it.

## Schema

Hibernate owns the schema (`spring.jpa.hibernate.ddl-auto: update`); there are no migration files. The entity `backend/src/main/java/com/blackjackfable/backend/game/GameRecord.java` is the source of truth. The one table:

`game_records`

| Column | Type | Notes |
|---|---|---|
| `id` | `bigint` identity, primary key | Order of play |
| `player_hand`, `dealer_hand` | `varchar(255)` | Space-separated codes, e.g. `AS 10H` |
| `player_score`, `dealer_score` | `integer` | |
| `outcome` | `varchar(16)` | CHECK: `WIN`, `LOSS`, `PUSH`, `BLACKJACK` |
| `bet`, `balance_delta`, `balance` | `numeric(12,2)` | `balance` is the running balance after the hand |
| `played_at` | `timestamptz` | |
| `split_hand` | `integer`, nullable | 1 or 2 for a hand from a split (the two rows are consecutive and share `dealer_hand` and `played_at`); null otherwise |

Every column except `split_hand` is `NOT NULL`. The game's current balance is the `balance` of the row with the highest `id`; with no rows it is 1000.00.

## Checklist: read-only inspection (no permission needed)

- [ ] Server up: `pg_isready -h localhost -p 5432`
- [ ] Table matches the entity: `\d+ game_records`, compared column by column with `GameRecord.java`
- [ ] Recent hands: `SELECT id, outcome, bet, balance_delta, balance, played_at FROM game_records ORDER BY id DESC LIMIT 20;`
- [ ] Totals: `SELECT outcome, count(*), sum(balance_delta) FROM game_records GROUP BY outcome;`
- [ ] Balance chain (returns the rows that break it; expect none):

```sql
SELECT id, balance, balance_delta, prev
FROM (SELECT id, balance, balance_delta,
             lag(balance, 1, 1000.00) OVER (ORDER BY id) AS prev
      FROM game_records) t
WHERE balance <> prev + balance_delta;
```

- [ ] Payouts match the rules (expect none): `SELECT id, outcome, bet, balance_delta FROM game_records WHERE balance_delta <> CASE outcome WHEN 'WIN' THEN bet WHEN 'BLACKJACK' THEN round(bet * 1.5, 2) WHEN 'PUSH' THEN 0 ELSE -bet END;`

## Checklist: backend will not start or connect

- [ ] `pg_isready` — is PostgreSQL running on 5432?
- [ ] Does the database exist and accept the login? Run the `psql` command above with `-c "select current_user, current_database()"`.
- [ ] Do the URL, username, and password in `application.yml` match the table above?
- [ ] Can the role create tables? `SELECT has_schema_privilege('blackjack_admin', 'public', 'CREATE');` Hibernate needs it to create and extend `game_records`.
- [ ] Report the exact error text from the backend log. Creating a role or database, or granting privileges, is a change: see the next checklist.

## Checklist: any change to data or schema

`UPDATE`, `DELETE`, `TRUNCATE`, `ALTER`, `DROP`, `CREATE`, and role or privilege changes.

- [ ] The task explicitly asks for this specific change. If it does not, stop: put the exact SQL, what it does, and the affected row count in your report, and run nothing.
- [ ] Look first: `SELECT count(*)` with the same `WHERE`, or `\d` for the object.
- [ ] Back up: `PGPASSWORD=postgres pg_dump -h localhost -p 5432 -U blackjack_admin -t game_records blackjack_fable > <absolute path>.sql`, and report the full path.
- [ ] Stop the backend first if it is running. It holds a hand in memory and reads the balance from the latest row, so changing rows underneath it gives confusing results.
- [ ] Run inside `BEGIN; ... COMMIT;`. Check the row count before committing; `ROLLBACK` if it is not what you expected.
- [ ] Re-run the balance-chain query afterwards. Deleting or editing a row in the middle of history breaks every later balance.
- [ ] Never drop or recreate the database, and never touch another database on this server.

Resetting the game to a fresh 1000.00 balance means removing every row: `TRUNCATE game_records RESTART IDENTITY;`. It deletes the whole history and cannot be undone without the backup, so it needs the same explicit request as any other change.

## Checklist: an entity change Hibernate will not apply

`ddl-auto: update` adds new tables and new columns. It does not do any of the following, so each needs reviewed SQL as well as the Java change:

- [ ] Rename a column or table (Hibernate adds a new empty one and leaves the old one).
- [ ] Drop a column that was removed from the entity.
- [ ] Change a column's type, length, precision, or nullability.
- [ ] Add a `NOT NULL` column to a table that already has rows (the `ALTER` fails; add it nullable or with a default, backfill, then tighten).
- [ ] Update the `game_records_outcome_check` constraint when a value is added to the `Outcome` enum. Until it is changed, inserts with the new value fail.
- [ ] Add an index that is not declared on the entity. Prefer declaring it on the entity (`@Table(indexes = ...)`) so the schema and the code stay together.

For each: change the entity first, write the matching SQL, apply it with the change checklist above, then start the backend and confirm `\d+ game_records` matches the entity.

## Who does what

- `postgres-dba` runs everything in this file. It does not edit Java or YAML; when the fix belongs in the entity or `application.yml`, it describes the change for `spring-backend-dev`.
- `spring-backend-dev` changes entities and configuration. When a change falls in the "Hibernate will not apply" list, it does not run SQL itself; it reports the needed change for `postgres-dba`. It may use the read-only checklist.
- `angular-frontend-dev` does not touch the database.
- If a `GameRecord` field changes, the JSON changes too: follow `api-contract-sync`.
