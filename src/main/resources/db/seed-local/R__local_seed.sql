-- 로컬 개발용 샘플 데이터 (local 프로필에서만 실행, 운영·테스트에는 없음)
-- Flyway 반복 마이그레이션: 이 파일이 바뀌면 다시 실행되므로 INSERT IGNORE + 고정 id로 중복을 막는다.
-- id는 9000번대를 써서 관리자 화면에서 만든 데이터와 섞이지 않게 한다.

INSERT IGNORE INTO categories (id, store_id, parent_id, name, sort_order, is_visible, created_at, updated_at) VALUES
    (9001, 1, NULL, '필기구', 1, TRUE, NOW(6), NOW(6)),
    (9002, 1, NULL, '노트·종이', 2, TRUE, NOW(6), NOW(6)),
    (9003, 1, NULL, '사무용품', 3, TRUE, NOW(6), NOW(6)),
    (9004, 1, NULL, '미술용품', 4, TRUE, NOW(6), NOW(6)),
    (9011, 1, 9001, '볼펜', 1, TRUE, NOW(6), NOW(6)),
    (9012, 1, 9001, '연필·샤프', 2, TRUE, NOW(6), NOW(6)),
    (9013, 1, 9001, '형광펜', 3, TRUE, NOW(6), NOW(6)),
    (9021, 1, 9002, '노트', 1, TRUE, NOW(6), NOW(6)),
    (9022, 1, 9002, '포스트잇', 2, TRUE, NOW(6), NOW(6)),
    (9031, 1, 9003, '풀·테이프', 1, TRUE, NOW(6), NOW(6)),
    (9032, 1, 9003, '파일·바인더', 2, TRUE, NOW(6), NOW(6)),
    (9041, 1, 9004, '색연필', 1, TRUE, NOW(6), NOW(6)),
    (9042, 1, 9004, '물감·붓', 2, TRUE, NOW(6), NOW(6));

INSERT IGNORE INTO products (id, store_id, category_id, name, brand, description, base_price, status, is_featured, created_at, updated_at) VALUES
    (9101, 1, 9011, '모나미 153 볼펜', '모나미', '국민 볼펜. 0.7mm', 300, 'ON_SALE', TRUE, NOW(6), NOW(6)),
    (9102, 1, 9011, '제트스트림 3색 볼펜', '유니', '부드러운 필기감의 3색 볼펜. 0.5mm', 3500, 'ON_SALE', TRUE, NOW(6), NOW(6)),
    (9103, 1, 9011, '사라사 클립 젤펜', '제브라', '선명한 젤잉크', 1500, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9104, 1, 9012, '스테들러 노리스 연필 HB', '스테들러', '학생용 연필', 800, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9105, 1, 9012, '쿠루토가 샤프 0.5', '유니', '심이 돌아가는 샤프', 7000, 'ON_SALE', TRUE, NOW(6), NOW(6)),
    (9106, 1, 9013, '마일드라이너 형광펜', '제브라', '은은한 색감의 형광펜', 1200, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9107, 1, 9021, '스프링 노트 A5', '모닝글로리', '줄 노트 80매', 2000, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9108, 1, 9021, '캠퍼스 노트 B5', '코쿠요', '도트 줄 노트', 2500, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9109, 1, 9022, '포스트잇 플래그', '3M', '분류용 플래그', 3000, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9110, 1, 9031, '딱풀 25g', '아모스', '종이용 고체풀', 1000, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9111, 1, 9031, '스카치 매직테이프', '3M', '보이지 않는 테이프', 2500, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9112, 1, 9032, 'A4 클리어파일 20매', '모닝글로리', '20매 포켓 파일', 3000, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9113, 1, 9041, '파버카스텔 색연필 24색', '파버카스텔', '수채 색연필 24색 세트', 15000, 'ON_SALE', TRUE, NOW(6), NOW(6)),
    (9114, 1, 9042, '신한 포스터칼라 12색', '신한', '학생용 포스터물감', 9000, 'ON_SALE', FALSE, NOW(6), NOW(6)),
    (9115, 1, 9011, '단종된 볼펜 (숨김 예시)', '모나미', '목록에 보이지 않아야 함', 500, 'DISCONTINUED', FALSE, NOW(6), NOW(6));

INSERT IGNORE INTO product_options (id, product_id, option_name, barcode, extra_price, created_at, updated_at) VALUES
    (9201, 9101, '검정', NULL, 0, NOW(6), NOW(6)),
    (9202, 9101, '빨강', NULL, 0, NOW(6), NOW(6)),
    (9203, 9101, '파랑', NULL, 0, NOW(6), NOW(6)),
    (9204, 9102, '블랙 바디', NULL, 0, NOW(6), NOW(6)),
    (9205, 9102, '화이트 바디', NULL, 0, NOW(6), NOW(6)),
    (9206, 9103, '0.5mm 검정', NULL, 0, NOW(6), NOW(6)),
    (9207, 9103, '0.5mm 파랑', NULL, 0, NOW(6), NOW(6)),
    (9208, 9104, '기본', NULL, 0, NOW(6), NOW(6)),
    (9209, 9104, '12자루 세트', NULL, 8600, NOW(6), NOW(6)),
    (9210, 9105, '기본', NULL, 0, NOW(6), NOW(6)),
    (9211, 9106, '노랑', NULL, 0, NOW(6), NOW(6)),
    (9212, 9106, '하늘', NULL, 0, NOW(6), NOW(6)),
    (9213, 9107, '기본', NULL, 0, NOW(6), NOW(6)),
    (9214, 9108, '기본', NULL, 0, NOW(6), NOW(6)),
    (9215, 9109, '기본', NULL, 0, NOW(6), NOW(6)),
    (9216, 9110, '기본', NULL, 0, NOW(6), NOW(6)),
    (9217, 9111, '기본', NULL, 0, NOW(6), NOW(6)),
    (9218, 9112, '기본', NULL, 0, NOW(6), NOW(6)),
    (9219, 9113, '기본', NULL, 0, NOW(6), NOW(6)),
    (9220, 9114, '기본', NULL, 0, NOW(6), NOW(6)),
    (9221, 9115, '기본', NULL, 0, NOW(6), NOW(6));

-- 재고: 여유 / 소량(3개 이하) / 품절 예시를 섞어 둔다
INSERT IGNORE INTO inventories (option_id, quantity, low_stock_threshold, is_sold_out, version, created_at, updated_at) VALUES
    (9201, 120, 3, FALSE, 0, NOW(6), NOW(6)),
    (9202, 40, 3, FALSE, 0, NOW(6), NOW(6)),
    (9203, 2, 3, FALSE, 0, NOW(6), NOW(6)),
    (9204, 15, 3, FALSE, 0, NOW(6), NOW(6)),
    (9205, 0, 3, FALSE, 0, NOW(6), NOW(6)),
    (9206, 20, 3, FALSE, 0, NOW(6), NOW(6)),
    (9207, 20, 3, TRUE, 0, NOW(6), NOW(6)),
    (9208, 60, 3, FALSE, 0, NOW(6), NOW(6)),
    (9209, 5, 3, FALSE, 0, NOW(6), NOW(6)),
    (9210, 3, 3, FALSE, 0, NOW(6), NOW(6)),
    (9211, 30, 3, FALSE, 0, NOW(6), NOW(6)),
    (9212, 30, 3, FALSE, 0, NOW(6), NOW(6)),
    (9213, 50, 3, FALSE, 0, NOW(6), NOW(6)),
    (9214, 25, 3, FALSE, 0, NOW(6), NOW(6)),
    (9215, 10, 3, FALSE, 0, NOW(6), NOW(6)),
    (9216, 80, 3, FALSE, 0, NOW(6), NOW(6)),
    (9217, 0, 3, FALSE, 0, NOW(6), NOW(6)),
    (9218, 12, 3, FALSE, 0, NOW(6), NOW(6)),
    (9219, 4, 3, FALSE, 0, NOW(6), NOW(6)),
    (9220, 7, 3, FALSE, 0, NOW(6), NOW(6)),
    (9221, 0, 3, FALSE, 0, NOW(6), NOW(6));

-- 매장 위치: 지도 확인용 샘플 값(서울시청). 관리자 API로 바꾼 값은 덮어쓰지 않는다.
UPDATE stores
   SET phone = '02-000-0000', address = '서울특별시 중구 세종대로 110', location_note = '샘플 위치입니다',
       latitude = 37.5665000, longitude = 126.9780000
 WHERE id = 1 AND address IS NULL;
