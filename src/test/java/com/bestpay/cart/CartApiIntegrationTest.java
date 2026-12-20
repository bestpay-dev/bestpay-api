package com.bestpay.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.security.JwtProvider;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.User;
import com.bestpay.user.domain.UserRole;
import com.bestpay.user.repository.UserRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 장바구니 API. 실제 MySQL로 검증한다. */
@IntegrationTest
class CartApiIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;
    @Autowired UserRepository userRepository;

    Long userId;
    String token;
    long categoryId;
    long productId;
    long black;
    long red;

    @BeforeEach
    void setUp() {
        cleanUp();
        userId = userRepository.save(User.newCustomer("장바구니 손님")).getId();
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
        jdbc.update("DELETE FROM cart_items");
        jdbc.update("DELETE FROM product_images");
        jdbc.update("DELETE FROM inventories");
        jdbc.update("DELETE FROM product_options");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM categories WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM categories");
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void 담으면_현재_가격으로_합계를_계산하고_같은_옵션은_수량을_더한다() throws Exception {
        add(black, 1).andExpect(status().isOk());
        add(red, 2).andExpect(status().isOk());
        add(black, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].optionName").value("검정"))
                .andExpect(jsonPath("$.data.items[0].quantity").value(3))
                .andExpect(jsonPath("$.data.items[1].price").value(1200))
                .andExpect(jsonPath("$.data.items[1].amount").value(2400))
                .andExpect(jsonPath("$.data.totalAmount").value(5400))
                .andExpect(jsonPath("$.data.totalQuantity").value(5));

        jdbc.update("UPDATE products SET base_price = 1500 WHERE id = ?", productId);
        send(get("/api/v1/cart"), null).andExpect(jsonPath("$.data.totalAmount").value(7900));
    }

    @Test
    void 수량은_99개까지() throws Exception {
        add(black, 99).andExpect(status().isOk());
        add(black, 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("CART_QUANTITY_EXCEEDED"));
        add(red, 100).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        add(red, 0).andExpect(status().isBadRequest());
    }

    @Test
    void 품절이거나_팔지_않는_옵션은_담을_수_없다() throws Exception {
        jdbc.update("UPDATE inventories SET is_sold_out = TRUE WHERE option_id = ?", black);
        add(black, 1).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("OUT_OF_STOCK"));

        jdbc.update("UPDATE categories SET is_visible = FALSE WHERE id = ?", categoryId);
        add(red, 1).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("OPTION_NOT_FOUND"));
        add(999999, 1).andExpect(status().isNotFound());
    }

    @Test
    void 담은_뒤_품절되거나_숨겨지면_표시하고_합계에서_빼며_늘릴_수는_없다() throws Exception {
        add(black, 2);
        add(red, 1);
        jdbc.update("UPDATE inventories SET quantity = 0 WHERE option_id = ?", black);

        send(get("/api/v1/cart"), null)
                .andExpect(jsonPath("$.data.items[0].status").value("SOLD_OUT"))
                .andExpect(jsonPath("$.data.items[1].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.totalAmount").value(1200))
                .andExpect(jsonPath("$.data.totalQuantity").value(1));
        change(itemId(black), 3).andExpect(status().isConflict());
        change(itemId(black), 1).andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].quantity").value(1));

        jdbc.update("UPDATE products SET status = 'HIDDEN' WHERE id = ?", productId);
        send(get("/api/v1/cart"), null)
                .andExpect(jsonPath("$.data.items[1].status").value("NOT_ON_SALE"))
                .andExpect(jsonPath("$.data.totalAmount").value(0));
        change(itemId(red), 2).andExpect(status().isNotFound());
    }

    @Test
    void 수량을_바꾸고_삭제한다() throws Exception {
        add(black, 1);
        change(itemId(black), 4).andExpect(jsonPath("$.data.totalAmount").value(4000));
        send(delete("/api/v1/cart/items/" + itemId(black)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    @Test
    void 남의_장바구니_항목은_보이지도_바꿀_수도_없다() throws Exception {
        add(black, 1);
        long mine = itemId(black);
        Long otherId = userRepository.save(User.newCustomer("다른 손님")).getId();
        token = jwtProvider.createAccessToken(otherId, UserRole.CUSTOMER);

        send(get("/api/v1/cart"), null).andExpect(jsonPath("$.data.items", hasSize(0)));
        change(mine, 5).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("CART_ITEM_NOT_FOUND"));
        send(delete("/api/v1/cart/items/" + mine), null).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id = ?", Integer.class, mine)).isEqualTo(1);
    }

    @Test
    void 같은_옵션을_동시에_담아도_한_줄에_모두_더해진다() throws Exception {
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<CompletableFuture<Integer>> results = IntStream.range(0, 8)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return add(black, 1).andReturn().getResponse().getStatus();
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }, pool))
                    .toList();
            assertThat(results.stream().map(CompletableFuture::join)).containsOnly(200);
        }
        assertThat(jdbc.queryForList("SELECT quantity FROM cart_items WHERE user_id = ?", Integer.class, userId))
                .containsExactly(8);
    }

    private long option(String name, int extraPrice, int quantity) {
        long id = insert("INSERT INTO product_options (product_id, option_name, extra_price, created_at, updated_at) "
                + "VALUES (" + productId + ", '" + name + "', " + extraPrice + ", NOW(6), NOW(6))");
        jdbc.update("INSERT INTO inventories (option_id, quantity, low_stock_threshold, is_sold_out, version, "
                + "created_at, updated_at) VALUES (?, ?, 3, FALSE, 0, NOW(6), NOW(6))", id, quantity);
        return id;
    }

    private long insert(String sql) {
        var keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS), keys);
        return keys.getKey().longValue();
    }

    private long itemId(long optionId) {
        return jdbc.queryForObject("SELECT id FROM cart_items WHERE user_id = ? AND option_id = ?",
                Long.class, userId, optionId);
    }

    private ResultActions add(long optionId, int quantity) throws Exception {
        return send(post("/api/v1/cart/items"), "{\"optionId\":" + optionId + ",\"quantity\":" + quantity + "}");
    }

    private ResultActions change(long itemId, int quantity) throws Exception {
        return send(patch("/api/v1/cart/items/" + itemId), "{\"quantity\":" + quantity + "}");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }
}
