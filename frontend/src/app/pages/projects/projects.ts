import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { ProjectSummary } from '../../core/models';
import { NotifyService } from '../../core/notify.service';

@Component({
  selector: 'app-projects',
  imports: [FormsModule, DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatInputModule, MatMenuModule, MatChipsModule, MatProgressBarModule],
  template: `
    <div class="page">
      <h1>Mes projets de CV</h1>

      <mat-card appearance="outlined">
        <mat-card-content>
          <form class="row" (ngSubmit)="create()">
            <mat-form-field class="grow" subscriptSizing="dynamic">
              <mat-label>Nouveau projet</mat-label>
              <input matInput name="name" [(ngModel)]="newName" maxlength="150"
                     placeholder="Ex. : CV Tech Lead, CV Développeur Java, CV DevOps">
            </mat-form-field>
            <button mat-flat-button type="submit" [disabled]="!newName.trim() || busy()">
              <mat-icon>add</mat-icon> Créer
            </button>
          </form>
          <p class="muted hint">
            Un projet = un CV : son contenu (importé depuis un PDF via l'IA, puis modifié dans l'éditeur),
            sa photo, ses versions sauvegardées.
          </p>
        </mat-card-content>
      </mat-card>

      @if (loading()) {
        <mat-progress-bar mode="indeterminate" />
      }

      <div class="grid">
        @for (p of projects(); track p.id) {
          <mat-card appearance="outlined" class="project">
            <mat-card-header>
              <mat-card-title>
                @if (renamingId() === p.id) {
                  <input class="rename" [(ngModel)]="renameValue" (keydown.enter)="rename(p)"
                         (keydown.escape)="renamingId.set(null)" (blur)="rename(p)" maxlength="150">
                } @else {
                  <a [routerLink]="['/projets', p.id]">{{ p.name }}</a>
                }
              </mat-card-title>
              <mat-card-subtitle>
                {{ p.owner ?? 'Pas encore de contenu' }} · modifié le {{ p.updatedAt | date: 'dd/MM/yyyy HH:mm' }}
              </mat-card-subtitle>
              <button mat-icon-button [matMenuTriggerFor]="menu" class="menu" aria-label="Actions">
                <mat-icon>more_vert</mat-icon>
              </button>
              <mat-menu #menu="matMenu">
                <button mat-menu-item (click)="startRename(p)"><mat-icon>edit</mat-icon> Renommer</button>
                <button mat-menu-item (click)="remove(p)"><mat-icon>delete</mat-icon> Supprimer</button>
              </mat-menu>
            </mat-card-header>
            <mat-card-content>
              <mat-chip-set>
                <mat-chip [highlighted]="p.hasContent">{{ p.hasContent ? 'Contenu importé' : 'Vide' }}</mat-chip>
                @if (p.hasPhoto) { <mat-chip>Photo</mat-chip> }
                <mat-chip>{{ p.versionCount }} version{{ p.versionCount > 1 ? 's' : '' }}</mat-chip>
                @if (p.sourcePdfName) { <mat-chip>PDF source</mat-chip> }
              </mat-chip-set>
            </mat-card-content>
            <mat-card-actions>
              @if (p.hasContent) {
                <a mat-button [routerLink]="['/projets', p.id, 'editeur']"><mat-icon>edit_note</mat-icon> Éditer</a>
                <a mat-button [routerLink]="['/projets', p.id, 'generer']"><mat-icon>picture_as_pdf</mat-icon> Générer</a>
              } @else {
                <a mat-flat-button [routerLink]="['/projets', p.id, 'import']"><mat-icon>upload</mat-icon> Importer un CV</a>
              }
            </mat-card-actions>
          </mat-card>
        } @empty {
          @if (!loading()) {
            <p class="muted">Aucun projet pour l'instant : créez-en un ci-dessus.</p>
          }
        }
      </div>
    </div>
  `,
  styles: `
    .hint { margin: 8px 0 0; font-size: 13px; }
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 16px; margin-top: 8px; }
    .project { margin: 0; }
    .project a { color: inherit; text-decoration: none; }
    .project mat-card-title a:hover { text-decoration: underline; }
    .menu { margin-left: auto; }
    .rename { font: inherit; width: 100%; }
  `,
})
export class ProjectsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly notify = inject(NotifyService);
  private readonly router = inject(Router);

  readonly projects = signal<ProjectSummary[]>([]);
  readonly loading = signal(true);
  readonly busy = signal(false);
  readonly renamingId = signal<number | null>(null);
  newName = '';
  renameValue = '';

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

  create(): void {
    const name = this.newName.trim();
    if (!name) {
      return;
    }
    this.busy.set(true);
    this.api.createProject(name).subscribe({
      next: (p) => {
        this.busy.set(false);
        this.newName = '';
        void this.router.navigate(['/projets', p.id, 'import']);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  startRename(p: ProjectSummary): void {
    this.renameValue = p.name;
    this.renamingId.set(p.id);
  }

  rename(p: ProjectSummary): void {
    if (this.renamingId() !== p.id) {
      return;
    }
    this.renamingId.set(null);
    const name = this.renameValue.trim();
    if (!name || name === p.name) {
      return;
    }
    this.api.renameProject(p.id, name).subscribe({
      next: () => this.load(),
      error: (err) => this.notify.error(err),
    });
  }

  remove(p: ProjectSummary): void {
    if (!confirm(`Supprimer le projet « ${p.name} », son contenu et ses ${p.versionCount} version(s) ?`)) {
      return;
    }
    this.api.deleteProject(p.id).subscribe({
      next: () => {
        this.notify.ok('Projet supprimé');
        this.load();
      },
      error: (err) => this.notify.error(err),
    });
  }
}
