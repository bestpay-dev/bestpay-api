package com.bestpay.user.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 50)
    private String name;

    /** 휴대폰 인증 전에는 null */
    @Column(length = 20, unique = true)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "marketing_agreed", nullable = false)
    private boolean marketingAgreed;

    private User(String name, UserRole role) {
        this.name = name;
        this.role = role;
        this.status = UserStatus.ACTIVE;
    }

    public static User newCustomer(String name) {
        return new User(name, UserRole.CUSTOMER);
    }

    public static User create(String name, UserRole role) {
        return new User(name, role);
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isPhoneVerified() {
        return phone != null;
    }
}
