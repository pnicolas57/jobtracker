import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, map, of, tap } from 'rxjs';
import { ApiService } from './api.service';

/** Session du compte unique. Le cookie de session est géré par le navigateur. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(ApiService);

  /** Nom de l'utilisateur connecté ; null = non connecté ; undefined = pas encore vérifié. */
  readonly user = signal<string | null | undefined>(undefined);

  /** Vérifie la session auprès du serveur (une seule fois, ensuite le signal fait foi). */
  check(): Observable<boolean> {
    const current = this.user();
    if (current !== undefined) {
      return of(current !== null);
    }
    return this.api.me().pipe(
      tap((me) => this.user.set(me.username)),
      map(() => true),
      catchError(() => {
        this.user.set(null);
        return of(false);
      }),
    );
  }

  login(username: string, password: string): Observable<void> {
    return this.api.login(username, password).pipe(tap(() => this.user.set(username)));
  }

  logout(): Observable<void> {
    return this.api.logout().pipe(tap(() => this.user.set(null)));
  }

  /** Session expirée (401 reçu). */
  expired(): void {
    this.user.set(null);
  }
}
