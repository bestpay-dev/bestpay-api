package com.bestpay.store.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 매장 기본 정보. 행은 마이그레이션으로 만들고 여기서는 수정만 한다. */
@Getter
@Entity
@Table(name = "stores")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Store extends BaseTimeEntity {

    @Id
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 20)
    private String phone;

    private String address;

    @Column(name = "address_detail", length = 100)
    private String addressDetail;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    /** 찾아오는 길 안내 (예: "2번 출구 앞") */
    @Column(name = "location_note")
    private String locationNote;

    public void update(String name, String phone, String address, String addressDetail,
                       BigDecimal latitude, BigDecimal longitude, String locationNote) {
        this.name = name.strip();
        this.phone = blankToNull(phone);
        this.address = blankToNull(address);
        this.addressDetail = blankToNull(addressDetail);
        this.latitude = scale(latitude);
        this.longitude = scale(longitude);
        this.locationNote = blankToNull(locationNote);
    }

    /** 지도 API는 소수점 10자리 이상을 주기도 하므로 컬럼 자릿수(7, 약 1cm)로 반올림한다. */
    private static BigDecimal scale(BigDecimal coordinate) {
        return coordinate == null ? null : coordinate.setScale(7, RoundingMode.HALF_UP);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
