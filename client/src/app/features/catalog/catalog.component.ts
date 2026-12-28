import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Category, Product } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-catalog', standalone: true, imports: [FormsModule, RouterLink],
  templateUrl: './catalog.component.html', styleUrl: './catalog.component.css'
})
export class CatalogComponent implements OnInit {
  readonly products = signal<Product[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly searchText = signal('');
  readonly categoryId = signal('');
  readonly sort = signal('newest');
  readonly adding = signal('');
  readonly saved = signal(new Set<string>());
  constructor(private readonly api: ApiService, readonly auth: AuthService, private readonly toast: ToastService) {}
  ngOnInit(): void {
    void this.api.categories().then(rows => this.categories.set(rows)).catch(() => undefined);
    void this.load();
    if (this.auth.user()) void this.api.wishlist().then(rows => this.saved.set(new Set(rows.map(item => item._id)))).catch(() => undefined);
  }
  async load(): Promise<void> {
    this.loading.set(true); this.error.set('');
    try {
      const result = await this.api.products({ page: 1, limit: 24, q: this.searchText(), category: this.categoryId(), sort: this.sort() });
      this.products.set(result.items);
    } catch (error) { this.error.set(error instanceof Error ? error.message : 'Không tải được sản phẩm.'); }
    finally { this.loading.set(false); }
  }
  search(): void { void this.load(); }
  chooseCategory(id: string): void { this.categoryId.set(id); void this.load(); }
  image(product: Product): string { return product.images?.[0]?.url || '/assets/shoe-placeholder.svg'; }
  money(value: number): string { return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(value || 0); }
  async add(product: Product): Promise<void> {
    if (!this.auth.user()) { this.toast.show('Đăng nhập để thêm sản phẩm vào giỏ.', 'error'); return; }
    const variant = product.variants.find(item => item.isActive && item.stock > 0);
    if (!variant) { this.toast.show('Sản phẩm đang tạm hết hàng.', 'error'); return; }
    this.adding.set(product._id);
    try { await this.api.addCart(product._id, variant._id); this.toast.show('Đã thêm vào giỏ hàng.'); }
    catch (error) { this.toast.show(error instanceof Error ? error.message : 'Không thêm được sản phẩm.', 'error'); }
    finally { this.adding.set(''); }
  }
  async toggleSaved(product: Product): Promise<void> {
    if (!this.auth.user()) { this.toast.show('Đăng nhập để lưu sản phẩm yêu thích.', 'error'); return; }
    const next = new Set(this.saved());
    try {
      if (next.has(product._id)) { await this.api.removeWishlist(product._id); next.delete(product._id); this.toast.show('Đã bỏ khỏi danh sách yêu thích.'); }
      else { await this.api.addWishlist(product._id); next.add(product._id); this.toast.show('Đã lưu vào danh sách yêu thích.'); }
      this.saved.set(next);
    } catch (error) { this.toast.show(error instanceof Error ? error.message : 'Không cập nhật được danh sách.', 'error'); }
  }
}
