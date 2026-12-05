import { Routes } from '@angular/router';
import { authGuard, unsavedChangesGuard } from './core/auth.guard';
import { preferMobile } from './core/device';

export const routes: Routes = [
  {
    path: 'connexion',
    title: 'Connexion — Job Tracker',
    loadComponent: () => import('./pages/login/login').then((m) => m.LoginPage),
  },
  {
    // Guide d'utilisation : public (consultable avant connexion, par un testeur par exemple)
    path: 'guide',
    title: 'Guide d\'utilisation — Job Tracker',
    loadComponent: () => import('./pages/guide/guide').then((m) => m.GuidePage),
  },
  {
    path: '',
    canActivate: [authGuard],
    children: [
      // Téléphone ou appli installée (PWA) : interface mobile ; sinon l'application complète
      { path: '', pathMatch: 'full', redirectTo: () => (preferMobile() ? 'm' : 'projets') },
      {
        // Interface mobile (PWA, adresse de départ du manifeste) : mêmes écrans que l'appli Android
        path: 'm',
        title: 'Mes CV — Job Tracker',
        loadComponent: () => import('./pages/mobile/mobile-list').then((m) => m.MobileListPage),
      },
      {
        path: 'm/cv/:id',
        title: 'CV — Job Tracker',
        canDeactivate: [unsavedChangesGuard],
        loadComponent: () => import('./pages/mobile/mobile-editor').then((m) => m.MobileEditorPage),
      },
      {
        path: 'projets',
        title: 'Projets — Job Tracker',
        loadComponent: () => import('./pages/projects/projects').then((m) => m.ProjectsPage),
      },
      // ----------------------------------------------------------------- module Offres (séparé du CV)
      {
        path: 'offres',
        title: 'Offres — Job Tracker',
        loadComponent: () => import('./offers/offers-page').then((m) => m.OffersPage),
      },
      {
        path: 'offres/recherches',
        title: 'Recherches d\'offres — Job Tracker',
        loadComponent: () => import('./offers/searches-page').then((m) => m.SearchesPage),
      },
      {
        path: 'offres/mails',
        title: 'Mails d\'alerte — Job Tracker',
        loadComponent: () => import('./offers/mails-page').then((m) => m.MailsPage),
      },
      {
        // :id = identifiant de la recherche, ou « nouvelle »
        path: 'offres/recherches/:id',
        title: 'Recherche d\'offres — Job Tracker',
        canDeactivate: [unsavedChangesGuard],
        loadComponent: () => import('./offers/search-page').then((m) => m.SearchPage),
      },
      {
        // Documentation technique (environnement de build, déploiement, supervision) : utilisateurs connectés
        path: 'technique',
        title: 'Documentation technique — Job Tracker',
        loadComponent: () => import('./pages/tech/tech').then((m) => m.TechPage),
      },
      {
        path: 'projets/:id',
        loadComponent: () => import('./pages/project/project').then((m) => m.ProjectPage),
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'editeur' },
          {
            path: 'import',
            title: 'Import — Job Tracker',
            loadComponent: () => import('./pages/import/import').then((m) => m.ImportPage),
          },
          {
            path: 'editeur',
            title: 'Éditeur — Job Tracker',
            canDeactivate: [unsavedChangesGuard],
            loadComponent: () => import('./pages/editor/editor').then((m) => m.EditorPage),
          },
          {
            path: 'versions',
            title: 'Versions — Job Tracker',
            loadComponent: () => import('./pages/versions/versions').then((m) => m.VersionsPage),
          },
          {
            path: 'generer',
            title: 'Générer — Job Tracker',
            loadComponent: () => import('./pages/generate/generate').then((m) => m.GeneratePage),
          },
        ],
      },
    ],
  },
  { path: '**', redirectTo: 'projets' },
];
