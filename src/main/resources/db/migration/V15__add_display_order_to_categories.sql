-- =============================================================================
-- Migration: V15__add_display_order_to_categories.sql
-- Description: Bổ sung cột display_order cho bảng categories đồng bộ với JPA Category Entity
-- =============================================================================

ALTER TABLE categories ADD COLUMN IF NOT EXISTS display_order INTEGER NOT NULL DEFAULT 0;
