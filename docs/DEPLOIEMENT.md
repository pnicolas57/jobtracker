# Installation et déploiement

Architecture retenue :

```
 Laptop (dev)                    NAS UGREEN DH4300 Plus            VM Debian (Freebox, 192.168.1.178)
 ─────────────                   ──────────────────────            ──────────────────────────────────
 IntelliJ : API :8080   ─┐       conteneur jobtracker-app :8080 ─┬─► PostgreSQL :5432 (jobtracker-db)
 ng serve : UI  :4200   ─┴──────────────────────────────────────┴─► Gotenberg  :3000 (jobtracker-gotenberg)
```

La VM (1 CPU, 717 Mo) garde PostgreSQL et Gotenberg ; elle n'a pas la mémoire pour une JVM en plus.
L'application tourne donc sur le NAS (ou sur le laptop pendant le développement).
Une variante « tout sur le NAS » est prête (`deploy/docker-compose.tout-en-un.yml`).

---

## 1. Prérequis

| Où | Quoi |
|---|---|
| VM | PostgreSQL et Gotenberg démarrés (`docker compose ps` dans `~/jobtracker`) |
| Laptop | IntelliJ avec un JDK 21, **Node.js 24 LTS** (https://nodejs.org), Git (facultatif) |
| NAS | Application Docker de UGOS installée, accès SSH activé (Panneau de configuration → Terminal) |

Vérifier depuis le laptop que la VM répond :

```powershell
Test-NetConnection 192.168.1.178 -Port 5432
Test-NetConnection 192.168.1.178 -Port 3000
```

---

## 2. Développement sur le laptop

### 2.1 Back-end (IntelliJ)

1. **File → Open** → choisir `Documents\jobtracker\backend\pom.xml` → *Open as Project*.
   Laisser Maven télécharger les dépendances (barre de progression en bas).
2. Ouvrir `fr.jobtracker.JobTrackerApplication`, cliquer sur la flèche verte à côté de `main` une première fois
   (le lancement échoue : variables manquantes, c'est normal).
3. **Run → Edit Configurations… → JobTrackerApplication → Environment variables** :
   ```
   DB_PASSWORD=<mot de passe PostgreSQL>;APP_USERNAME=pierre;APP_PASSWORD=<mot de passe de l'appli>;APP_ENCRYPTION_KEY=<clé de chiffrement>
   ```
   `APP_ENCRYPTION_KEY` (16 caractères minimum, ex. `openssl rand -base64 32`) chiffre les mots de passe
   des boîtes mail du module Offres. Sans elle, l'appli démarre mais refuse d'enregistrer une boîte.
4. Relancer. La base ayant été vidée le 02/12, Flyway crée tout le schéma (V1 puis V2) :
   ```
   Migrating schema "public" to version "1 - cv schema"
   Migrating schema "public" to version "2 - projects versions"
   Started JobTrackerApplication in ... seconds
   ```
5. Test : http://localhost:8080/swagger-ui.html renvoie 401 tant qu'on n'est pas connecté (normal) ;
   l'interface s'utilise via `npm start` (ci-dessous).

Les tests unitaires (validation, mapping, rendu) : clic droit sur `src/test/java` → *Run 'All Tests'*.

### 2.2 Interface (Angular)

Dans un terminal (PowerShell ou le terminal d'IntelliJ) :

```powershell
cd $HOME\Documents\jobtracker\frontend
npm install          # première fois seulement (quelques minutes)
npm start            # = ng serve
```

Ouvrir http://localhost:4200 : les appels `/api` sont relayés vers l'API sur le port 8080
(`proxy.conf.json`). Les modifications du code Angular sont rechargées automatiquement.

> Si `npm install` signale un conflit de versions Angular, la solution la plus simple est de générer un
> squelette avec la CLI et d'y recopier `src/` :
> `npx @angular/cli@22 new frontend --style=scss --ssr=false --zoneless` puis `npx ng add @angular/material`.

### 2.3 Premier parcours

1. Se connecter avec `APP_USERNAME` / `APP_PASSWORD`.
2. Créer un projet (ex. « CV Tech Lead »).
3. Onglet **Import** : déposer `CV_Pierre_NICOLAS_2.pdf`, **Copier le prompt**, ouvrir Claude, coller le prompt
   et joindre le PDF, copier la réponse JSON, la coller, **Vérifier**, puis **Importer**.
4. Onglet **Éditeur** : ajouter la photo (panneau Identité), relire, modifier, **Enregistrer**.
5. Onglet **Générer** : choisir un template, **PDF (serveur)** ou **Imprimer (navigateur)**.

---

## 3. Déploiement sur le NAS

### 3.1 Copier le projet sur le NAS

Au choix :

- **Avec GitHub** (recommandé) : pousser le dossier `jobtracker` dans un dépôt privé, puis sur le NAS
  `git clone https://github.com/<compte>/jobtracker.git`.
- **Sans GitHub** : copier le dossier `jobtracker` (sans `frontend\node_modules` ni `backend\target`) dans un
  dossier partagé du NAS, par exemple `docker/jobtracker`.

### 3.2 Configurer

En SSH sur le NAS (adapter le chemin du volume) :

```bash
cd /volume1/docker/jobtracker/deploy
cp .env.example .env
nano .env          # renseigner APP_PASSWORD, DB_PASSWORD et APP_ENCRYPTION_KEY (Ctrl+O, Entrée, Ctrl+X)
chmod 600 .env
```

### 3.3 Construire et démarrer

```bash
sudo docker compose up -d --build
```

La première construction prend 10 à 20 minutes (téléchargement des images Node, Maven et Java, puis
compilation). Les suivantes sont plus rapides. Suivre le démarrage :

```bash
sudo docker logs -f jobtracker-app       # Ctrl+C pour quitter
```

Puis ouvrir **http://\<IP du NAS\>:8080** depuis le laptop.

> Variante sans terminal : dans l'application Docker de UGOS, **Projet → Créer**, choisir le dossier
> `jobtracker/deploy`, le fichier `docker-compose.yml` est repris tel quel (le `.env` doit exister).

### 3.4 Mettre à jour

```bash
cd /volume1/docker/jobtracker
git pull                                  # ou recopier les fichiers modifiés
cd deploy && sudo docker compose up -d --build
sudo docker image prune -f                # supprime les anciennes images
```

### 3.5 Arrêter / redémarrer

```bash
sudo docker compose stop      # arrêter
sudo docker compose start     # redémarrer
```

Le conteneur redémarre seul après un redémarrage du NAS (`restart: unless-stopped`).

---

## 4. Variante « tout sur le NAS »

Pour libérer la VM de la Freebox (PostgreSQL + Gotenberg + application sur le NAS) :

1. Sauvegarder la base de la VM :
   `docker exec jobtracker-db pg_dump -U jobtracker -Fc jobtracker > jobtracker.dump`
2. Sur le NAS, dans `.env` : `DB_HOST=db`, `GOTENBERG_URL=http://gotenberg:3000`.
3. `sudo docker compose -f docker-compose.tout-en-un.yml up -d --build`
4. Restaurer : copier `jobtracker.dump` sur le NAS puis
   `cat jobtracker.dump | sudo docker exec -i jobtracker-db pg_restore -U jobtracker -d jobtracker --clean --if-exists`
5. Arrêter PostgreSQL et Gotenberg sur la VM.

---

## 5. Sauvegardes

La base contient tout (projets, PDF d'origine, photos, versions). Sur la machine qui héberge PostgreSQL :

```bash
docker exec jobtracker-db pg_dump -U jobtracker -Fc jobtracker > ~/sauvegardes/jobtracker-$(date +%F).dump
```

---

## 6. Dépannage

| Symptôme | Cause probable | Solution |
|---|---|---|
| `Compte non configuré : définir ... APP_USERNAME et APP_PASSWORD` | variables absentes | les ajouter (IntelliJ ou `.env`) |
| `Connection refused` vers 5432 | PostgreSQL arrêté sur la VM | `cd ~/jobtracker && docker compose up -d` sur la VM |
| « PDF (serveur) » grisé | Gotenberg injoignable | vérifier le conteneur sur la VM ; en attendant, « Imprimer (navigateur) » |
| PDF imprimé sans couleurs | option du navigateur | cocher « Graphiques d'arrière-plan », marges « Aucune » |
| `Validate failed: Migration checksum mismatch` | fichier V1 modifié | ne jamais modifier une migration appliquée : en créer une nouvelle (V3...) |
| Freebox lente pendant une génération | VM saturée par Chromium | une génération à la fois (déjà le cas) ; à terme, variante « tout sur le NAS » |
| Page blanche après mise à jour | cache du navigateur | Ctrl+F5 |
| « Clé de chiffrement absente » (Mails d'alerte) | `APP_ENCRYPTION_KEY` non définie | l'ajouter (Komodo, `.env` ou IntelliJ) puis redémarrer |
| « Mot de passe illisible » (Mails d'alerte) | `APP_ENCRYPTION_KEY` a changé | ressaisir le mot de passe de la boîte dans l'appli |
| Gmail : « Identifiants refusés » | mot de passe du compte au lieu d'un mot de passe d'application | activer la validation en deux étapes, créer un mot de passe d'application, le saisir dans l'appli |
