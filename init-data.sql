-- ==========================================
-- TripLog 초기 데이터 생성 스크립트
-- 당일치기 컨셉
-- ==========================================
-- 사용법: MySQL에서 실행
-- mysql -u root -p triplog_db < init-data.sql
-- ==========================================

-- 1. 테스트용 사용자 생성
INSERT INTO users (email, username, profile_image, provider, created_at)
VALUES
  ('test@example.com', '테스트사용자', 'https://via.placeholder.com/150', 'KAKAO', NOW()),
  ('demo@example.com', '데모사용자', 'https://via.placeholder.com/150', 'GOOGLE', NOW())
ON DUPLICATE KEY UPDATE email = email;

-- 생성된 사용자 확인
SELECT '✅ 사용자 생성 완료' AS status;
SELECT id, email, username, provider FROM users;

-- 2. 샘플 여행 생성 (당일치기 컨셉)
INSERT INTO trips (user_id, title, destination, travel_date, status, travel_style, is_public, created_at)
SELECT
  u.id,
  '부산 당일치기',
  '',  -- destination은 당일치기 컨셉에서 불필요하지만 DB 컬럼은 유지
  '2025-12-15',
  'PLANNING',  -- 기본값
  'MODERATE',  -- 기본값
  0,  -- 기본값
  NOW()
FROM users u
WHERE u.email = 'test@example.com'
LIMIT 1
ON DUPLICATE KEY UPDATE title = title;

INSERT INTO trips (user_id, title, destination, travel_date, status, travel_style, is_public, created_at)
SELECT
  u.id,
  '서울 핫플 투어',
  '',
  '2025-12-20',
  'PLANNING',
  'MODERATE',
  0,
  NOW()
FROM users u
WHERE u.email = 'test@example.com'
LIMIT 1
ON DUPLICATE KEY UPDATE title = title;

-- 생성된 여행 확인
SELECT '✅ 여행 생성 완료' AS status;
SELECT t.id, t.title, t.travel_date, u.username
FROM trips t
JOIN users u ON t.user_id = u.id;

-- 3. 샘플 장소 생성 (테스트용)
INSERT INTO places (place_name, address, latitude, longitude, category, phone, rating, photo_url, external_place_id, created_at)
VALUES
  ('해운대 해수욕장', '부산광역시 해운대구 우동', 35.158698, 129.160257, '관광,명소 > 해수욕장', '051-749-4000', 4.5, 'https://via.placeholder.com/400', 'kakao_12345', NOW()),
  ('광안리 해수욕장', '부산광역시 수영구 광안동', 35.153055, 129.118521, '관광,명소 > 해수욕장', '051-610-4000', 4.3, 'https://via.placeholder.com/400', 'kakao_23456', NOW()),
  ('자갈치시장', '부산광역시 중구 남포동', 35.096806, 129.030806, '음식점 > 수산시장', '051-713-8000', 4.6, 'https://via.placeholder.com/400', 'kakao_34567', NOW()),
  ('경복궁', '서울특별시 종로구 세종로', 37.579617, 126.977041, '관광,명소 > 고궁', '02-3700-3900', 4.7, 'https://via.placeholder.com/400', 'kakao_45678', NOW()),
  ('북촌 한옥마을', '서울특별시 종로구 계동', 37.582346, 126.985302, '관광,명소 > 한옥마을', '', 4.4, 'https://via.placeholder.com/400', 'kakao_56789', NOW())
ON DUPLICATE KEY UPDATE place_name = place_name;

-- 생성된 장소 확인
SELECT '✅ 장소 생성 완료' AS status;
SELECT id, place_name, address, category FROM places;

-- 4. 최종 요약
SELECT '========================================' AS '';
SELECT '✅ 초기 데이터 생성 완료!' AS message;
SELECT '========================================' AS '';
SELECT CONCAT('사용자: ', COUNT(*), '명') AS summary FROM users;
SELECT CONCAT('여행: ', COUNT(*), '개') AS summary FROM trips;
SELECT CONCAT('장소: ', COUNT(*), '개') AS summary FROM places;
SELECT '========================================' AS '';
SELECT '다음 단계: 애플리케이션을 실행하세요' AS next_step;
SELECT 'Swagger UI: http://localhost:8080/swagger-ui.html' AS swagger_url;
