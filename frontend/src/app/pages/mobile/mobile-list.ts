import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { ProjectSummary } from '../../core/models';
import { NotifyService } from '../../core/notify.service';

/**
 * Interface mobile (PWA) — « Mes CV » : les projets qui ont un contenu, comme dans l'appli Android.
 * La création et l'import se font depuis l'application complète, sur ordinateur.
 */
@Component({
  selector: 'app-mobile-list',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressBarModule],
  template: `
    <div class="m-screen">
      <header class="m-bar">
        <img src="favicon.svg" alt="" width="26" height="26">
        <span class="m-title">Mes CV</span>
        <button mat-icon-button (click)="load()" aria-label="Actualiser"><mat-icon>refresh</mat-icon></button>
        <button mat-icon-button (click)="logout()" aria-label="Se déconnecter"><mat-icon>logout</mat-icon></button>
      </header>
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" />
      }

      <main class="m-body">
        @for (p of withContent(); track p.id) {
          <a class="m-card m-card-link" [routerLink]="['/m/cv', p.id]">
            <span class="m-card-text">
              <b>{{ p.name }}</b>
              <small>{{ details(p) }}</small>
            </span>
            <mat-icon>chevron_right</mat-icon>
          </a>
        } @empty {
          @if (!loading()) {
            <p class="muted">Aucun CV importé pour l'instant. L'import se fait depuis l'application complète, sur ordinateur.</p>
          }
        }

        <div class="m-footer-links">
          <a routerLink="/projets"><mat-icon>desktop_windows</mat-icon> Version complète</a>
          <a routerLink="/guide" fragment="android"><mat-icon>help_outline</mat-icon> Aide</a>
        </div>
      </main>
    </div>
  `,
})
export class MobileListPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly notify = inject(NotifyService);
  private readonly router = inject(Router);

  readonly projects = signal<ProjectSummary[]>([]);
  readonly loading = signal(true);
  readonly withContent = computed(() => this.projects().filter((p) => p.hasContent));

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.projects().subscribe({
      next: (list) => {
        this.projects.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
      },
    });
  }

  details(p: ProjectSummary): string {
    const parts = [p.owner, p.versionCount > 0 ? `${p.versionCount} version${p.versionCount > 1 ? 's' : ''}` : null];
    return parts.filter(Boolean).join(' · ');
  }

  logout(): void {
    if (confirm('Se déconnecter ?')) {
      this.auth.logout().subscribe({ complete: () => void this.router.navigate(['/connexion']) });
    }
  }
}
