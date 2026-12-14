-- Vong Moi relational schema. Apply inside the selected project database.
-- All tables use InnoDB transactions and UTF-8 Vietnamese text.
CREATE TABLE IF NOT EXISTS app_state (
  id TINYINT PRIMARY KEY CHECK (id = 1),
  schema_version INT NOT NULL,
  demo BOOLEAN NOT NULL,
  demo_chat_version INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS users (
  id VARCHAR(64) PRIMARY KEY,
  name VARCHAR(60) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('user','admin') NOT NULL DEFAULT 'user',
  verified BOOLEAN NOT NULL DEFAULT FALSE,
  blocked BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(6) NOT NULL,
  verify_hash VARCHAR(100) NULL,
  verify_until BIGINT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS listings (
  id VARCHAR(64) PRIMARY KEY,
  seller_id VARCHAR(64) NOT NULL,
  title VARCHAR(120) NOT NULL,
  description TEXT NOT NULL,
  category ENUM('electronics','furniture','books','fashion','home','sports') NOT NULL,
  mode ENUM('sell','exchange','both') NOT NULL,
  price BIGINT NOT NULL CHECK (price BETWEEN 0 AND 10000000000),
  condition_percent TINYINT UNSIGNED NOT NULL CHECK (condition_percent BETWEEN 1 AND 100),
  location VARCHAR(100) NOT NULL,
  status ENUM('pending','approved','rejected','sold') NOT NULL,
  reason VARCHAR(500) NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_listings_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  INDEX idx_listings_market (status,category,price),
  INDEX idx_listings_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS listing_images (
  listing_id VARCHAR(64) NOT NULL,
  position TINYINT NOT NULL CHECK (position BETWEEN 0 AND 3),
  image_url MEDIUMTEXT NOT NULL,
  PRIMARY KEY (listing_id,position),
  CONSTRAINT fk_images_listing FOREIGN KEY (listing_id) REFERENCES listings(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversations (
  id VARCHAR(64) PRIMARY KEY,
  buyer_id VARCHAR(64) NOT NULL,
  seller_id VARCHAR(64) NOT NULL,
  listing_id VARCHAR(64) NOT NULL,
  offer_id VARCHAR(64) NULL,
  offer_key VARCHAR(64) AS (IFNULL(offer_id,'')) PERSISTENT,
  status ENUM('open','completed') NOT NULL,
  created_at DATETIME(6) NOT NULL,
  completed_at DATETIME(6) NULL,
  CHECK (buyer_id <> seller_id),
  UNIQUE KEY uq_conversation (buyer_id,listing_id,offer_key),
  CONSTRAINT fk_chat_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
  CONSTRAINT fk_chat_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  CONSTRAINT fk_chat_listing FOREIGN KEY (listing_id) REFERENCES listings(id),
  CONSTRAINT fk_chat_offer FOREIGN KEY (offer_id) REFERENCES listings(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS messages (
  id VARCHAR(64) PRIMARY KEY,
  conversation_id VARCHAR(64) NOT NULL,
  sender_id VARCHAR(64) NOT NULL,
  text TEXT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_message_chat FOREIGN KEY (conversation_id) REFERENCES conversations(id),
  CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES users(id),
  INDEX idx_messages_chat_time (conversation_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS favorites (
  id VARCHAR(64) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  listing_id VARCHAR(64) NOT NULL,
  UNIQUE KEY uq_favorite (user_id,listing_id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_favorite_listing FOREIGN KEY (listing_id) REFERENCES listings(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reviews (
  id VARCHAR(64) PRIMARY KEY,
  conversation_id VARCHAR(64) NOT NULL UNIQUE,
  seller_id VARCHAR(64) NOT NULL,
  buyer_id VARCHAR(64) NOT NULL,
  rating TINYINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment TEXT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_review_chat FOREIGN KEY (conversation_id) REFERENCES conversations(id),
  CONSTRAINT fk_review_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  CONSTRAINT fk_review_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reports (
  id VARCHAR(64) PRIMARY KEY,
  listing_id VARCHAR(64) NOT NULL,
  reporter_id VARCHAR(64) NOT NULL,
  reason TEXT NOT NULL,
  status ENUM('open','resolved','dismissed') NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_report_listing FOREIGN KEY (listing_id) REFERENCES listings(id),
  CONSTRAINT fk_report_user FOREIGN KEY (reporter_id) REFERENCES users(id),
  INDEX idx_reports_status (status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
