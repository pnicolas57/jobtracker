import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'jobtracker.template';
const DEFAULT_TEMPLATE = 'grenat';

/**
 * Dernier modèle de CV choisi, partagé entre l'éditeur et l'onglet Générer et mémorisé dans le navigateur
 * (confort personnel : si le stockage local est indisponible, on revient simplement au modèle d'origine).
 */
@Injectable({ providedIn: 'root' })
export class TemplateChoice {
  readonly current = signal(read());

  set(name: string): void {
    this.current.set(name);
    try {
      localStorage.setItem(STORAGE_KEY, name);
    } catch {
      // stockage indisponible (navigation privée, iframe…) : sans conséquence
    }
  }
}

function read(): string {
  try {
    return localStorage.getItem(STORAGE_KEY) || DEFAULT_TEMPLATE;
  } catch {
    return DEFAULT_TEMPLATE;
  }
}
