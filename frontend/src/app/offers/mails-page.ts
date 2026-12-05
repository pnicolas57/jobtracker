import { Clipboard } from '@angular/cdk/clipboard';
import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { ProjectSummary } from '../core/models';
import { NotifyService } from '../core/notify.service';
import { ChipsField } from './chips-field';
import { ImportPanel } from './import-panel';
import { OffersApiService } from './offers-api.service';
import { OffersNav } from './offers-nav';
import {
  DEFAULT_ALERT_SENDERS,
  MAIL_STATUSES,
  MailAccountRequest,
  MailAccountView,
  MailPrompt,
  MailStatus,
  MailTestResult,
  MailView,
  emptyMailAccount,
} from './offers.models';

/**
 * Mails d'alerte (/offres/mails) : boîtes IMAP (ajout, test, relève), mails relevés,
 * extraction des offres par Claude (prompt → JSON collé → import).
 */
@Component({
  selector: 'app-mails-page',
  imports: [FormsModule, DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, MatSlideToggleModule, MatChipsModule, MatTooltipModule, MatProgressBarModule,
    ChipsField, ImportPanel, OffersNav],
  template: `
    <div class="page">
      <app-offers-nav />
      <h1>Mails d'alerte</h1>
      <p class="muted">
        L'appli lit vos boîtes en IMAP, <strong>en lecture seule</strong> (rien n'est supprimé ni marqué comme lu),
        et ne garde que les mails des expéditeurs surveillés. Claude en extrait ensuite les offres.
      </p>

      @if (!encryptionConfigured()) {
        <div class="error-list">
          La clé de chiffrement des mots de passe n'est pas définie : ajoutez la variable d'environnement
          <code>APP_ENCRYPTION_KEY</code> (16 caractères minimum) dans Komodo, puis redéployez.
          Aucune boîte ne peut être enregistrée sans elle.
        </div>
      }

      <!-- 1. Boîtes -->
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>1. Boîtes mail</mat-card-title>
          <mat-card-subtitle>Gmail : adresse complète + mot de passe d'application (validation en deux étapes requise)</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          @for (a of accounts(); track a.id) {
            <div class="account">
              <div class="grow">
                <div class="t">{{ a.name }}</div>
                <div class="muted small">
                  {{ a.username }} · {{ a.host }}:{{ a.port }}{{ a.ssl ? ' (SSL)' : '' }} · dossier « {{ a.folder }} »
                </div>
                <div class="muted small">
                  @if (a.senderFilter.length) {
                    Expéditeurs : {{ a.senderFilter.join(', ') }}
                  } @else {
                    Tous les expéditeurs
                  }
                </div>
                <div class="small">
                  @if (a.lastFetchAt) {
                    <span class="muted">Dernière relève : {{ a.lastFetchAt | date: 'dd/MM/yyyy HH:mm' }}</span>
                  } @else {
                    <span class="muted">Jamais relevée (la première relève lit les 30 derniers jours)</span>
                  }
                  @if (a.lastError) {
                    <div class="error-text">{{ a.lastError }}</div>
                  }
                </div>
                @if (testResults()[a.id]; as t) {
                  <div class="small test" [class.error-text]="!t.ok">
                    {{ t.message }}{{ t.ok && t.messageCount != null ? ' — ' + t.messageCount + ' mail(s) dans le dossier' : '' }}
                  </div>
                  @if (t.folders.length) {
                    <div class="small muted">Dossiers disponibles (libellés Gmail compris) :</div>
                    <mat-chip-set>
                      @for (f of t.folders; track f) {
                        <mat-chip (click)="useFolder(a, f)" [highlighted]="f === a.folder"
                                  matTooltip="Lire ce dossier">{{ f }}</mat-chip>
                      }
                    </mat-chip-set>
                  }
                }
              </div>
              <div class="actions">
                <button mat-flat-button (click)="fetch(a)" [disabled]="busy()">
                  <mat-icon>download</mat-icon> Relever
                </button>
                <button mat-stroked-button (click)="test(a)" [disabled]="busy()">
                  <mat-icon>wifi_tethering</mat-icon> Tester
                </button>
                <button mat-icon-button (click)="edit(a)" matTooltip="Modifier"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button (click)="removeAccount(a)" matTooltip="Supprimer"><mat-icon>delete</mat-icon></button>
              </div>
            </div>
          } @empty {
            <p class="muted">Aucune boîte configurée.</p>
          }

          @if (form()) {
            <div class="form">
              <h3>{{ editingId() ? 'Modifier la boîte' : 'Nouvelle boîte' }}</h3>
              <div class="grid3">
                <mat-form-field>
                  <mat-label>Nom</mat-label>
                  <input matInput [(ngModel)]="fm.name" maxlength="100" required>
                </mat-form-field>
                <mat-form-field>
                  <mat-label>Serveur IMAP</mat-label>
                  <input matInput [(ngModel)]="fm.host" required placeholder="imap.gmail.com">
                </mat-form-field>
                <mat-form-field>
                  <mat-label>Port</mat-label>
                  <input matInput type="number" [(ngModel)]="fm.port" min="1" max="65535">
                </mat-form-field>
                <mat-form-field>
                  <mat-label>Identifiant</mat-label>
                  <input matInput [(ngModel)]="fm.username" required autocomplete="off"
                         placeholder="adresse complète pour Gmail">
                </mat-form-field>
                <mat-form-field>
                  <mat-label>{{ editingId() ? 'Nouveau mot de passe (vide = inchangé)' : 'Mot de passe' }}</mat-label>
                  <input matInput type="password" [(ngModel)]="fm.password" autocomplete="new-password">
                  <mat-hint>Gmail : mot de passe d'application (16 lettres)</mat-hint>
                </mat-form-field>
                <mat-form-field>
                  <mat-label>Dossier à lire</mat-label>
                  <input matInput [(ngModel)]="fm.folder" placeholder="INBOX">
                  <mat-hint>Un libellé Gmail se lit comme un dossier (ex. Emploi/Alertes)</mat-hint>
                </mat-form-field>
              </div>
              <mat-slide-toggle [(ngModel)]="fm.ssl">Connexion SSL (port 993)</mat-slide-toggle>
              <app-chips-field class="senders" label="Expéditeurs surveillés (domaines ou adresses ; vide = tous)"
                               placeholder="Ajouter un domaine…" [(values)]="fm.senderFilter"
                               hint="Un domaine couvre ses sous-domaines (linkedin.com → e.linkedin.com)" />
              <div class="row">
                <button mat-flat-button (click)="saveAccount()" [disabled]="busy() || !encryptionConfigured()">
                  <mat-icon>save</mat-icon> Enregistrer
                </button>
                <button mat-button (click)="form.set(null)">Annuler</button>
                <button mat-button (click)="fm.senderFilter = defaultSenders()">Expéditeurs par défaut</button>
              </div>
            </div>
          } @else {
            <button mat-stroked-button (click)="add()"><mat-icon>add</mat-icon> Ajouter une boîte</button>
          }
        </mat-card-content>
      </mat-card>

      <!-- 2. Mails relevés -->
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title>2. Mails relevés</mat-card-title>
          <mat-card-subtitle>{{ pendingCount() }} à traiter · {{ mails().length }} au total</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <mat-slide-toggle [ngModel]="showAll()" (ngModelChange)="showAll.set($event)">
            Afficher aussi les mails traités et ignorés
          </mat-slide-toggle>
          @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
          <table class="mails">
            <tbody>
              @for (m of visibleMails(); track m.id) {
                <tr [class.done]="m.status !== 'PENDING'">
                  <td class="date">{{ m.receivedAt | date: 'dd/MM HH:mm' }}</td>
                  <td>
                    <div class="t">{{ m.subject ?? '(sans sujet)' }}</div>
                    <div class="muted small">{{ m.sender }} · {{ accountName(m.accountId) }}</div>
                    @if (openedId() === m.id) {
                      <pre class="body">{{ openedBody() }}</pre>
                    }
                  </td>
                  <td class="status">{{ statusLabel(m.status) }}</td>
                  <td class="actions">
                    <button mat-icon-button (click)="toggleBody(m)" [matTooltip]="openedId() === m.id ? 'Masquer' : 'Voir le texte'">
                      <mat-icon>{{ openedId() === m.id ? 'visibility_off' : 'visibility' }}</mat-icon>
                    </button>
                    @if (m.status === 'PENDING') {
                      <button mat-icon-button (click)="setStatus(m, 'IGNORED')" matTooltip="Ignorer ce mail">
                        <mat-icon>block</mat-icon>
                      </button>
                    } @else {
                      <button mat-icon-button (click)="setStatus(m, 'PENDING')" matTooltip="Remettre à traiter">
                        <mat-icon>undo</mat-icon>
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr><td class="muted">Aucun mail {{ showAll() ? '' : 'à traiter' }} : cliquez sur « Relever ».</td></tr>
              }
            </tbody>
          </table>
        </mat-card-content>
      </mat-card>

      <!-- 3. Extraction -->
      <mat-card appearance="outlined" [class.disabled]="pendingCount() === 0 && !prompt()">
        <mat-card-header>
          <mat-card-title>3. Extraire les offres avec Claude</mat-card-title>
          <mat-card-subtitle>Le CV choisi sert au score de pertinence ; 50 mails au plus par prompt</mat-card-subtitle>
        </mat-card-header>
        <mat-card-content>
          <div class="row">
            <mat-form-field subscriptSizing="dynamic">
              <mat-label>CV</mat-label>
              <mat-select [ngModel]="projectId()" (ngModelChange)="projectId.set($event)">
                @for (p of projects(); track p.id) { <mat-option [value]="p.id">{{ p.name }}</mat-option> }
              </mat-select>
            </mat-form-field>
            <button mat-flat-button (click)="preparePrompt()"
                    [disabled]="busy() || projectId() == null || pendingCount() === 0">
              <mat-icon>auto_awesome</mat-icon> Préparer le prompt
            </button>
          </div>
          @if (prompt(); as p) {
            <p>
              Prompt prêt : <strong>{{ p.mailIds.length }}</strong> mail(s)
              @if (p.remaining > 0) { — {{ p.remaining }} restent pour un prochain prompt }.
            </p>
            <div class="row">
              <button mat-flat-button (click)="copyPrompt()"><mat-icon>content_copy</mat-icon> Copier le prompt</button>
              <a mat-button href="https://claude.ai/new" target="_blank" rel="noopener">
                <mat-icon>open_in_new</mat-icon> Ouvrir Claude
              </a>
              <button mat-button (click)="showPrompt.set(!showPrompt())">
                {{ showPrompt() ? 'Masquer' : 'Afficher' }} le prompt
              </button>
            </div>
            @if (showPrompt()) { <pre class="prompt">{{ p.prompt }}</pre> }
            <h3>Coller la réponse de Claude</h3>
            <app-import-panel [mailIds]="p.mailIds" (imported)="onImported()" />
          }
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    mat-card { margin-bottom: 16px; }
    mat-card.disabled { opacity: .6; }
    .account { display: flex; gap: 16px; align-items: flex-start; padding: 12px 0;
               border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .account .actions { display: flex; gap: 4px; align-items: center; flex-wrap: wrap; justify-content: flex-end; }
    .t { font-weight: 500; }
    .small { font-size: 12px; }
    .test { margin-top: 6px; }
    .form { margin-top: 16px; padding: 12px; border-radius: 8px; background: var(--mat-sys-surface-container-low); }
    .form h3 { margin: 0 0 8px; }
    .grid3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 4px 16px; }
    .senders { display: block; margin: 12px 0; }
    .mails { width: 100%; border-collapse: collapse; margin-top: 8px; }
    .mails td { padding: 6px 8px; border-bottom: 1px solid var(--mat-sys-outline-variant); vertical-align: top; }
    .mails .date { width: 90px; white-space: nowrap; font-size: 13px; }
    .mails .status { width: 80px; font-size: 13px; }
    .mails .actions { width: 96px; white-space: nowrap; text-align: right; }
    .mails tr.done { opacity: .6; }
    .body, .prompt { white-space: pre-wrap; background: var(--mat-sys-surface-container); padding: 12px;
                     border-radius: 8px; font-size: 12px; max-height: 360px; overflow: auto; }
    code { font-family: ui-monospace, Consolas, monospace; }
  `,
})
export class MailsPage implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly cvApi = inject(ApiService);
  private readonly notify = inject(NotifyService);
  private readonly clipboard = inject(Clipboard);
  private readonly router = inject(Router);

  readonly encryptionConfigured = signal(true);
  readonly accounts = signal<MailAccountView[]>([]);
  readonly mails = signal<MailView[]>([]);
  readonly projects = signal<ProjectSummary[]>([]);
  readonly projectId = signal<number | null>(null);
  readonly testResults = signal<Record<number, MailTestResult>>({});
  readonly form = signal<MailAccountRequest | null>(null);
  readonly editingId = signal<number | null>(null);
  readonly showAll = signal(false);
  readonly openedId = signal<number | null>(null);
  readonly openedBody = signal('');
  readonly prompt = signal<MailPrompt | null>(null);
  readonly showPrompt = signal(false);
  readonly loading = signal(false);
  readonly busy = signal(false);

  readonly pendingCount = computed(() => this.mails().filter((m) => m.status === 'PENDING').length);
  readonly visibleMails = computed(() =>
    this.showAll() ? this.mails() : this.mails().filter((m) => m.status === 'PENDING'));

  ngOnInit(): void {
    this.api.mailStatus().subscribe({
      next: (s) => this.encryptionConfigured.set(s.encryptionConfigured),
      error: (err) => this.notify.error(err),
    });
    this.loadAccounts();
    this.loadMails();
    this.cvApi.projects().subscribe({
      next: (list) => {
        const withContent = list.filter((p) => p.hasContent);
        this.projects.set(withContent);
        if (withContent.length) {
          this.projectId.set(withContent[0].id);
        }
      },
      error: (err) => this.notify.error(err),
    });
  }

  // ----------------------------------------------------------------- boîtes
  add(): void {
    this.editingId.set(null);
    this.form.set(emptyMailAccount());
  }

  edit(a: MailAccountView): void {
    this.editingId.set(a.id);
    this.form.set({
      name: a.name, host: a.host, port: a.port, ssl: a.ssl, username: a.username, password: '',
      folder: a.folder, senderFilter: [...a.senderFilter],
    });
  }

  /** Formulaire en cours (affiché seulement quand form() n'est pas null). */
  protected get fm(): MailAccountRequest {
    return this.form()!;
  }

  defaultSenders(): string[] {
    return [...DEFAULT_ALERT_SENDERS];
  }

  saveAccount(): void {
    const f = this.form();
    if (!f) {
      return;
    }
    const id = this.editingId();
    this.busy.set(true);
    const call = id == null ? this.api.createMailAccount(f) : this.api.updateMailAccount(id, f);
    call.subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.form.set(null);
        this.editingId.set(null);
        this.notify.ok(`Boîte « ${saved.name} » enregistrée : testez la connexion`);
        this.loadAccounts();
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  /** Choisit un dossier proposé par le test (libellé Gmail par exemple). */
  useFolder(a: MailAccountView, folder: string): void {
    if (folder === a.folder || !confirm(`Lire le dossier « ${folder} » pour la boîte « ${a.name} » ?`)) {
      return;
    }
    this.api.updateMailAccount(a.id, {
      name: a.name, host: a.host, port: a.port, ssl: a.ssl, username: a.username, password: '',
      folder, senderFilter: a.senderFilter,
    }).subscribe({
      next: () => {
        this.notify.ok(`Dossier « ${folder} » choisi`);
        this.loadAccounts();
        this.test({ ...a, folder });
      },
      error: (err) => this.notify.error(err),
    });
  }

  removeAccount(a: MailAccountView): void {
    if (!confirm(`Supprimer la boîte « ${a.name} » et ses mails relevés ? Les offres importées restent.`)) {
      return;
    }
    this.api.deleteMailAccount(a.id).subscribe({
      next: () => {
        this.notify.ok('Boîte supprimée');
        this.loadAccounts();
        this.loadMails();
      },
      error: (err) => this.notify.error(err),
    });
  }

  test(a: MailAccountView): void {
    this.busy.set(true);
    this.api.testMailAccount(a.id).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.testResults.set({ ...this.testResults(), [a.id]: r });
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  fetch(a: MailAccountView): void {
    this.busy.set(true);
    this.api.fetchMails(a.id).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.notify.ok(`${r.added} nouveau(x) mail(s) d'alerte` +
          (r.skipped ? `, ${r.skipped} autre(s) mail(s) ignoré(s)` : '') +
          (r.more ? ' — il en reste : relancez « Relever »' : ''));
        this.loadAccounts();
        this.loadMails();
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
        this.loadAccounts();
      },
    });
  }

  accountName(id: number): string {
    return this.accounts().find((a) => a.id === id)?.name ?? '';
  }

  // ----------------------------------------------------------------- mails
  statusLabel(status: MailStatus): string {
    return MAIL_STATUSES.find((s) => s.value === status)?.label ?? status;
  }

  toggleBody(m: MailView): void {
    if (this.openedId() === m.id) {
      this.openedId.set(null);
      return;
    }
    this.api.mail(m.id).subscribe({
      next: (d) => {
        this.openedBody.set(d.body);
        this.openedId.set(m.id);
      },
      error: (err) => this.notify.error(err),
    });
  }

  setStatus(m: MailView, status: MailStatus): void {
    this.api.setMailStatus(m.id, status).subscribe({
      next: (saved) => this.mails.set(this.mails().map((x) => (x.id === saved.id ? saved : x))),
      error: (err) => this.notify.error(err),
    });
  }

  // ----------------------------------------------------------------- extraction
  preparePrompt(): void {
    const projectId = this.projectId();
    if (projectId == null) {
      return;
    }
    this.busy.set(true);
    this.api.mailPrompt(projectId).subscribe({
      next: (p) => {
        this.busy.set(false);
        this.prompt.set(p);
        this.showPrompt.set(false);
      },
      error: (err) => {
        this.busy.set(false);
        this.notify.error(err);
      },
    });
  }

  copyPrompt(): void {
    const p = this.prompt();
    if (p && this.clipboard.copy(p.prompt)) {
      this.notify.ok('Prompt copié : collez-le dans une nouvelle conversation Claude');
    } else {
      this.showPrompt.set(true);
      this.notify.error('Copie impossible : sélectionnez le texte affiché et copiez-le à la main');
    }
  }

  onImported(): void {
    const remaining = this.prompt()?.remaining ?? 0;
    this.prompt.set(null);
    this.loadMails();
    if (remaining === 0) {
      void this.router.navigate(['/offres']);
    } else {
      this.notify.ok(`Il reste ${remaining} mail(s) à traiter : préparez le prompt suivant`);
    }
  }

  private loadAccounts(): void {
    this.api.mailAccounts().subscribe({
      next: (list) => this.accounts.set(list),
      error: (err) => this.notify.error(err),
    });
  }

  private loadMails(): void {
    this.loading.set(true);
    this.api.mails().subscribe({
      next: (list) => {
        this.loading.set(false);
        this.mails.set(list);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
      },
    });
  }
}
