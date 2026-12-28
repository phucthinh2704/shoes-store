CREATE TABLE categories (
  id varchar(24) PRIMARY KEY,
  name varchar(100) NOT NULL,
  slug varchar(120) NOT NULL UNIQUE,
  description varchar(1000) NOT NULL DEFAULT '',
  image_url varchar(2048) NOT NULL DEFAULT '',
  parent_category_id varchar(24) NULL REFERENCES categories(id) DEFERRABLE INITIALLY DEFERRED,
  sort_order integer NOT NULL DEFAULT 0,
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_categories_parent_active_sort ON categories(parent_category_id, is_active, sort_order);

CREATE TABLE users (
  id varchar(24) PRIMARY KEY,
  name varchar(100) NOT NULL,
  email varchar(254) NOT NULL UNIQUE,
  password_hash varchar(100) NOT NULL,
  phone varchar(20) NOT NULL DEFAULT '',
  role varchar(20) NOT NULL DEFAULT 'customer' CHECK (role IN ('customer','admin')),
  is_active boolean NOT NULL DEFAULT true,
  token_version integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_users_role_created ON users(role, created_at DESC);

CREATE TABLE user_addresses (
  id varchar(24) PRIMARY KEY,
  user_id varchar(24) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  label varchar(40) NOT NULL DEFAULT 'Nhà riêng',
  recipient_name varchar(100) NOT NULL,
  phone varchar(20) NOT NULL,
  line1 varchar(160) NOT NULL,
  line2 varchar(160) NOT NULL DEFAULT '',
  ward varchar(100) NOT NULL,
  district varchar(100) NOT NULL,
  city varchar(100) NOT NULL,
  country varchar(80) NOT NULL DEFAULT 'Vietnam',
  postal_code varchar(20) NOT NULL DEFAULT '',
  note varchar(200) NOT NULL DEFAULT '',
  is_default boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_user_addresses_user ON user_addresses(user_id);
CREATE UNIQUE INDEX uq_user_default_address ON user_addresses(user_id) WHERE is_default;

CREATE TABLE products (
  id varchar(24) PRIMARY KEY,
  name varchar(160) NOT NULL,
  slug varchar(140) NOT NULL UNIQUE,
  short_description varchar(300) NOT NULL DEFAULT '',
  description text NOT NULL,
  brand varchar(80) NOT NULL,
  category_id varchar(24) NOT NULL REFERENCES categories(id),
  gender varchar(20) NOT NULL DEFAULT 'unisex' CHECK (gender IN ('men','women','unisex','kids')),
  tags jsonb NOT NULL DEFAULT '[]'::jsonb,
  images jsonb NOT NULL DEFAULT '[]'::jsonb,
  status varchar(20) NOT NULL DEFAULT 'draft' CHECK (status IN ('draft','active','archived')),
  featured boolean NOT NULL DEFAULT false,
  min_price bigint NOT NULL DEFAULT 0,
  max_price bigint NOT NULL DEFAULT 0,
  rating_average numeric(4,2) NOT NULL DEFAULT 0,
  rating_count integer NOT NULL DEFAULT 0,
  sold_count integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_status_category_created ON products(status, category_id, created_at DESC);
CREATE INDEX idx_products_status_featured_created ON products(status, featured, created_at DESC);
CREATE INDEX idx_products_search ON products USING gin (to_tsvector('simple', name || ' ' || brand || ' ' || description));

CREATE TABLE product_variants (
  id varchar(24) PRIMARY KEY,
  product_id varchar(24) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
  sku varchar(40) NOT NULL UNIQUE,
  size varchar(10) NOT NULL,
  color varchar(50) NOT NULL,
  color_hex varchar(7) NOT NULL DEFAULT '',
  price bigint NOT NULL CHECK (price >= 0),
  compare_at_price bigint NULL,
  stock integer NOT NULL DEFAULT 0 CHECK (stock >= 0),
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_product_variants_product_active ON product_variants(product_id, is_active);

CREATE TABLE carts (
  id varchar(24) PRIMARY KEY,
  user_id varchar(24) NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE cart_items (
  cart_id varchar(24) NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
  product_id varchar(24) NOT NULL REFERENCES products(id),
  variant_id varchar(24) NOT NULL REFERENCES product_variants(id),
  quantity integer NOT NULL CHECK (quantity BETWEEN 1 AND 99),
  PRIMARY KEY(cart_id, variant_id)
);

CREATE TABLE wishlists (
  id varchar(24) PRIMARY KEY,
  user_id varchar(24) NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE wishlist_items (
  wishlist_id varchar(24) NOT NULL REFERENCES wishlists(id) ON DELETE CASCADE,
  product_id varchar(24) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
  position integer NOT NULL DEFAULT 0,
  PRIMARY KEY(wishlist_id, product_id)
);

CREATE TABLE coupons (
  id varchar(24) PRIMARY KEY,
  code varchar(32) NOT NULL UNIQUE,
  discount_type varchar(20) NOT NULL CHECK (discount_type IN ('percentage','fixed')),
  value integer NOT NULL CHECK (value > 0),
  min_subtotal bigint NOT NULL DEFAULT 0,
  max_discount bigint NULL,
  usage_limit integer NULL,
  per_user_limit integer NOT NULL DEFAULT 1,
  usage_count integer NOT NULL DEFAULT 0,
  starts_at timestamptz NOT NULL,
  expires_at timestamptz NOT NULL,
  product_ids jsonb NOT NULL DEFAULT '[]'::jsonb,
  category_ids jsonb NOT NULL DEFAULT '[]'::jsonb,
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CHECK (starts_at < expires_at)
);
CREATE TABLE coupon_redemptions (
  coupon_id varchar(24) NOT NULL REFERENCES coupons(id),
  user_id varchar(24) NOT NULL REFERENCES users(id),
  order_id varchar(24) NOT NULL UNIQUE,
  created_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY(coupon_id,user_id,order_id)
);

CREATE TABLE refresh_sessions (
  id varchar(24) PRIMARY KEY,
  user_id varchar(24) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  token_hash varchar(128) NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL,
  revoked_at timestamptz NULL,
  user_agent varchar(300) NOT NULL DEFAULT '',
  ip_address varchar(80) NOT NULL DEFAULT '',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_user_revoked ON refresh_sessions(user_id, revoked_at);

CREATE TABLE orders (
  id varchar(24) PRIMARY KEY,
  order_number varchar(80) NOT NULL UNIQUE,
  user_id varchar(24) NOT NULL REFERENCES users(id),
  recipient_name varchar(100) NOT NULL,
  phone varchar(20) NOT NULL,
  line1 varchar(160) NOT NULL,
  line2 varchar(160) NOT NULL DEFAULT '',
  ward varchar(100) NOT NULL,
  district varchar(100) NOT NULL,
  city varchar(100) NOT NULL,
  country varchar(80) NOT NULL DEFAULT 'Vietnam',
  postal_code varchar(20) NOT NULL DEFAULT '',
  address_note varchar(200) NOT NULL DEFAULT '',
  subtotal bigint NOT NULL CHECK (subtotal >= 0),
  shipping_fee bigint NOT NULL CHECK (shipping_fee >= 0),
  discount_amount bigint NOT NULL CHECK (discount_amount >= 0),
  total bigint NOT NULL CHECK (total >= 0),
  currency varchar(3) NOT NULL DEFAULT 'VND',
  coupon_id varchar(24) NULL REFERENCES coupons(id),
  coupon_code varchar(32) NOT NULL DEFAULT '',
  payment_method varchar(30) NOT NULL CHECK (payment_method IN ('cash_on_delivery','bank_transfer')),
  payment_status varchar(20) NOT NULL CHECK (payment_status IN ('unpaid','pending','paid','failed','refunded')),
  status varchar(20) NOT NULL CHECK (status IN ('placed','confirmed','processing','shipped','delivered','cancelled')),
  note varchar(500) NOT NULL DEFAULT '',
  idempotency_key varchar(100) NULL,
  shipped_at timestamptz NULL,
  delivered_at timestamptz NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_orders_user_created ON orders(user_id, created_at DESC);
CREATE INDEX idx_orders_status_created ON orders(status, created_at DESC);
CREATE UNIQUE INDEX uq_orders_idempotency ON orders(user_id, idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE order_items (
  order_id varchar(24) NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  position integer NOT NULL,
  product_id varchar(24) NOT NULL REFERENCES products(id),
  variant_id varchar(24) NOT NULL REFERENCES product_variants(id),
  sku varchar(40) NOT NULL,
  product_name varchar(160) NOT NULL,
  product_slug varchar(140) NOT NULL,
  image varchar(2048) NOT NULL DEFAULT '',
  size varchar(10) NOT NULL,
  color varchar(50) NOT NULL,
  unit_price bigint NOT NULL,
  quantity integer NOT NULL,
  line_total bigint NOT NULL,
  PRIMARY KEY(order_id, position)
);
CREATE TABLE order_status_history (
  order_id varchar(24) NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  position integer NOT NULL,
  status varchar(20) NOT NULL,
  note varchar(500) NOT NULL DEFAULT '',
  changed_by varchar(24) NULL REFERENCES users(id),
  changed_at timestamptz NOT NULL,
  PRIMARY KEY(order_id, position)
);
CREATE TABLE order_payment_history (
  order_id varchar(24) NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  position integer NOT NULL,
  status varchar(20) NOT NULL,
  note varchar(500) NOT NULL DEFAULT '',
  changed_by varchar(24) NULL REFERENCES users(id),
  changed_at timestamptz NOT NULL,
  PRIMARY KEY(order_id, position)
);

CREATE TABLE reviews (
  id varchar(24) PRIMARY KEY,
  product_id varchar(24) NOT NULL REFERENCES products(id),
  user_id varchar(24) NOT NULL REFERENCES users(id),
  order_id varchar(24) NOT NULL REFERENCES orders(id),
  rating integer NOT NULL CHECK (rating BETWEEN 1 AND 5),
  title varchar(120) NOT NULL,
  content varchar(2000) NOT NULL,
  verified_purchase boolean NOT NULL DEFAULT true,
  status varchar(20) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','approved','rejected')),
  moderation_note varchar(500) NOT NULL DEFAULT '',
  moderated_by varchar(24) NULL REFERENCES users(id),
  moderated_at timestamptz NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE(product_id, user_id)
);
CREATE INDEX idx_reviews_product_status_created ON reviews(product_id, status, created_at DESC);

CREATE TABLE stock_movements (
  id varchar(24) PRIMARY KEY,
  product_id varchar(24) NOT NULL REFERENCES products(id),
  variant_id varchar(24) NOT NULL REFERENCES product_variants(id),
  sku varchar(40) NOT NULL,
  delta integer NOT NULL,
  before_stock integer NOT NULL,
  after_stock integer NOT NULL,
  reason varchar(200) NOT NULL,
  adjusted_by varchar(24) NOT NULL REFERENCES users(id),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_stock_movements_product_created ON stock_movements(product_id, created_at DESC);
CREATE INDEX idx_stock_movements_actor_created ON stock_movements(adjusted_by, created_at DESC);

CREATE TABLE chat_conversations (
  id varchar(24) PRIMARY KEY,
  customer_id varchar(24) NOT NULL UNIQUE REFERENCES users(id),
  status varchar(20) NOT NULL DEFAULT 'open' CHECK (status IN ('open','resolved')),
  last_message jsonb NULL,
  last_message_at timestamptz NULL,
  unread_for_customer integer NOT NULL DEFAULT 0,
  unread_for_admin integer NOT NULL DEFAULT 0,
  customer_last_read_at timestamptz NULL,
  admin_last_read_at timestamptz NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_status_last_message ON chat_conversations(status, last_message_at DESC, updated_at DESC);
CREATE TABLE chat_messages (
  id varchar(24) PRIMARY KEY,
  conversation_id varchar(24) NOT NULL REFERENCES chat_conversations(id) ON DELETE CASCADE,
  sender_id varchar(24) NOT NULL REFERENCES users(id),
  sender_role varchar(20) NOT NULL CHECK (sender_role IN ('customer','admin')),
  content varchar(2000) NOT NULL,
  read_at timestamptz NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_messages_conversation_created ON chat_messages(conversation_id, created_at DESC, id DESC);
