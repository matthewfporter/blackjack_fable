import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { GameRecord, GameView } from './models';

export const GAME_API_URL = 'http://localhost:8083/api/game';

@Injectable({ providedIn: 'root' })
export class GameApi {
  private readonly http = inject(HttpClient);

  /** The hand in progress, or null when there is none (the backend answers 204). */
  current(): Observable<GameView | null> {
    return this.http.get<GameView | null>(GAME_API_URL);
  }

  start(bet: number): Observable<GameView> {
    return this.http.post<GameView>(`${GAME_API_URL}/start`, { bet });
  }

  hit(): Observable<GameView> {
    return this.http.post<GameView>(`${GAME_API_URL}/hit`, null);
  }

  stand(): Observable<GameView> {
    return this.http.post<GameView>(`${GAME_API_URL}/stand`, null);
  }

  split(): Observable<GameView> {
    return this.http.post<GameView>(`${GAME_API_URL}/split`, null);
  }

  /** Completed hands, newest first. */
  history(): Observable<GameRecord[]> {
    return this.http.get<GameRecord[]>(`${GAME_API_URL}/history`);
  }
}
