import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { errorMessage } from './errors';

@Injectable({ providedIn: 'root' })
export class NotifyService {
  private readonly snackBar = inject(MatSnackBar);

  ok(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 3000 });
  }

  error(err: unknown): void {
    this.snackBar.open(typeof err === 'string' ? err : errorMessage(err), 'Fermer', { duration: 8000 });
  }
}
