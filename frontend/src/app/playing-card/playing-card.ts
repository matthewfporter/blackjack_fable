import { Component, computed, input } from '@angular/core';

import { Card, Rank, Suit } from '../models';

const RANK_LABELS: Record<Rank, string> = {
  TWO: '2', THREE: '3', FOUR: '4', FIVE: '5', SIX: '6', SEVEN: '7', EIGHT: '8', NINE: '9', TEN: '10',
  JACK: 'J', QUEEN: 'Q', KING: 'K', ACE: 'A',
};

const SUIT_SYMBOLS: Record<Suit, string> = { CLUBS: '♣', DIAMONDS: '♦', HEARTS: '♥', SPADES: '♠' };

/** One playing card. Pass `null` to show a face-down card. */
@Component({
  selector: 'app-playing-card',
  templateUrl: './playing-card.html',
  styleUrl: './playing-card.css',
})
export class PlayingCard {
  readonly card = input.required<Card | null>();

  protected readonly rank = computed(() => {
    const card = this.card();
    return card ? RANK_LABELS[card.rank] : '';
  });

  protected readonly suit = computed(() => {
    const card = this.card();
    return card ? SUIT_SYMBOLS[card.suit] : '';
  });

  protected readonly red = computed(() => {
    const suit = this.card()?.suit;
    return suit === 'HEARTS' || suit === 'DIAMONDS';
  });

  protected readonly label = computed(() => {
    const card = this.card();
    if (!card) {
      return 'Face-down card';
    }
    const name = (word: string) => word.charAt(0) + word.slice(1).toLowerCase();
    return `${name(card.rank)} of ${name(card.suit)}`;
  });
}
