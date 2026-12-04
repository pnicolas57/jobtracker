import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import {
  CvDocument,
  ImportResult,
  ProjectSummary,
  TemplateGroup,
  TemplateInfo,
  ValidationResult,
  VersionSummary,
} from './models';

/** Accès à l'API REST du back-end Spring Boot (même origine ; en dev via proxy.conf.json). */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  // ----------------------------------------------------------------- authentification
  me(): Observable<{ username: string }> {
    return this.http.get<{ username: string }>('/api/auth/me');
  }

  login(username: string, password: string): Observable<void> {
    const body = new HttpParams().set('username', username).set('password', password);
    return this.http.post<void>('/api/auth/login', body);
  }

  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null);
  }

  // ----------------------------------------------------------------- projets
  projects(): Observable<ProjectSummary[]> {
    return this.http.get<ProjectSummary[]>('/api/projects');
  }

  project(id: number): Observable<ProjectSummary> {
    return this.http.get<ProjectSummary>(`/api/projects/${id}`);
  }

  createProject(name: string): Observable<ProjectSummary> {
    return this.http.post<ProjectSummary>('/api/projects', { name });
  }

  renameProject(id: number, name: string): Observable<ProjectSummary> {
    return this.http.patch<ProjectSummary>(`/api/projects/${id}`, { name });
  }

  deleteProject(id: number): Observable<void> {
    return this.http.delete<void>(`/api/projects/${id}`);
  }

  uploadSourcePdf(id: number, file: File): Observable<void> {
    const form = new FormData();
    form.append('file', file);
    return this.http.put<void>(`/api/projects/${id}/source-pdf`, form);
  }

  sourcePdfUrl(id: number): string {
    return `/api/projects/${id}/source-pdf`;
  }

  // ----------------------------------------------------------------- contenu
  /** Contenu courant, ou null si le projet est vide (204). */
  cv(id: number): Observable<CvDocument | null> {
    return this.http
      .get<CvDocument>(`/api/projects/${id}/cv`, { observe: 'response' })
      .pipe(map((r) => (r.status === 204 ? null : r.body)));
  }

  saveCv(id: number, doc: CvDocument): Observable<CvDocument> {
    return this.http.put<CvDocument>(`/api/projects/${id}/cv`, doc);
  }

  exportUrl(id: number): string {
    return `/api/projects/${id}/cv/export`;
  }

  photoUrl(id: number, cacheBuster = Date.now()): string {
    return `/api/projects/${id}/photo?t=${cacheBuster}`;
  }

  uploadPhoto(id: number, file: File): Observable<void> {
    const form = new FormData();
    form.append('file', file);
    return this.http.put<void>(`/api/projects/${id}/photo`, form);
  }

  deletePhoto(id: number): Observable<void> {
    return this.http.delete<void>(`/api/projects/${id}/photo`);
  }

  // ----------------------------------------------------------------- import (IA manuelle)
  importPrompt(): Observable<string> {
    return this.http.get('/api/import/prompt', { responseType: 'text' });
  }

  validateImport(raw: string): Observable<ValidationResult> {
    return this.http.post<ValidationResult>('/api/import/validate', raw, {
      headers: { 'Content-Type': 'text/plain' },
    });
  }

  importInto(id: number, raw: string): Observable<ImportResult> {
    return this.http.post<ImportResult>(`/api/projects/${id}/import`, raw, {
      headers: { 'Content-Type': 'text/plain' },
    });
  }

  // ----------------------------------------------------------------- versions
  versions(id: number): Observable<VersionSummary[]> {
    return this.http.get<VersionSummary[]>(`/api/projects/${id}/versions`);
  }

  createVersion(id: number, label: string | null): Observable<VersionSummary> {
    return this.http.post<VersionSummary>(`/api/projects/${id}/versions`, { label });
  }

  version(id: number, versionId: number): Observable<CvDocument> {
    return this.http.get<CvDocument>(`/api/projects/${id}/versions/${versionId}`);
  }

  renameVersion(id: number, versionId: number, label: string): Observable<VersionSummary> {
    return this.http.patch<VersionSummary>(`/api/projects/${id}/versions/${versionId}`, { label });
  }

  restoreVersion(id: number, versionId: number): Observable<CvDocument> {
    return this.http.post<CvDocument>(`/api/projects/${id}/versions/${versionId}/restore`, null);
  }

  deleteVersion(id: number, versionId: number): Observable<void> {
    return this.http.delete<void>(`/api/projects/${id}/versions/${versionId}`);
  }

  // ----------------------------------------------------------------- rendu
  templates(): Observable<TemplateInfo[]> {
    return this.http.get<TemplateInfo[]>('/api/templates');
  }

  /** Modèles rangés par groupe, dans l'ordre d'affichage. */
  templateGroups(): Observable<TemplateGroup[]> {
    return this.http.get<TemplateGroup[]>('/api/templates/groups');
  }

  pdfStatus(): Observable<{ available: boolean }> {
    return this.http.get<{ available: boolean }>('/api/pdf/status');
  }

  /** HTML d'aperçu ; draft = contenu non enregistré (null = contenu enregistré). */
  renderHtml(id: number, template: string, draft: CvDocument | null): Observable<string> {
    return this.http.post(`/api/projects/${id}/render/${template}/html`, draft, {
      responseType: 'text',
      headers: { 'Content-Type': 'application/json' },
    });
  }

  renderPdf(id: number, template: string, draft: CvDocument | null): Observable<{ blob: Blob; filename: string }> {
    return this.http
      .post(`/api/projects/${id}/render/${template}/pdf`, draft, {
        observe: 'response',
        responseType: 'blob',
        headers: { 'Content-Type': 'application/json' },
      })
      .pipe(map((r: HttpResponse<Blob>) => ({ blob: r.body!, filename: filenameOf(r, `CV_${template}.pdf`) })));
  }
}

function filenameOf(response: HttpResponse<unknown>, fallback: string): string {
  const header = response.headers.get('Content-Disposition') ?? '';
  const utf8 = /filename\*=UTF-8''([^;]+)/i.exec(header);
  if (utf8) {
    return decodeURIComponent(utf8[1]);
  }
  const plain = /filename="?([^";]+)"?/i.exec(header);
  return plain ? plain[1] : fallback;
}

/** Déclenche le téléchargement d'un Blob dans le navigateur. */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
