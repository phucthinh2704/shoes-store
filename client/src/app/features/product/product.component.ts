import { Component, OnDestroy, OnInit, signal } from '@angular/core';
import { TitleCasePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Product, ProductVariant } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({ selector:'app-product',standalone:true,imports:[RouterLink,TitleCasePipe],templateUrl:'./product.component.html',styleUrl:'./product.component.css' })
export class ProductComponent implements OnInit,OnDestroy {
  readonly product=signal<Product|null>(null);readonly loading=signal(true);readonly error=signal('');readonly selected=signal<ProductVariant|null>(null);readonly quantity=signal(1);readonly adding=signal(false);readonly activeImage=signal(0);readonly sizeGuideOpen=signal(false);
  private routeSubscription?:Subscription;
  constructor(private readonly route:ActivatedRoute,private readonly api:ApiService,private readonly auth:AuthService,private readonly toast:ToastService){}
  ngOnInit():void{this.routeSubscription=this.route.paramMap.subscribe(params=>{const key=params.get('slug')||'';void this.load(key);});}
  ngOnDestroy():void{this.routeSubscription?.unsubscribe();}
  async load(key:string):Promise<void>{this.loading.set(true);this.error.set('');try{const item=await this.api.product(key);this.product.set(item);this.selected.set(item.variants.find(v=>v.isActive&&v.stock>0)||item.variants[0]||null);}catch(e){this.error.set(e instanceof Error?e.message:'Không tìm thấy sản phẩm.');}finally{this.loading.set(false);}}
  sizes():string[]{return [...new Set(this.product()?.variants.map(v=>v.size)||[])];}
  colorHex(color:string):string{return this.product()?.variants.find(v=>v.color===color)?.colorHex||'#b7aa95';}
  variantForSize(size:string):ProductVariant|undefined{return this.product()?.variants.find(v=>v.size===size&&v.color===this.selected()?.color&&v.isActive)||this.product()?.variants.find(v=>v.size===size&&v.isActive);}
  colors():string[]{return [...new Set(this.product()?.variants.filter(v=>v.isActive).map(v=>v.color)||[])];}
  chooseSize(size:string):void{const next=this.variantForSize(size);if(next)this.selected.set(next);}
  chooseColor(color:string):void{const next=this.product()?.variants.find(v=>v.color===color&&v.size===this.selected()?.size&&v.isActive)||this.product()?.variants.find(v=>v.color===color&&v.isActive);if(next)this.selected.set(next);}
  closeSizeGuide():void{this.sizeGuideOpen.set(false);}
  image():string{return this.product()?.images?.[this.activeImage()]?.url||'/assets/shoe-placeholder.svg';}
  changeQuantity(delta:number):void{this.quantity.set(Math.max(1,Math.min(99,this.quantity()+delta)));}
  money(value:number):string{return new Intl.NumberFormat('vi-VN',{style:'currency',currency:'VND',maximumFractionDigits:0}).format(value||0);}
  async add():Promise<void>{const product=this.product(),variant=this.selected();if(!product||!variant)return;if(!this.auth.user()){this.toast.show('Đăng nhập để thêm sản phẩm vào giỏ.','error');return;}if(variant.stock<this.quantity()){this.toast.show('Số lượng vượt quá tồn kho hiện tại.','error');return;}this.adding.set(true);try{await this.api.addCart(product._id,variant._id,this.quantity());this.toast.show('Đã thêm vào giỏ hàng.');}catch(e){this.toast.show(e instanceof Error?e.message:'Không thêm được sản phẩm.','error');}finally{this.adding.set(false);}}
  async save():Promise<void>{const product=this.product();if(!product)return;if(!this.auth.user()){this.toast.show('Đăng nhập để lưu sản phẩm yêu thích.','error');return;}try{await this.api.addWishlist(product._id);this.toast.show('Đã lưu vào danh sách yêu thích.');}catch(e){this.toast.show(e instanceof Error?e.message:'Không lưu được sản phẩm.','error');}}
}
