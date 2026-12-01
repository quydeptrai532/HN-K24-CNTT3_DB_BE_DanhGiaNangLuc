package vn.rikkei.cinemabox.customer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ApiBadRequestException;
import vn.rikkei.cinemabox.common.ApiConflictException;
import vn.rikkei.cinemabox.common.ApiError;
import vn.rikkei.cinemabox.common.CustomerValidationException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^0\\d{9}$");

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        List<ApiError.FieldViolation> details = validate(request);

        if (!details.isEmpty()) {
            throw new CustomerValidationException(details);
        }

        String fullName = request.fullName().trim();
        String email = request.email().trim();
        String memberLevel = request.memberLevel() == null
                ? "STANDARD"
                : request.memberLevel();

        if (customerRepository.existsByEmail(email)) {
            throw new ApiConflictException("Email đã tồn tại");
        }

        Customer customer = new Customer();
        customer.setFullName(fullName);
        customer.setEmail(email);
        customer.setPhone(request.phone());
        customer.setMemberLevel(memberLevel);

        try {
            return CustomerResponse.from(customerRepository.saveAndFlush(customer));
        } catch (DataIntegrityViolationException ex) {
            // Đảm bảo email trùng do hai request đồng thời cũng trả về 409.
            throw new ApiConflictException("Email đã tồn tại");
        }
    }

    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));

        return CustomerResponse.from(customer);
    }

    public PageResponse<CustomerResponse> list(int page, int size) {
        if (page < 0) {
            throw new ApiBadRequestException("page phải lớn hơn hoặc bằng 0");
        }
        if (size < 1 || size > 30) {
            throw new ApiBadRequestException("size phải nằm trong khoảng 1 đến 30");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.ASC, "email"));

        Page<CustomerResponse> result = customerRepository.findAll(pageable)
                .map(CustomerResponse::from);

        return PageResponse.from(result);
    }

    private List<ApiError.FieldViolation> validate(CustomerRequest request) {
        List<ApiError.FieldViolation> details = new ArrayList<>();

        if (request == null) {
            details.add(new ApiError.FieldViolation("body", "Body không được để trống"));
            return details;
        }

        String fullName = request.fullName();
        if (fullName == null
                || fullName.trim().length() < 2
                || fullName.trim().length() > 80) {
            details.add(new ApiError.FieldViolation(
                    "fullName",
                    "Tên bắt buộc và phải dài từ 2 đến 80 ký tự sau khi bỏ khoảng trắng đầu cuối"));
        }

        String email = request.email();
        if (email == null || email.trim().isEmpty()) {
            details.add(new ApiError.FieldViolation("email", "Email là bắt buộc"));
        } else {
            String trimmedEmail = email.trim();
            if (trimmedEmail.length() > 150) {
                details.add(new ApiError.FieldViolation(
                        "email",
                        "Email không được dài quá 150 ký tự"));
            }
            if (!EMAIL_PATTERN.matcher(trimmedEmail).matches()) {
                details.add(new ApiError.FieldViolation(
                        "email",
                        "Email không đúng định dạng"));
            }
        }

        String phone = request.phone();
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            details.add(new ApiError.FieldViolation(
                    "phone",
                    "Số điện thoại phải gồm đúng 10 chữ số và bắt đầu bằng 0"));
        }

        String memberLevel = request.memberLevel();
        if (memberLevel != null
                && !memberLevel.equals("STANDARD")
                && !memberLevel.equals("GOLD")) {
            details.add(new ApiError.FieldViolation(
                    "memberLevel",
                    "memberLevel chỉ nhận STANDARD hoặc GOLD"));
        }

        return details;
    }
}