package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void datVeThanhCong_standardVaGoldGiam20PhanTram() throws Exception {
        int beforeSeats = showtimeRepository.findById(9L).orElseThrow().getAvailableSeats();

        // Khách STANDARD (id=2), suất 9 (price=80000), quantity=2 => 160000
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 2, "showtimeId": 9, "quantity": 2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty());

        // Khách GOLD (id=1), suất 9 (price=80000), quantity=1 => giảm 20% = 64000
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 1, "showtimeId": 9, "quantity": 1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(64000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        int afterSeats = showtimeRepository.findById(9L).orElseThrow().getAvailableSeats();
        assertEquals(beforeSeats - 3, afterSeats);
    }

    @Test
    void datVeSaiDuLieuHoacKhongTonTai_tra400Va404() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 2, "showtimeId": 9, "quantity": 7}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 9999, "showtimeId": 9, "quantity": 1}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void datVeKhongDuGhe_tra409VaGiuNguyenSoGhe() throws Exception {
        // Suất 10 có available_seats = 0 trong data.sql
        int beforeSeats = showtimeRepository.findById(10L).orElseThrow().getAvailableSeats();
        long beforeBookings = bookingRepository.count();

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 2, "showtimeId": 10, "quantity": 1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertEquals(beforeSeats, showtimeRepository.findById(10L).orElseThrow().getAvailableSeats());
        assertEquals(beforeBookings, bookingRepository.count());
    }

    @Test
    void thanhToanBiTuChoi_tra402VaHoanTacDuLieu() throws Exception {
        // Suất 14 có price = 250000; khách STANDARD (id=2) đặt 5 vé => 1.250.000 > 1.000.000
        int beforeSeats = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();
        long beforeBookings = bookingRepository.count();

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 2, "showtimeId": 14, "quantity": 5}
                                """))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertEquals(beforeSeats, showtimeRepository.findById(14L).orElseThrow().getAvailableSeats());
        assertEquals(beforeBookings, bookingRepository.count());
    }

    @Test
    void huyVe_hoanTraGheVaChanHuyLai() throws Exception {
        int beforeSeats = showtimeRepository.findById(5L).orElseThrow().getAvailableSeats();

        MvcResult created = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 2, "showtimeId": 5, "quantity": 2}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(created.getResponse().getContentAsString());
        long bookingId = json.get("id").asLong();

        assertEquals(beforeSeats - 2, showtimeRepository.findById(5L).orElseThrow().getAvailableSeats());

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(beforeSeats, showtimeRepository.findById(5L).orElseThrow().getAvailableSeats());

        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
    }

    @Test
    void datVeDongThoi_khongBanVuotSoGheVaDungKhiLanThanhToanLoi() throws Exception {
        // Suất 7 có available_seats = 8; 6 luồng cùng đặt mỗi luồng 2 vé => tối đa 4 thành công, 2 hết ghế
        Showtime s7 = showtimeRepository.findById(7L).orElseThrow();
        int initialSeats7 = s7.getAvailableSeats();
        int threads = 6;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"customerId": 2, "showtimeId": 7, "quantity": 2}
                                        """))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int okCount = 0;
        int conflictCount = 0;
        for (Future<Integer> f : futures) {
            int code = f.get();
            if (code == 201) {
                okCount++;
            } else if (code == 409) {
                conflictCount++;
            }
        }
        pool.shutdown();

        int expectedOk = initialSeats7 / 2;
        assertEquals(expectedOk, okCount);
        assertEquals(threads - expectedOk, conflictCount);
        int finalSeats7 = showtimeRepository.findById(7L).orElseThrow().getAvailableSeats();
        assertTrue(finalSeats7 >= 0);
        assertEquals(initialSeats7 - okCount * 2, finalSeats7);

        // Suất 14 (price=250000): trộn đồng thời request hợp lệ (quantity=2 -> 500k) và quá hạn mức (quantity=5 -> 1.25M)
        int initialSeats14 = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();
        ExecutorService mixedPool = Executors.newFixedThreadPool(6);
        CountDownLatch mixedReady = new CountDownLatch(6);
        CountDownLatch mixedStart = new CountDownLatch(1);
        List<Future<Integer>> mixedFutures = new ArrayList<>();

        for (int i = 0; i < 6; i++) {
            final int qty = (i % 2 == 0) ? 2 : 5;
            mixedFutures.add(mixedPool.submit(() -> {
                mixedReady.countDown();
                mixedStart.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"customerId\": 2, \"showtimeId\": 14, \"quantity\": " + qty + "}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        mixedReady.await();
        mixedStart.countDown();

        int mixedOk = 0;
        int paymentFailed = 0;
        for (Future<Integer> f : mixedFutures) {
            int code = f.get();
            if (code == 201) {
                mixedOk++;
            } else if (code == 402) {
                paymentFailed++;
            }
        }
        mixedPool.shutdown();

        assertEquals(3, mixedOk);
        assertEquals(3, paymentFailed);
        int finalSeats14 = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();
        assertEquals(initialSeats14 - mixedOk * 2, finalSeats14);
        assertNotNull(bookingRepository.findAll());
    }
}
