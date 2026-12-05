import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ImportPreview,
  ImportResult,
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

  validateImport(searchId: number | null, raw: string): Observable<ImportPreview> {
    return this.http.post<ImportPreview>('/api/offers/import/validate', raw, {
      headers: { 'Content-Type': 'text/plain' },
      params: searchParam(searchId),
    });
  }

  importOffers(searchId: number | null, raw: string): Observable<ImportResult> {
    return this.http.post<ImportResult>('/api/offers/import', raw, {
      headers: { 'Content-Type': 'text/plain' },
      params: searchParam(searchId),
    });
  }

  patchOffer(id: number, patch: OfferPatch): Observable<OfferView> {
    return this.http.patch<OfferView>(`/api/offers/${id}`, patch);
  }

  deleteOffer(id: number): Observable<void> {
    return this.http.delete<void>(`/api/offers/${id}`);
  }
}

function searchParam(searchId: number | null): HttpParams {
  return searchId == null ? new HttpParams() : new HttpParams().set('searchId', searchId);
}
