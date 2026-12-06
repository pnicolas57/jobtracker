import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { ANDROID_APK_URL, ANDROID_QR_IMAGE, SITE_URL } from '../../core/links';

interface GuideSection {
  id: string;
  title: string;
  icon: string;
}

interface TemplateCard {
  name: string;
  colors: string[];
  text: string;
}

interface TemplateFamily {
  label: string;
  text: string;
  templates: TemplateCard[];
}

interface Faq {
  q: string;
  a: string;
}

/**
 * Guide d'utilisation : page accessible sans connexion (/guide), sommaire qui suit la lecture,
 * ancres pour l'aide contextuelle des onglets (/guide#editeur…), impression en PDF par le navigateur.
 */
@Component({
  selector: 'app-guide',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatTooltipModule],
  templateUrl: './guide.html',
  styleUrl: './guide.scss',
})
export class GuidePage implements OnInit, AfterViewInit, OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly androidApk = ANDROID_APK_URL;
  protected readonly androidQr = ANDROID_QR_IMAGE;
  /** Adresse à ouvrir dans Safari pour installer l'application sur l'iPhone. */
  protected readonly siteUrl = SITE_URL;
  private readonly host = inject(ElementRef<HTMLElement>);

  readonly sections: GuideSection[] = [
    { id: 'demarrer', title: 'Premiers pas', icon: 'rocket_launch' },
    { id: 'projets', title: 'Les projets', icon: 'folder_open' },
    { id: 'import', title: 'Importer un CV', icon: 'upload_file' },
    { id: 'editeur', title: 'Modifier le contenu', icon: 'edit_note' },
    { id: 'versions', title: 'Les versions', icon: 'history' },
    { id: 'generer', title: 'Générer le CV', icon: 'picture_as_pdf' },
    { id: 'templates', title: 'Les modèles', icon: 'palette' },
    { id: 'android', title: 'Sur votre téléphone', icon: 'smartphone' },
    { id: 'faq', title: 'Questions fréquentes', icon: 'help' },
  ];

  /** Reflète groupes.txt et l'en-tête « Groupe : » des templates (côté serveur). */
  readonly templateFamilies: TemplateFamily[] = [
    {
      label: 'Grenat, le modèle d\'origine',
      text: 'Le CV d\'origine et ses variantes les plus proches.',
      templates: [
        { name: 'grenat', colors: ['#6E0F12', '#8B1538'], text: 'Le modèle d\'origine : en-tête et barre latérale grenat.' },
        { name: 'grenat-clair', colors: ['#f3e3e6', '#8B1538'], text: 'Version claire : en-tête blanc, barre latérale rosée.' },
        { name: 'grenat-serif', colors: ['#6E0F12', '#f3e6e8'], text: 'Titres à empattements, plus classique.' },
        { name: 'lorraine', colors: ['#6E0F12', '#E3A82B'], text: 'Grenat et or mirabelle.' },
      ],
    },
    {
      label: 'Autres couleurs',
      text: 'La même mise en page, dans d\'autres teintes.',
      templates: [
        { name: 'marine', colors: ['#0B2545', '#1D4E89'], text: 'Bleu marine, barre latérale à droite.' },
        { name: 'ardoise', colors: ['#2F3E46', '#52616B'], text: 'Gris ardoise, photo carrée.' },
        { name: 'sapin', colors: ['#1B4332', '#2D6A4F'], text: 'Vert sapin, cartes sans fond.' },
        { name: 'petrole', colors: ['#0F4C5C', '#1F7A8C'], text: 'Bleu pétrole, dates en pastilles.' },
        { name: 'prune', colors: ['#4A1942', '#7B2D6B'], text: 'Prune, titres en Poppins.' },
        { name: 'anthracite-cuivre', colors: ['#2b2b2b', '#C9733A'], text: 'Anthracite et accents cuivrés.' },
      ],
    },
    {
      label: 'Sobres et épurés',
      text: 'Beaucoup de blanc et une lecture rapide : tous secteurs, banque et finance.',
      templates: [
        { name: 'epure', colors: ['#ececec', '#6E0F12'], text: 'Style suisse, sobre et aéré.' },
        { name: 'prestige', colors: ['#2b2b2b', '#b08d57'], text: 'Ivoire, anthracite et filets or. Idéal banque et finance.' },
        { name: 'colonne', colors: ['#6E0F12', '#f3e6e8'], text: 'Une seule colonne, compétences en bandeau. Très lisible.' },
        { name: 'colonne-ardoise', colors: ['#2F3E46', '#C9733A'], text: 'Une seule colonne, gris ardoise et cuivre, bandeau sombre.' },
        { name: 'prestige-grenat', colors: ['#6E0F12', '#b08d57'], text: 'Le modèle prestige en grenat et or.' },
        { name: 'prestige-marine', colors: ['#14213d', '#d8b77f'], text: 'Bleu marine et or, barre latérale marine. Banque et finance.' },
      ],
    },
    {
      label: 'Tech et ingénierie',
      text: 'Pour les profils techniques : code, architecture, parcours en frise.',
      templates: [
        { name: 'terminal', colors: ['#221a1e', '#8B1538'], text: 'Police de code, barre latérale façon IDE.' },
        { name: 'blueprint', colors: ['#1d3557', '#e8eef5'], text: 'Plan d\'architecte : papier quadrillé, cartouches.' },
        { name: 'frise', colors: ['#6E0F12', '#f7eef0'], text: 'Expériences sur une ligne de temps.' },
        { name: 'cyanotype', colors: ['#123a68', '#f2a3b5'], text: 'Vrai tirage de plan : traits blancs sur papier bleu.' },
        { name: 'calque', colors: ['#fbf9f6', '#8B1538'], text: 'Papier calque millimétré, encre grenat.' },
        { name: 'colonne-frise', colors: ['#8B1538', '#f8f1f2'], text: 'Une seule colonne, parcours en ligne de temps.' },
      ],
    },
    {
      label: 'Créatifs',
      text: 'Plus audacieux, pour se démarquer.',
      templates: [
        { name: 'affiche', colors: ['#151113', '#A4162F'], text: 'Typographie XXL, compétences en étiquettes.' },
        { name: 'editorial', colors: ['#efe7dd', '#6E0F12'], text: 'Esprit magazine, photo encadrée.' },
        { name: 'nuit', colors: ['#17131a', '#E9B8A6'], text: 'Mode sombre, idéal à l\'écran.' },
        { name: 'studio', colors: ['#8B1538', '#e2725b'], text: 'Esprit start-up : cartes arrondies, dégradés doux.' },
        { name: 'gazette', colors: ['#f5f1e8', '#111111'], text: 'Une de journal : filets épais, rubriques en capitales.' },
        { name: 'revue', colors: ['#6E0F12', '#e9b8a6'], text: 'Couverture de magazine : bandeau grenat pleine largeur.' },
      ],
    },
  ];

  readonly templateCount = this.templateFamilies.reduce((n, f) => n + f.templates.length, 0);

  readonly faqs: Faq[] = [
    {
      q: 'Mon CV fait deux pages, comment le ramener à une seule ?',
      a: 'L\'application réduit d\'abord la taille du texte (jusqu\'à 80 %). Si ça ne suffit pas, elle passe sur deux pages. '
        + 'Pour revenir à une page, décochez « Visible » sur les puces ou expériences les moins utiles : elles restent dans le projet '
        + 'mais disparaissent du CV.',
    },
    {
      q: 'Une partie de mon CV n\'apparaît pas.',
      a: 'Au-delà de deux pages pleines, la fin du contenu est coupée. Masquez des éléments (case « Visible ») ou raccourcissez les textes. '
        + 'Vérifiez aussi que l\'élément concerné n\'est pas déjà masqué dans l\'éditeur.',
    },
    {
      q: 'Le bouton « PDF (serveur) » est grisé.',
      a: 'Le service de génération PDF ne répond pas. Utilisez « Imprimer (navigateur) » : destination « Enregistrer au format PDF », '
        + 'marges « Aucune », option « Graphiques d\'arrière-plan » cochée. Le résultat est identique.',
    },
    {
      q: 'L\'aperçu ne change pas après une modification.',
      a: 'Dans l\'éditeur, l\'aperçu se met à jour une demi-seconde après la dernière frappe. Dans l\'onglet Générer, c\'est le contenu '
        + 'enregistré qui est affiché : pensez à « Enregistrer » dans l\'éditeur.',
    },
    {
      q: 'L\'import refuse mon JSON.',
      a: 'Lisez la liste des erreurs : chacune indique l\'élément concerné (« Expérience 3 : date de début manquante »). '
        + 'Corrigez directement dans la zone de texte, ou copiez les erreurs dans Claude en lui demandant de corriger son JSON.',
    },
    {
      q: 'J\'ai été renvoyé vers l\'écran de connexion.',
      a: 'La session expire après 8 heures sans utilisation. Reconnectez-vous : vous revenez sur la page où vous étiez. '
        + 'Les modifications non enregistrées de l\'éditeur sont perdues : enregistrez régulièrement.',
    },
    {
      q: 'Comment revenir à une ancienne version de mon CV ?',
      a: 'Onglet Versions → « Restaurer » sur la version voulue. Le contenu actuel est d\'abord sauvegardé automatiquement '
        + 'dans une version « Avant restauration de … » : rien n\'est jamais perdu.',
    },
    {
      q: 'Puis-je utiliser le CV de quelqu\'un d\'autre ?',
      a: 'Oui, l\'import fonctionne avec n\'importe quel CV. Demandez simplement l\'accord de la personne, puisque son CV est transmis '
        + 'à l\'IA pour l\'extraction. Les rubriques absentes du format (centres d\'intérêt, projets personnels…) ne sont pas importées.',
    },
  ];

  readonly active = signal('demarrer');
  readonly openFaq = signal<number | null>(0);
  private observer?: IntersectionObserver;

  ngOnInit(): void {
    // La page est publique : on vérifie quand même la session pour afficher la bonne barre du haut.
    this.auth.check().subscribe();
  }

  ngAfterViewInit(): void {
    const root = this.host.nativeElement as HTMLElement;
    this.observer = new IntersectionObserver(
      (entries) => {
        const visible = entries.filter((e) => e.isIntersecting).sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
        if (visible.length) {
          this.active.set(visible[0].target.id);
        }
      },
      { rootMargin: '-90px 0px -60% 0px' },
    );
    root.querySelectorAll('section.chapter').forEach((s) => this.observer!.observe(s));

    // Aide contextuelle des onglets : /guide#editeur ouvre directement la bonne section
    const hash = decodeURIComponent(location.hash.replace('#', ''));
    if (hash && (this.sections.some((s) => s.id === hash) || hash === 'iphone')) {
      setTimeout(() => this.goTo(hash), 50);
    }
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }

  goTo(id: string, event?: Event): void {
    event?.preventDefault();
    const target = (this.host.nativeElement as HTMLElement).querySelector('#' + id);
    target?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    history.replaceState(null, '', '/guide#' + id);
    this.active.set(id);
  }

  toggleFaq(index: number): void {
    this.openFaq.set(this.openFaq() === index ? null : index);
  }

  /** PDF du guide : impression du navigateur (la mise en page d'impression masque menus et boutons). */
  print(): void {
    window.print();
  }
}
