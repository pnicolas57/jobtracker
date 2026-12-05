import { Component, OnDestroy, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService, saveBlob } from '../../core/api.service';
import { HasUnsavedChanges } from '../../core/auth.guard';
import { blobErrorMessage, validationErrors } from '../../core/errors';
import { CvDocument, ExperienceData, TemplateGroup, editable } from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { TemplateChoice } from '../../core/template-choice';

interface GeneratedPdf {
  file: File;
  url: string;
}

/**
 * Interface mobile (PWA) — retouches d'un CV, même périmètre que l'appli Android :
 * titre, accroche, disponibilité, cases « Visible » ; enregistrement ; PDF à partir du brouillon
 * (pas besoin d'enregistrer avant), puis partage par la feuille de partage du téléphone.
 * Le reste du cv.json est conservé tel quel.
 */
@Component({
  selector: 'app-mobile-editor',
  imports: [FormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule],
  template: `
    <div class="m-screen">
      <header class="m-bar">
        <a mat-icon-button routerLink="/m" aria-label="Retour à mes CV"><mat-icon>arrow_back</mat-icon></a>
        <span class="m-title">{{ projectName() || 'CV' }}</span>
      </header>
      @if (busy()) {
        <mat-progress-bar mode="indeterminate" />
      }

      @if (doc(); as d) {
        <main class="m-body with-actions">
          @if (owner(d)) {
            <h1 class="m-owner">{{ owner(d) }}</h1>
          }

          @if (errors().length) {
            <ul class="error-list">
              @for (e of errors(); track $index) { <li>{{ e }}</li> }
            </ul>
          }

          <h2 class="m-section">En-tête</h2>
          <mat-form-field class="m-field">
            <mat-label>Titre</mat-label>
            <input matInput [(ngModel)]="d.profile.headline" name="headline">
          </mat-form-field>
          <mat-form-field class="m-field">
            <mat-label>Accroche (**gras** possible)</mat-label>
            <textarea matInput [(ngModel)]="d.profile.summary" name="summary" rows="6"></textarea>
          </mat-form-field>
          <mat-form-field class="m-field">
            <mat-label>Disponibilité</mat-label>
            <input matInput [(ngModel)]="d.profile.availability" name="availability">
          </mat-form-field>

          @if (d.experiences.length) {
            <h2 class="m-section">Expériences</h2>
            @for (e of d.experiences; track $index) {
              <div class="m-card m-toggles">
                <mat-checkbox [(ngModel)]="e.visible" (change)="pdf.set(null)">
                  <span class="m-toggle-text"><b>{{ e.jobTitle }}</b><small>{{ experienceDetail(e) }}</small></span>
                </mat-checkbox>
                @if (e.visible) {
                  @for (item of e.items; track $index) {
                    <mat-checkbox class="m-indent" [(ngModel)]="item.visible" (change)="pdf.set(null)">
                      <span class="m-toggle-text">{{ plain(item.text) }}</span>
                    </mat-checkbox>
                  }
                }
              </div>
            }
          }

          @if (d.skillCategories.length) {
            <h2 class="m-section">Compétences</h2>
            <div class="m-card m-toggles">
              @for (c of d.skillCategories; track $index) {
                <mat-checkbox [(ngModel)]="c.visible" (change)="pdf.set(null)">
                  <span class="m-toggle-text"><b>{{ c.name }}</b><small>{{ c.skills.join(', ') }}</small></span>
                </mat-checkbox>
              }
            </div>
          }

          @if (d.languages.length) {
            <h2 class="m-section">Langues</h2>
            <div class="m-card m-toggles">
              @for (l of d.languages; track $index) {
                <mat-checkbox [(ngModel)]="l.visible" (change)="pdf.set(null)">
                  <span class="m-toggle-text"><b>{{ l.name }}</b><small>{{ join([l.level, l.cefr]) }}</small></span>
                </mat-checkbox>
              }
            </div>
          }

          @if (d.educations.length) {
            <h2 class="m-section">Formations</h2>
            <div class="m-card m-toggles">
              @for (f of d.educations; track $index) {
                <mat-checkbox [(ngModel)]="f.visible" (change)="pdf.set(null)">
                  <span class="m-toggle-text"><b>{{ f.title }}</b><small>{{ join([f.institution, f.date]) }}</small></span>
                </mat-checkbox>
              }
            </div>
          }
        </main>

        <!-- Barre d'actions fixe en bas de l'écran -->
        <footer class="m-actions">
          @if (pdf(); as p) {
            <div class="m-pdf">
              <mat-icon>picture_as_pdf</mat-icon>
              <span class="m-pdf-name">{{ p.file.name }}</span>
              @if (canShare()) {
                <button mat-flat-button (click)="share(p)"><mat-icon>ios_share</mat-icon> Partager</button>
              }
              <button mat-stroked-button (click)="open(p)">Ouvrir</button>
            </div>
          }
          <button mat-stroked-button class="m-template" (click)="picker.set(true)" [disabled]="!groups().length">
            <span class="dot" [style.background]="currentTemplate()?.color ?? '#999'"></span>
            <span class="m-template-label">Modèle : {{ currentTemplate()?.label ?? choice.current() }}</span>
            <mat-icon>arrow_drop_down</mat-icon>
          </button>
          <div class="m-actions-row">
            <button mat-stroked-button (click)="save()" [disabled]="busy()">Enregistrer</button>
            <button mat-flat-button (click)="generate()" [disabled]="busy() || !currentTemplate()">Générer le PDF</button>
          </div>
        </footer>
      }

      <!-- Choix du modèle : arbre des thèmes (le thème du modèle actuel est ouvert) -->
      @if (picker()) {
        <div class="m-sheet-backdrop" (click)="picker.set(false)"></div>
        <div class="m-sheet" role="dialog" aria-label="Choisir un modèle">
          <header>
            <b>Choisir un modèle</b>
            <button mat-icon-button (click)="picker.set(false)" aria-label="Fermer"><mat-icon>close</mat-icon></button>
          </header>
          <div class="m-sheet-body">
            @for (g of groups(); track g.id) {
              <details [open]="g.id === currentTemplate()?.group">
                <summary>
                  <span class="m-toggle-text"><b>{{ g.label }}</b><small>{{ g.description }}</small></span>
                  <span class="count">{{ g.templates.length }}</span>
                </summary>
                @for (t of g.templates; track t.name) {
                  <button class="m-tpl" [class.active]="t.name === currentTemplate()?.name" (click)="chooseTemplate(t.name)">
                    <span class="dot" [style.background]="t.color ?? '#999'"></span>
                    <span class="m-toggle-text"><b>{{ t.label }}</b><small>{{ t.description }}</small></span>
                    @if (t.name === currentTemplate()?.name) { <mat-icon>check</mat-icon> }
                  </button>
                }
              </details>
            }
          </div>
        </div>
      }
    </div>
  `,
})
export class MobileEditorPage implements OnInit, OnDestroy, HasUnsavedChanges {
  private readonly api = inject(ApiService);
  private readonly notify = inject(NotifyService);
  protected readonly choice = inject(TemplateChoice);

  /** Identifiant du projet (paramètre de route :id). */
  readonly id = input.required<string>();

  readonly projectName = signal('');
  readonly doc = signal<CvDocument | null>(null);
  readonly groups = signal<TemplateGroup[]>([]);
  readonly busy = signal(true);
  readonly errors = signal<string[]>([]);
  readonly pdf = signal<GeneratedPdf | null>(null);
  readonly picker = signal(false);

  /** Modèle choisi (mémorisé) ; s'il n'existe plus, le premier de la liste. */
  readonly currentTemplate = computed(() => {
    const all = this.groups().flatMap((g) => g.templates);
    return all.find((t) => t.name === this.choice.current()) ?? all[0];
  });

  private saved = '';

  ngOnInit(): void {
    const id = Number(this.id());
    forkJoin({ project: this.api.project(id), cv: this.api.cv(id), groups: this.api.templateGroups() }).subscribe({
      next: ({ project, cv, groups }) => {
        this.projectName.set(project.name);
        this.groups.set(groups);
        if (cv) {
          this.load(cv);
        } else {
          this.notify.error('Ce projet n\'a pas encore de contenu : importez un CV depuis l\'application complète.');
        }
        this.busy.set(false);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  ngOnDestroy(): void {
    this.pdf.set(this.revoke(this.pdf()));
  }

  hasUnsavedChanges(): boolean {
    const d = this.doc();
    return d !== null && JSON.stringify(d) !== this.saved;
  }

  save(): void {
    const d = this.doc();
    if (!d) {
      return;
    }
    this.busy.set(true);
    this.errors.set([]);
    this.api.saveCv(Number(this.id()), payload(d)).subscribe({
      next: (stored) => {
        this.load(stored);
        this.busy.set(false);
        this.notify.ok('CV enregistré');
      },
      error: (err) => {
        this.busy.set(false);
        this.showError(err);
      },
    });
  }

  /** PDF du brouillon (modifications non enregistrées comprises). */
  generate(): void {
    const d = this.doc();
    const template = this.currentTemplate();
    if (!d || !template) {
      return;
    }
    this.busy.set(true);
    this.errors.set([]);
    this.pdf.set(this.revoke(this.pdf()));
    this.api.renderPdf(Number(this.id()), template.name, payload(d)).subscribe({
      next: ({ blob, filename }) => {
        this.busy.set(false);
        const file = new File([blob], filename, { type: 'application/pdf' });
        this.pdf.set({ file, url: URL.createObjectURL(file) });
      },
      error: async (err) => {
        this.busy.set(false);
        const list = validationErrors(err);
        if (list.length) {
          this.errors.set(list);
        } else {
          this.notify.error(await blobErrorMessage(err));
        }
      },
    });
  }

  /** Feuille de partage du téléphone (Mail, WhatsApp, Fichiers…) ; doit suivre un geste de l'utilisateur. */
  share(p: GeneratedPdf): void {
    navigator.share({ files: [p.file], title: p.file.name }).catch((err: unknown) => {
      if (!(err instanceof DOMException && err.name === 'AbortError')) {
        this.notify.error('Partage impossible : utilisez « Ouvrir ».');
      }
    });
  }

  open(p: GeneratedPdf): void {
    saveBlob(p.file, p.file.name);
  }

  canShare(): boolean {
    const p = this.pdf();
    try {
      return !!p && typeof navigator.canShare === 'function' && navigator.canShare({ files: [p.file] });
    } catch {
      return false;
    }
  }

  chooseTemplate(name: string): void {
    this.choice.set(name);
    this.picker.set(false);
    this.pdf.set(this.revoke(this.pdf()));
  }

  owner(d: CvDocument): string {
    return `${d.person?.firstName ?? ''} ${d.person?.lastName ?? ''}`.trim();
  }

  experienceDetail(e: ExperienceData): string {
    return this.join([e.company, `${e.start ?? '?'} → ${e.end || 'aujourd\'hui'}`]);
  }

  plain(text: string | null): string {
    return (text ?? '').split('**').join('');
  }

  join(parts: (string | null | undefined)[]): string {
    return parts.filter((p) => p && p.trim()).join(' · ');
  }

  private load(cv: CvDocument): void {
    const d = editable(cv);
    d.profile.headline ??= '';
    d.profile.summary ??= '';
    d.profile.availability ??= '';
    this.doc.set(d);
    this.saved = JSON.stringify(d);
  }

  private showError(err: unknown): void {
    const list = validationErrors(err);
    if (list.length) {
      this.errors.set(list);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } else {
      this.notify.error(err);
    }
  }

  private revoke(p: GeneratedPdf | null): null {
    if (p) {
      URL.revokeObjectURL(p.url);
    }
    return null;
  }
}

/** Document envoyé à l'API : textes du profil nettoyés (vide → absent), le reste tel quel. */
function payload(d: CvDocument): CvDocument {
  const copy = structuredClone(d);
  copy.profile.headline = clean(copy.profile.headline);
  copy.profile.summary = clean(copy.profile.summary);
  copy.profile.availability = clean(copy.profile.availability);
  return copy;
}

function clean(value: string | null | undefined): string | null {
  const v = (value ?? '').trim();
  return v ? v : null;
}
