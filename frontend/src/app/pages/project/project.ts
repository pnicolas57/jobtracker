import { Component, OnInit, inject, input, numberAttribute, signal } from '@angular/core';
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
    MatProgressBarModule],
  providers: [ProjectContext],
  template: `
    @if (ctx.project(); as p) {
      <div class="head">
        <div class="title">
          <a mat-icon-button routerLink="/projets" aria-label="Retour aux projets"><mat-icon>arrow_back</mat-icon></a>
          <h1>{{ p.name }}</h1>
          @if (p.owner) { <span class="muted">— {{ p.owner }}</span> }
        </div>
        <nav mat-tab-nav-bar [tabPanel]="panel">
          @for (tab of tabs; track tab.path) {
            <a mat-tab-link [routerLink]="tab.path" routerLinkActive #rla="routerLinkActive" [active]="rla.isActive">
              <mat-icon class="tab-icon">{{ tab.icon }}</mat-icon> {{ tab.label }}
            </a>
          }
        </nav>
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
  `,
})
export class ProjectPage implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);

  readonly id = input.required({ transform: numberAttribute });
  readonly error = signal<string | null>(null);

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
