package vn.rikkei.cinemabox.common;

public class ApiConflictException extends RuntimeException {

    public ApiConflictException(String message) {
        super(message);
    }
}