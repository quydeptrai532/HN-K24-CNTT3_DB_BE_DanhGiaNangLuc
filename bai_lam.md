# Bài làm CinemaBox – Database + Backend

Họ tên:Vi Trung Quý
Mã sinh viên:B24DTCN379
Lớp:CNTT3

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/rooms/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Sử dụng khoá bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên bản ghi `Showtime` thông qua `ShowtimeRepository.findByIdForUpdate(id)` bên trong `@Transactional` của `BookingService.create(...)` (và `cancel(...)`), kết hợp thêm ràng buộc `CONSTRAINT ck_showtimes_available_seats CHECK (available_seats >= 0)` trong `schema.sql`. Cách này tuần tự hoá các giao dịch cùng đặt vào một suất chiếu để không đọc phải `available_seats` cũ, không bán vượt và không từ chối nhầm khi còn ghế, trong khi các suất chiếu khác nhau vẫn chạy song song. Đã kiểm chứng bằng test đồng thời `datVeDongThoi_khongBanVuotSoGheVaDungKhiLanThanhToanLoi` trong `BookingApiTest`.

### Cách bạn hoàn tác khi thanh toán lỗi

Đặt toàn bộ logic kiểm tra ghế, trừ `available_seats`, gọi `PaymentGateway.charge(...)` và lưu `Booking` trong cùng một phương thức `@Transactional` ở `BookingService.create(...)`. Khi cổng thanh toán ném `PaymentFailedException` (một `RuntimeException`), Spring tự động rollback toàn bộ transaction ở H2 nên `available_seats` giữ nguyên và không có bản ghi `Booking` nào được lưu; `GlobalExceptionHandler` bắt `PaymentFailedException` để trả về HTTP `402 PAYMENT_FAILED`. Đã kiểm chứng bằng test `thanhToanBiTuChoi_tra402VaHoanTacDuLieu` và test đồng thời hỗn hợp trong `BookingApiTest`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Lớp `vn.rikkei.cinemabox.BookingApiTest`:
- `datVeThanhCong_standardVaGoldGiam20PhanTram`: kiểm tra đặt vé hợp lệ trả `201`, trừ đúng `available_seats`, khách `GOLD` được giảm 20%.
- `datVeSaiDuLieuHoacKhongTonTai_tra400Va404`: kiểm tra `quantity` ngoài `1..6` trả `400 VALIDATION_FAILED` kèm `details`, `customerId` không tồn tại trả `404 NOT_FOUND`.
- `datVeKhongDuGhe_tra409VaGiuNguyenSoGhe`: kiểm tra suất hết ghế trả `409 NOT_ENOUGH_SEATS` và không đổi dữ liệu.
- `thanhToanBiTuChoi_tra402VaHoanTacDuLieu`: kiểm tra giao dịch vượt hạn mức trả `402 PAYMENT_FAILED`, hoàn tác `available_seats` và không sinh `Booking`.
- `huyVe_hoanTraGheVaChanHuyLai`: kiểm tra `POST /api/bookings/{id}/cancel` trả `200`, đổi trạng thái `CANCELLED`, cộng lại ghế, và huỷ lần 2 trả `409 INVALID_STATE`.
- `datVeDongThoi_khongBanVuotSoGheVaDungKhiLanThanhToanLoi`: kiểm tra nhiều luồng đặt cùng lúc một suất chiếu và trường hợp đồng thời trộn lẫn request bị từ chối thanh toán.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Kiểm tra lỗi Pha 1 trước khi làm Pha 2 | Phát hiện thừa `countByRoom_Id` trong `RoomRepository` làm `TuKiemTraTest` fail | Giữ: xoá phương thức thừa và chạy lại `.\gradlew.bat test` thấy xanh |
| 2 | Thiết kế API đặt vé, chống oversell và rollback | Dùng `PESSIMISTIC_WRITE` trên `Showtime`, `@Transactional` rollback khi `PaymentFailedException`, thêm `CHECK (available_seats >= 0)` và `POST /api/bookings/{id}/cancel` | Giữ và kiểm chứng bằng 6 test trong `BookingApiTest` (gồm test đồng thời và thanh toán lỗi) |
| 3 | Xử lý lỗi validation & nghiệp vụ tập trung | Bổ sung handler `MethodArgumentNotValidException`, `NotEnoughSeatsException`, `PaymentFailedException`, `InvalidStateException` vào `GlobalExceptionHandler` | Giữ: đảm bảo mọi lỗi trả đúng mã HTTP và cấu trúc `ApiError` |
