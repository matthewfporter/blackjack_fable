---
name: api-contract-sync
description: Keeps the /api/game REST contract identical on both sides — Spring controller and DTOs in backend/, Angular client and types in frontend/. Use when adding or changing an endpoint, a request or response field, an enum value, a status code, a port, or CORS, and when the frontend and backend disagree (unexpected 4xx, undefined field, CORS error in the browser).
---

# API contract sync

The contract is defined by the backend and mirrored by hand in the frontend. Nothing generates one side from the other, so every change has two halves, and the change is not done until both are.

## The contract today

Base URL `http://localhost:8083/api/game`. Every endpoint stays under `/api/game/**`.

| Method and path | Request body | Success | Errors |
|---|---|---|---|
| `GET /api/game` | — | 200 `GameView` of the hand in progress, or 204 with no body | — |
| `POST /api/game/start` | optional `{ "bet": number }`; no body means bet 10 | 200 `GameView` | 400 invalid bet, 409 hand already in progress |
| `POST /api/game/hit` | — | 200 `GameView` | 409 no hand in progress |
| `POST /api/game/stand` | — | 200 `GameView` | 409 no hand in progress |
| `POST /api/game/split` | — | 200 `GameView` | 409 no hand in progress, or split not allowed |
| `GET /api/game/history` | — | 200 `GameRecord[]`, newest first | — |

Errors are problem-details JSON; the frontend shows the `detail` string.

`GameView`: `status` (`IN_PROGRESS` \| `FINISHED`), `hands` (`HandView[]`: one, or two after a split), `activeHand` (index of the hand being played; null once finished), `canSplit` (boolean, decided by the server), `dealerHand` (`Card[]`), `dealerScore`, `balanceDelta` (total over all hands; null until finished), `balance`. While `IN_PROGRESS`, `dealerHand` and `dealerScore` cover only the face-up card.

`HandView`: `cards` (`Card[]`), `score`, `outcome` (null until finished), `bet`, `balanceDelta` (null until finished).

`GameRecord`: `id`, `playerHand` and `dealerHand` (strings of space-separated codes such as `"AS 10H"`), `playerScore`, `dealerScore`, `outcome`, `bet`, `balanceDelta`, `balance`, `playedAt` (ISO-8601 string), `splitHand` (1 or 2 for a hand from a split, else null).

`Card`: `rank` (`TWO` … `TEN`, `JACK`, `QUEEN`, `KING`, `ACE`), `suit` (`CLUBS`, `DIAMONDS`, `HEARTS`, `SPADES`). `Outcome`: `WIN`, `LOSS`, `PUSH`, `BLACKJACK`. Money fields are JSON numbers with two decimals.

## Where each half lives

| Part of the contract | Backend (`backend/src/main/java/com/blackjackfable/backend/`) | Frontend (`frontend/src/app/`) |
|---|---|---|
| Paths and methods | `game/GameController.java` | `game-api.ts` |
| Round view | `game/GameView.java`, `HandView.java`, `RoundStatus.java` | `models.ts` → `GameView`, `HandView`, `RoundStatus` |
| History row | `game/GameRecord.java` (getters are the JSON fields) | `models.ts` → `GameRecord` |
| Cards and enums | `game/Card.java`, `Rank.java`, `Suit.java`, `Outcome.java` | `models.ts`; label maps in `playing-card/playing-card.ts` and `history-panel/history-panel.ts`; `describeResult` in `app.ts` |
| Start request | `game/StartRequest.java` | `GameApi.start` |
| Error shape | `GameStateException` + handler in `GameController` | `describe()` in `app.ts` |
| Backend port | `server.port` in `backend/src/main/resources/application.yml` | `GAME_API_URL` in `game-api.ts`, and the message in `describe()` |
| Frontend origin | `FRONTEND_ORIGIN` in `config/GameConfig.java` | `serve.options.port` in `frontend/angular.json` |

## Checklist: backend half

- [ ] Keep the path under `/api/game/**`.
- [ ] Change the controller, record, or entity. Remember that every public getter on `GameRecord` becomes a JSON field, and every `GameView` component does too.
- [ ] Never add a field that exposes the dealer's hole card, the deck, or anything the player should not see mid-hand.
- [ ] Keep illegal moves as 409 through `GameStateException`, and bad input as 400 through Bean Validation.
- [ ] If a new HTTP method is used (anything beyond GET and POST), add it to `allowedMethods` in `GameConfig`. Do not widen the allowed origin.
- [ ] If `GameRecord` changed, it is also a schema change: follow `postgres-blackjack-db`.
- [ ] Run `./mvnw test` from `backend/`.
- [ ] Update the tables in this file.
- [ ] Report the exact contract difference for the other half: method, path, each field with its name, JSON type, nullability, and when it is present.

## Checklist: frontend half

- [ ] Start from the backend's reported difference, or read the Java sources in the table above. Do not infer the shape from what the UI seems to need.
- [ ] Update `models.ts` first: same field names, `number` for numeric fields, `string` for instants, `| null` wherever the backend can send null, string-literal unions for enums.
- [ ] Update `game-api.ts` for any path, method, or body change.
- [ ] For a new enum value, update every map and switch that is keyed by it (`RANK_LABELS`, `SUIT_SYMBOLS`, `OUTCOME_LABELS`, the `describeResult` switch, the `data-outcome` CSS selectors). The compiler flags the `Record<...>` maps; the CSS it does not.
- [ ] Update the fixtures in `app.spec.ts` so they match the new shape.
- [ ] Run `npm run build` and `npm test -- --watch=false` from `frontend/`.

## Checklist: ports and CORS

- [ ] Backend port and `GAME_API_URL` change together (currently 8083).
- [ ] Frontend dev port and `FRONTEND_ORIGIN` change together (currently 4202).
- [ ] Update `CLAUDE.md` in the same change; it is the source of truth for both ports.
- [ ] A browser CORS error almost always means one of these pairs is out of step, or the page was opened on a different port than 4202.

## Checklist: verifying both halves agree

- [ ] Diff by eye: each row of the "where each half lives" table, backend against frontend.
- [ ] Read-only live check with the backend running: `curl -i -H 'Origin: http://localhost:4202' http://localhost:8083/api/game` (expect 200 or 204 with `Access-Control-Allow-Origin`) and the same for `/history`.
- [ ] `POST /start`, `/hit`, `/stand`, and `/split` against a running server write rows to `game_records` and move the user's balance. Do not use them to verify a change unless an end-to-end check was asked for; if you do, report which rows you created.

## Who does what

Agents stay in their own directory, so a contract change is a hand-off, in this order:

1. `spring-backend-dev` does the backend half and reports the contract difference.
2. `angular-frontend-dev` does the frontend half from that report. If the frontend needs something the API lacks, it reports the need rather than editing `backend/`.
3. `postgres-dba` is involved only when `GameRecord` changed in a way Hibernate's `ddl-auto: update` will not apply.

Whoever coordinates the change (the main session) passes the report from step 1 into step 2 and confirms both builds pass before calling it done.
