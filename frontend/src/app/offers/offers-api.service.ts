import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  FetchResult,
  ImportPreview,
  ImportResult,
  MailAccountRequest,
  MailAccountView,
  MailDetail,
  MailPrompt,
  MailStatus,
  MailTestResult,
  MailView,
  OfferPatch,
  OfferView,
  SearchCriteria,
  SearchRequest,
  SearchView,
} from './offers.models';

/** API du module Offres (/api/searches, /api/offers). Séparée de l'API du CV. */
@Injectable({ providedIn: 'root' })
export class OffersApiService {
  private readonly http = inject(HttpClient);

  // ----------------------------------------------------------------- recherches
  criteriaFromCv(projectId: number): Observable<SearchCriteria> {
    return this.http.get<SearchCriteria>('/api/searches/criteria-from-cv', {
      params: new HttpParams().set('projectId', projectId),
    });
  }

  searches(): Observable<SearchView[]> {
    return this.http.get<SearchView[]>('/api/searches');
  }

  search(id: number): Observable<SearchView> {
    return this.http.get<SearchView>(`/api/searches/${id}`);
  }

  createSearch(request: SearchRequest): Observable<SearchView> {
    return this.http.post<SearchView>('/api/searches', request);
  }

  updateSearch(id: number, request: SearchRequest): Observable<SearchView> {
    return this.http.put<SearchView>(`/api/searches/${id}`, request);
  }

  deleteSearch(id: number): Observable<void> {
    return this.http.delete<void>(`/api/searches/${id}`);
  }

  prompt(id: number): Observable<string> {
    return this.http.get(`/api/searches/${id}/prompt`, { responseType: 'text' });
  }

  // ----------------------------------------------------------------- offres
  offers(): Observable<OfferView[]> {
    return this.http.get<OfferView[]>('/api/offers');
  }

  /** mailIds : mails du prompt d'extraction (offres issues des mails d'alerte). */
  validateImport(searchId: number | null, raw: string, mailIds: number[] = []): Observable<ImportPreview> {
    return this.http.post<ImportPreview>('/api/offers/import/validate', raw, {
      headers: { 'Content-Type': 'text/plain' },
      params: originParams(searchId, mailIds),
    });
  }

  importOffers(searchId: number | null, raw: string, mailIds: number[] = []): Observable<ImportResult> {
    return this.http.post<ImportResult>('/api/offers/import', raw, {
      headers: { 'Content-Type': 'text/plain' },
      params: originParams(searchId, mailIds),
    });
  }

  patchOffer(id: number, patch: OfferPatch): Observable<OfferView> {
    return this.http.patch<OfferView>(`/api/offers/${id}`, patch);
  }

  deleteOffer(id: number): Observable<void> {
    return this.http.delete<void>(`/api/offers/${id}`);
  }

  // ----------------------------------------------------------------- boîtes mail et mails d'alerte
  mailStatus(): Observable<{ encryptionConfigured: boolean }> {
    return this.http.get<{ encryptionConfigured: boolean }>('/api/mail-accounts/status');
  }

  mailAccounts(): Observable<MailAccountView[]> {
    return this.http.get<MailAccountView[]>('/api/mail-accounts');
  }

  createMailAccount(request: MailAccountRequest): Observable<MailAccountView> {
    return this.http.post<MailAccountView>('/api/mail-accounts', request);
  }

  updateMailAccount(id: number, request: MailAccountRequest): Observable<MailAccountView> {
    return this.http.put<MailAccountView>(`/api/mail-accounts/${id}`, request);
  }

  deleteMailAccount(id: number): Observable<void> {
    return this.http.delete<void>(`/api/mail-accounts/${id}`);
  }

  testMailAccount(id: number): Observable<MailTestResult> {
    return this.http.post<MailTestResult>(`/api/mail-accounts/${id}/test`, null);
  }

  fetchMails(id: number): Observable<FetchResult> {
    return this.http.post<FetchResult>(`/api/mail-accounts/${id}/fetch`, null);
  }

  mails(): Observable<MailView[]> {
    return this.http.get<MailView[]>('/api/mails');
  }

  mail(id: number): Observable<MailDetail> {
    return this.http.get<MailDetail>(`/api/mails/${id}`);
  }

  setMailStatus(id: number, status: MailStatus): Observable<MailView> {
    return this.http.patch<MailView>(`/api/mails/${id}`, { status });
  }

  mailPrompt(projectId: number): Observable<MailPrompt> {
    return this.http.get<MailPrompt>('/api/mails/prompt', { params: new HttpParams().set('projectId', projectId) });
  }
}

function originParams(searchId: number | null, mailIds: number[]): HttpParams {
  let params = new HttpParams();
  if (searchId != null) {
    params = params.set('searchId', searchId);
  }
  if (mailIds.length) {
    params = params.set('mailIds', mailIds.join(','));
  }
  return params;
}
