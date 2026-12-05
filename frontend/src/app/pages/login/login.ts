import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/errors';
import { preferMobile } from '../../core/device';
import { ANDROID_APK_URL } from '../../core/links';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <div class="center">
      <mat-card appearance="outlined" class="login">
        <mat-card-header>
          <mat-card-title>Job Tracker · CV</mat-card-title>
          <mat-card-subtitle>Connexion</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <form (ngSubmit)="submit()" class="form">
            <mat-form-field>
              <mat-label>Identifiant</mat-label>
              <input matInput name="username" [(ngModel)]="username" autocomplete="username" required>
            </mat-form-field>
            <mat-form-field>
              <mat-label>Mot de passe</mat-label>
              <input matInput name="password" type="password" [(ngModel)]="password"
                     autocomplete="current-password" required>
            </mat-form-field>
            @if (error()) {
              <p class="error-text">{{ error() }}</p>
            }
            <button mat-flat-button type="submit" [disabled]="busy() || !username || !password">Se connecter</button>
          </form>
          <a class="guide-link" routerLink="/guide"><mat-icon>menu_book</mat-icon> Découvrir l'application : guide d'utilisation</a>
          <a class="guide-link android-link" [href]="androidApk"><mat-icon>android</mat-icon> Application Android (APK)</a>
          <a class="guide-link android-link" routerLink="/guide" fragment="iphone"><mat-icon>phone_iphone</mat-icon> iPhone : installer sur l'écran d'accueil</a>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .center { min-height: 100vh; display: grid; place-items: center;
              background: linear-gradient(135deg, var(--grenat) 0%, var(--grenat-2) 100%); }
    .login { width: min(340px, calc(100vw - 32px)); }
    .form { display: flex; flex-direction: column; gap: 4px; margin-top: 16px; }
    .guide-link { display: flex; align-items: center; justify-content: center; gap: 6px; margin-top: 16px;
                  font-size: 13px; color: var(--grenat); text-decoration: none; }
    .guide-link:hover { text-decoration: underline; }
    .guide-link mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .android-link { margin-top: 8px; }
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** URL à rouvrir après connexion (paramètre ?retour=). */
  readonly retour = input<string>();

  protected readonly androidApk = ANDROID_APK_URL;

  username = '';
  password = '';
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  submit(): void {
    this.busy.set(true);
    this.error.set(null);
    this.auth.login(this.username, this.password).subscribe({
      next: () => void this.router.navigateByUrl(this.retour() || (preferMobile() ? '/m' : '/projets')),
      error: (err: unknown) => {
        this.busy.set(false);
        this.error.set(err instanceof HttpErrorResponse && err.status === 401
          ? 'Identifiant ou mot de passe incorrect'
          : errorMessage(err));
      },
    });
  }
}
