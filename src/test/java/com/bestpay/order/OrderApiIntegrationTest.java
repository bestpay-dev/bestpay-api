package com.bestpay.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.security.JwtProvider;
import com.bestpay.pickup.service.PickupSlotService;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.User;
import com.bestpay.user.domain.UserRole;
import com.bestpay.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 주문 생성·조회 API. 실제 MySQL로 검증한다. 지난 시간의 영향을 받지 않도록 픽업은 내일 날짜를 쓴다. */
@IntegrationTest
class OrderApiIntegrationTest {

    private static final String DEFAULT_HOURS = "{\"MON\":{\"open\":\"09:00\",\"close\":\"21:00\"},\"SUN\":null}";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;
    @Autowired UserRepository userRepository;
    @Autowired PickupSlotService pickupSlotService;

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
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void 주문하면_서버가_금액을_계산하고_결제_대기_주문을_만든다() throws Exception {
        String today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);

        order(slot, item(black, 2) + "," + item(red, 1), "\"영수증 주세요\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderNo").value(matchesPattern("BP" + today + "-\\d{4,}")))
                .andExpect(jsonPath("$.data.orderName").value("볼펜 외 1건"))
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.totalAmount").value(3200))
                .andExpect(jsonPath("$.data.pickupDate").value(tomorrow.toString()))
                .andExpect(jsonPath("$.data.pickupTime").value("10:00"))
                .andExpect(jsonPath("$.data.pickupCode").value(matchesPattern("\\d{4}")))
                .andExpect(jsonPath("$.data.requestMemo").value("영수증 주세요"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[1].optionName").value("빨강"))
                .andExpect(jsonPath("$.data.items[1].unitPrice").value(1200))
                .andExpect(jsonPath("$.data.items[1].amount").value(1200))
                .andExpect(jsonPath("$.data.items[1].status").value("NORMAL"));

        assertThat(reserved(slot)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT quantity FROM inventories WHERE option_id = ?", Integer.class, black))
                .as("재고는 결제할 때 뺀다").isEqualTo(10);
        assertThat(jdbc.queryForList("SELECT CONCAT(COALESCE(from_status, '-'), '>', to_status, ':', changed_by) "
                + "FROM order_status_history", String.class))
                .containsExactly("->PENDING_PAYMENT:" + userId);
    }

    @Test
    void 주문_뒤에_상품명과_가격이_바뀌어도_주문_내용은_그대로다() throws Exception {
        String orderNo = orderNo(order(slot, item(black, 1), null));
        jdbc.update("UPDATE products SET name = '새 볼펜', base_price = 9000 WHERE id = ?", productId);

        send(get("/api/v1/orders/" + orderNo), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderName").value("볼펜"))
                .andExpect(jsonPath("$.data.totalAmount").value(1000))
                .andExpect(jsonPath("$.data.items[0].productName").value("볼펜"))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(1000));
    }

    @Test
    void 주문번호는_하루_안에서_차례로_늘어난다() throws Exception {
        int first = sequence(orderNo(order(slot, item(black, 1), null)));
        int second = sequence(orderNo(order(slot, item(black, 1), null)));

        assertThat(second).isEqualTo(first + 1);
    }

    @Test
    void 주문이_일시중지되면_거절한다() throws Exception {
        jdbc.update("UPDATE store_settings SET is_ordering_paused = TRUE WHERE store_id = 1");

        order(slot, item(black, 1), null)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("ORDERING_PAUSED"));

        assertNothingOrdered();
    }

    @Test
    void 팔지_않거나_품절인_옵션이_있으면_주문하지_않고_자리도_잡지_않는다() throws Exception {
        jdbc.update("UPDATE inventories SET is_sold_out = TRUE WHERE option_id = ?", red);
        order(slot, item(black, 1) + "," + item(red, 1), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OUT_OF_STOCK"))
                .andExpect(jsonPath("$.error.message").value("'볼펜 (빨강)' 상품이 품절되었습니다."));

        order(slot, item(999999, 1), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("OPTION_NOT_FOUND"));

        jdbc.update("UPDATE products SET status = 'HIDDEN' WHERE id = ?", productId);
        order(slot, item(black, 1), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("OPTION_NOT_FOUND"));

        assertNothingOrdered();
    }

    @Test
    void 마감되었거나_없는_픽업_시간은_고를_수_없다() throws Exception {
        jdbc.update("UPDATE pickup_slots SET reserved_count = max_orders WHERE id = ?", slot);
        order(slot, item(black, 1), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PICKUP_SLOT_FULL"));

        order(999999, item(black, 1), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PICKUP_SLOT_UNAVAILABLE"));

        assertThat(count("orders")).isZero();
    }

    @Test
    void 잘못된_요청은_400() throws Exception {
        for (String body : List.of(
                "{\"pickupSlotId\":" + slot + ",\"items\":[]}",
                "{\"items\":[" + item(black, 1) + "]}",
                "{\"pickupSlotId\":" + slot + ",\"items\":[" + item(black, 0) + "]}",
                "{\"pickupSlotId\":" + slot + ",\"items\":[" + item(black, 100) + "]}",
                "{\"pickupSlotId\":" + slot + ",\"items\":[null]}",
                "{\"pickupSlotId\":" + slot + ",\"items\":[" + item(black, 1) + "," + item(black, 2) + "]}",
                "{\"pickupSlotId\":" + slot + ",\"items\":[" + item(black, 1) + "],\"requestMemo\":\""
                        + "가".repeat(301) + "\"}")) {
            send(post("/api/v1/orders"), body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        }
        assertNothingOrdered();
    }

    @Test
    void 합계가_0원이거나_너무_크면_주문하지_않는다() throws Exception {
        jdbc.update("UPDATE products SET base_price = 0 WHERE id = ?", productId);
        order(slot, item(black, 1), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

        jdbc.update("UPDATE products SET base_price = 20000000 WHERE id = ?", productId);
        order(slot, item(black, 99) + "," + item(red, 99), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

        assertNothingOrdered();
    }

    @Test
    void 내_주문_목록은_최신순으로_나눠_내려준다() throws Exception {
        String first = orderNo(order(slot, item(black, 1), null));
        String second = orderNo(order(nextSlot, item(red, 3), null));

        send(get("/api/v1/orders").param("size", "1"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.content[0].orderNo").value(second))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.content[0].totalAmount").value(3600))
                .andExpect(jsonPath("$.data.content[0].pickupTime").value("10:30"));
        send(get("/api/v1/orders").param("size", "1").param("page", "1"), null)
                .andExpect(jsonPath("$.data.content[0].orderNo").value(first));
        send(get("/api/v1/orders").param("size", "101"), null).andExpect(status().isBadRequest());
    }

    @Test
    void 남의_주문은_보이지_않는다() throws Exception {
        String mine = orderNo(order(slot, item(black, 1), null));
        Long otherId = userRepository.save(User.newCustomer("다른 손님")).getId();
        token = jwtProvider.createAccessToken(otherId, UserRole.CUSTOMER);

        send(get("/api/v1/orders"), null).andExpect(jsonPath("$.data.content", hasSize(0)));
        send(get("/api/v1/orders/" + mine), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void 동시에_주문해도_정원을_넘지_않고_주문번호가_겹치지_않는다() throws Exception {
        jdbc.update("UPDATE store_settings SET slot_max_orders = 3 WHERE store_id = 1");

        List<String> responses;
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<CompletableFuture<String>> results = IntStream.range(0, 8)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return order(i % 2 == 0 ? slot : nextSlot, item(black, 1), null)
                                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }, pool))
                    .toList();
            responses = results.stream().map(CompletableFuture::join).toList();
        }

        assertThat(responses.stream().filter(r -> r.contains("\"success\":true"))).hasSize(6);
        assertThat(responses.stream().filter(r -> r.contains("PICKUP_SLOT_FULL"))).hasSize(2);
        assertThat(jdbc.queryForList("SELECT order_no FROM orders", String.class)).hasSize(6).doesNotHaveDuplicates();
        assertThat(reserved(slot)).isEqualTo(3);
        assertThat(reserved(nextSlot)).isEqualTo(3);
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

    private void assertNothingOrdered() {
        assertThat(count("orders")).isZero();
        assertThat(count("order_items")).isZero();
        assertThat(reserved(slot)).isZero();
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

    private int sequence(String orderNo) {
        return Integer.parseInt(orderNo.substring(orderNo.indexOf('-') + 1));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }
}
