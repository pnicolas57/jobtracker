import { Component, OnInit, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { ApiService, saveBlob } from '../../core/api.service';
import { blobErrorMessage } from '../../core/errors';
import { TemplateInfo } from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { CvPreview } from '../../shared/cv-preview';
import { ProjectContext } from '../project/project-context';

/**
 * Génération du CV à partir du contenu enregistré : choix du template, aperçu, PDF par Gotenberg
 * (serveur) ou impression du navigateur (solution de repli).
 */
@Component({
  selector: 'app-generate',
  imports: [RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatProgressBarModule, MatTooltipModule, CvPreview],
  template: `
    @if (!ctx.project()?.hasContent) {
      <div class="page">
        <p>Ce projet n'a pas encore de contenu.</p>
        <a mat-flat-button routerLink="../import"><mat-icon>upload_file</mat-icon> Importer un CV</a>
      </div>
    } @else {
      <div class="layout">
        <section>
          <h2>Template</h2>
          <div class="templates">
            @for (t of templates(); track t.name) {
              <button class="tpl" [class.active]="t.name === template()" (click)="select(t.name)">
                <span class="swatch" [style.background]="t.color ?? '#999'"></span>
                <span class="tpl-text">
                  <strong>{{ t.label }}</strong>
                  <span class="muted">{{ t.description }}</span>
                </span>
              </button>
            }
          </div>

          <h2>Télécharger</h2>
          <div class="row">
            <button mat-flat-button (click)="downloadPdf()" [disabled]="generating() || pdfAvailable() === false"
                    [matTooltip]="pdfAvailable() === false ? 'Gotenberg est injoignable' : 'PDF généré sur le serveur'">
              <mat-icon>picture_as_pdf</mat-icon> PDF (serveur)
            </button>
            <button mat-stroked-button (click)="print()" matTooltip="Ouvre l'impression du navigateur">
              <mat-icon>print</mat-icon> Imprimer (navigateur)
            </button>
          </div>
          @if (generating()) { <mat-progress-bar mode="indeterminate" class="bar" /> }
          @if (pdfAvailable() === false) {
            <p class="muted small">
              Génération serveur indisponible (Gotenberg arrêté ou injoignable). Utilisez « Imprimer (navigateur) » :
              destination « Enregistrer au format PDF », marges « Aucune », cochez « Graphiques d'arrière-plan ».
            </p>
          }
          <p class="muted small">Le CV est généré à partir du contenu <strong>enregistré</strong> du projet.</p>
        </section>

        <aside>
          <app-cv-preview [html]="html()" [scale]="0.62" placeholder="Chargement de l'aperçu…" />
        </aside>
      </div>
    }
  `,
  styles: `
    .layout { display: grid; grid-template-columns: minmax(320px, 1fr) auto; gap: 24px; padding: 16px; align-items: start; }
    @media (max-width: 1000px) { .layout { grid-template-columns: 1fr; } }
    h2 { font-size: 16px; margin: 8px 0; }
    .templates { display: flex; flex-direction: column; gap: 6px; margin-bottom: 16px; }
    .tpl { display: flex; gap: 12px; align-items: center; text-align: left; padding: 8px 12px; cursor: pointer;
           border: 1px solid var(--mat-sys-outline-variant); border-radius: 8px; background: var(--mat-sys-surface);
           font: inherit; color: inherit; }
    .tpl.active { border: 2px solid var(--grenat); background: var(--mat-sys-surface-container); }
    .tpl-text { display: flex; flex-direction: column; font-size: 13px; }
    .swatch { flex: none; width: 22px; height: 22px; border-radius: 50%; }
    .small { font-size: 12px; }
    .bar { margin-top: 8px; }
  `,
})
export class GeneratePage implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);
  private readonly notify = inject(NotifyService);
  private readonly preview = viewChild(CvPreview);

  readonly templates = signal<TemplateInfo[]>([]);
  readonly template = signal('grenat');
  readonly html = signal<string | null>(null);
  readonly pdfAvailable = signal<boolean | null>(null);
  readonly generating = signal(false);

  ngOnInit(): void {
    if (!this.ctx.project()?.hasContent) {
      return;
    }
    this.api.templates().subscribe((list) => {
      this.templates.set(list);
      if (list.length && !list.some((t) => t.name === this.template())) {
        this.template.set(list[0].name);
      }
      this.render();
    });
    this.api.pdfStatus().subscribe({
      next: (s) => this.pdfAvailable.set(s.available),
      error: () => this.pdfAvailable.set(false),
    });
  }

  select(name: string): void {
    this.template.set(name);
    this.render();
  }

  render(): void {
    this.html.set(null);
    this.api.renderHtml(this.ctx.id, this.template(), null).subscribe({
      next: (html) => this.html.set(html),
      error: (err) => this.notify.error(err),
    });
  }

  downloadPdf(): void {
    this.generating.set(true);
    this.api.renderPdf(this.ctx.id, this.template(), null).subscribe({
      next: ({ blob, filename }) => {
        this.generating.set(false);
        saveBlob(blob, filename);
      },
      error: async (err) => {
        this.generating.set(false);
        this.notify.error(await blobErrorMessage(err));
        this.api.pdfStatus().subscribe((s) => this.pdfAvailable.set(s.available));
      },
    });
  }

  print(): void {
    void this.preview()?.print();
  }
}
