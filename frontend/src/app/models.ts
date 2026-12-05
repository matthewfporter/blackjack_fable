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

/** A hand as the backend exposes it. While IN_PROGRESS the dealer's hole card is withheld. */
export interface GameView {
  status: RoundStatus;
  playerHand: Card[];
  playerScore: number;
  dealerHand: Card[];
  dealerScore: number;
  outcome: Outcome | null;
  bet: number;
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
}
