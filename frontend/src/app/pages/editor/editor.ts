import { COMMA, ENTER } from '@angular/cdk/keycodes';
import { CdkTextareaAutosize } from '@angular/cdk/text-field';
import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, DestroyRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { Subject, catchError, debounceTime, of, switchMap } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { HasUnsavedChanges } from '../../core/auth.guard';
import { errorMessage, validationErrors } from '../../core/errors';
import {
  CONTRACT_TYPES,
  CvDocument,
  EDUCATION_TYPES,
  EducationData,
  ExperienceData,
  LanguageData,
  SkillCategoryData,
  TemplateGroup,
  editable,
} from '../../core/models';
import { NotifyService } from '../../core/notify.service';
import { TemplateChoice } from '../../core/template-choice';
import { CvPreview } from '../../shared/cv-preview';
import { ProjectContext } from '../project/project-context';

/**
 * Éditeur du contenu : formulaire à gauche, aperçu à droite (rendu serveur du brouillon non enregistré,
 * rafraîchi 600 ms après la dernière frappe). « visible » décoché = gardé dans le projet mais absent du CV.
 */
@Component({
  selector: 'app-editor',
  imports: [FormsModule, RouterLink, CdkDropList, CdkDrag, CdkDragHandle, MatExpansionModule, MatFormFieldModule,
    MatInputModule, MatButtonModule, MatButtonToggleModule, MatIconModule, MatCheckboxModule, MatSelectModule,
    MatChipsModule, MatTooltipModule, MatProgressBarModule, CdkTextareaAutosize, CvPreview],
  templateUrl: './editor.html',
  styleUrl: './editor.scss',
})
export class EditorPage implements OnInit, HasUnsavedChanges {
  private readonly api = inject(ApiService);
  protected readonly ctx = inject(ProjectContext);
  private readonly notify = inject(NotifyService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly choice = inject(TemplateChoice);

  readonly contractTypes = CONTRACT_TYPES;
  readonly educationTypes = EDUCATION_TYPES;
  readonly separatorKeys = [ENTER, COMMA] as const;

  /** Brouillon édité (objet mutable lié aux champs). */
  doc: CvDocument | null = null;
  readonly loading = signal(true);
  readonly empty = signal(false);
  readonly dirty = signal(false);
  readonly saving = signal(false);
  readonly errors = signal<string[]>([]);

  readonly templateGroups = signal<TemplateGroup[]>([]);
  /** Modèle de l'aperçu : partagé avec l'onglet Générer (TemplateChoice). */
  template = this.choice.current();
  zoom = 0.6;
  readonly previewHtml = signal<string | null>(null);
  readonly previewLoading = signal(false);
  readonly photoUrl = signal<string | null>(null);

  private readonly preview = viewChild(CvPreview);
  private readonly previewRequests = new Subject<void>();

  ngOnInit(): void {
    this.previewRequests
      .pipe(
        debounceTime(600),
        switchMap(() => {
          this.previewLoading.set(true);
          return this.api.renderHtml(this.ctx.id, this.template, this.doc).pipe(
            catchError((err) => {
              this.notify.error(err);
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((html) => {
        this.previewLoading.set(false);
        if (html !== null) {
          this.previewHtml.set(html);
        }
      });

    this.api.templateGroups().subscribe((groups) => this.templateGroups.set(groups));
    this.load();
  }

  hasUnsavedChanges(): boolean {
    return this.dirty();
  }

  load(): void {
    this.loading.set(true);
    this.api.cv(this.ctx.id).subscribe({
      next: (doc) => {
        this.loading.set(false);
        this.empty.set(doc === null);
        this.doc = doc ? editable(doc) : null;
        this.dirty.set(false);
        this.errors.set([]);
        this.refreshPhoto();
        if (doc) {
          this.previewRequests.next();
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err);
      },
    });
  }

  /** À appeler à chaque modification du brouillon. */
  changed(): void {
    this.dirty.set(true);
    this.previewRequests.next();
  }

  templateChanged(name: string): void {
    this.choice.set(name);
    this.refreshPreview();
  }

  refreshPreview(): void {
    this.previewRequests.next();
  }

  save(withVersion: boolean): void {
    if (!this.doc) {
      return;
    }
    let label: string | null = null;
    if (withVersion) {
      const answer = prompt('Libellé de la version (vide = date du jour) :', '');
      if (answer === null) {
        return;
      }
      label = answer.trim() || null;
    }
    this.saving.set(true);
    this.errors.set([]);
    this.api.saveCv(this.ctx.id, this.doc).subscribe({
      next: (saved) => {
        this.doc = editable(saved);
        this.dirty.set(false);
        if (withVersion) {
          this.api.createVersion(this.ctx.id, label).subscribe({
            next: (v) => {
              this.saving.set(false);
              this.notify.ok(`Enregistré et version « ${v.label} » créée`);
              this.ctx.refresh();
            },
            error: (err) => {
              this.saving.set(false);
              this.notify.error(err);
            },
          });
        } else {
          this.saving.set(false);
          this.notify.ok('Enregistré');
          this.ctx.refresh();
        }
      },
      error: (err) => {
        this.saving.set(false);
        const errors = validationErrors(err);
        if (errors.length) {
          this.errors.set(errors);
          this.notify.error(`${errors.length} erreur(s) : voir en haut du formulaire`);
        } else {
          this.notify.error(errorMessage(err));
        }
      },
    });
  }

  cancel(): void {
    if (confirm('Abandonner les modifications non enregistrées ?')) {
      this.load();
    }
  }

  exportUrl(): string {
    return this.api.exportUrl(this.ctx.id);
  }

  print(): void {
    void this.preview()?.print();
  }

  // ------------------------------------------------------------------ photo
  refreshPhoto(): void {
    this.photoUrl.set(this.ctx.project()?.hasPhoto || this.photoUrl() ? this.api.photoUrl(this.ctx.id) : null);
  }

  uploadPhoto(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.api.uploadPhoto(this.ctx.id, file).subscribe({
      next: () => {
        this.photoUrl.set(this.api.photoUrl(this.ctx.id));
        this.ctx.refresh();
        this.previewRequests.next();
      },
      error: (err) => this.notify.error(err),
    });
  }

  deletePhoto(): void {
    if (!confirm('Supprimer la photo ?')) {
      return;
    }
    this.api.deletePhoto(this.ctx.id).subscribe({
      next: () => {
        this.photoUrl.set(null);
        this.ctx.refresh();
        this.previewRequests.next();
      },
      error: (err) => this.notify.error(err),
    });
  }

  // ------------------------------------------------------------------ listes
  move<T>(list: T[], index: number, delta: number): void {
    const target = index + delta;
    if (target < 0 || target >= list.length) {
      return;
    }
    moveItemInArray(list, index, target);
    this.changed();
  }

  drop<T>(list: T[], event: CdkDragDrop<T[]>): void {
    if (event.previousIndex !== event.currentIndex) {
      moveItemInArray(list, event.previousIndex, event.currentIndex);
      this.changed();
    }
  }

  remove<T>(list: T[], index: number, what: string): void {
    if (confirm(`Supprimer ${what} ? (Pour simplement la cacher du CV, décochez « Visible ».)`)) {
      list.splice(index, 1);
      this.changed();
    }
  }

  addCategory(): void {
    const category: SkillCategoryData = { name: 'Nouvelle catégorie', skills: [], visible: true };
    this.doc!.skillCategories.push(category);
    this.changed();
  }

  addSkill(category: SkillCategoryData, event: MatChipInputEvent): void {
    const value = (event.value ?? '').trim();
    if (value) {
      category.skills.push(value);
      this.changed();
    }
    event.chipInput.clear();
  }

  removeSkill(category: SkillCategoryData, index: number): void {
    category.skills.splice(index, 1);
    this.changed();
  }

  dropSkill(category: SkillCategoryData, event: CdkDragDrop<string[]>): void {
    this.drop(category.skills, event);
  }

  addLanguage(): void {
    const language: LanguageData = { name: '', level: '', cefr: null, visible: true };
    this.doc!.languages.push(language);
    this.changed();
  }

  addExperience(): void {
    const experience: ExperienceData = {
      jobTitle: 'NOUVEAU POSTE', company: 'ENTREPRISE', start: currentMonth(), end: null, items: [], visible: true,
    };
    this.doc!.experiences.unshift(experience);
    this.changed();
  }

  addItem(experience: ExperienceData): void {
    experience.items.push({ text: '', visible: true });
    this.changed();
  }

  addEducation(): void {
    const education: EducationData = { type: 'DIPLOMA', title: 'NOUVEAU DIPLÔME', date: null, visible: true };
    this.doc!.educations.push(education);
    this.changed();
  }

  /** Période d'une expérience pour l'en-tête du panneau : « 10/2020 – aujourd'hui ». */
  period(e: ExperienceData): string {
    return `${monthLabel(e.start)} – ${e.end ? monthLabel(e.end) : 'aujourd\'hui'}`;
  }

  /** Les champs numériques vides doivent valoir null, pas "". */
  setTeamSize(e: ExperienceData, value: string | number | null): void {
    const n = value === null || value === '' ? null : Number(value);
    e.teamSize = n !== null && Number.isFinite(n) ? n : null;
    this.changed();
  }

  setCurrentJob(e: ExperienceData, current: boolean): void {
    e.end = current ? null : currentMonth();
    this.changed();
  }
}

function currentMonth(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
}

function monthLabel(ym: string | null | undefined): string {
  if (!ym || !/^\d{4}-\d{2}$/.test(ym)) {
    return '?';
  }
  return `${ym.substring(5)}/${ym.substring(0, 4)}`;
}
