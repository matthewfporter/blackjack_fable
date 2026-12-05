import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { App } from './app';
import { GAME_API_URL } from './game-api';
import { GameRecord, GameView } from './models';

const IN_PROGRESS: GameView = {
  status: 'IN_PROGRESS',
  hands: [
    {
      cards: [
        { rank: 'TEN', suit: 'SPADES' },
        { rank: 'FIVE', suit: 'HEARTS' },
      ],
      score: 15,
      outcome: null,
      bet: 10,
      balanceDelta: null,
    },
  ],
  activeHand: 0,
  canSplit: false,
  dealerHand: [{ rank: 'NINE', suit: 'CLUBS' }],
  dealerScore: 9,
  balanceDelta: null,
  balance: 1000,
};

const PAIR: GameView = {
  ...IN_PROGRESS,
  hands: [
    {
      cards: [
        { rank: 'KING', suit: 'SPADES' },
        { rank: 'QUEEN', suit: 'HEARTS' },
      ],
      score: 20,
      outcome: null,
      bet: 10,
      balanceDelta: null,
    },
  ],
  canSplit: true,
};

const SPLIT: GameView = {
  ...IN_PROGRESS,
  hands: [
    {
      cards: [
        { rank: 'KING', suit: 'SPADES' },
        { rank: 'FIVE', suit: 'CLUBS' },
      ],
      score: 15,
      outcome: null,
      bet: 10,
      balanceDelta: null,
    },
    {
      cards: [
        { rank: 'QUEEN', suit: 'HEARTS' },
        { rank: 'NINE', suit: 'DIAMONDS' },
      ],
      score: 19,
      outcome: null,
      bet: 10,
      balanceDelta: null,
    },
  ],
};

const RECORD: GameRecord = {
  id: 1,
  playerHand: '10S 5H 6D',
  dealerHand: '9C KD',
  playerScore: 21,
  dealerScore: 19,
  outcome: 'WIN',
  bet: 10,
  balanceDelta: 10,
  balance: 1010,
  playedAt: '2026-12-05T14:00:00Z',
  splitHand: null,
};

describe('App', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function render(history: GameRecord[], current: GameView | null) {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    http.expectOne(`${GAME_API_URL}/history`).flush(history);
    http.expectOne(GAME_API_URL).flush(current, { status: current ? 200 : 204, statusText: 'OK' });
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  function button(el: HTMLElement, text: string): HTMLButtonElement {
    const match = [...el.querySelectorAll('button')].find((b) => b.textContent?.trim() === text);
    if (!match) {
      throw new Error(`No button "${text}"`);
    }
    return match;
  }

  it('starts with only New Hand enabled and the starting balance', async () => {
    const { el } = await render([], null);

    expect(button(el, 'New Hand').disabled).toBe(false);
    expect(button(el, 'Hit').disabled).toBe(true);
    expect(button(el, 'Stand').disabled).toBe(true);
    expect(button(el, 'Split').disabled).toBe(true);
    expect(el.querySelector('.table .balance strong')?.textContent).toContain('$1,000.00');
    expect(el.querySelector('app-history-panel')?.textContent).toContain('No hands played yet');
  });

  it('shows history and takes the balance from the latest record', async () => {
    const { el } = await render([RECORD], null);

    const panel = el.querySelector('app-history-panel')!;
    expect(panel.textContent).toContain('Win');
    expect(panel.textContent).toContain('10♠');
    expect(el.querySelector('.table .balance strong')?.textContent).toContain('$1,010.00');
  });

  it('deals a hand, hides the hole card, then finishes it and refreshes history', async () => {
    const { fixture, el } = await render([], null);

    button(el, 'New Hand').click();
    const start = http.expectOne(`${GAME_API_URL}/start`);
    expect(start.request.body).toEqual({ bet: 10 });
    start.flush(IN_PROGRESS);
    await fixture.whenStable();

    expect(el.querySelectorAll('app-playing-card').length).toBe(4);
    expect(el.querySelectorAll('.card.back').length).toBe(1);
    expect(button(el, 'New Hand').disabled).toBe(true);
    expect(button(el, 'Hit').disabled).toBe(false);
    expect(button(el, 'Split').disabled).toBe(true);

    button(el, 'Stand').click();
    http.expectOne(`${GAME_API_URL}/stand`).flush({
      ...IN_PROGRESS,
      status: 'FINISHED',
      hands: [{ ...IN_PROGRESS.hands[0], outcome: 'LOSS', balanceDelta: -10 }],
      activeHand: null,
      dealerHand: [
        { rank: 'NINE', suit: 'CLUBS' },
        { rank: 'KING', suit: 'DIAMONDS' },
      ],
      dealerScore: 19,
      balanceDelta: -10,
      balance: 990,
    } satisfies GameView);
    http.expectOne(`${GAME_API_URL}/history`).flush([]);
    await fixture.whenStable();

    expect(el.querySelector('.result')?.textContent).toContain('Dealer wins');
    expect(el.querySelectorAll('.card.back').length).toBe(0);
    expect(el.querySelector('.table .balance strong')?.textContent).toContain('$990.00');
    expect(button(el, 'New Hand').disabled).toBe(false);
  });

  it('resumes a hand the server still has open', async () => {
    const { el } = await render([], IN_PROGRESS);

    expect(button(el, 'Hit').disabled).toBe(false);
    expect(button(el, 'New Hand').disabled).toBe(true);
  });

  it('offers Split only when the server says so, then shows both hands and the active one', async () => {
    const { fixture, el } = await render([], PAIR);

    expect(button(el, 'Split').disabled).toBe(false);
    expect(el.querySelectorAll('.player-hands .hand').length).toBe(1);

    button(el, 'Split').click();
    const split = http.expectOne(`${GAME_API_URL}/split`);
    expect(split.request.method).toBe('POST');
    split.flush(SPLIT);
    await fixture.whenStable();

    const hands = el.querySelectorAll('.player-hands .hand');
    expect(hands.length).toBe(2);
    expect(hands[0].classList.contains('active')).toBe(true);
    expect(hands[1].classList.contains('active')).toBe(false);
    expect(hands[0].textContent).toContain('Hand 1');
    expect(el.querySelector('.status')?.textContent).toContain('Hand 1 of 2');
    expect(button(el, 'Split').disabled).toBe(true);
    expect(button(el, 'Hit').disabled).toBe(false);
  });

  it('shows a result for each split hand and the total change', async () => {
    const { fixture, el } = await render([], { ...SPLIT, activeHand: 1 });

    expect(el.querySelectorAll('.player-hands .hand')[1].classList.contains('active')).toBe(true);

    button(el, 'Stand').click();
    http.expectOne(`${GAME_API_URL}/stand`).flush({
      ...SPLIT,
      status: 'FINISHED',
      hands: [
        { ...SPLIT.hands[0], outcome: 'LOSS', balanceDelta: -10 },
        { ...SPLIT.hands[1], outcome: 'WIN', balanceDelta: 10 },
      ],
      activeHand: null,
      dealerHand: [
        { rank: 'NINE', suit: 'CLUBS' },
        { rank: 'NINE', suit: 'SPADES' },
      ],
      dealerScore: 18,
      balanceDelta: 0,
      balance: 1000,
    } satisfies GameView);
    http.expectOne(`${GAME_API_URL}/history`).flush([]);
    await fixture.whenStable();

    const results = [...el.querySelectorAll('.hand-result')].map((p) => p.textContent);
    expect(results.length).toBe(2);
    expect(results[0]).toContain('Dealer wins');
    expect(results[1]).toContain('You win');
    expect(el.querySelector('.status')?.textContent).toContain('$0.00');
    expect(el.querySelectorAll('.player-hands .hand.active').length).toBe(0);
  });

  it('marks split hands in the history', async () => {
    const { el } = await render(
      [
        { ...RECORD, id: 3, splitHand: 2 },
        { ...RECORD, id: 2, splitHand: 1 },
        { ...RECORD, id: 1 },
      ],
      null,
    );

    const badges = [...el.querySelectorAll('app-history-panel .badge.split')].map((b) =>
      b.textContent?.trim(),
    );
    expect(badges).toEqual(['Split · hand 2', 'Split · hand 1']);
  });
});
