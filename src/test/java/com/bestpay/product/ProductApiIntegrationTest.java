package com.bestpay.product;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.product.domain.Category;
import com.bestpay.product.domain.Inventory;
import com.bestpay.product.domain.Product;
import com.bestpay.product.domain.ProductOption;
import com.bestpay.product.domain.ProductStatus;
import com.bestpay.product.repository.CategoryRepository;
import com.bestpay.product.repository.InventoryRepository;
import com.bestpay.product.repository.ProductRepository;
import com.bestpay.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 카테고리·상품 조회 API. 실제 MySQL(FULLTEXT ngram 검색 포함)로 검증한다. 로그인 없이 호출한다.
 */
@IntegrationTest
class ProductApiIntegrationTest {

    static final long STORE = 1L;

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired InventoryRepository inventoryRepository;

    Category writing;      // 필기구
    Category pens;         //   └ 볼펜
    Category pencils;      //   └ 연필
    Category hiddenChild;  //   └ (숨김)
    Category office;       // 사무용품
    Category hiddenRoot;   // (숨김 최상위)
    Category hiddenRootChild;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM product_images");
        jdbc.update("DELETE FROM inventories");
        jdbc.update("DELETE FROM product_options");
        jdbc.update("DELETE FROM products");
        jdbc.update("DELETE FROM categories WHERE parent_id IS NOT NULL");
        jdbc.update("DELETE FROM categories");

        tx.executeWithoutResult(s -> {
            office = categoryRepository.save(Category.root(STORE, "사무용품", 2));
            writing = categoryRepository.save(Category.root(STORE, "필기구", 1));
            pencils = categoryRepository.save(Category.child(writing, "연필", 2));
            pens = categoryRepository.save(Category.child(writing, "볼펜", 1));
            hiddenChild = Category.child(writing, "숨김 하위", 3);
            hiddenChild.hide();
            categoryRepository.save(hiddenChild);
            hiddenRoot = Category.root(STORE, "숨김 최상위", 3);
            hiddenRoot.hide();
            categoryRepository.save(hiddenRoot);
            hiddenRootChild = categoryRepository.save(Category.child(hiddenRoot, "숨김 최상위의 하위", 1));
        });
    }

    // ------------------------------------------------------------------ 카테고리

    @Test
    void 카테고리는_보이는_것만_정렬순서대로_트리로_내려준다() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name", contains("필기구", "사무용품")))
                .andExpect(jsonPath("$.data[0].children[*].name", contains("볼펜", "연필")))
                .andExpect(jsonPath("$.data[1].children").isEmpty());
    }

    // ------------------------------------------------------------------ 목록

    @Test
    void 목록에는_판매중이고_보이는_카테고리의_상품만_나온다() throws Exception {
        product(pens, "모나미 153 볼펜", "모나미", 300, 10);
        Product hidden = product(pens, "숨긴 볼펜", "모나미", 500, 10);
        tx.executeWithoutResult(s -> productRepository.findById(hidden.getId()).orElseThrow().changeStatus(ProductStatus.HIDDEN));
        product(hiddenChild, "숨김 카테고리 상품", null, 1000, 10);
        product(hiddenRootChild, "숨김 최상위 카테고리 상품", null, 1000, 10);

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].name", contains("모나미 153 볼펜")))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void 최상위_카테고리로_조회하면_하위_카테고리_상품까지_나온다() throws Exception {
        product(pens, "볼펜A", null, 1000, 10);
        product(pencils, "연필A", null, 500, 10);
        product(office, "테이프A", null, 2000, 10);

        mockMvc.perform(get("/api/v1/products").param("categoryId", writing.getId().toString()))
                .andExpect(jsonPath("$.data.content[*].name", containsInAnyOrder("볼펜A", "연필A")));
        mockMvc.perform(get("/api/v1/products").param("categoryId", pens.getId().toString()))
                .andExpect(jsonPath("$.data.content[*].name", contains("볼펜A")));
    }

    @Test
    void 없거나_숨긴_카테고리로_조회하면_404() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("categoryId", hiddenRoot.getId().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/products").param("categoryId", hiddenRootChild.getId().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products").param("categoryId", "999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 두_글자_이상은_FULLTEXT로_상품명과_브랜드를_검색한다() throws Exception {
        product(pens, "모나미 153 볼펜", "모나미", 300, 10);
        product(pens, "제트스트림 3색 볼펜", "유니", 3500, 10);
        product(pencils, "노리스 연필 HB", "스테들러", 800, 10);

        mockMvc.perform(get("/api/v1/products").param("q", "볼펜"))
                .andExpect(jsonPath("$.data.content[*].name", containsInAnyOrder("모나미 153 볼펜", "제트스트림 3색 볼펜")));
        // 브랜드로도 검색
        mockMvc.perform(get("/api/v1/products").param("q", "스테들러"))
                .andExpect(jsonPath("$.data.content[*].name", contains("노리스 연필 HB")));
        // 단어 중간 일부
        mockMvc.perform(get("/api/v1/products").param("q", "스트림"))
                .andExpect(jsonPath("$.data.content[*].name", contains("제트스트림 3색 볼펜")));
        // 띄어쓰기 포함 구문은 붙어 있는 순서대로
        mockMvc.perform(get("/api/v1/products").param("q", "153 볼펜"))
                .andExpect(jsonPath("$.data.content[*].name", contains("모나미 153 볼펜")));
        mockMvc.perform(get("/api/v1/products").param("q", "지우개"))
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void 한_글자_검색은_부분일치로_찾는다() throws Exception {
        product(pens, "모나미 153 볼펜", "모나미", 300, 10);
        product(pens, "마일드라이너 형광펜", "제브라", 1200, 10);
        product(pencils, "노리스 연필 HB", "스테들러", 800, 10);

        mockMvc.perform(get("/api/v1/products").param("q", "펜"))
                .andExpect(jsonPath("$.data.content[*].name", containsInAnyOrder("모나미 153 볼펜", "마일드라이너 형광펜")));
    }

    @Test
    void 검색어의_특수문자는_검색_문법으로_해석하지_않는다() throws Exception {
        product(pens, "모나미 153 볼펜", "모나미", 300, 10);

        for (String q : new String[] {"%", "_", "\"", "볼펜*", "+볼펜 -모나미", "100%", "(볼펜)"}) {
            mockMvc.perform(get("/api/v1/products").param("q", q))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/v1/products").param("q", "%"))
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void 가격순_정렬과_페이지() throws Exception {
        product(pens, "B", null, 2000, 10);
        product(pens, "A", null, 1000, 10);
        product(pens, "C", null, 3000, 10);

        mockMvc.perform(get("/api/v1/products").param("sort", "PRICE_ASC"))
                .andExpect(jsonPath("$.data.content[*].price", contains(1000, 2000, 3000)));
        mockMvc.perform(get("/api/v1/products").param("sort", "PRICE_DESC").param("size", "2"))
                .andExpect(jsonPath("$.data.content[*].price", contains(3000, 2000)))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true));
        mockMvc.perform(get("/api/v1/products").param("sort", "PRICE_DESC").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.data.content[*].price", contains(1000)))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 인기상품만_조회() throws Exception {
        Product star = product(pens, "인기 볼펜", null, 1000, 10);
        product(pens, "일반 볼펜", null, 1000, 10);
        tx.executeWithoutResult(s -> productRepository.findById(star.getId()).orElseThrow().markFeatured(true));

        mockMvc.perform(get("/api/v1/products").param("featured", "true"))
                .andExpect(jsonPath("$.data.content[*].name", contains("인기 볼펜")))
                .andExpect(jsonPath("$.data.content[0].featured").value(true));
    }

    @Test
    void 목록_항목은_최저가_썸네일_재고상태를_담는다() throws Exception {
        Long id = tx.execute(s -> {
            Product p = Product.create(pens, "제트스트림", "유니", "설명", 3000);
            ProductOption black = p.addOption("블랙", "8801", 0);
            ProductOption set = p.addOption("3개 세트", "8802", 5000);
            p.addImage("products/jet-1.jpg");
            p.addImage("products/jet-2.jpg");
            productRepository.save(p);
            inventoryRepository.save(new Inventory(black, 0));   // 품절
            inventoryRepository.save(new Inventory(set, 2));     // 소량
            return p.getId();
        });

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(jsonPath("$.data.content[0].id").value(id))
                .andExpect(jsonPath("$.data.content[0].price").value(3000))
                .andExpect(jsonPath("$.data.content[0].thumbnailUrl", endsWith("/products/jet-1.jpg")))
                .andExpect(jsonPath("$.data.content[0].stockStatus").value("LOW"));
    }

    @Test
    void 잘못된_목록_파라미터는_400() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("sort", "CHEAPEST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/v1/products").param("size", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/products").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ 상세

    @Test
    void 상세는_옵션별_가격과_재고상태를_담는다() throws Exception {
        Long id = tx.execute(s -> {
            Product p = Product.create(pens, "모나미 153", "모나미", "국민 볼펜", 300);
            ProductOption black = p.addOption("검정", null, 0);
            ProductOption red = p.addOption("빨강", null, 0);
            ProductOption blue = p.addOption("파랑", null, 0);
            ProductOption set = p.addOption("12자루", null, 3000);   // 재고 행 없음
            p.addImage("products/monami.jpg");
            productRepository.save(p);
            inventoryRepository.save(new Inventory(black, 100));
            inventoryRepository.save(new Inventory(red, 3));
            Inventory blueStock = new Inventory(blue, 50);
            blueStock.markSoldOut(true);                             // 사장님이 직접 품절 처리
            inventoryRepository.save(blueStock);
            return p.getId();
        });

        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("모나미 153"))
                .andExpect(jsonPath("$.data.categoryName").value("볼펜"))
                .andExpect(jsonPath("$.data.imageUrls[0]", endsWith("/products/monami.jpg")))
                .andExpect(jsonPath("$.data.options[*].name", contains("검정", "빨강", "파랑", "12자루")))
                .andExpect(jsonPath("$.data.options[*].price", contains(300, 300, 300, 3300)))
                .andExpect(jsonPath("$.data.options[*].stockStatus", contains("AVAILABLE", "LOW", "SOLD_OUT", "SOLD_OUT")))
                .andExpect(jsonPath("$.data.stockStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.options[0].quantity").doesNotExist());   // 정확한 수량은 노출하지 않음
    }

    @Test
    void 판매중이_아니거나_없는_상품은_404() throws Exception {
        Product p = product(pens, "단종 볼펜", null, 500, 10);
        tx.executeWithoutResult(s -> productRepository.findById(p.getId()).orElseThrow().changeStatus(ProductStatus.DISCONTINUED));
        Product inHidden = product(hiddenChild, "숨김 카테고리 상품", null, 500, 10);
        Product underHiddenRoot = product(hiddenRootChild, "숨김 최상위 아래 상품", null, 500, 10);

        mockMvc.perform(get("/api/v1/products/{id}", p.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PRODUCT_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/products/{id}", inHidden.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/{id}", underHiddenRoot.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/{id}", 999999))
                .andExpect(status().isNotFound());
    }

    /** "기본" 옵션 하나 + 재고를 가진 상품 */
    private Product product(Category category, String name, String brand, int price, int quantity) {
        return tx.execute(s -> {
            Product p = Product.create(category, name, brand, null, price);
            ProductOption option = p.addOption("기본", null, 0);
            productRepository.save(p);
            inventoryRepository.save(new Inventory(option, quantity));
            return p;
        });
    }
}
