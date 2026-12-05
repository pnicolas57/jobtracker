/** Module Offres : types identiques aux objets Java (fr.jobtracker.offers.OffersDtos). */

export interface SearchCriteria {
  jobTitles: string[];
  technologies: string[];
  yearsOfExperience: number | null;
  location: string | null;
  contractTypes: string[];
  remote: string | null;
  minSalary: number | null;
  preferredSectors: string[];
  excludedSectors: string[];
  maxAgeDays: number | null;
  notes: string | null;
}

export interface SearchView {
  id: number;
  name: string;
  projectId: number | null;
  /** Nom du CV utilisé (null si le projet a été supprimé). */
  projectName: string | null;
  criteria: SearchCriteria;
  offerCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface SearchRequest {
  name: string;
  projectId: number | null;
  criteria: SearchCriteria;
}

export type OfferStatus = 'SPOTTED' | 'APPLIED' | 'FOLLOWED_UP' | 'INTERVIEW' | 'REJECTED' | 'OFFER';
export type Priority = 'A' | 'B' | 'C';

export interface OfferView {
  id: number;
  searchId: number | null;
  /** Mail d'alerte d'origine (offre extraite d'un mail). */
  mailMessageId: number | null;
  source: string;
  title: string;
  company: string | null;
  location: string | null;
  contractType: string | null;
  remote: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  salaryText: string | null;
  technologies: string[];
  experienceRequired: string | null;
  summary: string | null;
  url: string | null;
  site: string | null;
  /** AAAA-MM-JJ */
  publishedOn: string | null;
  matchScore: number | null;
  matchReason: string | null;
  toVerify: boolean;
  verifyNote: string | null;
  status: OfferStatus;
  priority: Priority | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

/** Champ absent = inchangé ; priorité ou notes '' = effacées. */
export interface OfferPatch {
  status?: OfferStatus;
  priority?: Priority | '';
  notes?: string;
}

export type CandidateStatus = 'NEW' | 'DUPLICATE' | 'REJECTED';

export interface Candidate {
  index: number;
  status: CandidateStatus;
  title: string | null;
  company: string | null;
  location: string | null;
  url: string | null;
  publishedOn: string | null;
  matchScore: number | null;
  errors: string[];
  existingOfferId: number | null;
}

export interface ImportPreview {
  readable: boolean;
  errors: string[];
  newCount: number;
  duplicateCount: number;
  rejectedCount: number;
  offers: Candidate[];
}

export interface ImportResult {
  imported: number;
  duplicates: number;
  rejected: number;
  offers: OfferView[];
}

export const OFFER_STATUSES: { value: OfferStatus; label: string; color: string }[] = [
  { value: 'SPOTTED', label: 'Repérée', color: '#e0e0e0' },
  { value: 'APPLIED', label: 'Postulée', color: '#cfe3ff' },
  { value: 'FOLLOWED_UP', label: 'Relancée', color: '#fff0b3' },
  { value: 'INTERVIEW', label: 'Entretien', color: '#e6d9ff' },
  { value: 'REJECTED', label: 'Refus', color: '#ffd6d6' },
  { value: 'OFFER', label: 'Offre', color: '#cdeccf' },
];

export const PRIORITIES: Priority[] = ['A', 'B', 'C'];

export const OFFER_CONTRACTS: { value: string; label: string }[] = [
  { value: 'CDI', label: 'CDI' },
  { value: 'CDD', label: 'CDD' },
  { value: 'FREELANCE', label: 'Freelance' },
  { value: 'INTERIM', label: 'Intérim' },
  { value: 'INTERNSHIP', label: 'Stage' },
  { value: 'APPRENTICESHIP', label: 'Alternance' },
];

export function statusLabel(status: OfferStatus): string {
  return OFFER_STATUSES.find((s) => s.value === status)?.label ?? status;
}

export function contractLabel(contract: string | null): string {
  return contract ? (OFFER_CONTRACTS.find((c) => c.value === contract)?.label ?? contract) : '';
}

/** « 55–61 k€ », « ≥ 55 k€ », sinon le texte de l'annonce. */
export function salaryLabel(o: Pick<OfferView, 'salaryMin' | 'salaryMax' | 'salaryText'>): string {
  const k = (v: number) => `${Math.round(v / 1000)}`;
  if (o.salaryMin != null && o.salaryMax != null) {
    return o.salaryMin === o.salaryMax ? `${k(o.salaryMin)} k€` : `${k(o.salaryMin)}–${k(o.salaryMax)} k€`;
  }
  if (o.salaryMin != null) {
    return `≥ ${k(o.salaryMin)} k€`;
  }
  if (o.salaryMax != null) {
    return `≤ ${k(o.salaryMax)} k€`;
  }
  return o.salaryText ?? '';
}

export function emptyCriteria(): SearchCriteria {
  return {
    jobTitles: [],
    technologies: [],
    yearsOfExperience: null,
    location: 'Île-de-France',
    contractTypes: ['CDI'],
    remote: null,
    minSalary: null,
    preferredSectors: [],
    excludedSectors: [],
    maxAgeDays: 30,
    notes: null,
  };
}

// ------------------------------------------------------------------- boîtes mail et mails d'alerte

export interface MailAccountView {
  id: number;
  name: string;
  host: string;
  port: number;
  ssl: boolean;
  username: string;
  folder: string;
  senderFilter: string[];
  lastFetchAt: string | null;
  lastError: string | null;
}

/** Mot de passe vide à la modification = inchangé. */
export interface MailAccountRequest {
  name: string;
  host: string;
  port: number;
  ssl: boolean;
  username: string;
  password: string;
  folder: string;
  senderFilter: string[];
}

export interface MailTestResult {
  ok: boolean;
  message: string;
  messageCount: number | null;
  folders: string[];
}

export interface FetchResult {
  added: number;
  skipped: number;
  more: boolean;
  pending: number;
}

export type MailStatus = 'PENDING' | 'PROCESSED' | 'IGNORED';

export interface MailView {
  id: number;
  accountId: number;
  sender: string | null;
  subject: string | null;
  receivedAt: string | null;
  status: MailStatus;
  length: number;
}

export interface MailDetail {
  mail: MailView;
  body: string;
}

export interface MailPrompt {
  prompt: string;
  mailIds: number[];
  remaining: number;
}

export const MAIL_STATUSES: { value: MailStatus; label: string }[] = [
  { value: 'PENDING', label: 'À traiter' },
  { value: 'PROCESSED', label: 'Traité' },
  { value: 'IGNORED', label: 'Ignoré' },
];

/** Expéditeurs des alertes d'emploi les plus courants (domaines, sous-domaines compris). */
export const DEFAULT_ALERT_SENDERS = [
  'linkedin.com',
  'indeed.com',
  'apec.fr',
  'francetravail.fr',
  'welcometothejungle.com',
  'hellowork.com',
  'cadremploi.fr',
];

export function emptyMailAccount(): MailAccountRequest {
  return {
    name: 'Gmail',
    host: 'imap.gmail.com',
    port: 993,
    ssl: true,
    username: '',
    password: '',
    folder: 'INBOX',
    senderFilter: [...DEFAULT_ALERT_SENDERS],
  };
}
