package vn.rikkei.cinemabox.common;

import java.util.List;

public class CustomerValidationException extends RuntimeException {

    private final List<ApiError.FieldViolation> details;

    public CustomerValidationException(List<ApiError.FieldViolation> details) {
        super("Dữ liệu khách hàng không hợp lệ");
        this.details = List.copyOf(details);
    }

    public List<ApiError.FieldViolation> getDetails() {
        return details;
    }
}