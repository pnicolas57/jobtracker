import { Component, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { ApiService, saveBlob } from '../../core/api.service';
import { blobErrorMessage } from '../../core/errors';
import { TemplateGroup } from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { TemplateChoice } from '../../core/template-choice';
import { CvPreview } from '../../shared/cv-preview';
import { ProjectContext } from '../project/project-context';

/**
 * Génération du CV à partir du contenu enregistré : choix du modèle dans un arbre (groupes repliables),
 * aperçu, PDF par Gotenberg (serveur) ou impression du navigateur (solution de repli).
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
          <div class="tree-head">
            <h2>Modèle <span class="total">{{ total() }}</span></h2>
            <button mat-button (click)="toggleAll()">
              <mat-icon>{{ allOpen() ? 'unfold_less' : 'unfold_more' }}</mat-icon>
              {{ allOpen() ? 'Tout replier' : 'Tout déplier' }}
            </button>
          </div>

          <div class="tree" role="tree" aria-label="Modèles de CV par thème">
            @for (g of groups(); track g.id) {
              <div class="group" [class.open]="isOpen(g.id)" [class.selected-inside]="groupOf(choice.current()) === g.id">
                <button class="group-head" role="treeitem" (click)="toggle(g.id)" [attr.aria-expanded]="isOpen(g.id)">
                  <mat-icon class="chev">chevron_right</mat-icon>
                  <span class="g-dots">
                    @for (t of g.templates.slice(0, 4); track t.name) {
                      <span class="dot" [style.background]="t.color ?? '#999'"></span>
                    }
                  </span>
                  <span class="g-text">
                    <b>{{ g.label }}</b>
                    <small>{{ g.description }}</small>
                  </span>
                  @if (groupOf(choice.current()) === g.id && !isOpen(g.id)) {
                    <span class="g-current" [matTooltip]="'Modèle sélectionné : ' + currentLabel()">{{ currentLabel() }}</span>
                  }
                  <span class="count">{{ g.templates.length }}</span>
                </button>

                @if (isOpen(g.id)) {
                  <div class="items" role="group">
                    @for (t of g.templates; track t.name) {
                      <button class="tpl" role="treeitem" [class.active]="t.name === choice.current()"
                              [attr.aria-selected]="t.name === choice.current()" (click)="select(t.name)">
                        <span class="swatch" [style.background]="t.color ?? '#999'"></span>
                        <span class="tpl-text">
                          <strong>{{ t.label }}</strong>
                          <span class="muted">{{ t.description }}</span>
                        </span>
                        @if (t.name === choice.current()) {
                          <mat-icon class="check">check_circle</mat-icon>
                        }
                      </button>
                    }
                  </div>
                }
              </div>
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
          <p class="current-label">
            <span class="dot big" [style.background]="currentColor()"></span>
            <b>{{ currentLabel() }}</b>
            <span class="muted">· {{ currentGroupLabel() }}</span>
          </p>
          <app-cv-preview [html]="html()" [scale]="0.62" placeholder="Chargement de l'aperçu…" />
        </aside>
      </div>
    }
  `,
  styles: `
    .layout { display: grid; grid-template-columns: minmax(340px, 1fr) auto; gap: 24px; padding: 16px; align-items: start; }
    @media (max-width: 1000px) { .layout { grid-template-columns: 1fr; } }
    h2 { font-size: 16px; margin: 8px 0; }
    .tree-head { display: flex; align-items: center; justify-content: space-between; }
    .total { margin-left: 6px; padding: 1px 8px; border-radius: 99px; background: var(--mat-sys-surface-container-high);
             font-size: 12px; font-weight: 500; vertical-align: middle; }

    .tree { display: flex; flex-direction: column; gap: 8px; margin-bottom: 18px; }
    .group { border: 1px solid var(--mat-sys-outline-variant); border-radius: 12px; background: var(--mat-sys-surface);
             overflow: hidden; transition: border-color .15s; }
    .group.selected-inside { border-color: color-mix(in srgb, var(--grenat) 45%, transparent); }
    .group-head { width: 100%; display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 0;
                  background: none; cursor: pointer; text-align: left; font: inherit; color: inherit; }
    .group-head:hover { background: var(--mat-sys-surface-container-low); }
    .chev { flex: none; color: var(--grenat); transition: transform .2s; }
    .group.open .chev { transform: rotate(90deg); }
    .g-dots { flex: none; display: flex; }
    .g-dots .dot { margin-left: -4px; border: 2px solid var(--mat-sys-surface); }
    .g-dots .dot:first-child { margin-left: 0; }
    .g-text { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .g-text b { font-size: 14px; }
    .g-text small { font-size: 12px; color: var(--mat-sys-on-surface-variant); line-height: 1.35; }
    .g-current { flex: none; padding: 2px 8px; border-radius: 99px; background: color-mix(in srgb, var(--grenat) 12%, transparent);
                 color: var(--grenat); font-size: 12px; font-weight: 500; }
    .count { flex: none; min-width: 24px; padding: 1px 7px; border-radius: 99px; text-align: center;
             background: var(--mat-sys-surface-container-high); font-size: 12px; }

    .items { display: flex; flex-direction: column; gap: 4px; padding: 0 10px 10px 40px; position: relative; }
    .items::before { content: ''; position: absolute; left: 23px; top: 0; bottom: 16px;
                     border-left: 1px dashed var(--mat-sys-outline-variant); }
    .tpl { display: flex; gap: 12px; align-items: center; text-align: left; padding: 7px 10px; cursor: pointer;
           border: 1px solid transparent; border-radius: 10px; background: none; font: inherit; color: inherit; }
    .tpl:hover { background: var(--mat-sys-surface-container-low); }
    .tpl.active { border-color: var(--grenat); background: var(--mat-sys-surface-container); }
    .tpl-text { flex: 1; display: flex; flex-direction: column; font-size: 13px; }
    .check { color: var(--grenat); }

    .dot, .swatch { flex: none; display: inline-block; border-radius: 50%; }
    .dot { width: 14px; height: 14px; }
    .dot.big { width: 16px; height: 16px; vertical-align: middle; margin-right: 6px; }
    .swatch { width: 22px; height: 22px; box-shadow: inset 0 0 0 1px rgb(0 0 0 / 10%); }

    .current-label { margin: 4px 0 10px; font-size: 14px; }
    .small { font-size: 12px; }
    .bar { margin-top: 8px; }
  `,
})
export class GeneratePage implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);
  protected readonly choice = inject(TemplateChoice);
  private readonly notify = inject(NotifyService);
  private readonly preview = viewChild(CvPreview);

  readonly groups = signal<TemplateGroup[]>([]);
  private readonly open = signal<ReadonlySet<string>>(new Set());
  readonly html = signal<string | null>(null);
  readonly pdfAvailable = signal<boolean | null>(null);
  readonly generating = signal(false);

  readonly total = computed(() => this.groups().reduce((n, g) => n + g.templates.length, 0));
  readonly allOpen = computed(() => this.groups().length > 0 && this.groups().every((g) => this.open().has(g.id)));
  private readonly current = computed(() => {
    for (const g of this.groups()) {
      const t = g.templates.find((x) => x.name === this.choice.current());
      if (t) {
        return { template: t, group: g };
      }
    }
    return null;
  });
  readonly currentLabel = computed(() => this.current()?.template.label ?? this.choice.current());
  readonly currentGroupLabel = computed(() => this.current()?.group.label ?? '');
  readonly currentColor = computed(() => this.current()?.template.color ?? '#999');

  ngOnInit(): void {
    if (!this.ctx.project()?.hasContent) {
      return;
    }
    this.api.templateGroups().subscribe((groups) => {
      this.groups.set(groups);
      const all = groups.flatMap((g) => g.templates);
      if (all.length && !all.some((t) => t.name === this.choice.current())) {
        this.choice.set(all[0].name);
      }
      // Le groupe du modèle sélectionné est ouvert d'emblée
      const selectedGroup = this.groupOf(this.choice.current());
      this.open.set(new Set(selectedGroup ? [selectedGroup] : []));
      this.render();
    });
    this.api.pdfStatus().subscribe({
      next: (s) => this.pdfAvailable.set(s.available),
      error: () => this.pdfAvailable.set(false),
    });
  }

  groupOf(name: string): string | null {
    return this.groups().find((g) => g.templates.some((t) => t.name === name))?.id ?? null;
  }

  isOpen(id: string): boolean {
    return this.open().has(id);
  }

  toggle(id: string): void {
    const next = new Set(this.open());
    if (next.has(id)) {
      next.delete(id);
    } else {
      next.add(id);
    }
    this.open.set(next);
  }

  toggleAll(): void {
    this.open.set(this.allOpen() ? new Set() : new Set(this.groups().map((g) => g.id)));
  }

  select(name: string): void {
    if (name === this.choice.current()) {
      return;
    }
    this.choice.set(name);
    this.render();
  }

  render(): void {
    this.html.set(null);
    this.api.renderHtml(this.ctx.id, this.choice.current(), null).subscribe({
      next: (html) => this.html.set(html),
      error: (err) => this.notify.error(err),
    });
  }

  downloadPdf(): void {
    this.generating.set(true);
    this.api.renderPdf(this.ctx.id, this.choice.current(), null).subscribe({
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
