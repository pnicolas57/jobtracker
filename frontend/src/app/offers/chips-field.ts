import { COMMA, ENTER, SEMICOLON } from '@angular/cdk/keycodes';
import { Component, input, model } from '@angular/core';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';

/** Liste de textes saisie en étiquettes (Entrée, virgule ou point-virgule pour valider). */
@Component({
  selector: 'app-chips-field',
  imports: [MatFormFieldModule, MatChipsModule, MatIconModule],
  template: `
    <mat-form-field class="full" subscriptSizing="dynamic">
      <mat-label>{{ label() }}</mat-label>
      <mat-chip-grid #grid [attr.aria-label]="label()">
        @for (v of values(); track v) {
          <mat-chip-row (removed)="remove(v)">
            {{ v }}
            <button matChipRemove [attr.aria-label]="'Retirer ' + v"><mat-icon>cancel</mat-icon></button>
          </mat-chip-row>
        }
        <input [placeholder]="placeholder()" [matChipInputFor]="grid"
               [matChipInputSeparatorKeyCodes]="separators" [matChipInputAddOnBlur]="true"
               (matChipInputTokenEnd)="add($event)">
      </mat-chip-grid>
      @if (hint()) {
        <mat-hint>{{ hint() }}</mat-hint>
      }
    </mat-form-field>
  `,
  styles: `.full { width: 100%; }`,
})
export class ChipsField {
  readonly label = input.required<string>();
  readonly placeholder = input('');
  readonly hint = input('');
  readonly values = model<string[]>([]);

  protected readonly separators = [ENTER, COMMA, SEMICOLON] as const;

  add(event: MatChipInputEvent): void {
    const value = event.value.trim();
    if (value && !this.values().some((v) => v.toLowerCase() === value.toLowerCase())) {
      this.values.set([...this.values(), value]);
    }
    event.chipInput.clear();
  }

  remove(value: string): void {
    this.values.set(this.values().filter((v) => v !== value));
  }
}
