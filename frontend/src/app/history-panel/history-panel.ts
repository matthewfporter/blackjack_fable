import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';

import { GameRecord, Outcome } from '../models';

const SUIT_SYMBOLS: Record<string, string> = { C: '♣', D: '♦', H: '♥', S: '♠' };

const OUTCOME_LABELS: Record<Outcome, string> = {
  WIN: 'Win',
  LOSS: 'Loss',
  PUSH: 'Push',
  BLACKJACK: 'Blackjack',
};

interface MiniCard {
  text: string;
  red: boolean;
}

interface Row {
  record: GameRecord;
  label: string;
  player: MiniCard[];
  dealer: MiniCard[];
}

/** Turns stored codes such as "AS 10H" into display cards. */
function parseHand(codes: string): MiniCard[] {
  return codes
    .split(' ')
    .filter((code) => code.length > 1)
    .map((code) => {
      const suit = code.slice(-1);
      return { text: code.slice(0, -1) + (SUIT_SYMBOLS[suit] ?? suit), red: suit === 'H' || suit === 'D' };
    });
}

@Component({
  selector: 'app-history-panel',
  imports: [CurrencyPipe, DatePipe],
  templateUrl: './history-panel.html',
  styleUrl: './history-panel.css',
})
export class HistoryPanel {
  /** Completed hands, newest first. */
  readonly records = input.required<GameRecord[]>();
  readonly balance = input.required<number>();
  /** False until the first history response arrives. */
  readonly loaded = input(true);

  protected readonly rows = computed<Row[]>(() =>
    this.records().map((record) => ({
      record,
      label: OUTCOME_LABELS[record.outcome],
      player: parseHand(record.playerHand),
      dealer: parseHand(record.dealerHand),
    })),
  );

  protected readonly tally = computed(() => {
    const tally = { wins: 0, losses: 0, pushes: 0 };
    for (const record of this.records()) {
      if (record.outcome === 'LOSS') {
        tally.losses++;
      } else if (record.outcome === 'PUSH') {
        tally.pushes++;
      } else {
        tally.wins++;
      }
    }
    return tally;
  });
}
