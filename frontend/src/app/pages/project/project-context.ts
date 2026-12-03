import { Injectable, inject, signal } from '@angular/core';
import { ApiService } from '../../core/api.service';
import { ProjectSummary } from '../../core/models';

/**
 * Projet ouvert, partagé par les onglets (import, éditeur, versions, génération).
 * Fourni par ProjectPage : une instance par projet ouvert.
 */
@Injectable()
export class ProjectContext {
  private readonly api = inject(ApiService);

  readonly project = signal<ProjectSummary | null>(null);

  get id(): number {
    return this.project()!.id;
  }

  /** Recharge le résumé (après import, enregistrement, nouvelle version...). */
  refresh(): void {
    const current = this.project();
    if (current) {
      this.api.project(current.id).subscribe((p) => this.project.set(p));
    }
  }
}
