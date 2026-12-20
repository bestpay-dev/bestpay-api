-- 매장 위치: 지도 표시에 필요한 좌표와 안내 문구
ALTER TABLE stores
    ADD COLUMN address_detail VARCHAR(100)  AFTER address,
    ADD COLUMN latitude       DECIMAL(10,7) AFTER address_detail,
    ADD COLUMN longitude      DECIMAL(10,7) AFTER latitude,
    ADD COLUMN location_note  VARCHAR(255)  AFTER longitude;
