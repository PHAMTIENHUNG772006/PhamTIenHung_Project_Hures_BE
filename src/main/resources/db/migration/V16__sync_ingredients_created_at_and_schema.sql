-- =============================================================================
-- Migration: V16__sync_ingredients_created_at_and_schema.sql
-- Description: Bổ sung cột created_at cho bảng ingredients, sửa nullable ingredient_master_id và bổ sung các cột thiếu cho stock_transactions
-- =============================================================================

-- 1. Bảng ingredients
ALTER TABLE ingredients ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;

-- Làm nullable ingredient_master_id cũ từ V1 vì V4 đã chuyển sang master_id
ALTER TABLE ingredients ALTER COLUMN ingredient_master_id DROP NOT NULL;

-- 2. Bảng stock_transactions
ALTER TABLE stock_transactions ADD COLUMN IF NOT EXISTS user_id BIGINT;
ALTER TABLE stock_transactions ADD COLUMN IF NOT EXISTS unit_price DOUBLE PRECISION DEFAULT 0.0;
ALTER TABLE stock_transactions ADD COLUMN IF NOT EXISTS reference_order_id BIGINT;
