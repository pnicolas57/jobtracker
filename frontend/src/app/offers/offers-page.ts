import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, effect, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { NotifyService } from '../core/notify.service';
import { OffersApiService } from './offers-api.service';
import { OffersNav } from './offers-nav';
import {
  OFFER_CONTRACTS,
  OFFER_STATUSES,
  OfferPatch,
  OfferStatus,
  OfferView,
  PRIORITIES,
  Priority,
  SearchView,
  contractLabel,
  salaryLabel,
  statusLabel,
} from './offers.models';

/** Tableau des offres (/offres) : filtres, tri, pagination, suivi dans la ligne, détail repliable. */
@Component({
  selector: 'app-offers-page',
  imports: [FormsModule, DatePipe, RouterLink, MatTableModule, MatSortModule, MatPaginatorModule, MatSelectModule,
    MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatCheckboxModule, MatChipsModule,
    MatTooltipModule, MatProgressBarModule, OffersNav],
  template: `
    <div class="page wide">
      <app-offers-nav />
      <h1>Offres d'emploi</h1>

      <div class="filters">
        <mat-form-field subscriptSizing="dynamic" class="text">
          <mat-label>Rechercher</mat-label>
          <mat-icon matPrefix>search</mat-icon>
          <input matInput [ngModel]="text()" (ngModelChange)="text.set($event)"
                 placeholder="Titre, entreprise, lieu, technologie…">
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Statut</mat-label>
          <mat-select multiple [ngModel]="statuses()" (ngModelChange)="statuses.set($event)">
            @for (s of statusOptions; track s.value) {
              <mat-option [value]="s.value">{{ s.label }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic" class="narrow">
          <mat-label>Priorité</mat-label>
          <mat-select [ngModel]="priority()" (ngModelChange)="priority.set($event)">
            <mat-option value="">Toutes</mat-option>
            @for (p of priorities; track p) { <mat-option [value]="p">{{ p }}</mat-option> }
            <mat-option value="NONE">Sans priorité</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic" class="narrow">
          <mat-label>Contrat</mat-label>
          <mat-select [ngModel]="contract()" (ngModelChange)="contract.set($event)">
            <mat-option value="">Tous</mat-option>
            @for (c of contractOptions; track c.value) { <mat-option [value]="c.value">{{ c.label }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Recherche d'origine</mat-label>
          <mat-select [ngModel]="searchId()" (ngModelChange)="searchId.set($event)">
            <mat-option [value]="null">Toutes</mat-option>
            @for (s of searches(); track s.id) { <mat-option [value]="s.id">{{ s.name }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic" class="narrow">
          <mat-label>Score minimum</mat-label>
          <input matInput type="number" min="0" max="100" [ngModel]="minScore()" (ngModelChange)="minScore.set($event)">
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic" class="narrow">
          <mat-label>Publiées depuis</mat-label>
          <mat-select [ngModel]="maxAgeDays()" (ngModelChange)="maxAgeDays.set($event)">
            <mat-option [value]="null">Toujours</mat-option>
            <mat-option [value]="7">7 jours</mat-option>
            <mat-option [value]="14">14 jours</mat-option>
            <mat-option [value]="30">30 jours</mat-option>
            <mat-option [value]="60">60 jours</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-checkbox [ngModel]="hideRejected()" (ngModelChange)="hideRejected.set($event)">Masquer les refus</mat-checkbox>
        @if (hasFilters()) {
          <button mat-button (click)="resetFilters()"><mat-icon>filter_alt_off</mat-icon> Effacer</button>
        }
      </div>

      <p class="muted count">
        {{ filtered().length }} offre(s) affichée(s) sur {{ offers().length }}
      </p>
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" />
      }

      @if (!loading() && offers().length === 0) {
        <p class="muted">
          Aucune offre pour l'instant. <a routerLink="/offres/recherches/nouvelle">Créez une recherche</a>,
          lancez-la dans Claude et importez sa réponse.
        </p>
      } @else {
        <div class="table-wrap mat-elevation-z0">
          <table mat-table [dataSource]="dataSource" matSort matSortActive="score" matSortDirection="desc"
                 multiTemplateDataRows>
            <ng-container matColumnDef="priority">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Prio</th>
              <td mat-cell *matCellDef="let o" (click)="$event.stopPropagation()">
                <mat-select class="cell-select prio" [ngModel]="o.priority ?? ''" placeholder="–"
                            (ngModelChange)="update(o, { priority: $event })" aria-label="Priorité">
                  <mat-option value="">–</mat-option>
                  @for (p of priorities; track p) { <mat-option [value]="p">{{ p }}</mat-option> }
                </mat-select>
              </td>
            </ng-container>

            <ng-container matColumnDef="score">
              <th mat-header-cell *matHeaderCellDef mat-sort-header matTooltip="Pertinence par rapport au CV (Claude)">Score</th>
              <td mat-cell *matCellDef="let o">
                @if (o.matchScore != null) {
                  <span class="score" [class.high]="o.matchScore >= 80" [class.mid]="o.matchScore >= 60 && o.matchScore < 80">
                    {{ o.matchScore }}
                  </span>
                }
              </td>
            </ng-container>

            <ng-container matColumnDef="title">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Poste</th>
              <td mat-cell *matCellDef="let o" class="title-cell">
                <div class="t">
                  {{ o.title }}
                  @if (o.toVerify) {
                    <mat-icon class="warn" [matTooltip]="o.verifyNote ?? 'Information à vérifier'">error_outline</mat-icon>
                  }
                </div>
                <div class="muted small">{{ o.company }}</div>
              </td>
            </ng-container>

            <ng-container matColumnDef="location">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Lieu</th>
              <td mat-cell *matCellDef="let o">{{ o.location }}</td>
            </ng-container>

            <ng-container matColumnDef="contract">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Contrat</th>
              <td mat-cell *matCellDef="let o">{{ contractName(o.contractType) }}</td>
            </ng-container>

            <ng-container matColumnDef="salary">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Salaire</th>
              <td mat-cell *matCellDef="let o" class="nowrap" [matTooltip]="o.salaryText ?? ''">{{ salary(o) }}</td>
            </ng-container>

            <ng-container matColumnDef="published">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Publiée</th>
              <td mat-cell *matCellDef="let o" class="nowrap">{{ o.publishedOn | date: 'dd/MM/yy' }}</td>
            </ng-container>

            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef mat-sort-header>Suivi</th>
              <td mat-cell *matCellDef="let o" (click)="$event.stopPropagation()">
                <mat-select class="cell-select status" [ngModel]="o.status" [style.background]="statusColor(o.status)"
                            (ngModelChange)="update(o, { status: $event })" aria-label="Statut">
                  @for (s of statusOptions; track s.value) { <mat-option [value]="s.value">{{ s.label }}</mat-option> }
                </mat-select>
              </td>
            </ng-container>

            <ng-container matColumnDef="actions">
              <th mat-header-cell *matHeaderCellDef></th>
              <td mat-cell *matCellDef="let o" class="actions" (click)="$event.stopPropagation()">
                @if (o.url) {
                  <a mat-icon-button [href]="o.url" target="_blank" rel="noopener" matTooltip="Ouvrir l'annonce">
                    <mat-icon>open_in_new</mat-icon>
                  </a>
                }
                <button mat-icon-button (click)="toggle(o)" [matTooltip]="expanded() === o.id ? 'Replier' : 'Détail'">
                  <mat-icon>{{ expanded() === o.id ? 'expand_less' : 'expand_more' }}</mat-icon>
                </button>
              </td>
            </ng-container>

            <ng-container matColumnDef="detail">
              <td mat-cell *matCellDef="let o" [attr.colspan]="columns.length">
                @if (expanded() === o.id) {
                  <div class="detail">
                    <div class="col">
                      @if (o.summary) { <p>{{ o.summary }}</p> }
                      @if (o.matchReason) {
                        <p><strong>Pourquoi ce score :</strong> {{ o.matchReason }}</p>
                      }
                      @if (o.toVerify) {
                        <p class="warn-text"><strong>À vérifier :</strong> {{ o.verifyNote ?? 'information incertaine' }}</p>
                      }
                      @if (o.technologies.length) {
                        <mat-chip-set>
                          @for (t of o.technologies; track t) { <mat-chip>{{ t }}</mat-chip> }
                        </mat-chip-set>
                      }
                      <dl>
                        @if (o.experienceRequired) { <dt>Expérience</dt><dd>{{ o.experienceRequired }}</dd> }
                        @if (o.remote) { <dt>Télétravail</dt><dd>{{ o.remote }}</dd> }
                        @if (o.salaryText) { <dt>Salaire</dt><dd>{{ o.salaryText }}</dd> }
                        @if (o.site) { <dt>Trouvée sur</dt><dd>{{ o.site }}</dd> }
                        <dt>Origine</dt><dd>{{ o.source === 'MAIL_ALERT' ? 'Mail d\'alerte' : 'Recherche web par Claude' }}</dd>
                        @if (o.searchId != null) { <dt>Recherche</dt><dd>{{ searchName(o.searchId) }}</dd> }
                        <dt>Importée le</dt><dd>{{ o.createdAt | date: 'dd/MM/yyyy HH:mm' }}</dd>
                      </dl>
                    </div>
                    <div class="col notes">
                      <mat-form-field class="full" subscriptSizing="dynamic">
                        <mat-label>Mes notes</mat-label>
                        <textarea matInput rows="5" [(ngModel)]="notesDraft"
                                  placeholder="Contact, date de candidature, impressions…"></textarea>
                      </mat-form-field>
                      <div class="row">
                        <button mat-stroked-button (click)="saveNotes(o)" [disabled]="notesDraft === (o.notes ?? '')">
                          <mat-icon>save</mat-icon> Enregistrer les notes
                        </button>
                        <span class="toolbar-spacer"></span>
                        <button mat-button (click)="remove(o)"><mat-icon>delete</mat-icon> Supprimer l'offre</button>
                      </div>
                    </div>
                  </div>
                }
              </td>
            </ng-container>

            <tr mat-header-row *matHeaderRowDef="columns; sticky: true"></tr>
            <tr mat-row *matRowDef="let o; columns: columns" class="main-row" [class.open]="expanded() === o.id"
                [class.rejected]="o.status === 'REJECTED'" (click)="toggle(o)"></tr>
            <tr mat-row *matRowDef="let o; columns: ['detail']" class="detail-row"
                [class.collapsed]="expanded() !== o.id"></tr>
          </table>
        </div>
        <mat-paginator [pageSizeOptions]="[25, 50, 100]" [pageSize]="25" showFirstLastButtons
                       aria-label="Pages d'offres" />
      }
    </div>
  `,
  styles: `
    .page.wide { max-width: 1400px; }
    .filters { display: flex; flex-wrap: wrap; gap: 8px 12px; align-items: center; margin-bottom: 4px; }
    .filters mat-form-field { width: 190px; }
    .filters mat-form-field.text { width: 300px; }
    .filters mat-form-field.narrow { width: 140px; }
    .count { margin: 8px 0; font-size: 13px; }
    /* Le tableau défile dans son propre cadre : l'en-tête reste visible sans passer sur la barre de l'appli */
    .table-wrap { overflow: auto; max-height: calc(100vh - 300px); min-height: 240px;
                  border-radius: 8px 8px 0 0; border: 1px solid var(--mat-sys-outline-variant); border-bottom: 0; }
    mat-paginator { border: 1px solid var(--mat-sys-outline-variant); border-top: 0; border-radius: 0 0 8px 8px; }
    .nowrap { white-space: nowrap; }
    table { width: 100%; }
    .main-row { cursor: pointer; }
    .main-row:hover { background: var(--mat-sys-surface-container); }
    .main-row.open { background: var(--mat-sys-surface-container-high); }
    .main-row.rejected { opacity: .55; }
    .main-row td { border-bottom-width: 0; }
    .detail-row { height: 0; }
    .detail-row.collapsed td { padding: 0; border-bottom-width: 0; }
    .detail-row td { border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .title-cell { min-width: 260px; }
    .t { font-weight: 500; display: flex; align-items: center; gap: 4px; }
    .small { font-size: 12px; }
    .warn { font-size: 18px; width: 18px; height: 18px; color: #b26a00; }
    .warn-text { color: #8a5300; }
    .score { display: inline-block; min-width: 28px; text-align: center; padding: 2px 6px; border-radius: 10px;
             background: #eee; font-weight: 500; }
    .score.high { background: #cdeccf; }
    .score.mid { background: #fff0b3; }
    .cell-select { font-size: 13px; padding: 2px 6px; border-radius: 6px; }
    .cell-select.prio { width: 48px; }
    .cell-select.status { width: 110px; }
    .actions { white-space: nowrap; text-align: right; }
    .detail { display: grid; grid-template-columns: 3fr 2fr; gap: 24px; padding: 12px 8px 16px; }
    .detail p { margin: 0 0 8px; }
    .detail dl { display: grid; grid-template-columns: max-content 1fr; gap: 2px 12px; margin: 8px 0 0; font-size: 13px; }
    .detail dt { color: var(--mat-sys-on-surface-variant); }
    .detail dd { margin: 0; }
    .full { width: 100%; }
    @media (max-width: 800px) { .detail { grid-template-columns: 1fr; } }
  `,
})
export class OffersPage implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly notify = inject(NotifyService);

  protected readonly columns = ['priority', 'score', 'title', 'location', 'contract', 'salary', 'published', 'status', 'actions'];
  protected readonly statusOptions = OFFER_STATUSES;
  protected readonly contractOptions = OFFER_CONTRACTS;
  protected readonly priorities = PRIORITIES;

  readonly offers = signal<OfferView[]>([]);
  readonly searches = signal<SearchView[]>([]);
  readonly loading = signal(true);
  readonly expanded = signal<number | null>(null);
  notesDraft = '';

  // Filtres
  readonly text = signal('');
  readonly statuses = signal<OfferStatus[]>([]);
  readonly priority = signal<'' | Priority | 'NONE'>('');
  readonly contract = signal('');
  readonly searchId = signal<number | null>(null);
  readonly minScore = signal<number | null>(null);
  readonly maxAgeDays = signal<number | null>(null);
  readonly hideRejected = signal(false);

  readonly filtered = computed(() => {
    const words = normalize(this.text()).split(' ').filter((w) => w);
    const statuses = this.statuses();
    const priority = this.priority();
    const contract = this.contract();
    const searchId = this.searchId();
    const minScore = this.minScore();
    const maxAge = this.maxAgeDays();
    const since = maxAge == null ? null : isoDaysAgo(maxAge);
    const hideRejected = this.hideRejected();
    return this.offers().filter((o) => {
      if (statuses.length && !statuses.includes(o.status)) return false;
      if (hideRejected && o.status === 'REJECTED') return false;
      if (priority === 'NONE' ? o.priority != null : priority && o.priority !== priority) return false;
      if (contract && o.contractType !== contract) return false;
      if (searchId != null && o.searchId !== searchId) return false;
      if (minScore != null && (o.matchScore ?? -1) < minScore) return false;
      if (since && (!o.publishedOn || o.publishedOn < since)) return false;
      if (words.length) {
        const haystack = normalize([o.title, o.company, o.location, o.site, o.summary, ...o.technologies].join(' '));
        if (!words.every((w) => haystack.includes(w))) return false;
      }
      return true;
    });
  });

  readonly hasFilters = computed(() =>
    !!this.text() || this.statuses().length > 0 || !!this.priority() || !!this.contract() ||
    this.searchId() != null || this.minScore() != null || this.maxAgeDays() != null || this.hideRejected());

  protected readonly dataSource = new MatTableDataSource<OfferView>([]);
  private readonly sort = viewChild(MatSort);
  private readonly paginator = viewChild(MatPaginator);

  constructor() {
    this.dataSource.sortingDataAccessor = (o, column) => {
      switch (column) {
        case 'priority': return o.priority ?? 'Z';
        case 'score': return o.matchScore ?? -1;
        case 'title': return normalize(o.title);
        case 'location': return normalize(o.location ?? '');
        case 'contract': return o.contractType ?? '';
        case 'salary': return o.salaryMin ?? o.salaryMax ?? -1;
        case 'published': return o.publishedOn ?? '';
        case 'status': return OFFER_STATUSES.findIndex((s) => s.value === o.status);
        default: return '';
      }
    };
    effect(() => {
      this.dataSource.data = this.filtered();
    });
    effect(() => {
      const sort = this.sort();
      const paginator = this.paginator();
      if (sort) this.dataSource.sort = sort;
      if (paginator) this.dataSource.paginator = paginator;
    });
  }

  ngOnInit(): void {
    this.api.offers().subscribe({
      next: (list) => {
        this.offers.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
      },
    });
    this.api.searches().subscribe({
      next: (list) => this.searches.set(list),
      error: (err) => this.notify.error(err),
    });
  }

  toggle(o: OfferView): void {
    if (this.expanded() === o.id) {
      this.expanded.set(null);
    } else {
      this.notesDraft = o.notes ?? '';
      this.expanded.set(o.id);
    }
  }

  update(o: OfferView, patch: OfferPatch): void {
    this.api.patchOffer(o.id, patch).subscribe({
      next: (saved) => {
        this.replace(saved);
        if (patch.status) {
          this.notify.ok(`« ${saved.title} » : ${statusLabel(saved.status)}`);
        }
      },
      error: (err) => {
        this.notify.error(err);
        this.offers.set([...this.offers()]); // ré-affiche la valeur enregistrée
      },
    });
  }

  saveNotes(o: OfferView): void {
    this.api.patchOffer(o.id, { notes: this.notesDraft }).subscribe({
      next: (saved) => {
        this.replace(saved);
        this.notify.ok('Notes enregistrées');
      },
      error: (err) => this.notify.error(err),
    });
  }

  remove(o: OfferView): void {
    if (!confirm(`Supprimer l'offre « ${o.title} » ? Elle pourra être réimportée par une prochaine recherche.`)) {
      return;
    }
    this.api.deleteOffer(o.id).subscribe({
      next: () => {
        this.offers.set(this.offers().filter((x) => x.id !== o.id));
        this.expanded.set(null);
        this.notify.ok('Offre supprimée');
      },
      error: (err) => this.notify.error(err),
    });
  }

  resetFilters(): void {
    this.text.set('');
    this.statuses.set([]);
    this.priority.set('');
    this.contract.set('');
    this.searchId.set(null);
    this.minScore.set(null);
    this.maxAgeDays.set(null);
    this.hideRejected.set(false);
  }

  contractName(contract: string | null): string {
    return contractLabel(contract);
  }

  salary(o: OfferView): string {
    return salaryLabel(o);
  }

  statusColor(status: OfferStatus): string {
    return OFFER_STATUSES.find((s) => s.value === status)?.color ?? 'transparent';
  }

  searchName(searchId: number | null): string {
    if (searchId == null) {
      return '—';
    }
    return this.searches().find((s) => s.id === searchId)?.name ?? '(supprimée)';
  }

  private replace(saved: OfferView): void {
    this.offers.set(this.offers().map((x) => (x.id === saved.id ? saved : x)));
  }
}

/** Minuscules sans accents, pour la recherche plein texte. */
function normalize(value: string): string {
  return value.normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/\s+/g, ' ').trim();
}

/** Date ISO (AAAA-MM-JJ) d'il y a N jours, comparable aux dates de publication. */
function isoDaysAgo(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() - days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
