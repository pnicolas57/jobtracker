# Application Android « Job Tracker CV »

Client mobile minimal de l'API jobtracker : connexion, choix d'un CV déjà importé, retouches, PDF.

## Fonctions
- **Connexion** : identifiant et mot de passe (jamais enregistré). L'adresse du serveur est fixée dans le code (`AppViewModel.SERVER_URL` = `https://pierrenicolas57.freeboxos.fr`, Caddy sur la VM) : la même à la maison et en 4G.
- **Mes CV** : projets qui ont déjà un contenu (l'import se fait depuis l'appli web).
- **Édition** : titre, accroche, disponibilité ; cases « Visible » des expériences et de leurs puces, des compétences, des langues et des formations. Le reste du `cv.json` est conservé tel quel.
- **Enregistrer** : `PUT /api/projects/{id}/cv` (erreurs de validation affichées).
- **Modèle** : choisi dans un arbre par thème (`GET /api/templates/groups`, repli sur `/api/templates` si le serveur est plus ancien), avec la pastille de couleur de chaque modèle.
- **Générer le PDF** : `POST /api/projects/{id}/render/{template}/pdf` avec le brouillon (pas besoin d'enregistrer). Le PDF est copié dans **Téléchargements**, ouvert, et peut être partagé.

## Technique
- Kotlin 2.1, Jetpack Compose (Material 3), Android 10 minimum (API 29), cible API 35.
- Aucune bibliothèque réseau : `HttpURLConnection` + `CookieManager` (cookie de session `JOBTRACKER_SESSION`), `org.json` pour garder le `cv.json` intact.
- HTTPS uniquement : trafic non chiffré interdit (`res/xml/network_security_config.xml`).
- Signature : `app/debug.keystore` (clé de debug, mot de passe standard `android`) versionnée pour que chaque nouvel APK s'installe par-dessus le précédent.

## Construction
- **GitHub Actions** (`.github/workflows/android.yml`) : à chaque push touchant `android/`, l'APK est publié dans la pré-version `android-latest` :
  `https://github.com/pnicolas57/jobtracker/releases/download/android-latest/jobtracker-cv.apk`
- **En local** : ouvrir le dossier `android/` dans Android Studio, puis *Build › Build APK(s)*.
