package com.bestpay.pickup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.security.JwtProvider;
import com.bestpay.pickup.dto.PickupSlotsResponse;
import com.bestpay.pickup.service.PickupSlotService;
import com.bestpay.support.IntegrationTest;
import com.bestpay.user.domain.UserRole;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** 픽업 슬롯. 실제 MySQL로 검증한다. 지난 시간의 영향을 받지 않도록 주로 내일 날짜를 쓴다. */
@IntegrationTest
class PickupSlotIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtProvider jwtProvider;
    @Autowired PickupSlotService pickupSlotService;

    final LocalDate tomorrow = LocalDate.now().plusDays(1);

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM pickup_slots");
        saveSettings("10:00", "12:00", 30, 2, "[]", false);
    }

    @AfterEach
    void restore() {
        jdbc.update("DELETE FROM pickup_slots");
        jdbc.update("UPDATE stores SET name = '샘플 문구점' WHERE id = 1");
        jdbc.update("UPDATE store_settings SET business_hours = ?, holidays = '[]', slot_interval_min = 30, "
                + "slot_max_orders = 5, auto_reject_min = 10, is_ordering_paused = FALSE WHERE store_id = 1",
                "{\"MON\":{\"open\":\"09:00\",\"close\":\"21:00\"},\"SUN\":null}");
    }

    @Test
    void 설정을_저장하면_7일치_슬롯이_생기고_로그인_없이_조회한다() throws Exception {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pickup_slots", Integer.class)).isEqualTo(7 * 4);

        mockMvc.perform(get("/api/v1/pickup-slots").param("date", tomorrow.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.date").value(tomorrow.toString()))
                .andExpect(jsonPath("$.data.slots.length()").value(4))
                .andExpect(jsonPath("$.data.slots[0].time").value("10:00"))
                .andExpect(jsonPath("$.data.slots[3].time").value("11:30"))
                .andExpect(jsonPath("$.data.slots[0].available").value(true));
    }

    @Test
    void 하루_종일_영업해도_시간순으로_내려준다() throws Exception {
        saveSettings("00:00", "23:59", 60, 2, "[]", false);

        assertThat(slots(tomorrow)).hasSize(23).extracting(PickupSlotsResponse.Slot::time).isSorted();
    }

    @Test
    void 다시_생성해도_중복이_없고_예약_수가_유지된다() {
        pickupSlotService.reserve(slot(0).id());
        pickupSlotService.generateUpcoming();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pickup_slots", Integer.class)).isEqualTo(28);
        assertThat(reserved(slot(0).id())).isEqualTo(1);
    }

    @Test
    void 정원이_차면_마감되고_자리를_돌려주면_다시_열린다() {
        long id = slot(0).id();
        pickupSlotService.reserve(id);
        pickupSlotService.reserve(id);

        assertThat(slot(0).available()).isFalse();
        assertFails(() -> pickupSlotService.reserve(id), ErrorCode.PICKUP_SLOT_FULL);

        pickupSlotService.release(id);
        assertThat(slot(0).available()).isTrue();
    }

    @Test
    void 정원을_줄이면_기존_예약은_두고_새_예약만_새_정원을_따른다() throws Exception {
        long id = slot(0).id();
        pickupSlotService.reserve(id);
        pickupSlotService.reserve(id);

        saveSettings("10:00", "12:00", 30, 1, "[]", false);
        pickupSlotService.release(id);   // 예약 1건, 새 정원 1

        assertThat(slot(0).available()).isFalse();
        assertFails(() -> pickupSlotService.reserve(id), ErrorCode.PICKUP_SLOT_FULL);
    }

    @Test
    void 영업시간이_바뀌면_없어진_시간은_조회도_예약도_안_된다() throws Exception {
        long ten = slot(0).id();
        saveSettings("11:00", "13:00", 60, 2, "[]", false);

        assertThat(slots(tomorrow)).extracting(PickupSlotsResponse.Slot::time)
                .containsExactly(LocalTime.of(11, 0), LocalTime.of(12, 0));
        assertFails(() -> pickupSlotService.reserve(ten), ErrorCode.PICKUP_SLOT_UNAVAILABLE);
    }

    @Test
    void 휴무일은_비어_있고_일시중지면_모두_선택할_수_없다() throws Exception {
        saveSettings("10:00", "12:00", 30, 2, "[\"" + tomorrow + "\"]", false);
        assertThat(slots(tomorrow)).isEmpty();

        saveSettings("10:00", "12:00", 30, 2, "[]", true);
        mockMvc.perform(get("/api/v1/pickup-slots").param("date", tomorrow.toString()))
                .andExpect(jsonPath("$.data.orderingPaused").value(true));
        assertThat(slots(tomorrow)).hasSize(4).noneMatch(PickupSlotsResponse.Slot::available);
    }

    @Test
    void 오늘은_지나지_않은_시간만_보인다() throws Exception {
        saveSettings("00:00", "23:59", 60, 2, "[]", false);
        LocalTime before = LocalTime.now();

        assertThat(slots(null)).allMatch(s -> s.time().isAfter(before));
    }

    @Test
    void 조회할_수_있는_날짜는_오늘부터_7일() throws Exception {
        for (LocalDate date : List.of(LocalDate.now().minusDays(1), LocalDate.now().plusDays(7))) {
            mockMvc.perform(get("/api/v1/pickup-slots").param("date", date.toString()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        }
        assertThat(slots(LocalDate.now().plusDays(6))).hasSize(4);
    }

    @Test
    void 동시에_예약해도_정원을_넘지_않는다() throws Exception {
        saveSettings("10:00", "12:00", 30, 3, "[]", false);
        long id = slot(0).id();

        try (var pool = Executors.newFixedThreadPool(8)) {
            List<CompletableFuture<Boolean>> results = IntStream.range(0, 8)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                        try {
                            pickupSlotService.reserve(id);
                            return true;
                        } catch (BusinessException e) {
                            return false;
                        }
                    }, pool))
                    .toList();
            assertThat(results.stream().map(CompletableFuture::join).filter(r -> r)).hasSize(3);
        }
        assertThat(reserved(id)).isEqualTo(3);
    }

    private void saveSettings(String open, String close, int interval, int max, String holidays, boolean paused)
            throws Exception {
        String hours = Stream.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                .map(d -> "\"" + d + "\":{\"open\":\"" + open + "\",\"close\":\"" + close + "\"}")
                .collect(Collectors.joining(",", "{", "}"));
        String body = "{\"name\":\"샘플 문구점\",\"businessHours\":" + hours + ",\"holidays\":" + holidays
                + ",\"slotIntervalMin\":" + interval + ",\"slotMaxOrders\":" + max
                + ",\"autoRejectMin\":10,\"orderingPaused\":" + paused + "}";
        mockMvc.perform(put("/api/v1/admin/settings")
                        .header("Authorization", "Bearer " + jwtProvider.createAccessToken(1L, UserRole.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    private List<PickupSlotsResponse.Slot> slots(LocalDate date) {
        return pickupSlotService.getSlots(date).slots();
    }

    private PickupSlotsResponse.Slot slot(int index) {
        return slots(tomorrow).get(index);
    }

    private int reserved(long id) {
        return jdbc.queryForObject("SELECT reserved_count FROM pickup_slots WHERE id = ?", Integer.class, id);
    }

    private void assertFails(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
