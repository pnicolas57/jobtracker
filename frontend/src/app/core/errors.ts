import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from './models';

/** Message lisible à partir d'une erreur HTTP (ProblemDetail du back-end si présent). */
export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'Serveur injoignable : l\'application est-elle démarrée ?';
    }
    const problem = asProblem(err.error);
    if (problem?.detail) {
      return problem.detail;
    }
    return `Erreur ${err.status} ${err.statusText ?? ''}`.trim();
  }
  return err instanceof Error ? err.message : String(err);
}

/** Liste d'erreurs de validation d'un CV (réponse 422), sinon vide. */
export function validationErrors(err: unknown): string[] {
  if (err instanceof HttpErrorResponse && err.status === 422) {
    return asProblem(err.error)?.errors ?? [];
  }
  return [];
}

/** Erreur reçue en Blob (réponse attendue : PDF) → message. */
export async function blobErrorMessage(err: unknown): Promise<string> {
  if (err instanceof HttpErrorResponse && err.error instanceof Blob) {
    try {
      const problem = JSON.parse(await err.error.text()) as Problem;
      if (problem.detail) {
        return problem.detail;
      }
    } catch {
      // pas du JSON
    }
  }
  return errorMessage(err);
}

function asProblem(body: unknown): Problem | null {
  if (body && typeof body === 'object') {
    return body as Problem;
  }
  if (typeof body === 'string') {
    try {
      return JSON.parse(body) as Problem;
    } catch {
      return null;
    }
  }
  return null;
}
