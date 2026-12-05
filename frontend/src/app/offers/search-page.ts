import { Clipboard } from '@angular/cdk/clipboard';
import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { HasUnsavedChanges } from '../core/auth.guard';
import { ProjectSummary } from '../core/models';
import { NotifyService } from '../core/notify.service';
import { ChipsField } from './chips-field';
import { OffersApiService } from './offers-api.service';
import { OffersNav } from './offers-nav';
import { ImportPreview, OFFER_CONTRACTS, SearchCriteria, SearchView, emptyCriteria } from './offers.models';

/**
 * Une recherche : CV + critères → prompt pour Claude → JSON collé → vérification → import.
 * Route /offres/recherches/:id (« nouvelle » pour créer).
 */
@Component({
  selector: 'app-search-page',
  imports: [FormsModule, DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, MatTooltipModule, MatProgressBarModule, ChipsField, OffersNav],
  template: `
    <div class="page">
      <app-offers-nav />
      <h1>{{ isNew() ? 'Nouvelle recherche' : name() }}</h1>
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" />
      }

      <!-- 1. CV et critères -->
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>1. CV et critères</mat-card-title>
          <mat-card-subtitle>Les critères sont tirés du CV choisi : complétez-les puis enregistrez</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          @if (!loading() && projects().length === 0) {
            <p class="error-text">
              Aucun CV n'a encore de contenu : <a routerLink="/projets">importez d'abord un CV</a>.
            </p>
          }
          <div class="grid2">
            <mat-form-field>
              <mat-label>Nom de la recherche</mat-label>
              <input matInput [ngModel]="name()" (ngModelChange)="name.set($event); touch()" maxlength="150" required>
            </mat-form-field>
            <mat-form-field>
              <mat-label>CV utilisé</mat-label>
              <mat-select [ngModel]="projectId()" (ngModelChange)="selectProject($event)" required>
                @for (p of projects(); track p.id) {
                  <mat-option [value]="p.id">{{ p.name }}</mat-option>
                }
              </mat-select>
              @if (!isNew() && projectId() == null) {
                <mat-hint class="error-text">Le CV de cette recherche a été supprimé : choisissez-en un autre</mat-hint>
              }
            </mat-form-field>
          </div>
          <div class="row">
            <button mat-button (click)="reloadFromCv()" [disabled]="projectId() == null || busy()"
                    matTooltip="Remplace les postes, technologies et années d'expérience par ceux du CV">
              <mat-icon>restart_alt</mat-icon> Reprendre les critères du CV
            </button>
          </div>

          <app-chips-field label="Postes visés" placeholder="Ajouter un intitulé…"
                           [(values)]="c.jobTitles" (valuesChange)="touch()" />
          <app-chips-field label="Technologies" placeholder="Ajouter une technologie…"
                           [(values)]="c.technologies" (valuesChange)="touch()" />
          <div class="grid3">
            <mat-form-field>
              <mat-label>Zone géographique</mat-label>
              <input matInput [(ngModel)]="c.location" (ngModelChange)="touch()">
            </mat-form-field>
            <mat-form-field>
              <mat-label>Types de contrat</mat-label>
              <mat-select multiple [(ngModel)]="c.contractTypes" (ngModelChange)="touch()">
                @for (ct of contracts; track ct.value) {
                  <mat-option [value]="ct.value">{{ ct.label }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
            <mat-form-field>
              <mat-label>Télétravail souhaité</mat-label>
              <input matInput [(ngModel)]="c.remote" (ngModelChange)="touch()" placeholder="Ex. : 2 jours par semaine">
            </mat-form-field>
            <mat-form-field>
              <mat-label>Années d'expérience</mat-label>
              <input matInput type="number" min="0" max="60" [(ngModel)]="c.yearsOfExperience" (ngModelChange)="touch()">
            </mat-form-field>
            <mat-form-field>
              <mat-label>Salaire minimum (€ brut / an)</mat-label>
              <input matInput type="number" min="0" step="1000" [(ngModel)]="c.minSalary" (ngModelChange)="touch()">
            </mat-form-field>
            <mat-form-field>
              <mat-label>Offres publiées depuis (jours)</mat-label>
              <input matInput type="number" min="1" max="365" [(ngModel)]="c.maxAgeDays" (ngModelChange)="touch()">
            </mat-form-field>
          </div>
          <app-chips-field label="Secteurs à privilégier" placeholder="Ex. : banque, finance, éditeurs…"
                           [(values)]="c.preferredSectors" (valuesChange)="touch()" />
          <app-chips-field label="Secteurs à éviter" placeholder="Ajouter un secteur…"
                           [(values)]="c.excludedSectors" (valuesChange)="touch()" />
          <mat-form-field class="full">
            <mat-label>Consignes particulières pour Claude</mat-label>
            <textarea matInput rows="2" [(ngModel)]="c.notes" (ngModelChange)="touch()"
                      placeholder="Ex. : privilégier les postes de tech lead ; éviter les missions en régie"></textarea>
          </mat-form-field>
          <div class="row">
            <button mat-flat-button (click)="save()" [disabled]="busy() || !canSave()">
              <mat-icon>save</mat-icon> Enregistrer
            </button>
            @if (dirty() && !isNew()) {
              <span class="muted">Modifications non enregistrées</span>
            }
            @if (search(); as s) {
              <span class="muted">{{ s.offerCount }} offre(s) importée(s) · modifiée le {{ s.updatedAt | date: 'dd/MM/yyyy HH:mm' }}</span>
            }
          </div>
        </mat-card-content>
      </mat-card>

      <!-- 2. Prompt -->
      <mat-card appearance="outlined" [class.disabled]="!promptReady()">
        <mat-card-header>
          <mat-card-title>2. Lancer la recherche dans Claude</mat-card-title>
          <mat-card-subtitle>
            Copiez le prompt et collez-le dans une nouvelle conversation Claude, avec la recherche web activée
          </mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          @if (!promptReady()) {
            <p class="muted">Enregistrez d'abord la recherche.</p>
          } @else {
            <div class="row">
              <button mat-flat-button (click)="copyPrompt()" [disabled]="!prompt()">
                <mat-icon>content_copy</mat-icon> Copier le prompt
              </button>
              <a mat-button href="https://claude.ai/new" target="_blank" rel="noopener">
                <mat-icon>open_in_new</mat-icon> Ouvrir Claude
              </a>
              <button mat-button (click)="showPrompt.set(!showPrompt())">
                {{ showPrompt() ? 'Masquer' : 'Afficher' }} le prompt
              </button>
            </div>
            <p class="muted small">
              La recherche prend quelques minutes. Le prompt contient le résumé de votre CV, vos critères et la liste
              des offres déjà connues, pour que Claude ne les renvoie pas.
            </p>
            @if (showPrompt()) {
              <pre class="prompt">{{ prompt() }}</pre>
            }
          }
        </mat-card-content>
      </mat-card>

      <!-- 3. Import -->
      <mat-card appearance="outlined" [class.disabled]="!promptReady()">
        <mat-card-header>
          <mat-card-title>3. Coller la réponse de Claude</mat-card-title>
          <mat-card-subtitle>Chaque offre est vérifiée ; les doublons et les offres sans URL ou sans date sont écartés</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <mat-form-field class="full">
            <mat-label>Réponse (JSON)</mat-label>
            <textarea matInput rows="10" class="mono" [disabled]="!promptReady()"
                      [ngModel]="raw()" (ngModelChange)="raw.set($event); preview.set(null)"
                      placeholder='{ "schemaVersion": 1, "offers": [ ... ] }'></textarea>
          </mat-form-field>
          <div class="row">
            <button mat-stroked-button (click)="validate()" [disabled]="!raw().trim() || busy() || !promptReady()">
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
              <button mat-flat-button (click)="importOffers()" [disabled]="busy() || p.newCount === 0">
                <mat-icon>download_done</mat-icon> Importer {{ p.newCount }} offre(s)
              </button>
            }
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .full { width: 100%; }
    .grid2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 0 16px; }
    .grid3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0 16px; margin-top: 8px; }
    app-chips-field { display: block; margin-bottom: 12px; }
    mat-card { margin-bottom: 16px; }
    mat-card.disabled { opacity: .6; }
    .mono { font-family: ui-monospace, Consolas, monospace; font-size: 12px; }
    .prompt { white-space: pre-wrap; background: var(--mat-sys-surface-container); padding: 12px; border-radius: 8px;
              font-size: 12px; max-height: 360px; overflow: auto; }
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
export class SearchPage implements OnInit, HasUnsavedChanges {
  /** Paramètre de route : identifiant ou « nouvelle ». */
  readonly id = input<string>();

  private readonly api = inject(ApiService);
  private readonly offersApi = inject(OffersApiService);
  private readonly notify = inject(NotifyService);
  private readonly clipboard = inject(Clipboard);
  private readonly router = inject(Router);

  protected readonly contracts = OFFER_CONTRACTS;

  readonly projects = signal<ProjectSummary[]>([]);
  readonly search = signal<SearchView | null>(null);
  readonly name = signal('');
  readonly projectId = signal<number | null>(null);
  readonly criteria = signal<SearchCriteria>(emptyCriteria());
  /** Différences avec la recherche enregistrée (le prompt est alors masqué). */
  readonly dirty = signal(false);
  /** Saisies faites par l'utilisateur (alerte si on quitte la page sans enregistrer). */
  readonly edited = signal(false);
  readonly loading = signal(false);
  readonly busy = signal(false);
  readonly prompt = signal('');
  readonly showPrompt = signal(false);
  readonly raw = signal('');
  readonly preview = signal<ImportPreview | null>(null);

  readonly isNew = computed(() => !this.id() || this.id() === 'nouvelle');
  readonly canSave = computed(() => !!this.name().trim() && this.projectId() != null);
  /** Le prompt n'a de sens que pour une recherche enregistrée et sans modification en cours. */
  readonly promptReady = computed(() => this.search() != null && !this.dirty());

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => this.load(id));
    });
  }

  ngOnInit(): void {
    this.api.projects().subscribe({
      next: (list) => {
        const withContent = list.filter((p) => p.hasContent);
        this.projects.set(withContent);
        if (this.isNew() && this.projectId() == null && withContent.length > 0) {
          this.selectProject(withContent[0].id, false);
        }
      },
      error: (err) => this.notify.error(err),
    });
  }

  hasUnsavedChanges(): boolean {
    return this.edited();
  }

  /** Appelé par le formulaire à chaque saisie. */
  touch(): void {
    this.dirty.set(true);
    this.edited.set(true);
  }

  /** @param byUser false quand le premier CV est choisi automatiquement */
  selectProject(projectId: number, byUser = true): void {
    this.projectId.set(projectId);
    this.dirty.set(true);
    if (byUser) {
      this.edited.set(true);
    }
    // Nouvelle recherche : les critères suivent le CV choisi
    if (this.isNew()) {
      this.reloadFromCv();
    }
  }

  reloadFromCv(): void {
    const projectId = this.projectId();
    if (projectId == null) {
      return;
    }
    this.busy.set(true);
    this.offersApi.criteriaFromCv(projectId).subscribe({
      next: (fromCv) => {
        this.busy.set(false);
        const current = this.criteria();
        // Le CV fournit postes, technologies et expérience ; le reste saisi est conservé (sauf création)
        this.criteria.set(this.isNew() && !this.dirtyBeyondCv
          ? fromCv
          : { ...current, jobTitles: fromCv.jobTitles, technologies: fromCv.technologies,
              yearsOfExperience: fromCv.yearsOfExperience });
        if (this.isNew() && !this.name().trim()) {
          const project = this.projects().find((p) => p.id === projectId);
          this.name.set(`Recherche ${project?.name ?? ''} du ${new Date().toLocaleDateString('fr-FR')}`.replace('  ', ' '));
        }
        this.dirty.set(true);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  /** Critères en cours d'édition (liés au formulaire). */
  protected get c(): SearchCriteria {
    return this.criteria();
  }

  /** Vrai dès qu'un critère a été saisi à la main dans une nouvelle recherche (évite de l'écraser). */
  private get dirtyBeyondCv(): boolean {
    const c = this.criteria();
    return !!(c.remote || c.minSalary || c.notes || c.preferredSectors.length || c.excludedSectors.length);
  }

  save(): void {
    const projectId = this.projectId();
    if (!this.canSave() || projectId == null) {
      return;
    }
    const request = { name: this.name().trim(), projectId, criteria: this.criteria() };
    const current = this.search();
    this.busy.set(true);
    const call = current ? this.offersApi.updateSearch(current.id, request) : this.offersApi.createSearch(request);
    call.subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.apply(saved);
        this.notify.ok('Recherche enregistrée');
        if (!current) {
          void this.router.navigate(['/offres/recherches', saved.id], { replaceUrl: true });
        }
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  copyPrompt(): void {
    if (this.clipboard.copy(this.prompt())) {
      this.notify.ok('Prompt copié : collez-le dans Claude (recherche web activée)');
    } else {
      this.showPrompt.set(true);
      this.notify.error('Copie impossible : sélectionnez le texte affiché et copiez-le à la main');
    }
  }

  validate(): void {
    const s = this.search();
    if (!s) {
      return;
    }
    this.busy.set(true);
    this.offersApi.validateImport(s.id, this.raw()).subscribe({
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
    const s = this.search();
    if (!s) {
      return;
    }
    this.busy.set(true);
    this.offersApi.importOffers(s.id, this.raw()).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.notify.ok(`${r.imported} offre(s) importée(s)` +
          (r.duplicates ? `, ${r.duplicates} doublon(s) ignoré(s)` : '') +
          (r.rejected ? `, ${r.rejected} rejetée(s)` : ''));
        this.raw.set('');
        this.preview.set(null);
        void this.router.navigate(['/offres']);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  private load(id: string | undefined): void {
    this.preview.set(null);
    if (!id || id === 'nouvelle') {
      this.search.set(null);
      this.prompt.set('');
      return;
    }
    const numericId = Number(id);
    if (this.search()?.id === numericId) {
      return; // vient d'être créée : déjà à jour
    }
    this.loading.set(true);
    this.offersApi.search(numericId).subscribe({
      next: (s) => {
        this.loading.set(false);
        this.apply(s);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
        void this.router.navigate(['/offres/recherches']);
      },
    });
  }

  /** Recopie la recherche enregistrée dans le formulaire et prépare le prompt. */
  private apply(s: SearchView): void {
    this.search.set(s);
    this.name.set(s.name);
    this.projectId.set(s.projectId);
    this.criteria.set({ ...emptyCriteria(), ...s.criteria });
    this.dirty.set(false);
    this.edited.set(false);
    this.prompt.set('');
    if (s.projectId != null) {
      this.offersApi.prompt(s.id).subscribe({
        next: (p) => this.prompt.set(p),
        error: (err) => this.notify.error(err),
      });
    }
  }
}
