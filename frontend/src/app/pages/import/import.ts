import { Clipboard } from '@angular/cdk/clipboard';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { errorMessage, validationErrors } from '../../core/errors';
import { ValidationResult } from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { ProjectContext } from '../project/project-context';

/** Import « IA manuelle » : PDF source → prompt + PDF donnés à Claude → JSON collé ici → validation → import. */
@Component({
  selector: 'app-import',
  imports: [FormsModule, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule],
  template: `
    <div class="page">
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>1. PDF du CV (facultatif)</mat-card-title>
          <mat-card-subtitle>Conservé dans le projet pour mémoire</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content class="row">
          @if (ctx.project()?.sourcePdfName; as name) {
            <a mat-button [href]="api.sourcePdfUrl(ctx.id)"><mat-icon>picture_as_pdf</mat-icon> {{ name }}</a>
          } @else {
            <span class="muted">Aucun PDF enregistré.</span>
          }
          <input #pdfInput type="file" accept="application/pdf" hidden (change)="uploadPdf(pdfInput)">
          <button mat-stroked-button (click)="pdfInput.click()">
            <mat-icon>upload</mat-icon> {{ ctx.project()?.sourcePdfName ? 'Remplacer' : 'Choisir un PDF' }}
          </button>
        </mat-card-content>
      </mat-card>

      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>2. Demander l'extraction à l'IA</mat-card-title>
          <mat-card-subtitle>Copiez ce prompt, collez-le dans Claude avec le PDF du CV en pièce jointe</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <div class="row">
            <button mat-flat-button (click)="copyPrompt()"><mat-icon>content_copy</mat-icon> Copier le prompt</button>
            <a mat-button href="https://claude.ai/new" target="_blank" rel="noopener">
              <mat-icon>open_in_new</mat-icon> Ouvrir Claude
            </a>
            <button mat-button (click)="showPrompt.set(!showPrompt())">
              {{ showPrompt() ? 'Masquer' : 'Afficher' }} le prompt
            </button>
          </div>
          @if (showPrompt()) {
            <pre class="prompt">{{ prompt() }}</pre>
          }
        </mat-card-content>
      </mat-card>

      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>3. Coller la réponse de l'IA</mat-card-title>
          <mat-card-subtitle>Le JSON est vérifié avant tout enregistrement ; les \`\`\` éventuels sont ignorés</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <mat-form-field class="full">
            <mat-label>Réponse (cv.json)</mat-label>
            <textarea matInput rows="12" [(ngModel)]="raw" (ngModelChange)="result.set(null)" class="mono"
                      placeholder='{ "schemaVersion": 1, "person": { ... } }'></textarea>
          </mat-form-field>
          <div class="row">
            <button mat-stroked-button (click)="validate()" [disabled]="!raw.trim() || busy()">
              <mat-icon>rule</mat-icon> Vérifier
            </button>
            <input #jsonInput type="file" accept=".json,application/json,text/plain" hidden (change)="loadFile(jsonInput)">
            <button mat-button (click)="jsonInput.click()"><mat-icon>file_open</mat-icon> Charger un fichier .json</button>
          </div>

          @if (result(); as r) {
            @if (r.valid && r.stats; as s) {
              <div class="ok-box">
                <strong>JSON valide — {{ s.fullName }}</strong> :
                {{ s.experiences }} expérience(s), {{ s.items }} puce(s), {{ s.skillCategories }} catégorie(s)
                de compétences ({{ s.skills }} compétences), {{ s.languages }} langue(s), {{ s.educations }} formation(s).
                Relisez le résumé : l'IA peut oublier ou fusionner des éléments.
              </div>
              @if (ctx.project()?.hasContent) {
                <p class="muted">
                  Le contenu actuel du projet sera remplacé (la photo est conservée).
                  Pensez à créer une version avant si vous voulez pouvoir y revenir.
                </p>
              }
              <button mat-flat-button (click)="import()" [disabled]="busy()">
                <mat-icon>download_done</mat-icon> Importer dans le projet
              </button>
            } @else {
              <p class="error-text">Le JSON n'est pas valide :</p>
              <ul class="error-list">
                @for (e of r.errors; track $index) { <li>{{ e }}</li> }
              </ul>
              <p class="muted">Corrigez à la main, ou renvoyez ces erreurs à l'IA en lui demandant de corriger son JSON.</p>
            }
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .full { width: 100%; }
    .mono { font-family: ui-monospace, Consolas, monospace; font-size: 12px; }
    .prompt { white-space: pre-wrap; background: var(--mat-sys-surface-container); padding: 12px; border-radius: 8px;
              font-size: 12px; max-height: 360px; overflow: auto; }
    .ok-box { margin: 12px 0; }
  `,
})
export class ImportPage implements OnInit {
  protected readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);
  private readonly notify = inject(NotifyService);
  private readonly clipboard = inject(Clipboard);
  private readonly router = inject(Router);

  readonly prompt = signal('');
  readonly showPrompt = signal(false);
  readonly result = signal<ValidationResult | null>(null);
  readonly busy = signal(false);
  raw = '';

  ngOnInit(): void {
    this.api.importPrompt().subscribe({
      next: (p) => this.prompt.set(p),
      error: (err) => this.notify.error(err),
    });
  }

  copyPrompt(): void {
    if (this.clipboard.copy(this.prompt())) {
      this.notify.ok('Prompt copié : collez-le dans Claude avec votre PDF');
    } else {
      this.showPrompt.set(true);
      this.notify.error('Copie impossible : sélectionnez le texte affiché et copiez-le à la main');
    }
  }

  uploadPdf(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.api.uploadSourcePdf(this.ctx.id, file).subscribe({
      next: () => {
        this.notify.ok('PDF enregistré');
        this.ctx.refresh();
      },
      error: (err) => this.notify.error(err),
    });
  }

  loadFile(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (file) {
      void file.text().then((text) => {
        this.raw = text;
        this.validate();
      });
    }
  }

  validate(): void {
    this.busy.set(true);
    this.api.validateImport(this.raw).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.result.set(r);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  import(): void {
    this.busy.set(true);
    this.api.importInto(this.ctx.id, this.raw).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.notify.ok(`Contenu importé (version « ${r.version.label} » créée)`);
        this.ctx.refresh();
        void this.router.navigate(['/projets', this.ctx.id, 'editeur']);
      },
      error: (err) => {
        this.busy.set(false);
        const errors = validationErrors(err);
        if (errors.length) {
          this.result.set({ valid: false, errors, document: null, stats: null });
        } else {
          this.notify.error(errorMessage(err));
        }
      },
    });
  }
}
