package com.academicerp.fees.entity;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** State of a fee at one moment, stored as JSON in the audit trail. */
public record FeeSnapshot(Integer studentId, String rollNumber, FeeCategory category, String description,
                          // a string, because MySQL would store a JSON number as a double
                          @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount) {

    public static FeeSnapshot of(Fee fee) {
        return new FeeSnapshot(fee.getStudent().getId(), fee.getStudent().getRollNumber(), fee.getCategory(),
                fee.getDescription(), fee.getAmount().setScale(2, RoundingMode.UNNECESSARY));
    }
}
