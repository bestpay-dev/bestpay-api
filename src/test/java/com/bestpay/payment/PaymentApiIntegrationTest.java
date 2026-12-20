package com.bestpay.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.security.JwtProvider;
import com.bestpay.payment.toss.TossPayment;
import com.bestpay.payment.toss.TossPaymentsClient;
import com.bestpay.pickup.service.PickupSlotService;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.User;
import com.bestpay.user.domain.UserRole;
import com.bestpay.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 결제 승인 API. 토스만 가짜로 두고 실제 MySQL로 검증한다. 지난 시간의 영향을 받지 않도록 픽업은 내일 날짜를 쓴다. */
@IntegrationTest
class PaymentApiIntegrationTest {

    private static final String DEFAULT_HOURS = "{\"MON\":{\"open\":\"09:00\",\"close\":\"21:00\"},\"SUN\":null}";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;
    @Autowired UserRepository userRepository;
    @Autowired PickupSlotService pickupSlotService;
    @MockitoBean TossPaymentsClient toss;

    final LocalDate tomorrow = LocalDate.now().plusDays(1);

    Long userId;
    String token;
    long categoryId;
    long productId;
    long black;
    long red;
    long slot;
    long nextSlot;

    @BeforeEach
    void setUp() {
        cleanUp();
        String day = "{\"open\":\"10:00\",\"close\":\"12:00\"}";
        String week = "{\"MON\":" + day + ",\"TUE\":" + day + ",\"WED\":" + day + ",\"THU\":" + day
                + ",\"FRI\":" + day + ",\"SAT\":" + day + ",\"SUN\":" + day + "}";
        saveSettings(week, 5);
        pickupSlotService.generateUpcoming();
        List<Long> slots = jdbc.queryForList(
                "SELECT id FROM pickup_slots WHERE slot_date = ? ORDER BY id", Long.class, tomorrow);
        slot = slots.get(0);
        nextSlot = slots.get(1);

        userId = userRepository.save(User.newCustomer("주문 손님")).getId();
        token = jwtProvider.createAccessToken(userId, UserRole.CUSTOMER);
        categoryId = insert("INSERT INTO categories (store_id, name, sort_order, is_visible, created_at, updated_at) "
                + "VALUES (1, '필기구', 1, TRUE, NOW(6), NOW(6))");
        productId = insert("INSERT INTO products (store_id, category_id, name, base_price, status, is_featured, "
                + "created_at, updated_at) VALUES (1, " + categoryId + ", '볼펜', 1000, 'ON_SALE', FALSE, NOW(6), NOW(6))");
        black = option("검정", 0, 10);
        red = option("빨강", 200, 10);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM payments");
        jdbc.update("DELETE FROM order_status_history");
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM cart_items");
        jdbc.update("DELETE FROM inventories");
        jdbc.update("DELETE FROM product_options");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM categories WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM pickup_slots");
        saveSettings(DEFAULT_HOURS, 5);
    }

    @Test
    void 승인되면_결제_완료가_되고_재고를_빼고_장바구니에서_지운다() throws Exception {
        send(post("/api/v1/cart/items"), item(black, 2)).andExpect(status().isOk());
        send(post("/api/v1/cart/items"), item(red, 1)).andExpect(status().isOk());
        String orderNo = orderNo(order(slot, item(black, 2), null));
        approve(orderNo, 2000);

        confirm("pk_1", orderNo, 2000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        assertThat(orderStatus(orderNo)).isEqualTo("PAID");
        assertThat(stock(black)).isEqualTo(8);
        assertThat(jdbc.queryForList("SELECT option_id FROM cart_items", Long.class)).containsExactly(red);
        assertThat(jdbc.queryForMap("SELECT payment_key, method, amount, status FROM payments"))
                .containsEntry("payment_key", "pk_1").containsEntry("method", "카드")
                .containsEntry("amount", 2000).containsEntry("status", "DONE");
        assertThat(jdbc.queryForObject("SELECT raw_response->>'$.paymentKey' FROM payments", String.class))
                .isEqualTo("pk_1");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_status_history WHERE to_status = 'PAID'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void 금액이_다르면_토스에_요청하지_않는다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 2), null));

        confirm("pk_1", orderNo, 100)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_AMOUNT_MISMATCH"));

        assertNotPaid(orderNo);
        verify(toss, never()).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    void 남의_주문이나_없는_주문은_결제할_수_없다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));
        Long otherId = userRepository.save(User.newCustomer("다른 손님")).getId();
        token = jwtProvider.createAccessToken(otherId, UserRole.CUSTOMER);

        confirm("pk_1", orderNo, 1000)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
        verify(toss, never()).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    void 결제_전에_재고가_모자라거나_품절되면_승인하지_않고_다른_재고도_그대로다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 2) + "," + item(red, 3), null));
        jdbc.update("UPDATE inventories SET quantity = 2 WHERE option_id = ?", red);

        confirm("pk_1", orderNo, 5600)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OUT_OF_STOCK"))
                .andExpect(jsonPath("$.error.message").value("'볼펜 (빨강)' 상품의 재고가 부족합니다."));
        assertThat(stock(black)).isEqualTo(10);

        jdbc.update("UPDATE inventories SET quantity = 10, is_sold_out = TRUE WHERE option_id = ?", red);
        confirm("pk_1", orderNo, 5600).andExpect(status().isConflict());

        assertNotPaid(orderNo);
        verify(toss, never()).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    void 주문이_일시중지되었거나_픽업_시간이_지났으면_승인하지_않는다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));

        jdbc.update("UPDATE store_settings SET is_ordering_paused = TRUE WHERE store_id = 1");
        confirm("pk_1", orderNo, 1000)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("ORDERING_PAUSED"));

        jdbc.update("UPDATE store_settings SET is_ordering_paused = FALSE WHERE store_id = 1");
        jdbc.update("UPDATE pickup_slots SET slot_date = '2020-01-01' WHERE id = ?", slot);
        confirm("pk_1", orderNo, 1000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PICKUP_SLOT_UNAVAILABLE"));

        assertNotPaid(orderNo);
        verify(toss, never()).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    void 토스가_거절하면_주문과_재고가_그대로다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));
        when(toss.confirm("pk_1", orderNo, 1000))
                .thenThrow(new BusinessException(ErrorCode.PAYMENT_REJECTED, "잔액이 부족합니다."));

        confirm("pk_1", orderNo, 1000)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REJECTED"));

        assertNotPaid(orderNo);
    }

    @Test
    void 같은_결제를_다시_보내면_한_번만_처리하고_다른_결제는_거절한다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));
        approve(orderNo, 1000);
        confirm("pk_1", orderNo, 1000).andExpect(status().isOk());

        confirm("pk_1", orderNo, 1000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
        confirm("pk_2", orderNo, 1000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_ORDER_STATUS"));

        assertThat(stock(black)).isEqualTo(9);
        verify(toss, times(1)).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    void 동시에_승인을_요청해도_한_번만_처리한다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));
        approve(orderNo, 1000);

        try (var pool = Executors.newFixedThreadPool(4)) {
            List<CompletableFuture<Integer>> results = IntStream.range(0, 4)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return confirm("pk_1", orderNo, 1000).andReturn().getResponse().getStatus();
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }, pool))
                    .toList();
            assertThat(results.stream().map(CompletableFuture::join)).containsOnly(200);
        }

        assertThat(stock(black)).isEqualTo(9);
        assertThat(count("payments")).isEqualTo(1);
        verify(toss, times(1)).confirm(anyString(), anyString(), anyInt());
    }

    private void approve(String orderNo, int amount) {
        when(toss.confirm("pk_1", orderNo, amount)).thenReturn(new TossPayment("pk_1", orderNo, "DONE", "카드",
                amount, OffsetDateTime.now(), "{\"paymentKey\":\"pk_1\"}"));
    }

    private ResultActions confirm(String paymentKey, String orderNo, int amount) throws Exception {
        return send(post("/api/v1/payments/confirm"), "{\"paymentKey\":\"" + paymentKey + "\",\"orderId\":\""
                + orderNo + "\",\"amount\":" + amount + "}");
    }

    private String orderStatus(String orderNo) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo);
    }

    private int stock(long optionId) {
        return jdbc.queryForObject("SELECT quantity FROM inventories WHERE option_id = ?", Integer.class, optionId);
    }

    private void assertNotPaid(String orderNo) {
        assertThat(orderStatus(orderNo)).isEqualTo("PENDING_PAYMENT");
        assertThat(count("payments")).isZero();
        assertThat(stock(black)).isEqualTo(10);
    }

    private void saveSettings(String businessHours, int slotMaxOrders) {
        jdbc.update("UPDATE store_settings SET business_hours = ?, holidays = '[]', slot_interval_min = 30, "
                        + "slot_max_orders = ?, auto_reject_min = 10, is_ordering_paused = FALSE WHERE store_id = 1",
                businessHours, slotMaxOrders);
    }

    private long option(String name, int extraPrice, int quantity) {
        long id = insert("INSERT INTO product_options (product_id, option_name, extra_price, created_at, updated_at) "
                + "VALUES (" + productId + ", '" + name + "', " + extraPrice + ", NOW(6), NOW(6))");
        jdbc.update("INSERT INTO inventories (option_id, quantity, low_stock_threshold, is_sold_out, version, "
                + "created_at, updated_at) VALUES (?, ?, 3, FALSE, 0, NOW(6), NOW(6))", id, quantity);
        return id;
    }

    private long insert(String sql) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS), keys);
        return keys.getKey().longValue();
    }

    private int reserved(long slotId) {
        return jdbc.queryForObject("SELECT reserved_count FROM pickup_slots WHERE id = ?", Integer.class, slotId);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private String item(long optionId, int quantity) {
        return "{\"optionId\":" + optionId + ",\"quantity\":" + quantity + "}";
    }

    /** @param memo JSON 문자열 그대로. 없으면 null */
    private ResultActions order(long slotId, String items, String memo) throws Exception {
        return send(post("/api/v1/orders"),
                "{\"pickupSlotId\":" + slotId + ",\"items\":[" + items + "],\"requestMemo\":" + memo + "}");
    }

    private String orderNo(ResultActions result) throws Exception {
        String body = result.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.data.orderNo");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }
}
