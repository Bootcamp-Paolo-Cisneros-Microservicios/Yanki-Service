package com.bootcamp.yanki_service.model.document;

import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.model.enums.PaymentStep;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "yanki_payments")
public class YankiPayment {

    @Id
    private String id;
    private String senderPhone;
    private String receiverPhone;
    private BigDecimal amount;
    private PaymentStatus status;
    private PaymentStep step;
    private String message;
    private LocalDateTime date;
}
