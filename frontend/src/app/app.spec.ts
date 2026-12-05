import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { App } from './app';
import { GAME_API_URL } from './game-api';
import { GameRecord, GameView } from './models';

const IN_PROGRESS: GameView = {
  status: 'IN_PROGRESS',
  playerHand: [
    { rank: 'TEN', suit: 'SPADES' },
    { rank: 'FIVE', suit: 'HEARTS' },
  ],
  playerScore: 15,
  dealerHand: [{ rank: 'NINE', suit: 'CLUBS' }],
  dealerScore: 9,
  outcome: null,
  bet: 10,
  balanceDelta: null,
  balance: 1000,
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

    button(el, 'Stand').click();
    http.expectOne(`${GAME_API_URL}/stand`).flush({
      ...IN_PROGRESS,
      status: 'FINISHED',
      dealerHand: [
        { rank: 'NINE', suit: 'CLUBS' },
        { rank: 'KING', suit: 'DIAMONDS' },
      ],
      dealerScore: 19,
      outcome: 'LOSS',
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
});
