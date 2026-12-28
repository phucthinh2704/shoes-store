import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Address, Cart } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({selector:'app-cart',standalone:true,imports:[FormsModule,RouterLink],templateUrl:'./cart.component.html',styleUrl:'./cart.component.css'})
export class CartComponent implements OnInit {
  readonly cart=signal<Cart|null>(null);readonly profile=signal<{addresses:Address[]}|null>(null);readonly loading=signal(true);readonly busy=signal(false);readonly selectedAddressId=signal('');readonly addressMode=signal<'saved'|'new'>('saved');readonly coupon=signal<{code:string;discountAmount:number}|null>(null);readonly couponCode=signal('');readonly error=signal('');
  shipping={recipientName:'',phone:'',line1:'',line2:'',ward:'',district:'',city:'',country:'Vietnam',postalCode:'',note:''};
  constructor(private readonly api:ApiService,readonly auth:AuthService,private readonly router:Router,private readonly toast:ToastService){}
  ngOnInit():void{void this.load();}
  async load():Promise<void>{if(!this.auth.user()){this.loading.set(false);return;}this.loading.set(true);try{const [cart,profile]=await Promise.all([this.api.cart(),this.api.profile()]);this.cart.set(cart);this.profile.set(profile);const defaultAddress=profile.addresses.find(a=>a.isDefault)||profile.addresses[0];if(defaultAddress)this.selectedAddressId.set(defaultAddress._id);else this.addressMode.set('new');}catch(e){this.error.set(e instanceof Error?e.message:'Không tải được giỏ hàng.');}finally{this.loading.set(false);}}
  money(value:number):string{return new Intl.NumberFormat('vi-VN',{style:'currency',currency:'VND',maximumFractionDigits:0}).format(value||0);}
  progress():number{const bag=this.cart();return bag?.freeShippingThreshold?Math.min(100,bag.subtotal/bag.freeShippingThreshold*100):100;}
  total():number{const c=this.cart();return Math.max(0,(c?.subtotal||0)-(this.coupon()?.discountAmount||0)+(c?.shippingFee||0));}
  async change(item:Cart['items'][number],delta:number):Promise<void>{try{this.cart.set(await this.api.updateCart(item.variant.id||item.variant._id,Math.max(1,item.quantity+delta)));this.coupon.set(null);}catch(e){this.toast.show(e instanceof Error?e.message:'Không cập nhật được số lượng.','error');}}
  async remove(item:Cart['items'][number]):Promise<void>{try{this.cart.set(await this.api.removeCart(item.variant.id||item.variant._id));this.coupon.set(null);}catch(e){this.toast.show(e instanceof Error?e.message:'Không xóa được sản phẩm.','error');}}
  async applyCoupon():Promise<void>{try{this.coupon.set(await this.api.previewCoupon(this.couponCode().trim()));this.toast.show('Mã giảm giá đã được áp dụng.');}catch(e){this.coupon.set(null);this.toast.show(e instanceof Error?e.message:'Mã giảm giá không hợp lệ.','error');}}
  async checkout(event:Event):Promise<void>{event.preventDefault();if(!this.cart()?.items.length)return;const shippingAddress=this.addressMode()==='new'?this.shipping:null;if(shippingAddress&&(!shippingAddress.recipientName||!shippingAddress.phone||!shippingAddress.line1||!shippingAddress.ward||!shippingAddress.district||!shippingAddress.city)){this.toast.show('Vui lòng điền đầy đủ địa chỉ giao hàng.','error');return;}this.busy.set(true);try{const form=event.target as HTMLFormElement;const paymentMethod=(new FormData(form).get('paymentMethod')||'cash_on_delivery').toString();const note=(new FormData(form).get('orderNote')||'').toString();const order=await this.api.checkout({...(shippingAddress?{shippingAddress}:{addressId:this.selectedAddressId()}),paymentMethod,note,...(this.coupon()?{couponCode:this.coupon()?.code}:{})});this.toast.show(`Đặt hàng thành công · ${order.orderNumber}`);await this.router.navigate(['/orders',order._id]);}catch(e){this.toast.show(e instanceof Error?e.message:'Đặt hàng chưa thành công.','error');await this.load();}finally{this.busy.set(false);}}
  requestLogin():void{this.auth.requestLogin();}
}
