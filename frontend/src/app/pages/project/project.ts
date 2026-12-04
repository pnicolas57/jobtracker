import { Component, OnInit, computed, inject, input, numberAttribute, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationEnd, Router } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/errors';
import { ProjectContext } from './project-context';

@Component({
  selector: 'app-project',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatTabsModule, MatButtonModule, MatIconModule,
    MatProgressBarModule, MatTooltipModule],
  providers: [ProjectContext],
  template: `
    @if (ctx.project(); as p) {
      <div class="head">
        <div class="title">
          <a mat-icon-button routerLink="/projets" aria-label="Retour aux projets"><mat-icon>arrow_back</mat-icon></a>
          <h1>{{ p.name }}</h1>
          @if (p.owner) { <span class="muted">— {{ p.owner }}</span> }
        </div>
        <div class="tabs-row">
          <nav mat-tab-nav-bar [tabPanel]="panel">
            @for (tab of tabs; track tab.path) {
              <a mat-tab-link [routerLink]="tab.path" routerLinkActive #rla="routerLinkActive" [active]="rla.isActive">
                <mat-icon class="tab-icon">{{ tab.icon }}</mat-icon> {{ tab.label }}
              </a>
            }
          </nav>
          <a mat-icon-button class="help" [href]="'/guide#' + helpSection()" target="_blank" rel="noopener"
             matTooltip="Aide sur cet onglet (s'ouvre dans un nouvel onglet)">
            <mat-icon>help_outline</mat-icon>
          </a>
        </div>
      </div>
      <mat-tab-nav-panel #panel>
        <router-outlet />
      </mat-tab-nav-panel>
    } @else if (error()) {
      <div class="page"><p class="error-text">{{ error() }}</p><a mat-button routerLink="/projets">Retour</a></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .head { background: var(--mat-sys-surface); border-bottom: 1px solid var(--mat-sys-outline-variant); padding: 8px 16px 0; }
    .title { display: flex; align-items: center; gap: 8px; }
    .title h1 { margin: 0; font-size: 22px; }
    .tab-icon { margin-right: 6px; }
    .tabs-row { display: flex; align-items: center; }
    .tabs-row nav { flex: 1; }
    .help { color: var(--grenat); }
  `,
})
export class ProjectPage implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);

  readonly id = input.required({ transform: numberAttribute });
  readonly error = signal<string | null>(null);

  private readonly router = inject(Router);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map(() => this.router.url),
      startWith(this.router.url),
    ),
    { initialValue: this.router.url },
  );

  /** Section du guide correspondant à l'onglet affiché (aide contextuelle). */
  readonly helpSection = computed(() => {
    const url = this.url();
    if (url.includes('/import')) {
      return 'import';
    }
    if (url.includes('/versions')) {
      return 'versions';
    }
    if (url.includes('/generer')) {
      return 'generer';
    }
    return 'editeur';
  });

  readonly tabs = [
    { path: 'import', label: 'Import', icon: 'upload_file' },
    { path: 'editeur', label: 'Éditeur', icon: 'edit_note' },
    { path: 'versions', label: 'Versions', icon: 'history' },
    { path: 'generer', label: 'Générer', icon: 'picture_as_pdf' },
  ];

  ngOnInit(): void {
    this.api.project(this.id()).subscribe({
      next: (p) => this.ctx.project.set(p),
      error: (err) => this.error.set(errorMessage(err)),
    });
  }
}
