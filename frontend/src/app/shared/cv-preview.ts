import { Component, ElementRef, computed, inject, input, viewChild } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';

/** Largeur et hauteur d'une page A4 à 96 dpi. */
const A4_WIDTH = 794;
const A4_HEIGHT = 1123;

/**
 * Aperçu d'un CV : le HTML rendu par le serveur dans une iframe (srcdoc) à l'échelle voulue.
 * Le HTML contient une balise <base> vers /api/templates/<nom>/ pour charger CSS et polices.
 */
@Component({
  selector: 'app-cv-preview',
  template: `
    <div class="frame" [style.width.px]="width()" [style.height.px]="height()">
      @if (safeHtml(); as html) {
        <iframe #iframe title="Aperçu du CV" [srcdoc]="html"
                [style.transform]="'scale(' + scale() + ')'"></iframe>
      } @else {
        <div class="empty">{{ placeholder() }}</div>
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .frame { position: relative; overflow: hidden; background: #fff; box-shadow: 0 2px 12px rgb(0 0 0 / 18%); }
    iframe { position: absolute; top: 0; left: 0; width: 794px; height: 1123px;
             border: 0; transform-origin: 0 0; }
    .empty { display: grid; place-items: center; height: 100%; color: var(--mat-sys-on-surface-variant);
             padding: 24px; text-align: center; }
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

  readonly width = computed(() => Math.round(A4_WIDTH * this.scale()));
  readonly height = computed(() => Math.round(A4_HEIGHT * this.scale()));

  /** HTML produit par notre serveur (contenu utilisateur déjà échappé) : on l'autorise dans l'iframe. */
  readonly safeHtml = computed(() => {
    const html = this.html();
    return html ? this.sanitizer.bypassSecurityTrustHtml(html) : null;
  });

  /**
   * Impression par le navigateur (solution de repli sans Gotenberg) : attend que le script
   * d'ajustement du template ait fini (window.cvReady), puis ouvre la boîte d'impression.
   * Choisir « Enregistrer au format PDF », marges « Aucune », « Graphiques d'arrière-plan » cochés.
   */
  async print(): Promise<void> {
    const win = this.iframe()?.nativeElement.contentWindow as (Window & { cvReady?: boolean }) | null;
    if (!win) {
      return;
    }
    for (let i = 0; i < 50 && !win.cvReady; i++) {
      await new Promise((resolve) => setTimeout(resolve, 100));
    }
    win.focus();
    win.print();
  }
}
