-- ========================================
-- WishlistItem 스키마 수정
-- is_selected_for_today 컬럼 삭제
-- ========================================

USE triplog;

-- 1. is_selected_for_today 컬럼 삭제
ALTER TABLE wishlist_items DROP COLUMN is_selected_for_today;

-- 2. 확인: 테이블 스키마 확인
DESCRIBE wishlist_items;
