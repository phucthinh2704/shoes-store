import { HttpClient } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Envelope, User } from './models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly user = signal<User | null>(null);
  readonly ready = signal(false);
  readonly loginPrompt = signal(false);
  readonly cartRevision = signal(0);
  private readonly accessToken = signal<string | null>(null);
  private refreshPromise: Promise<boolean> | null = null;

  constructor(private readonly http: HttpClient) {}

  token(): string | null { return this.accessToken(); }
  requestLogin(): void { this.loginPrompt.set(true); }
  cartChanged(): void { this.cartRevision.update(value => value + 1); }

  async restore(): Promise<void> {
    try { await this.refresh(); } catch { this.clear(); }
    finally { this.ready.set(true); }
  }

  async ensureToken(): Promise<boolean> {
    if (this.accessToken()) return true;
    try { return await this.refresh(); } catch { return false; }
  }

  async login(email: string, password: string): Promise<User> {
    const response = await firstValueFrom(this.http.post<Envelope<{ user: User; accessToken: string }>>(`${API}/auth/login`, { email, password }, { withCredentials: true }));
    this.accept(response.data);
    return response.data.user;
  }

  async register(name: string, email: string, password: string, phone = ''): Promise<User> {
    const response = await firstValueFrom(this.http.post<Envelope<{ user: User; accessToken: string }>>(`${API}/auth/register`, { name, email, password, phone }, { withCredentials: true }));
    this.accept(response.data);
    return response.data.user;
  }

  async logout(): Promise<void> {
    try { await firstValueFrom(this.http.post(`${API}/auth/logout`, {}, { withCredentials: true })); }
    finally { this.clear(); }
  }

  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    const response = await firstValueFrom(this.http.post<Envelope<{ user: User; accessToken: string }>>(`${API}/auth/change-password`, { currentPassword, newPassword }, { withCredentials: true, headers: { Authorization: `Bearer ${this.accessToken() ?? ''}` } }));
    this.accept(response.data);
  }

  async refresh(): Promise<boolean> {
    if (this.refreshPromise) return this.refreshPromise;
    this.refreshPromise = firstValueFrom(this.http.post<Envelope<{ user: User; accessToken: string }>>(`${API}/auth/refresh`, {}, { withCredentials: true }))
      .then(response => { this.accept(response.data); return true; })
      .finally(() => { this.refreshPromise = null; });
    return this.refreshPromise;
  }

  clear(): void { this.accessToken.set(null); this.user.set(null); }
  private accept(credentials: { user: User; accessToken: string }): void { this.accessToken.set(credentials.accessToken); this.user.set(credentials.user); }
}
