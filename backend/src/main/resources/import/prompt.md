Tu es un assistant d'extraction de CV. Je te joins mon CV au format PDF.
Extrais-en TOUT le contenu et réponds UNIQUEMENT avec un objet JSON valide
(pas de texte avant ou après, pas de commentaire), conforme au format ci-dessous.

Règles :
1. Ne rien inventer, ne rien reformuler : recopie le texte du CV tel quel
   (corrige seulement les coupures de ligne et les espaces en trop).
2. Garde l'ordre du CV (expériences de la plus récente à la plus ancienne).
3. Gras : si un passage est en gras dans le CV (ex. le début d'une puce
   « Migration technique : »), entoure-le de **...**. Aucune autre mise en forme
   (pas d'italique, pas de liens, pas de HTML).
4. Dates d'expérience au format "AAAA-MM". Si seul l'année est connue, utilise "AAAA-01".
   "end": null pour le poste actuel (« Aujourd'hui », « En cours »...).
5. Date de formation : "AAAA" ou "AAAA-MM" (date d'obtention).
6. Champs inconnus : mets null (ou omets-les). Listes vides : [].
7. contractType : "CDI", "CDD", "FREELANCE", "CONSULTANT", "INTERNSHIP" ou null.
   education.type : "DIPLOMA", "CERTIFICATION" ou "TRAINING".
   languages.cefr : "A1" à "C2" seulement si le niveau CECRL est écrit, sinon null.
8. Le sous-titre d'une expérience (ex. « Val de Fontenay - Services Banque en Ligne
   (12 pers.) – Éditeur logiciel financier ») se découpe en
   location / teamName / teamSize (nombre) / context.
9. La photo n'est pas à extraire (elle est gérée à part dans l'application).

Format attendu :

{
  "schemaVersion": 1,
  "person": {
    "firstName": "Prénom",
    "lastName": "NOM",
    "email": "adresse@exemple.fr",
    "phone": "06 00 00 00 00",
    "city": "Ville",
    "linkedinUrl": null,
    "githubUrl": null,
    "websiteUrl": null
  },
  "profile": {
    "language": "fr",
    "headline": "TITRE DU CV",
    "summary": "Accroche avec éventuellement du **gras**.",
    "availability": "Disponible immédiatement"
  },
  "skillCategories": [
    { "name": "Nom de la catégorie", "skills": ["Compétence 1", "Compétence 2"] }
  ],
  "languages": [
    { "name": "Anglais", "level": "courant", "cefr": null }
  ],
  "experiences": [
    {
      "jobTitle": "INTITULÉ DU POSTE",
      "company": "ENTREPRISE",
      "location": "Ville",
      "teamName": "Nom de l'équipe",
      "teamSize": 12,
      "context": "Contexte",
      "contractType": null,
      "start": "2019-04",
      "end": "2024-07",
      "items": [
        { "text": "**Thème :** description de la réalisation" }
      ]
    }
  ],
  "educations": [
    {
      "type": "DIPLOMA",
      "title": "INTITULÉ DU DIPLÔME",
      "institution": "ÉCOLE",
      "description": "Spécialité",
      "date": "2005"
    }
  ]
}
