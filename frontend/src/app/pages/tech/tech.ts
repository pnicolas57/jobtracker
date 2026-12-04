import { AfterViewInit, Component, ElementRef, OnDestroy, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';

interface Section {
  id: string;
  title: string;
  icon: string;
}

interface Machine {
  name: string;
  icon: string;
  role: string;
  specs: [string, string][];
}

interface Container {
  name: string;
  image: string;
  port: string;
  limits: string;
  stack: string;
  role: string;
}

interface Link {
  label: string;
  url: string;
  icon: string;
  note: string;
}

interface Runbook {
  title: string;
  icon: string;
  steps: string[];
  code?: string;
}

/**
 * Documentation technique : l'environnement de construction, de déploiement et de supervision.
 * Réservée aux utilisateurs connectés. Aucun secret ici : le dépôt est public.
 * Mise en forme commune avec le guide (guide.scss) + compléments (tech.scss).
 */
@Component({
  selector: 'app-tech',
  imports: [MatButtonModule, MatIconModule, MatTooltipModule],
  templateUrl: './tech.html',
  styleUrls: ['../guide/guide.scss', './tech.scss'],
})
export class TechPage implements AfterViewInit, OnDestroy {
  private readonly host = inject(ElementRef<HTMLElement>);

  readonly sections: Section[] = [
    { id: 'architecture', title: 'Vue d\'ensemble', icon: 'hub' },
    { id: 'machines', title: 'Les machines', icon: 'dns' },
    { id: 'code', title: 'Code et technologies', icon: 'code' },
    { id: 'build', title: 'Construction (CI)', icon: 'construction' },
    { id: 'deploiement', title: 'Déploiement', icon: 'rocket_launch' },
    { id: 'execution', title: 'Exécution sur la VM', icon: 'widgets' },
    { id: 'supervision', title: 'Supervision', icon: 'monitor_heart' },
    { id: 'securite', title: 'Sécurité et secrets', icon: 'lock' },
    { id: 'exploitation', title: 'Exploitation courante', icon: 'menu_book' },
    { id: 'evolutions', title: 'Évolutions prévues', icon: 'trending_up' },
  ];

  readonly machines: Machine[] = [
    {
      name: 'Laptop de développement', icon: 'laptop_windows', role: 'Écrire le code, le tester, le pousser sur GitHub.',
      specs: [
        ['Système', 'Windows, PowerShell'],
        ['Outils', 'IntelliJ IDEA (édition gratuite), JDK Temurin 21, Node.js 24 LTS, Git for Windows'],
        ['Projet', 'Documents\\jobtracker (dépôt Git, remote SSH)'],
        ['Adresse', '192.168.1.131'],
      ],
    },
    {
      name: 'VM debian-java (Freebox Delta)', icon: 'memory', role: 'Fait tourner l\'application, la base et le moteur PDF.',
      specs: [
        ['Système', 'Debian 13 « trixie », ARM64 (Cortex-A72)'],
        ['Ressources', '2 CPU, 6 Go de RAM (barrette 8 Go ajoutée), swap 1 Go, disque sur SSD'],
        ['Logiciels', 'Docker + Compose, agent Komodo Periphery (systemd), agent Beszel'],
        ['Adresse', '192.168.1.178 — ssh pierre@…'],
      ],
    },
    {
      name: 'NAS UGREEN DH4300 Plus', icon: 'storage', role: 'Héberge les outils d\'industrialisation : déploiement et supervision.',
      specs: [
        ['Système', 'UGOS, ARM64 (Rockchip RK3588, 8 cœurs), 8 Go'],
        ['Stockage', 'RAID 6 sur 4 disques, partage /volume1/docker'],
        ['Logiciels', 'Docker 29 + Compose 5 ; Komodo Core (base FerretDB) ; hub Beszel'],
        ['Adresse', '192.168.1.55 — docker via sudo'],
      ],
    },
  ];

  readonly containers: Container[] = [
    { name: 'jobtracker-app', image: 'ghcr.io/pnicolas57/jobtracker:${IMAGE_TAG}', port: '8080', limits: '1 Go, 1 CPU', stack: 'jobtracker-app', role: 'Application (API Spring Boot + interface Angular)' },
    { name: 'jobtracker-db', image: 'postgres:16', port: '5432 (LAN)', limits: 'mémoire bridée', stack: 'jobtracker', role: 'Base de données (volume pgdata)' },
    { name: 'jobtracker-gotenberg', image: 'gotenberg/gotenberg:9-chromium', port: '3000 (LAN)', limits: '1 CPU, mémoire bridée', stack: 'jobtracker', role: 'HTML → PDF (Chromium relancé toutes les 10 conversions)' },
    { name: 'beszel-agent', image: 'henrygd/beszel-agent', port: '45876', limits: '—', stack: '~/beszel-agent', role: 'Envoie les mesures de la VM au hub Beszel' },
  ];

  readonly links: Link[] = [
    { label: 'Application', url: 'http://192.168.1.178:8080', icon: 'web', note: 'VM, réseau local' },
    { label: 'Dépôt GitHub', url: 'https://github.com/pnicolas57/jobtracker', icon: 'code', note: 'public' },
    { label: 'Builds (Actions)', url: 'https://github.com/pnicolas57/jobtracker/actions', icon: 'construction', note: 'état des builds' },
    { label: 'Images (GHCR)', url: 'https://github.com/pnicolas57/jobtracker/pkgs/container/jobtracker', icon: 'inventory_2', note: 'package public' },
    { label: 'Komodo', url: 'http://192.168.1.55:9120', icon: 'rocket_launch', note: 'NAS, réseau local' },
    { label: 'Beszel', url: 'http://192.168.1.55:8090', icon: 'monitor_heart', note: 'NAS, réseau local' },
    { label: 'API (Swagger)', url: '/swagger-ui.html', icon: 'api', note: 'après connexion' },
    { label: 'État de GitHub', url: 'https://www.githubstatus.com', icon: 'health_and_safety', note: 'incidents Actions' },
  ];

  readonly runbooks: Runbook[] = [
    {
      title: 'Livrer une nouvelle version', icon: 'rocket_launch',
      steps: [
        'Tester en local (backend dans IntelliJ + npm start).',
        'Commiter et pousser sur main.',
        'Vérifier que le build démarre (icône jaune à côté du commit) ; sinon Actions → CI → Run workflow.',
        'Attendre la coche verte (≈ 2 min).',
        'Komodo → Stack jobtracker-app → Deploy, puis attendre « Started JobTrackerApplication » (≈ 1 min).',
        'Ouvrir l\'application avec Ctrl+F5.',
      ],
      code: 'git add -A\ngit commit -m "…"\ngit push',
    },
    {
      title: 'Figer une version', icon: 'sell',
      steps: [
        'Créer un tag vX.Y.Z et le pousser : le build publie l\'image :X.Y.Z.',
        'Dans Komodo, IMAGE_TAG=X.Y.Z puis Deploy.',
      ],
      code: 'git tag v0.2.0\ngit push origin v0.2.0',
    },
    {
      title: 'Revenir en arrière', icon: 'undo',
      steps: [
        'Komodo → jobtracker-app → Config → Environment : remettre l\'ancienne valeur de IMAGE_TAG (version ou sha-xxxxxxx).',
        'Save puis Deploy.',
        'Attention : une migration Flyway déjà appliquée n\'est pas annulée. Sauvegarder la base avant une livraison qui en contient.',
      ],
    },
    {
      title: 'Sauvegarder la base', icon: 'backup',
      steps: ['Sur la VM (invite pierre@debian-java) :'],
      code: 'mkdir -p ~/sauvegardes\ndocker exec jobtracker-db pg_dump -U jobtracker -Fc jobtracker > ~/sauvegardes/jobtracker-$(date +%F).dump',
    },
    {
      title: 'La Freebox ralentit', icon: 'speed',
      steps: [
        'Regarder Beszel (CPU, mémoire de la VM) et la température dans Freebox OS.',
        'Arrêter Gotenberg seul : Komodo → Stack jobtracker → service gotenberg → Stop. L\'application propose alors l\'impression du navigateur.',
        'En dernier recours : arrêter la VM depuis Freebox OS.',
      ],
    },
    {
      title: 'Le build ne s\'est pas lancé', icon: 'sync_problem',
      steps: [
        'Le dernier commit n\'a pas d\'icône de build : événement retardé ou perdu côté GitHub.',
        'Consulter githubstatus.com puis Actions → CI → Run workflow.',
        'Tant que le build n\'est pas vert, ne pas lancer Deploy (on redéploierait l\'ancienne image :main).',
      ],
    },
  ];

  readonly active = signal('architecture');
  private observer?: IntersectionObserver;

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
    const hash = decodeURIComponent(location.hash.replace('#', ''));
    if (hash && this.sections.some((s) => s.id === hash)) {
      setTimeout(() => this.goTo(hash), 50);
    }
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }

  goTo(id: string, event?: Event): void {
    event?.preventDefault();
    (this.host.nativeElement as HTMLElement).querySelector('#' + id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    history.replaceState(null, '', '/technique#' + id);
    this.active.set(id);
  }

  print(): void {
    window.print();
  }
}
