import { Component, effect, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterOutlet } from '@angular/router';
import { ApiService } from './core/api.service';
import { AuthService } from './core/auth.service';
import { ToastService } from './core/toast.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  readonly authOpen = signal(false);
  readonly registering = signal(false);
  readonly authError = signal('');
  readonly cartCount = signal(0);
  readonly busy = signal(false);
  email = '';
  password = '';
  name = '';
  phone = '';
  readonly theme = signal<'light' | 'dark'>(localStorage.getItem('sole.theme.v1') === 'dark' ? 'dark' : 'light');

  constructor(readonly auth: AuthService, private readonly api: ApiService, readonly toast: ToastService) {
    this.applyTheme();
    effect(() => {
      if (this.auth.loginPrompt()) { this.openAuth(); this.auth.loginPrompt.set(false); }
      const user = this.auth.user();
      this.auth.cartRevision();
      if (!user) { this.cartCount.set(0); return; }
      void this.api.cart().then(cart => this.cartCount.set(cart.itemCount)).catch(() => this.cartCount.set(0));
    });
  }

  openAuth(): void { this.authError.set(''); this.authOpen.set(true); }
  closeAuth(): void { this.authOpen.set(false); this.authError.set(''); }
  toggleTheme(): void { this.theme.set(this.theme() === 'light' ? 'dark' : 'light'); this.applyTheme(); }
  async submitAuth(event: Event): Promise<void> {
    event.preventDefault(); this.busy.set(true); this.authError.set('');
    try {
      if (this.registering()) await this.auth.register(this.name, this.email, this.password, this.phone);
      else await this.auth.login(this.email, this.password);
      this.closeAuth(); this.password = ''; this.toast.show(this.registering() ? 'Tài khoản đã được tạo.' : 'Chào mừng bạn quay lại.');
    } catch (error) { this.authError.set(error instanceof Error ? error.message : 'Không thể đăng nhập.'); }
    finally { this.busy.set(false); }
  }
  async logout(): Promise<void> { await this.auth.logout(); this.toast.show('Bạn đã đăng xuất.'); }
  private applyTheme(): void {
    document.documentElement.dataset['theme'] = this.theme();
    document.documentElement.style.colorScheme = this.theme();
    localStorage.setItem('sole.theme.v1', this.theme());
  }
}
