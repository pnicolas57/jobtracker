import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { NotifyService } from '../core/notify.service';
import { OffersApiService } from './offers-api.service';
import { OffersNav } from './offers-nav';
import { SearchView } from './offers.models';

/** Liste des recherches enregistrées (/offres/recherches). */
@Component({
  selector: 'app-searches-page',
  imports: [DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatChipsModule, MatProgressBarModule,
    OffersNav],
  template: `
    <div class="page">
      <app-offers-nav />
      <h1>Mes recherches</h1>
      <p class="muted">
        Une recherche = un CV + des critères. Elle produit un prompt à coller dans Claude ; la réponse (JSON)
        est ensuite importée dans le tableau des offres. Relancez-la régulièrement : les offres déjà connues
        sont exclues du prompt.
      </p>
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" />
      }
      <div class="grid">
        @for (s of searches(); track s.id) {
          <mat-card appearance="outlined">
            <mat-card-header>
              <mat-card-title><a [routerLink]="['/offres/recherches', s.id]">{{ s.name }}</a></mat-card-title>
              <mat-card-subtitle>
                CV : {{ s.projectName ?? 'supprimé' }} · modifiée le {{ s.updatedAt | date: 'dd/MM/yyyy HH:mm' }}
              </mat-card-subtitle>
            </mat-card-header>
            <mat-card-content>
              <mat-chip-set>
                <mat-chip>{{ s.offerCount }} offre(s)</mat-chip>
                @if (s.criteria.location) { <mat-chip>{{ s.criteria.location }}</mat-chip> }
                @for (ct of s.criteria.contractTypes; track ct) { <mat-chip>{{ ct }}</mat-chip> }
                <mat-chip>{{ s.criteria.maxAgeDays }} jours</mat-chip>
              </mat-chip-set>
              <p class="muted small">{{ s.criteria.jobTitles.join(' · ') }}</p>
            </mat-card-content>
            <mat-card-actions>
              <a mat-button [routerLink]="['/offres/recherches', s.id]"><mat-icon>play_arrow</mat-icon> Ouvrir</a>
              <button mat-button (click)="remove(s)"><mat-icon>delete</mat-icon> Supprimer</button>
            </mat-card-actions>
          </mat-card>
        } @empty {
          @if (!loading()) {
            <p class="muted">
              Aucune recherche pour l'instant.
              <a routerLink="/offres/recherches/nouvelle">Créer la première</a>.
            </p>
          }
        }
      </div>
    </div>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(340px, 1fr)); gap: 16px; }
    mat-card { margin: 0; }
    mat-card-title a { color: inherit; text-decoration: none; }
    mat-card-title a:hover { text-decoration: underline; }
    .small { font-size: 13px; margin: 8px 0 0; }
  `,
})
export class SearchesPage implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly notify = inject(NotifyService);

  readonly searches = signal<SearchView[]>([]);
  readonly loading = signal(true);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.searches().subscribe({
      next: (list) => {
        this.searches.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
      },
    });
  }

  remove(s: SearchView): void {
    if (!confirm(`Supprimer la recherche « ${s.name} » ? Ses ${s.offerCount} offre(s) restent dans le tableau.`)) {
      return;
    }
    this.api.deleteSearch(s.id).subscribe({
      next: () => {
        this.notify.ok('Recherche supprimée');
        this.load();
      },
      error: (err) => this.notify.error(err),
    });
  }
}
