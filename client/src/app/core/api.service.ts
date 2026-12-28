import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';
import { Address, Cart, Category, Envelope, Order, Page, Product, User } from './models';

const API = '/api/v1';
const query = (params: Record<string, unknown> = {}) => {
  const value = new URLSearchParams();
  for (const [key, item] of Object.entries(params)) if (item !== undefined && item !== null && item !== '') value.set(key, String(item));
  const result = value.toString();
  return result ? `?${result}` : '';
};

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private readonly http: HttpClient, private readonly auth: AuthService) {}

  health() { return this.send<{ status: string; database: string }>('GET', '/health'); }
  categories() { return this.send<Category[]>('GET', '/categories'); }
  products(params: Record<string, unknown> = {}) { return this.send<Page<Product>>('GET', `/products${query(params)}`, undefined, false, true); }
  product(key: string) { return this.send<Product>('GET', `/products/${encodeURIComponent(key)}`); }
  adminProducts(params: Record<string, unknown> = {}) { return this.send<Page<Product>>('GET', `/products/admin/list${query(params)}`, undefined, true, true); }

  cart() { return this.send<Cart>('GET', '/cart', undefined, true); }
  async addCart(productId: string, variantId: string, quantity = 1) { const result=await this.send<Cart>('POST', '/cart/items', { productId, variantId, quantity }, true);this.auth.cartChanged();return result; }
  async updateCart(variantId: string, quantity: number) { const result=await this.send<Cart>('PATCH', `/cart/items/${encodeURIComponent(variantId)}`, { quantity }, true);this.auth.cartChanged();return result; }
  async removeCart(variantId: string) { const result=await this.send<Cart>('DELETE', `/cart/items/${encodeURIComponent(variantId)}`, undefined, true);this.auth.cartChanged();return result; }
  wishlist() { return this.send<Product[]>('GET', '/wishlist', undefined, true); }
  addWishlist(productId: string) { return this.send<Product[]>('POST', '/wishlist', { productId }, true); }
  removeWishlist(productId: string) { return this.send<Product[]>('DELETE', `/wishlist/${encodeURIComponent(productId)}`, undefined, true); }

  profile() { return this.send<User & { addresses: Address[] }>('GET', '/users/me', undefined, true); }
  updateProfile(body: Partial<User>) { return this.send<User>('PATCH', '/users/me', body, true); }
  addAddress(body: Partial<Address>) { return this.send<Address>('POST', '/users/me/addresses', body, true); }
  deleteAddress(id: string) { return this.send<{ deleted: boolean }>('DELETE', `/users/me/addresses/${id}`, undefined, true); }

  orders(params: Record<string, unknown> = {}) { return this.send<Page<Order>>('GET', `/orders${query(params)}`, undefined, true, true); }
  order(id: string) { return this.send<Order>('GET', `/orders/${encodeURIComponent(id)}`, undefined, true); }
  async checkout(body: Record<string, unknown>) { const result=await this.send<Order>('POST', '/orders', body, true, false, { 'Idempotency-Key': crypto.randomUUID() });this.auth.cartChanged();return result; }
  cancelOrder(id: string) { return this.send<Order>('PATCH', `/orders/${id}/cancel`, {}, true); }
  previewCoupon(code: string) { return this.send<{ code: string; discountAmount: number }>('POST', '/coupons/validate', { code }, true); }

  dashboard() { return this.send<Record<string, unknown>>('GET', '/admin/dashboard', undefined, true); }
  adminOrders(params: Record<string, unknown> = {}) { return this.send<Page<Order>>('GET', `/orders/admin/list${query(params)}`, undefined, true, true); }
  updateOrderStatus(id: string, status: string, note = '') { return this.send<Order>('PATCH', `/orders/admin/${id}/status`, { status, note }, true); }
  adminCategories(params: Record<string, unknown> = {}) { return this.send<Page<Category>>('GET', `/categories/admin/list${query(params)}`, undefined, true, true); }
  adminCoupons(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/coupons/admin/list${query(params)}`, undefined, true, true); }
  disableCoupon(id: string) { return this.send<Record<string, unknown>>('DELETE', `/coupons/${id}`, undefined, true); }
  adminCustomers(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/admin/customers${query(params)}`, undefined, true, true); }
  updateCustomer(id: string, body: Record<string, unknown>) { return this.send<Record<string, unknown>>('PATCH', `/admin/users/${id}`, body, true); }
  adminReviews(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/reviews/admin/list${query(params)}`, undefined, true, true); }
  moderateReview(id: string, status: string, moderationNote = '') { return this.send<Record<string, unknown>>('PATCH', `/reviews/admin/${id}`, { status, moderationNote }, true); }
  inventoryMovements(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/inventory/movements${query(params)}`, undefined, true, true); }
  adjustInventory(productId: string, variantId: string, delta: number, reason: string) { return this.send<Record<string, unknown>>('POST', `/inventory/products/${productId}/variants/${variantId}/adjust`, { delta, reason }, true); }
  adminConversations(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/chat/admin/conversations${query(params)}`, undefined, true, true); }
  adminMessages(conversationId: string, params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/chat/admin/conversations/${conversationId}/messages${query(params)}`, undefined, true, true); }
  sendAdminMessage(conversationId: string, content: string) { return this.send<Record<string, unknown>>('POST', `/chat/admin/conversations/${conversationId}/messages`, { content }, true); }
  markAdminRead(conversationId: string) { return this.send<Record<string, unknown>>('PATCH', `/chat/admin/conversations/${conversationId}/read`, {}, true); }
  updateConversationStatus(id: string, status: string) { return this.send<Record<string, unknown>>('PATCH', `/chat/admin/conversations/${id}/status`, { status }, true); }
  chatMine() { return this.send<Record<string, unknown> | null>('GET', '/chat/me', undefined, true); }
  createChat() { return this.send<Record<string, unknown>>('POST', '/chat/me', {}, true); }
  chatMessages(params: Record<string, unknown> = {}) { return this.send<Page<Record<string, unknown>>>('GET', `/chat/me/messages${query(params)}`, undefined, true, true); }
  sendChat(content: string) { return this.send<Record<string, unknown>>('POST', '/chat/me/messages', { content }, true); }
  markChatRead(id: string) { return this.send<Record<string, unknown>>('PATCH', `/chat/me/${id}/read`, {}, true); }

  private async send<T>(method: string, path: string, body?: unknown, authenticated = false, paged = false, extraHeaders: Record<string, string> = {}): Promise<T> {
    if (authenticated && !await this.auth.ensureToken()) throw new Error('Vui lòng đăng nhập để tiếp tục.');
    const run = async () => {
      let headers = new HttpHeaders({ Accept: 'application/json', ...extraHeaders });
      const token = authenticated ? this.auth.token() : null;
      if (token) headers = headers.set('Authorization', `Bearer ${token}`);
      const response = await firstValueFrom(this.http.request<Envelope<T>>(method, `${API}${path}`, { body, headers, withCredentials: true }));
      if (!paged) return response.data;
      const meta = response.meta as { pagination?: Page<T>['pagination'] } | undefined;
      return { items: response.data, pagination: meta?.pagination } as T;
    };
    try { return await run(); }
    catch (error) {
      if (authenticated && error instanceof HttpErrorResponse && error.status === 401 && !path.startsWith('/auth/')) {
        try { await this.auth.refresh(); return await run(); } catch { this.auth.clear(); }
      }
      throw error;
    }
  }
}
