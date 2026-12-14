package com.bootcamp.yanki_service.model.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debit_card_snapshots")
public class DebitCardSnapshot {

    @Id
    private String cardNumber;
    private String debitCardId;
    private String mainAccountId;
}
