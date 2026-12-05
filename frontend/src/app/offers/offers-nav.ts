import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink, RouterLinkActive } from '@angular/router';

/** Navigation interne du module Offres. */
@Component({
  selector: 'app-offers-nav',
  imports: [RouterLink, RouterLinkActive, MatButtonModule, MatIconModule],
  template: `
    <nav class="row">
      <a mat-button routerLink="/offres" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
        <mat-icon>table_view</mat-icon> Offres
      </a>
      <a mat-button routerLink="/offres/recherches" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
        <mat-icon>manage_search</mat-icon> Recherches
      </a>
      <a mat-button routerLink="/offres/mails" routerLinkActive="active">
        <mat-icon>mail_outline</mat-icon> Mails d'alerte
      </a>
      <span class="toolbar-spacer"></span>
      <a mat-stroked-button routerLink="/offres/recherches/nouvelle">
        <mat-icon>add</mat-icon> Nouvelle recherche
      </a>
    </nav>
  `,
  styles: `
    nav { margin-bottom: 8px; }
    .active { background: var(--mat-sys-secondary-container); }
  `,
})
export class OffersNav {}
