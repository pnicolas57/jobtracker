import { DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { NotifyService } from '../core/notify.service';
import { OffersApiService } from './offers-api.service';
import { ImportPreview, ImportResult } from './offers.models';

/**
 * Collage de la réponse JSON de Claude → « Vérifier » (offre par offre : nouvelle, doublon, rejetée)
 * → « Importer ». Commun à la recherche web et à l'extraction des mails d'alerte.
 */
@Component({
  selector: 'app-import-panel',
  imports: [FormsModule, DatePipe, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <mat-form-field class="full">
      <mat-label>Réponse de Claude (JSON)</mat-label>
      <textarea matInput rows="10" class="mono" [disabled]="disabled()"
                [ngModel]="raw()" (ngModelChange)="raw.set($event); preview.set(null)"
                placeholder='{ "schemaVersion": 1, "offers": [ ... ] }'></textarea>
    </mat-form-field>
    <div class="row">
      <button mat-stroked-button (click)="validate()" [disabled]="!raw().trim() || busy() || disabled()">
        <mat-icon>rule</mat-icon> Vérifier
      </button>
    </div>

    @if (preview(); as p) {
      @if (!p.readable) {
        <p class="error-text">Le texte collé n'est pas exploitable :</p>
        <ul class="error-list">
          @for (e of p.errors; track $index) { <li>{{ e }}</li> }
        </ul>
      } @else {
        <p class="summary">
          <strong>{{ p.newCount }}</strong> nouvelle(s) offre(s),
          {{ p.duplicateCount }} déjà connue(s), {{ p.rejectedCount }} rejetée(s).
        </p>
        <table class="candidates">
          <tbody>
            @for (o of p.offers; track o.index) {
              <tr [class]="'c-' + o.status">
                <td class="state">
                  @switch (o.status) {
                    @case ('NEW') { <span class="pill new">Nouvelle</span> }
                    @case ('DUPLICATE') { <span class="pill dup">Doublon</span> }
                    @default { <span class="pill rej">Rejetée</span> }
                  }
                </td>
                <td>
                  <div class="t">
                    @if (o.url) {
                      <a [href]="o.url" target="_blank" rel="noopener">{{ o.title ?? '(sans titre)' }}</a>
                    } @else {
                      {{ o.title ?? '(sans titre)' }}
                    }
                  </div>
                  <div class="muted small">
                    {{ o.company }}{{ o.location ? ' · ' + o.location : '' }}
                    {{ o.publishedOn ? ' · publiée le ' + (o.publishedOn | date: 'dd/MM/yyyy') : '' }}
                  </div>
                  @for (e of o.errors; track $index) {
                    <div class="small" [class.error-text]="o.status === 'REJECTED'">{{ e }}</div>
                  }
                </td>
                <td class="score">{{ o.matchScore ?? '' }}</td>
              </tr>
            }
          </tbody>
        </table>
        @if (p.rejectedCount > 0) {
          <p class="muted small">
            Les offres rejetées peuvent être corrigées à la main dans le JSON, ou renvoyées à Claude avec les erreurs.
          </p>
        }
        @if (mailIds().length) {
          <p class="muted small">
            Après l'import, les {{ mailIds().length }} mail(s) du prompt passeront à « Traité », même ceux sans offre.
          </p>
        }
        <button mat-flat-button (click)="importOffers()" [disabled]="busy() || (p.newCount === 0 && !mailIds().length)">
          <mat-icon>download_done</mat-icon> Importer {{ p.newCount }} offre(s)
        </button>
      }
    }
  `,
  styles: `
    :host { display: block; }
    .full { width: 100%; }
    .mono { font-family: ui-monospace, Consolas, monospace; font-size: 12px; }
    .small { font-size: 12px; }
    .summary { margin: 12px 0 8px; }
    .candidates { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
    .candidates td { padding: 6px 8px; border-bottom: 1px solid var(--mat-sys-outline-variant); vertical-align: top; }
    .candidates .state { width: 90px; }
    .candidates .score { width: 40px; text-align: right; font-weight: 500; }
    .candidates .t a { color: inherit; }
    .c-DUPLICATE, .c-REJECTED { opacity: .75; }
    .pill { display: inline-block; padding: 2px 8px; border-radius: 10px; font-size: 12px; }
    .pill.new { background: #cdeccf; }
    .pill.dup { background: #e0e0e0; }
    .pill.rej { background: #ffd6d6; }
  `,
})
export class ImportPanel {
  /** Recherche d'origine (recherche web), sinon null. */
  readonly searchId = input<number | null>(null);
  /** Mails du prompt d'extraction (mails d'alerte), sinon vide. */
  readonly mailIds = input<number[]>([]);
  readonly disabled = input(false);
  readonly imported = output<ImportResult>();

  private readonly api = inject(OffersApiService);
  private readonly notify = inject(NotifyService);

  readonly raw = signal('');
  readonly preview = signal<ImportPreview | null>(null);
  readonly busy = signal(false);

  validate(): void {
    this.busy.set(true);
    this.api.validateImport(this.searchId(), this.raw(), this.mailIds()).subscribe({
      next: (p) => {
        this.busy.set(false);
        this.preview.set(p);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  importOffers(): void {
    this.busy.set(true);
    this.api.importOffers(this.searchId(), this.raw(), this.mailIds()).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.notify.ok(`${r.imported} offre(s) importée(s)` +
          (r.duplicates ? `, ${r.duplicates} doublon(s) ignoré(s)` : '') +
          (r.rejected ? `, ${r.rejected} rejetée(s)` : ''));
        this.raw.set('');
        this.preview.set(null);
        this.imported.emit(r);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }
}
