--liquibase formatted sql
--changeset vongmoi:001-initial-schema dbms:postgresql
CREATE TABLE app_state (
  id SMALLINT PRIMARY KEY CHECK (id = 1),
  schema_version INT NOT NULL,
  demo BOOLEAN NOT NULL,
  demo_chat_version INT NOT NULL DEFAULT 0
);

CREATE TABLE users (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(60) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(32) CHECK (role IN ('user','admin')) NOT NULL DEFAULT 'user',
  verified BOOLEAN NOT NULL DEFAULT FALSE,
  blocked BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  verify_hash VARCHAR(100) NULL,
  verify_until BIGINT NULL
);

CREATE TABLE listings (
  id VARCHAR(64) PRIMARY KEY,
  seller_id VARCHAR(64) NOT NULL,
  title VARCHAR(120) NOT NULL,
  description TEXT NOT NULL,
  category VARCHAR(32) CHECK (category IN ('electronics','furniture','books','fashion','home','sports')) NOT NULL,
  mode VARCHAR(32) CHECK (mode IN ('sell','exchange','both')) NOT NULL,
  price BIGINT NOT NULL CHECK (price BETWEEN 0 AND 10000000000),
  condition_percent SMALLINT NOT NULL CHECK (condition_percent BETWEEN 1 AND 100),
  location VARCHAR(100) NOT NULL,
  status VARCHAR(32) CHECK (status IN ('pending','approved','rejected','sold')) NOT NULL,
  reason VARCHAR(500) NULL,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  CONSTRAINT fk_listings_seller FOREIGN KEY (seller_id) REFERENCES users(id)
);

CREATE TABLE listing_images (
  listing_id VARCHAR(64) NOT NULL,
  position SMALLINT NOT NULL CHECK (position BETWEEN 0 AND 3),
  image_url TEXT NOT NULL,
  PRIMARY KEY (listing_id,position),
  CONSTRAINT fk_images_listing FOREIGN KEY (listing_id) REFERENCES listings(id) ON DELETE CASCADE
);

CREATE TABLE conversations (
  id VARCHAR(64) PRIMARY KEY,
  buyer_id VARCHAR(64) NOT NULL,
  seller_id VARCHAR(64) NOT NULL,
  listing_id VARCHAR(64) NOT NULL,
  offer_id VARCHAR(64) NULL,
  offer_key VARCHAR(64) GENERATED ALWAYS AS (COALESCE(offer_id,'')) STORED,
  status VARCHAR(32) CHECK (status IN ('open','completed')) NOT NULL,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  completed_at TIMESTAMP(6) WITH TIME ZONE NULL,
  CHECK (buyer_id <> seller_id),
  CONSTRAINT uq_conversation UNIQUE (buyer_id,listing_id,offer_key),
  CONSTRAINT fk_chat_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
  CONSTRAINT fk_chat_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  CONSTRAINT fk_chat_listing FOREIGN KEY (listing_id) REFERENCES listings(id),
  CONSTRAINT fk_chat_offer FOREIGN KEY (offer_id) REFERENCES listings(id)
);

CREATE TABLE messages (
  id VARCHAR(64) PRIMARY KEY,
  conversation_id VARCHAR(64) NOT NULL,
  sender_id VARCHAR(64) NOT NULL,
  text TEXT NOT NULL,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  CONSTRAINT fk_message_chat FOREIGN KEY (conversation_id) REFERENCES conversations(id),
  CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES users(id)
);

CREATE TABLE favorites (
  id VARCHAR(64) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  listing_id VARCHAR(64) NOT NULL,
  CONSTRAINT uq_favorite UNIQUE (user_id,listing_id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_favorite_listing FOREIGN KEY (listing_id) REFERENCES listings(id)
);

CREATE TABLE reviews (
  id VARCHAR(64) PRIMARY KEY,
  conversation_id VARCHAR(64) NOT NULL UNIQUE,
  seller_id VARCHAR(64) NOT NULL,
  buyer_id VARCHAR(64) NOT NULL,
  rating SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment TEXT NOT NULL,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  CONSTRAINT fk_review_chat FOREIGN KEY (conversation_id) REFERENCES conversations(id),
  CONSTRAINT fk_review_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  CONSTRAINT fk_review_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
);

CREATE TABLE reports (
  id VARCHAR(64) PRIMARY KEY,
  listing_id VARCHAR(64) NOT NULL,
  reporter_id VARCHAR(64) NOT NULL,
  reason TEXT NOT NULL,
  status VARCHAR(32) CHECK (status IN ('open','resolved','dismissed')) NOT NULL,
  created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  CONSTRAINT fk_report_listing FOREIGN KEY (listing_id) REFERENCES listings(id),
  CONSTRAINT fk_report_user FOREIGN KEY (reporter_id) REFERENCES users(id)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE INDEX idx_listings_market ON listings (status,category,price);
CREATE INDEX idx_listings_created ON listings (created_at);
CREATE INDEX idx_messages_chat_time ON messages (conversation_id,created_at);
CREATE INDEX idx_reports_status ON reports (status,created_at);
