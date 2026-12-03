# Job Tracker — module CV

Application web mono-utilisateur pour gérer ses CV :

- **Projets** : un projet = un CV (nom, PDF d'origine, contenu, photo, versions).
- **Import « IA manuelle »** : l'application fournit un prompt ; on le donne à Claude avec le PDF du CV ;
  on colle le JSON obtenu (`cv.json`) ; l'application le vérifie puis l'importe.
- **Éditeur** : formulaire complet (identité, accroche, compétences, langues, expériences, formations),
  éléments masquables, glisser-déposer, aperçu en direct du brouillon.
- **Versions** : instantanés du contenu (et de la photo), restauration, téléchargement.
- **Génération** : 10 templates « grenat », PDF d'une page par Gotenberg, ou impression du navigateur en secours.

## Technologies

| Partie | Choix |
|---|---|
| API | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security, Thymeleaf), Flyway, springdoc |
| Base | PostgreSQL 16 (contenu relationnel + versions en JSONB) |
| PDF | Gotenberg 9 (Chromium) ; repli : impression du navigateur |
| Interface | Angular 22 (composants autonomes, signals, sans zone.js), Angular Material |
| Déploiement | Image Docker unique (interface embarquée dans le jar), ARM64 |

## Arborescence

```
jobtracker/
├── backend/                 API Spring Boot (Maven)
│   └── src/main/
│       ├── java/fr/jobtracker/
│       │   ├── config/      sécurité (compte unique), SPA, propriétés
│       │   ├── project/     projets
│       │   ├── cv/          contenu (entités, cv.json, validation, mapping, photo)
│       │   ├── importer/    import IA manuelle (prompt, validation, import)
│       │   ├── version/     versions JSONB
│       │   ├── render/      templates, aperçu HTML, PDF Gotenberg
│       │   └── web/         erreurs de l'API (ProblemDetail)
│       └── resources/
│           ├── db/migration/   Flyway V1 (schéma CV), V2 (projets, versions)
│           ├── import/prompt.md
│           └── templates/cv/   les 10 templates (template.html + style.css + polices)
├── frontend/                interface Angular
├── deploy/                  docker-compose + .env.example
├── docs/DEPLOIEMENT.md      installation pas à pas
└── Dockerfile
```

## Démarrage rapide (développement)

Voir [docs/DEPLOIEMENT.md](docs/DEPLOIEMENT.md) pour le détail.

1. Back-end dans IntelliJ : lancer `JobTrackerApplication` avec les variables
   `DB_PASSWORD`, `APP_USERNAME`, `APP_PASSWORD` → http://localhost:8080/swagger-ui.html
2. Interface : `cd frontend && npm install && npm start` → http://localhost:4200

## API

Documentation interactive : `/swagger-ui.html` (après connexion). Principales routes :

| Méthode | Route | Rôle |
|---|---|---|
| POST | `/api/auth/login` | connexion (formulaire `username`, `password`) |
| GET/POST | `/api/projects` | liste / création |
| GET/PUT | `/api/projects/{id}/cv` | contenu courant (cv.json) |
| PUT | `/api/projects/{id}/photo` | photo (multipart `file`) |
| GET | `/api/import/prompt` | prompt à donner à l'IA |
| POST | `/api/projects/{id}/import` | import du JSON de l'IA (text/plain) |
| GET/POST | `/api/projects/{id}/versions` | versions |
| POST | `/api/projects/{id}/versions/{v}/restore` | restauration |
| GET | `/api/templates` | templates disponibles |
| POST | `/api/projects/{id}/render/{template}/html` | aperçu (corps optionnel = brouillon) |
| POST | `/api/projects/{id}/render/{template}/pdf` | PDF (Gotenberg) |

## Ajouter un template

Créer un dossier `backend/src/main/resources/templates/cv/<nom>/` avec `template.html` (contrat : variable
`${cv}`, voir `render/CvView.java`), `style.css` et les polices. La première ligne de commentaire
`Template "<nom>" : description` et la variable CSS `--c1` alimentent la liste de l'interface.
