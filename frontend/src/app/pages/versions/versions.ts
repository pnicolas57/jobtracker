import { DatePipe, JsonPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatListModule } from '@angular/material/list';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { ApiService, saveBlob } from '../../core/api.service';
import { CvDocument, VersionSummary } from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { ProjectContext } from '../project/project-context';

/** Versions figées du contenu : créer, consulter, restaurer, renommer, supprimer, télécharger. */
@Component({
  selector: 'app-versions',
  imports: [FormsModule, DatePipe, JsonPipe, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatInputModule, MatListModule, MatTooltipModule],
  template: `
    <div class="page">
      <mat-card appearance="outlined">
        <mat-card-content>
          <form class="row" (ngSubmit)="create()">
            <mat-form-field class="grow" subscriptSizing="dynamic">
              <mat-label>Libellé de la nouvelle version</mat-label>
              <input matInput name="label" [(ngModel)]="label" maxlength="150"
                     placeholder="Ex. : Avant candidature Société X (vide = date du jour)">
            </mat-form-field>
            <button mat-flat-button type="submit" [disabled]="!ctx.project()?.hasContent">
              <mat-icon>bookmark_add</mat-icon> Figer le contenu enregistré
            </button>
          </form>
          <p class="muted small">
            Une version est une copie complète du contenu enregistré (et de la photo) à un instant donné.
            Restaurer une version sauvegarde d'abord le contenu actuel dans une version automatique.
          </p>
        </mat-card-content>
      </mat-card>

      <mat-card appearance="outlined">
        <mat-card-content>
          @for (v of versions(); track v.id) {
            <div class="version" [class.selected]="selected()?.id === v.id">
              <mat-icon class="muted">history</mat-icon>
              <div class="grow">
                @if (renamingId() === v.id) {
                  <input class="rename" [(ngModel)]="renameValue" (keydown.enter)="rename(v)"
                         (keydown.escape)="renamingId.set(null)" (blur)="rename(v)" maxlength="150">
                } @else {
                  <div class="label">{{ v.label }}</div>
                }
                <div class="muted small">{{ v.createdAt | date: 'dd/MM/yyyy HH:mm' }}{{ v.hasPhoto ? ' · avec photo' : '' }}</div>
              </div>
              <button mat-icon-button (click)="show(v)" matTooltip="Consulter"><mat-icon>visibility</mat-icon></button>
              <button mat-icon-button (click)="download(v)" matTooltip="Télécharger le cv.json"><mat-icon>download</mat-icon></button>
              <button mat-icon-button (click)="startRename(v)" matTooltip="Renommer"><mat-icon>edit</mat-icon></button>
              <button mat-stroked-button (click)="restore(v)"><mat-icon>restore</mat-icon> Restaurer</button>
              <button mat-icon-button (click)="remove(v)" matTooltip="Supprimer"><mat-icon>delete</mat-icon></button>
            </div>
          } @empty {
            <p class="muted">Aucune version. Un import crée automatiquement une première version.</p>
          }
        </mat-card-content>
      </mat-card>

      @if (selected(); as v) {
        <mat-card appearance="outlined">
          <mat-card-header>
            <mat-card-title>{{ v.label }}</mat-card-title>
            <button mat-icon-button class="close" (click)="selected.set(null)"><mat-icon>close</mat-icon></button>
          </mat-card-header>
          <mat-card-content>
            @if (selectedDoc(); as d) {
              <p>
                <strong>{{ d.person.firstName }} {{ d.person.lastName }}</strong> — {{ d.profile.headline }}<br>
                {{ d.experiences.length }} expérience(s), {{ d.skillCategories.length }} catégorie(s) de compétences,
                {{ d.educations.length }} formation(s).
              </p>
              <details>
                <summary>Contenu JSON</summary>
                <pre>{{ d | json }}</pre>
              </details>
            }
          </mat-card-content>
        </mat-card>
      }
    </div>
  `,
  styles: `
    .small { font-size: 12px; }
    .version { display: flex; align-items: center; gap: 8px; padding: 8px 4px;
               border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .version:last-child { border-bottom: 0; }
    .version.selected { background: var(--mat-sys-surface-container); }
    .label { font-weight: 500; }
    .rename { font: inherit; width: 100%; }
    .close { margin-left: auto; }
    pre { font-size: 11px; max-height: 400px; overflow: auto; background: var(--mat-sys-surface-container);
          padding: 8px; border-radius: 8px; }
  `,
})
export class VersionsPage implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);
  private readonly notify = inject(NotifyService);
  private readonly router = inject(Router);

  readonly versions = signal<VersionSummary[]>([]);
  readonly selected = signal<VersionSummary | null>(null);
  readonly selectedDoc = signal<CvDocument | null>(null);
  readonly renamingId = signal<number | null>(null);
  label = '';
  renameValue = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.api.versions(this.ctx.id).subscribe({
      next: (list) => this.versions.set(list),
      error: (err) => this.notify.error(err),
    });
  }

  create(): void {
    this.api.createVersion(this.ctx.id, this.label.trim() || null).subscribe({
      next: (v) => {
        this.label = '';
        this.notify.ok(`Version « ${v.label} » créée`);
        this.load();
        this.ctx.refresh();
      },
      error: (err) => this.notify.error(err),
    });
  }

  show(v: VersionSummary): void {
    this.selected.set(v);
    this.selectedDoc.set(null);
    this.api.version(this.ctx.id, v.id).subscribe({
      next: (d) => this.selectedDoc.set(d),
      error: (err) => this.notify.error(err),
    });
  }

  download(v: VersionSummary): void {
    this.api.version(this.ctx.id, v.id).subscribe({
      next: (d) => saveBlob(new Blob([JSON.stringify(d, null, 2)], { type: 'application/json' }),
        `cv-${slug(v.label)}.json`),
      error: (err) => this.notify.error(err),
    });
  }

  startRename(v: VersionSummary): void {
    this.renameValue = v.label;
    this.renamingId.set(v.id);
  }

  rename(v: VersionSummary): void {
    if (this.renamingId() !== v.id) {
      return;
    }
    this.renamingId.set(null);
    const label = this.renameValue.trim();
    if (!label || label === v.label) {
      return;
    }
    this.api.renameVersion(this.ctx.id, v.id, label).subscribe({
      next: () => this.load(),
      error: (err) => this.notify.error(err),
    });
  }

  restore(v: VersionSummary): void {
    if (!confirm(`Remplacer le contenu actuel par la version « ${v.label} » ?\n`
      + 'Le contenu actuel sera d\'abord sauvegardé dans une version automatique.')) {
      return;
    }
    this.api.restoreVersion(this.ctx.id, v.id).subscribe({
      next: () => {
        this.notify.ok('Version restaurée');
        this.ctx.refresh();
        void this.router.navigate(['/projets', this.ctx.id, 'editeur']);
      },
      error: (err) => this.notify.error(err),
    });
  }

  remove(v: VersionSummary): void {
    if (!confirm(`Supprimer définitivement la version « ${v.label} » ?`)) {
      return;
    }
    this.api.deleteVersion(this.ctx.id, v.id).subscribe({
      next: () => {
        if (this.selected()?.id === v.id) {
          this.selected.set(null);
        }
        this.load();
        this.ctx.refresh();
      },
      error: (err) => this.notify.error(err),
    });
  }
}

function slug(value: string): string {
  return value.normalize('NFD').replace(/\p{M}/gu, '').replace(/[^A-Za-z0-9-]+/g, '_').replace(/_+/g, '_');
}
