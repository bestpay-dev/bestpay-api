package com.bestpay.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.security.JwtProvider;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.UserRole;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 관리자 카테고리·상품·재고 API. 실제 MySQL로 검증한다.
 * 고객 화면(공개 API)에 어떻게 보이는지도 함께 확인한다.
 */
@IntegrationTest
class AdminCatalogApiIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;

    String adminToken;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM cart_items");
        jdbc.update("DELETE FROM product_images");
        jdbc.update("DELETE FROM inventories");
        jdbc.update("DELETE FROM product_options");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM categories WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM categories");
        adminToken = jwtProvider.createAccessToken(1L, UserRole.ADMIN);
    }

    // ------------------------------------------------------------------ 권한

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void 고객_권한이면_403() throws Exception {
        String customer = jwtProvider.createAccessToken(2L, UserRole.CUSTOMER);
        for (var request : new MockHttpServletRequestBuilder[] {
                get("/api/v1/admin/categories"),
                get("/api/v1/admin/products"),
                patch("/api/v1/admin/inventories/1").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}")}) {
            mockMvc.perform(request.header("Authorization", "Bearer " + customer))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }
    }

    // ------------------------------------------------------------------ 카테고리

    @Test
    void 카테고리를_만들면_트리에_숨김_카테고리까지_보이고_고객에게는_보이는_것만_나간다() throws Exception {
        long writing = createCategory(null, "필기구", 1);
        createCategory(writing, "볼펜", 1);
        createCategory(writing, "연필", 2);
        long hidden = createCategory(null, "시즌 상품", 3);

        send(put("/api/v1/admin/categories/" + hidden), "{\"name\":\"시즌 상품\",\"sortOrder\":3,\"visible\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.visible").value(false));

        admin(get("/api/v1/admin/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", contains("필기구", "시즌 상품")))
                .andExpect(jsonPath("$.data[0].children[*].name", contains("볼펜", "연필")))
                .andExpect(jsonPath("$.data[0].children[0].parentId").value((int) writing))
                .andExpect(jsonPath("$.data[1].visible").value(false));

        // 고객용 트리에는 숨긴 카테고리가 없다
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(jsonPath("$.data[*].name", contains("필기구")));
    }

    @Test
    void 카테고리는_2단계까지만_만들_수_있다() throws Exception {
        long root = createCategory(null, "필기구", 1);
        long child = createCategory(root, "볼펜", 1);

        send(post("/api/v1/admin/categories"), "{\"parentId\":" + child + ",\"name\":\"3단계\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_CATEGORY_PARENT"));
    }

    @Test
    void 같은_위치에_같은_이름은_안_되지만_다른_상위_아래에는_된다() throws Exception {
        long writing = createCategory(null, "필기구", 1);
        long office = createCategory(null, "사무용품", 2);
        createCategory(writing, "기타", 1);

        send(post("/api/v1/admin/categories"), "{\"name\":\"필기구\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_CATEGORY"));
        send(post("/api/v1/admin/categories"), "{\"parentId\":" + writing + ",\"name\":\"기타\"}")
                .andExpect(status().isConflict());
        // 다른 상위 아래에는 같은 이름 가능
        send(post("/api/v1/admin/categories"), "{\"parentId\":" + office + ",\"name\":\"기타\"}")
                .andExpect(status().isOk());
        // 수정으로 다른 카테고리와 이름이 겹쳐도 막는다
        send(put("/api/v1/admin/categories/" + office), "{\"name\":\"필기구\",\"sortOrder\":2,\"visible\":true}")
                .andExpect(status().isConflict());
        // 자기 이름 그대로 저장은 된다
        send(put("/api/v1/admin/categories/" + office), "{\"name\":\"사무용품\",\"sortOrder\":5,\"visible\":true}")
                .andExpect(status().isOk());
    }

    @Test
    void 비어있는_카테고리만_삭제된다() throws Exception {
        long root = createCategory(null, "필기구", 1);
        long child = createCategory(root, "볼펜", 1);
        long empty = createCategory(null, "빈 카테고리", 2);

        admin(delete("/api/v1/admin/categories/" + root))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_EMPTY"));

        createProduct(child, "모나미 153", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]");
        admin(delete("/api/v1/admin/categories/" + child))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_EMPTY"));

        admin(delete("/api/v1/admin/categories/" + empty)).andExpect(status().isOk());
        admin(delete("/api/v1/admin/categories/" + empty))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void 카테고리_이름이_비어있으면_400() throws Exception {
        send(post("/api/v1/admin/categories"), "{\"name\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("name"));
    }

    // ------------------------------------------------------------------ 상품 등록

    @Test
    void 상품을_옵션과_재고와_함께_등록하면_고객_화면에도_바로_보인다() throws Exception {
        long pens = createCategory(null, "볼펜", 1);

        String body = """
                {"categoryId":%d,"name":"제트스트림 3색 볼펜","brand":"유니","description":"부드러운 필기감","basePrice":2500,
                 "featured":true,
                 "options":[
                   {"name":"0.5mm 검정","barcode":"4902778000001","extraPrice":0,"quantity":10},
                   {"name":"0.7mm 파랑","barcode":"4902778000002","extraPrice":300,"quantity":2,"lowStockThreshold":5}],
                 "imageKeys":["products/jetstream-1.jpg","products/jetstream-2.jpg"]}
                """.formatted(pens);
        String response = send(post("/api/v1/admin/products"), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.featured").value(true))
                .andExpect(jsonPath("$.data.categoryName").value("볼펜"))
                .andExpect(jsonPath("$.data.options", hasSize(2)))
                .andExpect(jsonPath("$.data.options[0].quantity").value(10))
                .andExpect(jsonPath("$.data.options[0].lowStockThreshold").value(3))
                .andExpect(jsonPath("$.data.options[0].stockStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.options[1].price").value(2800))
                .andExpect(jsonPath("$.data.options[1].stockStatus").value("LOW"))
                .andExpect(jsonPath("$.data.images[*].key", contains("products/jetstream-1.jpg", "products/jetstream-2.jpg")))
                .andExpect(jsonPath("$.data.stockStatus").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        int productId = JsonPath.read(response, "$.data.id");

        // 고객용 상세·검색에서 보인다 (고객에게는 수량 대신 상태만)
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("제트스트림 3색 볼펜"))
                .andExpect(jsonPath("$.data.options[1].stockStatus").value("LOW"))
                .andExpect(jsonPath("$.data.options[1].quantity").doesNotExist());
        mockMvc.perform(get("/api/v1/products").param("q", "제트스트림"))
                .andExpect(jsonPath("$.data.content[*].id", contains(productId)));
    }

    @Test
    void 옵션이_없는_상품은_기본_옵션_하나로_등록하고_빈_옵션_목록은_거절한다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        createProduct(cat, "공책", "[{\"name\":\"기본\",\"extraPrice\":0}]")
                .andExpect(jsonPath("$.data.options[0].quantity").value(0))
                .andExpect(jsonPath("$.data.stockStatus").value("SOLD_OUT"));

        send(post("/api/v1/admin/products"),
                "{\"categoryId\":" + cat + ",\"name\":\"옵션없음\",\"basePrice\":100,\"options\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("options"));
    }

    @Test
    void 상품_등록_입력값을_검증한다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        send(post("/api/v1/admin/products"),
                "{\"categoryId\":" + cat + ",\"name\":\"\",\"basePrice\":-1,\"options\":[{\"name\":\"기본\",\"extraPrice\":0,\"barcode\":\"한글!\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.fieldErrors.length()").value(3));
    }

    @Test
    void 없는_카테고리로는_등록할_수_없다() throws Exception {
        send(post("/api/v1/admin/products"),
                "{\"categoryId\":999999,\"name\":\"X\",\"basePrice\":100,\"options\":[{\"name\":\"기본\",\"extraPrice\":0}]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void 바코드는_중복될_수_없다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        createProduct(cat, "A", "[{\"name\":\"기본\",\"barcode\":\"111\",\"extraPrice\":0}]");

        // 이미 다른 상품이 쓰는 바코드
        send(post("/api/v1/admin/products"), productJson(cat, "B", "[{\"name\":\"기본\",\"barcode\":\"111\",\"extraPrice\":0}]"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_BARCODE"));
        // 한 요청 안에서 겹침
        send(post("/api/v1/admin/products"), productJson(cat, "C",
                "[{\"name\":\"a\",\"barcode\":\"222\",\"extraPrice\":0},{\"name\":\"b\",\"barcode\":\"222\",\"extraPrice\":0}]"))
                .andExpect(status().isConflict());
        // 빈 문자열 바코드는 '없음'이라 여러 개 있어도 된다
        send(post("/api/v1/admin/products"), productJson(cat, "D",
                "[{\"name\":\"a\",\"barcode\":\"\",\"extraPrice\":0},{\"name\":\"b\",\"barcode\":\"\",\"extraPrice\":0}]"))
                .andExpect(status().isOk());
        // 실패한 등록은 아무것도 남기지 않는다
        admin(get("/api/v1/admin/products")).andExpect(jsonPath("$.data.totalElements").value(2));
    }

    // ------------------------------------------------------------------ 조회·바코드

    @Test
    void 관리자_목록에는_숨김과_단종_상품도_나오고_상태와_카테고리와_검색으로_거를_수_있다() throws Exception {
        long writing = createCategory(null, "필기구", 1);
        long pens = createCategory(writing, "볼펜", 1);
        long office = createCategory(null, "사무용품", 2);
        long a = productId(createProduct(pens, "모나미 153 볼펜", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]"));
        long b = productId(createProduct(pens, "숨긴 볼펜", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]"));
        long c = productId(createProduct(office, "스테이플러", "[{\"name\":\"기본\",\"extraPrice\":0}]"));
        send(patch("/api/v1/admin/products/" + b + "/status"), "{\"status\":\"HIDDEN\"}").andExpect(status().isOk());
        send(patch("/api/v1/admin/products/" + c + "/status"), "{\"status\":\"DISCONTINUED\"}").andExpect(status().isOk());

        admin(get("/api/v1/admin/products"))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].id", contains((int) c, (int) b, (int) a)));   // 최신순
        admin(get("/api/v1/admin/products").param("status", "HIDDEN"))
                .andExpect(jsonPath("$.data.content[*].id", contains((int) b)));
        // 최상위 카테고리는 하위 카테고리 상품을 포함한다
        admin(get("/api/v1/admin/products").param("categoryId", String.valueOf(writing)))
                .andExpect(jsonPath("$.data.content[*].id", contains((int) b, (int) a)));
        admin(get("/api/v1/admin/products").param("q", "스테이플러"))
                .andExpect(jsonPath("$.data.content[*].id", contains((int) c)))
                .andExpect(jsonPath("$.data.content[0].stockStatus").value("SOLD_OUT"))
                .andExpect(jsonPath("$.data.content[0].status").value("DISCONTINUED"));
        // 고객에게는 판매 중인 것만
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(jsonPath("$.data.content[*].id", contains((int) a)));
    }

    @Test
    void 바코드로_옵션과_상품을_찾는다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = createProduct(cat, "볼펜",
                "[{\"name\":\"검정\",\"barcode\":\"8801234567890\",\"extraPrice\":0,\"quantity\":3},"
                        + "{\"name\":\"파랑\",\"barcode\":\"8801234567891\",\"extraPrice\":0,\"quantity\":4}]")
                .andReturn().getResponse().getContentAsString();
        int blueOptionId = JsonPath.read(created, "$.data.options[1].id");

        admin(get("/api/v1/admin/products/barcode/8801234567891"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedOptionId").value(blueOptionId))
                .andExpect(jsonPath("$.data.product.name").value("볼펜"))
                .andExpect(jsonPath("$.data.product.options", hasSize(2)));
        admin(get("/api/v1/admin/products/barcode/0000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PRODUCT_NOT_FOUND"));
        admin(get("/api/v1/admin/products/barcode/한글"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ 수정

    @Test
    void 상품을_수정하면_옵션은_id로_수정하고_없으면_추가하고_빠진_것은_삭제한다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        long other = createCategory(null, "기타", 2);
        String created = createProduct(cat, "공책",
                "[{\"name\":\"A5\",\"barcode\":\"100\",\"extraPrice\":0,\"quantity\":10},"
                        + "{\"name\":\"B5\",\"barcode\":\"200\",\"extraPrice\":500,\"quantity\":7},"
                        + "{\"name\":\"A4\",\"barcode\":\"300\",\"extraPrice\":800,\"quantity\":4}]")
                .andReturn().getResponse().getContentAsString();
        int productId = JsonPath.read(created, "$.data.id");
        int a5 = JsonPath.read(created, "$.data.options[0].id");
        int b5 = JsonPath.read(created, "$.data.options[1].id");

        // A5 이름·가격 수정, B5 유지(재고 값을 보내도 기존 옵션 재고는 안 바뀜), A4 삭제, 새 옵션 추가(삭제된 A4의 바코드를 이어 씀)
        String update = """
                {"categoryId":%d,"name":"고급 공책","brand":"모닝글로리","basePrice":2000,"featured":true,"status":"ON_SALE",
                 "options":[
                   {"id":%d,"name":"A5 (수정)","barcode":"100","extraPrice":100,"quantity":999},
                   {"id":%d,"name":"B5","barcode":"200","extraPrice":500},
                   {"name":"A3","barcode":"300","extraPrice":1500,"quantity":6}]}
                """.formatted(other, a5, b5);
        send(put("/api/v1/admin/products/" + productId), update)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("고급 공책"))
                .andExpect(jsonPath("$.data.categoryId").value((int) other))
                .andExpect(jsonPath("$.data.featured").value(true))
                .andExpect(jsonPath("$.data.options", hasSize(3)))
                .andExpect(jsonPath("$.data.options[0].name").value("A5 (수정)"))
                .andExpect(jsonPath("$.data.options[0].price").value(2100))
                .andExpect(jsonPath("$.data.options[0].quantity").value(10))      // 기존 재고는 그대로
                .andExpect(jsonPath("$.data.options[1].quantity").value(7))
                .andExpect(jsonPath("$.data.options[2].name").value("A3"))
                .andExpect(jsonPath("$.data.options[2].quantity").value(6));      // 새 옵션은 처음 재고

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_options", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventories", Integer.class)).isEqualTo(3);
    }

    @Test
    void 이미지는_보내면_교체하고_안_보내면_유지한다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = send(post("/api/v1/admin/products"), """
                {"categoryId":%d,"name":"가위","basePrice":3000,"options":[{"name":"기본","extraPrice":0}],
                 "imageKeys":["products/a.jpg","products/b.jpg"]}""".formatted(cat))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.data.id");

        String keep = "{\"categoryId\":" + cat + ",\"name\":\"가위\",\"basePrice\":3000,"
                + "\"options\":[{\"id\":%d,\"name\":\"기본\",\"extraPrice\":0}]}";
        int optionId = JsonPath.read(created, "$.data.options[0].id");
        send(put("/api/v1/admin/products/" + id), keep.formatted(optionId))
                .andExpect(jsonPath("$.data.images", hasSize(2)));

        send(put("/api/v1/admin/products/" + id), ("{\"categoryId\":" + cat + ",\"name\":\"가위\",\"basePrice\":3000,"
                + "\"options\":[{\"id\":%d,\"name\":\"기본\",\"extraPrice\":0}],\"imageKeys\":[\"products/c.jpg\"]}").formatted(optionId))
                .andExpect(jsonPath("$.data.images[*].key", contains("products/c.jpg")));

        send(put("/api/v1/admin/products/" + id), ("{\"categoryId\":" + cat + ",\"name\":\"가위\",\"basePrice\":3000,"
                + "\"options\":[{\"id\":%d,\"name\":\"기본\",\"extraPrice\":0}],\"imageKeys\":[]}").formatted(optionId))
                .andExpect(jsonPath("$.data.images", hasSize(0)));
    }

    @Test
    void 다른_상품의_옵션_id를_보내면_404() throws Exception {
        long cat = createCategory(null, "문구", 1);
        int first = JsonPath.read(createProduct(cat, "A", "[{\"name\":\"기본\",\"extraPrice\":0}]")
                .andReturn().getResponse().getContentAsString(), "$.data.id");
        int foreignOption = JsonPath.read(createProduct(cat, "B", "[{\"name\":\"기본\",\"extraPrice\":0}]")
                .andReturn().getResponse().getContentAsString(), "$.data.options[0].id");

        send(put("/api/v1/admin/products/" + first), productJson(cat, "A",
                "[{\"id\":" + foreignOption + ",\"name\":\"기본\",\"extraPrice\":0}]"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("OPTION_NOT_FOUND"));
    }

    @Test
    void 숨김_처리하면_고객에게_안_보이고_다시_판매하면_보인다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        long id = productId(createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]"));

        send(patch("/api/v1/admin/products/" + id + "/status"), "{\"status\":\"HIDDEN\"}")
                .andExpect(jsonPath("$.data.status").value("HIDDEN"));
        mockMvc.perform(get("/api/v1/products/" + id)).andExpect(status().isNotFound());
        admin(get("/api/v1/admin/products/" + id)).andExpect(status().isOk());

        send(patch("/api/v1/admin/products/" + id + "/status"), "{\"status\":\"ON_SALE\"}").andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products/" + id)).andExpect(status().isOk());

        send(patch("/api/v1/admin/products/" + id + "/status"), "{\"status\":\"BOGUS\"}")
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ 삭제

    @Test
    void 상품을_삭제하면_옵션과_재고도_함께_사라진다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        long id = productId(createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]"));

        admin(delete("/api/v1/admin/products/" + id)).andExpect(status().isOk());

        admin(get("/api/v1/admin/products/" + id)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_options", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventories", Integer.class)).isZero();
    }

    @Test
    void 장바구니에_담긴_적_있는_상품은_삭제할_수_없고_아무것도_지워지지_않는다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":5}]")
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.data.id");
        int optionId = JsonPath.read(created, "$.data.options[0].id");
        putInCart(optionId);

        admin(delete("/api/v1/admin/products/" + id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PRODUCT_IN_USE"));

        // 롤백되어 재고까지 그대로
        admin(get("/api/v1/admin/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.options[0].quantity").value(5));
    }

    @Test
    void 장바구니에_쓰인_옵션을_빼고_수정하면_거절되고_다른_변경도_적용되지_않는다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = createProduct(cat, "공책",
                "[{\"name\":\"A5\",\"extraPrice\":0,\"quantity\":10},{\"name\":\"B5\",\"extraPrice\":0,\"quantity\":7}]")
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.data.id");
        int a5 = JsonPath.read(created, "$.data.options[0].id");
        int b5 = JsonPath.read(created, "$.data.options[1].id");
        putInCart(b5);

        // B5(장바구니에 있음)를 빼고, 이름도 바꾸는 요청
        send(put("/api/v1/admin/products/" + id), productJson(cat, "이름 바꿈",
                "[{\"id\":" + a5 + ",\"name\":\"A5\",\"extraPrice\":0}]"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OPTION_IN_USE"));

        admin(get("/api/v1/admin/products/" + id))
                .andExpect(jsonPath("$.data.name").value("공책"))
                .andExpect(jsonPath("$.data.options", hasSize(2)))
                .andExpect(jsonPath("$.data.options[1].quantity").value(7));
    }

    // ------------------------------------------------------------------ 재고

    @Test
    void 재고_수량을_바꾸면_고객에게_보이는_상태가_바뀐다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":10}]")
                .andReturn().getResponse().getContentAsString();
        int productId = JsonPath.read(created, "$.data.id");
        int optionId = JsonPath.read(created, "$.data.options[0].id");

        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":2}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(2))
                .andExpect(jsonPath("$.data.stockStatus").value("LOW"));
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(jsonPath("$.data.options[0].stockStatus").value("LOW"));

        // 소량 기준을 올리면 같은 수량도 소량, 수량과 상관없이 품절 표시도 가능
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":8,\"lowStockThreshold\":10}")
                .andExpect(jsonPath("$.data.stockStatus").value("LOW"));
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"soldOut\":true}")
                .andExpect(jsonPath("$.data.quantity").value(8))        // 보내지 않은 값은 그대로
                .andExpect(jsonPath("$.data.stockStatus").value("SOLD_OUT"));
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(jsonPath("$.data.stockStatus").value("SOLD_OUT"));
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"soldOut\":false,\"quantity\":0}")
                .andExpect(jsonPath("$.data.stockStatus").value("SOLD_OUT"));   // 수량 0은 품절
    }

    @Test
    void 재고_수정은_낙관적_락으로_오래된_화면의_덮어쓰기를_막는다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        String created = createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":10}]")
                .andReturn().getResponse().getContentAsString();
        int optionId = JsonPath.read(created, "$.data.options[0].id");
        int version = JsonPath.read(created, "$.data.options[0].version");

        // 화면 A, B가 같은 version을 읽고, A가 먼저 저장
        String first = send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":9,\"version\":" + version + "}")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int newVersion = JsonPath.read(first, "$.data.version");
        assertThat(newVersion).isGreaterThan(version);

        // B는 옛 version이라 거절
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":1,\"version\":" + version + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONCURRENT_MODIFICATION"));
        assertThat(jdbc.queryForObject("SELECT quantity FROM inventories WHERE option_id = ?", Integer.class, optionId))
                .isEqualTo(9);

        // 새로 읽은 version으로는 저장된다. version을 안 보내면 검사 없이 저장
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":8,\"version\":" + newVersion + "}")
                .andExpect(status().isOk());
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":7}").andExpect(status().isOk());
    }

    @Test
    void 재고_수정_입력값과_대상을_검증한다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        int optionId = JsonPath.read(createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":10}]")
                .andReturn().getResponse().getContentAsString(), "$.data.options[0].id");

        send(patch("/api/v1/admin/inventories/" + optionId), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("quantity"));
        send(patch("/api/v1/admin/inventories/999999"), "{\"quantity\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("OPTION_NOT_FOUND"));
    }

    @Test
    void 재고_행이_없는_옵션도_수정하면_만들어진다() throws Exception {
        long cat = createCategory(null, "문구", 1);
        int optionId = JsonPath.read(createProduct(cat, "풀", "[{\"name\":\"기본\",\"extraPrice\":0,\"quantity\":10}]")
                .andReturn().getResponse().getContentAsString(), "$.data.options[0].id");
        jdbc.update("DELETE FROM inventories WHERE option_id = ?", optionId);

        send(patch("/api/v1/admin/inventories/" + optionId), "{\"quantity\":4}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(4))
                .andExpect(jsonPath("$.data.stockStatus").value("AVAILABLE"));
    }

    // ------------------------------------------------------------------ 도우미

    ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + adminToken));
    }

    ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return admin(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    long createCategory(Long parentId, String name, int sortOrder) throws Exception {
        String body = "{" + (parentId == null ? "" : "\"parentId\":" + parentId + ",")
                + "\"name\":\"" + name + "\",\"sortOrder\":" + sortOrder + "}";
        String response = send(post("/api/v1/admin/categories"), body)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    String productJson(long categoryId, String name, String optionsJson) {
        return "{\"categoryId\":" + categoryId + ",\"name\":\"" + name + "\",\"basePrice\":1000,\"options\":" + optionsJson + "}";
    }

    ResultActions createProduct(long categoryId, String name, String optionsJson) throws Exception {
        return send(post("/api/v1/admin/products"), productJson(categoryId, name, optionsJson))
                .andExpect(status().isOk());
    }

    long productId(ResultActions created) throws Exception {
        String body = created.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    /** 장바구니(FK)에 옵션을 담아 "쓰인 적 있는" 상태로 만든다. */
    void putInCart(long optionId) {
        jdbc.update("INSERT INTO users (name, role, status, marketing_agreed, created_at, updated_at)"
                + " VALUES ('장바구니 손님', 'CUSTOMER', 'ACTIVE', FALSE, NOW(6), NOW(6))");
        Long userId = jdbc.queryForObject("SELECT MAX(id) FROM users", Long.class);
        jdbc.update("INSERT INTO cart_items (user_id, option_id, quantity, created_at, updated_at)"
                + " VALUES (?, ?, 1, NOW(6), NOW(6))", userId, optionId);
    }
}
