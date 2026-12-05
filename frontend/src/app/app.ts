import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';

import { GameApi } from './game-api';
import { HistoryPanel } from './history-panel/history-panel';
import { GameRecord, GameView, HandView } from './models';
import { PlayingCard } from './playing-card/playing-card';

/** Shown before any hand has been played; matches the backend's starting balance. */
const STARTING_BALANCE = 1000;

@Component({
  selector: 'app-root',
  imports: [CurrencyPipe, HistoryPanel, PlayingCard],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App implements OnInit {
  private readonly api = inject(GameApi);

  protected readonly betOptions = [5, 10, 25, 50, 100];

  protected readonly view = signal<GameView | null>(null);
  protected readonly history = signal<GameRecord[]>([]);
  protected readonly historyLoaded = signal(false);
  protected readonly bet = signal(10);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly inProgress = computed(() => this.view()?.status === 'IN_PROGRESS');

  protected readonly balance = computed(
    () => this.view()?.balance ?? this.history()[0]?.balance ?? STARTING_BALANCE,
  );

  protected readonly canSplit = computed(() => this.view()?.canSplit === true);

  protected readonly isSplit = computed(() => (this.view()?.hands.length ?? 0) > 1);

  /** Result text for each player hand, in order; null while the round is still open. */
  protected readonly results = computed(() => {
    const view = this.view();
    return view?.hands.map((hand) => describeResult(hand, view.dealerScore)) ?? [];
  });

  ngOnInit(): void {
    this.refreshHistory();
    this.resume();
  }

  protected newHand(): void {
    this.play(this.api.start(this.bet()));
  }

  protected hit(): void {
    this.play(this.api.hit());
  }

  protected stand(): void {
    this.play(this.api.stand());
  }

  protected split(): void {
    this.play(this.api.split());
  }

  private play(request: Observable<GameView>): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (view) => {
        this.busy.set(false);
        this.view.set(view);
        if (view.status === 'FINISHED') {
          this.refreshHistory();
        }
      },
      error: (response: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(describe(response));
        if (response.status === 409) {
          // The page and the server disagree about whether a hand is open; take the server's word.
          this.resume();
          this.refreshHistory();
        }
      },
    });
  }

  /** Picks up a hand the server still has open, e.g. after a page reload. */
  private resume(): void {
    this.api.current().subscribe({
      next: (view) => {
        if (view) {
          this.view.set(view);
        } else if (this.inProgress()) {
          this.view.set(null);
        }
      },
      error: (response: HttpErrorResponse) => this.error.set(describe(response)),
    });
  }

  private refreshHistory(): void {
    this.api.history().subscribe({
      next: (records) => {
        this.history.set(records);
        this.historyLoaded.set(true);
      },
      error: (response: HttpErrorResponse) => this.error.set(describe(response)),
    });
  }
}

function describeResult(hand: HandView, dealerScore: number): string | null {
  switch (hand.outcome) {
    case null:
      return null;
    case 'BLACKJACK':
      return 'Blackjack!';
    case 'WIN':
      return dealerScore > 21 ? 'Dealer busts — you win' : 'You win';
    case 'PUSH':
      return 'Push';
    case 'LOSS':
      return hand.score > 21 ? 'Bust — dealer wins' : 'Dealer wins';
  }
}

function describe(response: HttpErrorResponse): string {
  if (response.status === 0) {
    return "Can't reach the game server on localhost:8083. Is the backend running?";
  }
  const detail = (response.error as { detail?: unknown } | null)?.detail;
  return typeof detail === 'string' ? detail : `The game server returned an error (${response.status}).`;
}
