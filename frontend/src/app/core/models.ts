/** Format d'échange cv.json (schemaVersion 1), identique au CvDocument Java. */
export interface CvDocument {
  schemaVersion: number;
  person: PersonData;
  profile: ProfileData;
  skillCategories: SkillCategoryData[];
  languages: LanguageData[];
  experiences: ExperienceData[];
  educations: EducationData[];
}

export interface PersonData {
  firstName: string | null;
  lastName: string | null;
  email?: string | null;
  phone?: string | null;
  city?: string | null;
  linkedinUrl?: string | null;
  githubUrl?: string | null;
  websiteUrl?: string | null;
}

export interface ProfileData {
  language: string;
  headline: string | null;
  summary?: string | null;
  availability?: string | null;
}

export interface SkillCategoryData {
  name: string | null;
  skills: string[];
  visible?: boolean;
}

export interface LanguageData {
  name: string | null;
  level: string | null;
  cefr?: string | null;
  visible?: boolean;
}

export type ContractType = 'CDI' | 'CDD' | 'FREELANCE' | 'CONSULTANT' | 'INTERNSHIP';
export type EducationType = 'DIPLOMA' | 'CERTIFICATION' | 'TRAINING';

export interface ExperienceData {
  jobTitle: string | null;
  company: string | null;
  location?: string | null;
  teamName?: string | null;
  teamSize?: number | null;
  context?: string | null;
  contractType?: ContractType | null;
  /** AAAA-MM */
  start: string | null;
  /** AAAA-MM ; null = poste actuel */
  end?: string | null;
  items: ItemData[];
  visible?: boolean;
}

export interface ItemData {
  text: string | null;
  visible?: boolean;
}

export interface EducationData {
  type: EducationType;
  title: string | null;
  institution?: string | null;
  description?: string | null;
  /** AAAA ou AAAA-MM */
  date?: string | null;
  visible?: boolean;
}

export interface ProjectSummary {
  id: number;
  name: string;
  sourcePdfName: string | null;
  hasContent: boolean;
  hasPhoto: boolean;
  owner: string | null;
  versionCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface VersionSummary {
  id: number;
  label: string;
  createdAt: string;
  hasPhoto: boolean;
}

export interface TemplateInfo {
  name: string;
  label: string;
  description: string;
  color: string | null;
  /** Identifiant du groupe (backend/src/main/resources/templates/cv/groupes.txt). */
  group: string;
}

/** Nœud de l'arbre des modèles : un groupe et ses modèles. */
export interface TemplateGroup {
  id: string;
  label: string;
  description: string;
  templates: TemplateInfo[];
}

export interface ImportStats {
  fullName: string;
  skillCategories: number;
  skills: number;
  languages: number;
  experiences: number;
  items: number;
  educations: number;
}

export interface ValidationResult {
  valid: boolean;
  errors: string[];
  document: CvDocument | null;
  stats: ImportStats | null;
}

export interface ImportResult {
  document: CvDocument;
  version: VersionSummary;
}

/** Erreur de l'API (RFC 9457). */
export interface Problem {
  status?: number;
  detail?: string;
  errors?: string[];
}

export const CONTRACT_TYPES: { value: ContractType; label: string }[] = [
  { value: 'CDI', label: 'CDI' },
  { value: 'CDD', label: 'CDD' },
  { value: 'FREELANCE', label: 'Freelance' },
  { value: 'CONSULTANT', label: 'Consultant (ESN)' },
  { value: 'INTERNSHIP', label: 'Stage' },
];

export const EDUCATION_TYPES: { value: EducationType; label: string }[] = [
  { value: 'DIPLOMA', label: 'Diplôme' },
  { value: 'CERTIFICATION', label: 'Certification' },
  { value: 'TRAINING', label: 'Formation' },
];

export function emptyDocument(): CvDocument {
  return {
    schemaVersion: 1,
    person: { firstName: '', lastName: '' },
    profile: { language: 'fr', headline: '', summary: '', availability: '' },
    skillCategories: [],
    languages: [],
    experiences: [],
    educations: [],
  };
}

/** Complète un document reçu de l'API pour que l'éditeur puisse s'y lier sans tests de nullité. */
export function editable(doc: CvDocument): CvDocument {
  const copy: CvDocument = structuredClone(doc);
  copy.person ??= { firstName: '', lastName: '' };
  copy.profile ??= { language: 'fr', headline: '' };
  copy.skillCategories ??= [];
  copy.languages ??= [];
  copy.experiences ??= [];
  copy.educations ??= [];
  copy.skillCategories.forEach((c) => { c.skills ??= []; c.visible ??= true; });
  copy.languages.forEach((l) => (l.visible ??= true));
  copy.experiences.forEach((e) => {
    e.items ??= [];
    e.visible ??= true;
    e.items.forEach((i) => (i.visible ??= true));
  });
  copy.educations.forEach((e) => (e.visible ??= true));
  return copy;
}
