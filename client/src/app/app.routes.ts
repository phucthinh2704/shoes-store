import { Routes } from '@angular/router';
import { CatalogComponent } from './features/catalog/catalog.component';
import { ProductComponent } from './features/product/product.component';
import { CartComponent } from './features/cart/cart.component';
import { WorkspaceComponent } from './features/workspace/workspace.component';
import { SupportComponent } from './features/chat/support.component';

export const routes: Routes = [
  { path: '', component: CatalogComponent, title: 'Sole Studio · Cửa hàng' },
  { path: 'products/:slug', component: ProductComponent, title: 'Sole Studio · Sản phẩm' },
  { path: 'cart', component: CartComponent, title: 'Sole Studio · Giỏ hàng' },
  { path: 'wishlist', component: WorkspaceComponent, data: { mode: 'wishlist' }, title: 'Sole Studio · Đã lưu' },
  { path: 'account', component: WorkspaceComponent, data: { mode: 'account' }, title: 'Sole Studio · Tài khoản' },
  { path: 'orders', component: WorkspaceComponent, data: { mode: 'orders' }, title: 'Sole Studio · Đơn hàng' },
  { path: 'orders/:id', component: WorkspaceComponent, data: { mode: 'orders' }, title: 'Sole Studio · Chi tiết đơn hàng' },
  { path: 'admin', component: WorkspaceComponent, data: { mode: 'admin' }, title: 'Sole Studio · Quản trị' },
  { path: 'support', component: SupportComponent, title: 'Sole Studio · Hỗ trợ' },
  { path: '**', redirectTo: '' }
];
