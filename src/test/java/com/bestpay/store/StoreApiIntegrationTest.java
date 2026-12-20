package com.bestpay.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.security.JwtProvider;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 매장 정보·설정 API. 실제 MySQL로 검증한다. */
@IntegrationTest
class StoreApiIntegrationTest {

    private static final String VALID = """
            {
              "name": "테스트 문구점", "phone": "02-123-4567", "address": "서울특별시 중구 세종대로 110",
              "addressDetail": "1층", "latitude": 37.56650001234, "longitude": 126.9780, "locationNote": "2번 출구 앞",
              "businessHours": {"MON": {"open": "10:00", "close": "19:30"}, "SUN": null},
              "holidays": ["2099-01-02", "2099-01-01", "2099-01-01", "2000-01-01"],
              "slotIntervalMin": 20, "slotMaxOrders": 3, "autoRejectMin": 15, "orderingPaused": true
            }
            """;

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;

    /** 매장 행은 마이그레이션이 만든 것을 함께 쓰므로 원래 값으로 되돌린다. */
    @AfterEach
    void restore() {
        jdbc.update("UPDATE stores SET name = '샘플 문구점', phone = NULL, address = NULL, address_detail = NULL, "
                + "latitude = NULL, longitude = NULL, location_note = NULL WHERE id = 1");
        jdbc.update("UPDATE store_settings SET business_hours = ?, holidays = '[]', slot_interval_min = 30, "
                + "slot_max_orders = 5, auto_reject_min = 10, is_ordering_paused = FALSE WHERE store_id = 1",
                "{\"MON\":{\"open\":\"09:00\",\"close\":\"21:00\"},\"SUN\":null}");
    }

    @Test
    void 로그인하지_않아도_매장_정보를_본다() throws Exception {
        mockMvc.perform(get("/api/v1/store"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("샘플 문구점"))
                .andExpect(jsonPath("$.data.latitude").value(nullValue()))
                .andExpect(jsonPath("$.data.businessHours.MON.open").value("09:00"))
                .andExpect(jsonPath("$.data.orderingPaused").value(false))
                .andExpect(jsonPath("$.data.open").isBoolean());
    }

    @Test
    void 영업시간은_월요일부터_내려준다() throws Exception {
        String body = mockMvc.perform(get("/api/v1/store")).andReturn().getResponse().getContentAsString();
        assertThat(body.indexOf("\"MON\"")).isLessThan(body.indexOf("\"SUN\""));

        save(VALID);
        body = mockMvc.perform(get("/api/v1/store")).andReturn().getResponse().getContentAsString();
        assertThat(body).containsSubsequence("\"MON\"", "\"TUE\"", "\"WED\"", "\"THU\"", "\"FRI\"", "\"SAT\"", "\"SUN\"");
    }

    @Test
    void 관리자가_저장하면_고객_화면에_반영된다() throws Exception {
        save(VALID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.latitude").value(37.5665))
                .andExpect(jsonPath("$.data.holidays", contains("2000-01-01", "2099-01-01", "2099-01-02")))
                .andExpect(jsonPath("$.data.businessHours.TUE").value(nullValue()))
                .andExpect(jsonPath("$.data.slotIntervalMin").value(20));

        mockMvc.perform(get("/api/v1/store"))
                .andExpect(jsonPath("$.data.name").value("테스트 문구점"))
                .andExpect(jsonPath("$.data.locationNote").value("2번 출구 앞"))
                .andExpect(jsonPath("$.data.businessHours.MON.close").value("19:30"))
                .andExpect(jsonPath("$.data.orderingPaused").value(true))
                // 지난 휴무일은 고객에게 보내지 않는다
                .andExpect(jsonPath("$.data.holidays", contains("2099-01-01", "2099-01-02")));

        mockMvc.perform(get("/api/v1/admin/settings").header("Authorization", bearer(UserRole.ADMIN)))
                .andExpect(jsonPath("$.data.autoRejectMin").value(15))
                .andExpect(jsonPath("$.data.address").value("서울특별시 중구 세종대로 110"));
    }

    @Test
    void 설정은_관리자만_볼_수_있다() throws Exception {
        mockMvc.perform(get("/api/v1/admin/settings")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/settings").header("Authorization", bearer(UserRole.CUSTOMER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void 잘못된_값은_저장하지_않는다() throws Exception {
        String[] invalid = {
                VALID.replace("37.56650001234", "90.1"),
                VALID.replace("126.9780", "180.1"),
                VALID.replace("\"longitude\": 126.9780,", ""),
                VALID.replace("\"19:30\"", "\"09:00\""),
                VALID.replace("\"SUN\": null", "\"HOLIDAY\": null"),
                VALID.replace("\"slotIntervalMin\": 20", "\"slotIntervalMin\": 5"),
                VALID.replace("\"name\": \"테스트 문구점\"", "\"name\": \" \""),
                VALID.replace("02-123-4567", "전화"),
        };
        for (String body : invalid) {
            save(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        }
        mockMvc.perform(get("/api/v1/store")).andExpect(jsonPath("$.data.name").value("샘플 문구점"));
    }

    private ResultActions save(String body) throws Exception {
        return mockMvc.perform(put("/api/v1/admin/settings")
                .header("Authorization", bearer(UserRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String bearer(UserRole role) {
        return "Bearer " + jwtProvider.createAccessToken(1L, role);
    }
}
