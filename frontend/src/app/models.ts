export type Suit = 'CLUBS' | 'DIAMONDS' | 'HEARTS' | 'SPADES';

export type Rank =
  | 'TWO' | 'THREE' | 'FOUR' | 'FIVE' | 'SIX' | 'SEVEN' | 'EIGHT' | 'NINE' | 'TEN'
  | 'JACK' | 'QUEEN' | 'KING' | 'ACE';

export interface Card {
  rank: Rank;
  suit: Suit;
}

export type Outcome = 'WIN' | 'LOSS' | 'PUSH' | 'BLACKJACK';

export type RoundStatus = 'IN_PROGRESS' | 'FINISHED';

/** One of the player's hands. `outcome` and `balanceDelta` are null until the round is finished. */
export interface HandView {
  cards: Card[];
  score: number;
  outcome: Outcome | null;
  bet: number;
  balanceDelta: number | null;
}

/**
 * A round as the backend exposes it. `hands` has one entry, or two after a split. While IN_PROGRESS the
 * dealer's hole card is withheld, `activeHand` is the index of the hand being played, and `balanceDelta`
 * (the total over all hands) is null. Once FINISHED, `activeHand` is null and `canSplit` is false.
 */
export interface GameView {
  status: RoundStatus;
  hands: HandView[];
  activeHand: number | null;
  canSplit: boolean;
  dealerHand: Card[];
  dealerScore: number;
  balanceDelta: number | null;
  balance: number;
}

/** A completed hand from the history endpoint. Hands are space-separated codes such as "AS 10H". */
export interface GameRecord {
  id: number;
  playerHand: string;
  dealerHand: string;
  playerScore: number;
  dealerScore: number;
  outcome: Outcome;
  bet: number;
  balanceDelta: number;
  balance: number;
  playedAt: string;
  /** 1 or 2 when the hand came from a split; null otherwise. */
  splitHand: number | null;
}
