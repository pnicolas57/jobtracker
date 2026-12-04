import { Component, ElementRef, computed, inject, input, signal, viewChild } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';

/** Largeur et hauteur d'une page A4 à 96 dpi. */
const A4_WIDTH = 794;
const A4_HEIGHT = 1123;

/** Fenêtre du CV : variables posées par le script de mise en page du template. */
type CvWindow = Window & { cvReady?: boolean; cvPages?: number };

/**
 * Aperçu d'un CV : le HTML rendu par le serveur dans une iframe (srcdoc) à l'échelle voulue.
 * Le HTML contient une balise <base> vers /api/templates/<nom>/ pour charger CSS et polices.
 * Le CV peut faire une ou deux pages : la hauteur de l'iframe suit celle du document.
 */
@Component({
  selector: 'app-cv-preview',
  template: `
    <div class="frame" [style.width.px]="width()" [style.height.px]="height()">
      @if (safeHtml(); as html) {
        <iframe #iframe title="Aperçu du CV" [srcdoc]="html" (load)="onLoad()"
                [style.height.px]="contentHeight()"
                [style.transform]="'scale(' + scale() + ')'"></iframe>
      } @else {
        <div class="empty">{{ placeholder() }}</div>
      }
    </div>
    @if (pages() > 1) {
      <p class="pages">Le contenu ne tient pas sur une page : CV sur {{ pages() }} pages.</p>
    }
  `,
  styles: `
    :host { display: block; }
    .frame { position: relative; overflow: hidden; background: #fff; box-shadow: 0 2px 12px rgb(0 0 0 / 18%); }
    iframe { position: absolute; top: 0; left: 0; width: 794px; border: 0; transform-origin: 0 0; }
    .empty { display: grid; place-items: center; height: 100%; color: var(--mat-sys-on-surface-variant);
             padding: 24px; text-align: center; }
    .pages { margin: 6px 0 0; font-size: 12px; color: var(--mat-sys-on-surface-variant); }
  `,
})
export class CvPreview {
  private readonly sanitizer = inject(DomSanitizer);

  /** HTML complet renvoyé par /render/{template}/html. */
  readonly html = input<string | null>(null);
  /** Échelle d'affichage (1 = taille réelle). */
  readonly scale = input(0.6);
  readonly placeholder = input('Aucun aperçu');

  private readonly iframe = viewChild<ElementRef<HTMLIFrameElement>>('iframe');

  /** Hauteur du document affiché (une page par défaut, mesurée après la mise en page). */
  readonly contentHeight = signal(A4_HEIGHT);
  /** Nombre de pages du CV (1 ou 2). */
  readonly pages = signal(1);

  readonly width = computed(() => Math.round(A4_WIDTH * this.scale()));
  readonly height = computed(() => Math.round(this.contentHeight() * this.scale()));

  /** HTML produit par notre serveur (contenu utilisateur déjà échappé) : on l'autorise dans l'iframe. */
  readonly safeHtml = computed(() => {
    const html = this.html();
    return html ? this.sanitizer.bypassSecurityTrustHtml(html) : null;
  });

  /** Après chargement : attend la fin de la mise en page du template, puis ajuste la hauteur. */
  async onLoad(): Promise<void> {
    const win = await this.readyWindow();
    if (!win) {
      return;
    }
    this.pages.set(win.cvPages ?? 1);
    const doc = win.document.documentElement;
    this.contentHeight.set(Math.max(A4_HEIGHT, doc.scrollHeight));
  }

  /**
   * Impression par le navigateur (solution de repli sans Gotenberg).
   * Choisir « Enregistrer au format PDF », marges « Aucune », « Graphiques d'arrière-plan » cochés.
   */
  async print(): Promise<void> {
    const win = await this.readyWindow();
    if (win) {
      win.focus();
      win.print();
    }
  }

  /** Fenêtre de l'iframe une fois window.cvReady posé (5 s maximum). */
  private async readyWindow(): Promise<CvWindow | null> {
    const win = this.iframe()?.nativeElement.contentWindow as CvWindow | null;
    if (!win) {
      return null;
    }
    for (let i = 0; i < 50 && !win.cvReady; i++) {
      await new Promise((resolve) => setTimeout(resolve, 100));
    }
    return win;
  }
}
