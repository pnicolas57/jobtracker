import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { ANDROID_APK_URL } from './core/links';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule, MatIconModule, MatTooltipModule],
  template: `
    @if (auth.user()) {
      <mat-toolbar class="topbar">
        <a routerLink="/projets" class="brand">
          <img src="favicon.svg" alt="" width="28" height="28">
          <span>Job Tracker</span>
        </a>
        <nav class="modules">
          <a mat-button routerLink="/projets" routerLinkActive="active">
            <mat-icon>description</mat-icon> CV
          </a>
          <a mat-button routerLink="/offres" routerLinkActive="active">
            <mat-icon>work_outline</mat-icon> Offres
          </a>
        </nav>
        <span class="toolbar-spacer"></span>
        <a mat-button [href]="androidApk" matTooltip="Télécharger l'application Android (APK)">
          <mat-icon>android</mat-icon> Android
        </a>
        <a mat-button routerLink="/guide" matTooltip="Guide d'utilisation">
          <mat-icon>help_outline</mat-icon> Guide
        </a>
        <a mat-button routerLink="/technique" matTooltip="Documentation technique : build, déploiement, supervision">
          <mat-icon>engineering</mat-icon> Technique
        </a>
        <a mat-button href="/swagger-ui.html" target="_blank" matTooltip="Documentation de l'API">API</a>
        <span class="user">{{ auth.user() }}</span>
        <button mat-icon-button (click)="logout()" matTooltip="Se déconnecter">
          <mat-icon>logout</mat-icon>
        </button>
      </mat-toolbar>
    }
    <router-outlet />
  `,
  styles: `
    .topbar {
      position: sticky; top: 0; z-index: 10;
      background: linear-gradient(135deg, var(--grenat) 0%, var(--grenat-2) 100%);
      color: #fff;
      --mat-button-text-label-text-color: #fff;
      --mat-icon-button-icon-color: #fff;
      --mat-icon-color: #fff;
    }
    .brand { display: flex; align-items: center; gap: 10px; color: inherit; text-decoration: none; font-weight: 500; }
    .brand small { font-weight: 400; opacity: .8; }
    .user { margin: 0 8px; font-size: 14px; opacity: .9; }
    .modules { margin-left: 24px; display: flex; gap: 4px; }
    .modules .active { background: rgba(255, 255, 255, .18); }
  `,
})
export class App {
  /** Dernière version de l'application Android (release GitHub « android-latest »). */
  protected readonly androidApk = ANDROID_APK_URL;

  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  logout(): void {
    this.auth.logout().subscribe({ complete: () => void this.router.navigate(['/connexion']) });
  }
}
