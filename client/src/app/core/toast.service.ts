import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly message = signal('');
  readonly kind = signal<'success' | 'error'>('success');
  private timer: ReturnType<typeof setTimeout> | undefined;
  show(message: string, kind: 'success' | 'error' = 'success'): void {
    this.message.set(message); this.kind.set(kind);
    if (this.timer) clearTimeout(this.timer);
    this.timer = setTimeout(() => this.message.set(''), 3200);
  }
}
