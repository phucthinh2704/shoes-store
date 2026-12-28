export interface Category {
  _id: string;
  name: string;
  slug: string;
  description?: string;
  imageUrl?: string;
  isActive?: boolean;
  sortOrder?: number;
}

export interface ProductImage { url: string; alt?: string; }
export interface ProductVariant {
  _id: string;
  id?: string;
  sku: string;
  size: string;
  color: string;
  colorHex?: string;
  price: number;
  compareAtPrice?: number | null;
  stock: number;
  isActive: boolean;
}
export interface Product {
  _id: string;
  name: string;
  slug: string;
  shortDescription?: string;
  description: string;
  brand: string;
  category: Category;
  gender: string;
  tags: string[];
  images: ProductImage[];
  variants: ProductVariant[];
  status: string;
  featured: boolean;
  minPrice: number;
  maxPrice: number;
  ratingAverage: number;
  ratingCount: number;
  soldCount: number;
}

export interface User {
  _id: string;
  name: string;
  email: string;
  phone?: string;
  role: 'customer' | 'admin';
  isActive?: boolean;
  addresses?: Address[];
}
export interface Address {
  _id: string;
  label: string;
  recipientName: string;
  phone: string;
  line1: string;
  line2?: string;
  ward: string;
  district: string;
  city: string;
  country?: string;
  postalCode?: string;
  note?: string;
  isDefault: boolean;
}
export interface Cart {
  items: Array<{ product: Product; variant: ProductVariant & { id?: string }; quantity: number; lineTotal: number; available?: boolean }>;
  itemCount: number;
  subtotal: number;
  shippingFee: number;
  freeShippingThreshold: number;
  amountToFreeShipping: number;
}
export interface Order {
  _id: string;
  orderNumber: string;
  status: string;
  paymentStatus: string;
  paymentMethod: string;
  total: number;
  createdAt: string;
  items: Array<{ productName: string; productSlug: string; image: string; size: string; color: string; unitPrice: number; quantity: number; lineTotal: number }>;
  shippingAddress: Address;
}

export interface Page<T> { items: T[]; pagination: { page: number; limit: number; total: number; pages: number; hasNextPage: boolean; hasPreviousPage: boolean }; }
export interface Envelope<T> { success: boolean; data: T; meta?: Record<string, unknown>; }
