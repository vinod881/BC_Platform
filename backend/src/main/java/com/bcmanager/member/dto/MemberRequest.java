package com.bcmanager.member.dto;

import com.bcmanager.member.MemberStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record MemberRequest(
        @NotBlank(message = "Name is required.") @Size(max = 80, message = "Name is too long.") String name,
        @Size(max = 20, message = "Phone number is too long.") String phone,
        @Size(max = 255, message = "Details are too long.") String details,
        @DecimalMin(value = "1", message = "Amount must be at least 1.")
        @Digits(integer = 10, fraction = 2, message = "Amount is not valid.") BigDecimal monthlyAmount,
        LocalDate joiningDate,
        @Min(value = 1, message = "Seat number must be at least 1.") Integer seatNo,
        MemberStatus status,
        @Size(max = 160, message = "E-mail is too long.")
        @Pattern(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "E-mail is not valid.") String email,
        @Pattern(regexp = "^$|^[A-Za-z]{2,3}$", message = "Language is not valid.") String language) {
}
