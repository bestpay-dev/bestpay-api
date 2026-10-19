package com.bestpay.store;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param id 지금은 매장 하나만 운영하므로 고정 매장 id. 다점포가 되면 요청에서 매장을 받도록 바꾼다.
 */
@ConfigurationProperties(prefix = "bestpay.store")
public record StoreProperties(@DefaultValue("1") Long id) {
}
