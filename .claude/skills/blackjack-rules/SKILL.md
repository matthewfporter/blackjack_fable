---
name: blackjack-rules
description: The Blackjack rules this game implements (scoring, soft Aces, dealer play, naturals, payouts, balance) and the checklist for changing or reviewing one. Use when adding, changing, debugging, or testing game logic in backend/, when a hand's outcome or payout looks wrong, or when deciding whether a behavior is a bug or the intended rule.
---

# Blackjack rules

The backend owns every rule. The code is in `backend/src/main/java/com/blackjackfable/backend/game/`; the frontend only draws what the server returns. If this file and the code disagree, treat it as a bug in one of them and say which you think is wrong; do not silently pick one.

## The rules as implemented

| Rule | Behavior | Where |
|---|---|---|
| Deck | One fresh 52-card deck, shuffled with `SecureRandom`, for every hand | `Deck`, `GameConfig.deckFactory` |
| Deal order | Player, dealer, player, dealer | `GameService.start` |
| Card values | 2–10 face value; J, Q, K are 10; Ace is 1 or 11 | `Rank`, `HandScorer` |
| Soft hands | At most one Ace counts as 11, and only when that does not bust | `HandScorer.score`, `isSoft` |
| Bust | Total over 21 | `HandScorer.isBust` |
| Natural | 21 on exactly two cards | `HandScorer.isBlackjack` |
| Player natural | Hand ends at the deal: `BLACKJACK`, pays 3:2. If the dealer also has a natural: `PUSH` | `GameService.start` |
| Dealer natural | Hand ends at the deal: `LOSS` | `GameService.start` |
| Hit | One card to the active hand. Over 21 loses that hand; exactly 21 stands automatically. Either way play moves to the next hand, or to the dealer | `GameService.hit`, `advance` |
| Split | Offered once per round, on the two starting cards only, when they have equal value (8‑8, A‑A, and any two ten-value cards such as K‑Q). The second hand gets its own bet equal to the original, and each hand is dealt one more card (hand 1 first). No re-splitting. Split Aces play like any other hand | `GameService.split`, `canSplit` |
| Split play | Hand 1 is played to the end, then hand 2. A split hand dealt 21 stands automatically and is a plain `WIN` at 1:1, never `BLACKJACK` | `GameService.advance`, `showdown` |
| Dealer play | Hits on 16 or less, stands on any 17 or more, including soft 17. Does not draw when every player hand has bust | `GameService.settle` |
| Showdown | Per hand: player bust is `LOSS`. Otherwise dealer bust or higher player total: `WIN`. Equal: `PUSH`. Otherwise `LOSS` | `GameService.showdown` |
| Payouts | Per hand: `WIN` +bet, `BLACKJACK` +1.5 × bet, `PUSH` 0, `LOSS` −bet | `GameService.payout` |
| Records | One `GameRecord` per player hand. A split round saves two consecutive records, `splitHand` 1 then 2, each with its own delta and running balance | `GameService.finish` |
| Bet | Default 10.00, minimum 1, at most 6 integer and 2 decimal digits | `GameController`, `StartRequest` |
| Balance | Starts at 1000.00; it is the `balance` of the latest `GameRecord`. It may go negative; a bet is not checked against it | `GameService.currentBalance` |
| Hole card | Hidden from every response while the round is `IN_PROGRESS` | `GameService.inProgressView` |
| One round at a time | Starting during a round, hitting/standing/splitting without one, or splitting when it is not allowed, is a 409 | `GameStateException` |

Not implemented: re-splitting, double down, insurance, surrender, multi-deck shoes. Adding one is a new feature, not a fix.

## Checklist: changing or adding a rule

- [ ] Confirm the task actually asks for the rule change. A rule is a product decision; if the request is ambiguous (for example "fix the dealer" without saying how), report the ambiguity instead of guessing.
- [ ] Make the change in `backend/` only. No rule, score, or payout calculation goes in `frontend/`.
- [ ] Put pure scoring in `HandScorer` and turn flow in `GameService`. Keep `HandScorer` free of Spring and state.
- [ ] Keep money in `BigDecimal` at scale 2. No `double`.
- [ ] Any view returned mid-hand must still come from `inProgressView()` so the hole card stays hidden.
- [ ] Add or update tests that pin the rule:
  - scoring → `HandScorerTest`
  - turn flow, dealer play, payouts → `GameServiceTest`, with a rigged deck: `serviceDealing("10", "9", "5", "K", ...)` lists cards in deal order (player, dealer, player, dealer, then draws; after a split the next two cards go to hand 1 and hand 2)
  - cover both sides of the boundary you touched (for the dealer rule: 16 hits, hard 17 stands, soft 17 stands)
- [ ] Run `./mvnw test` from `backend/` and report the counts.
- [ ] Update the table in this file so it matches the new behavior.
- [ ] If the change adds an `Outcome` value or changes a field of `GameView` or `GameRecord`, it is also an API and schema change: follow the `api-contract-sync` skill, and note that the `outcome` column has a CHECK constraint that Hibernate will not update (see `postgres-blackjack-db`).

## Checklist: "is this outcome a bug?"

- [ ] Get the hand: both card lists, both scores, the outcome, the bet, and the balance delta (from the response, or the row in `game_records`).
- [ ] Re-score both hands by the table above, counting one Ace as 11 only if it fits.
- [ ] Check the early exits first: a two-card 21 on either side ends the hand at the deal, and a player bust ends it before the dealer draws.
- [ ] Check the dealer's final hand: every total before the last card must be 16 or less, and the final total 17 or more (or bust).
- [ ] Check the delta against the payout row, and the balance against the previous record's balance plus the delta.
- [ ] If it all matches, it is the intended rule. If not, write a failing `GameServiceTest` with that exact deal before fixing anything.

## Who does what

- `spring-backend-dev` implements and tests rule changes.
- `angular-frontend-dev` displays results and never computes them. It uses this skill only to label and explain outcomes correctly.
- `postgres-dba` uses the payout and balance rows to audit stored history, not to change rules.
