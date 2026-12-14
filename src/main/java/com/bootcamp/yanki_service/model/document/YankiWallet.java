package com.bootcamp.yanki_service.model.document;

import com.bootcamp.yanki_service.model.enums.DocumentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "yanki_wallets")
public class YankiWallet {

    @Id
    private String id;
    private DocumentType documentType;
    private String documentNumber;
    private String phoneNumber;
    private String imei;
    private String email;
    private BigDecimal balance;
    private String debitCardNumber;
    private String mainAccountId;

    public boolean hasDebitCard() {
        return mainAccountId != null;
    }
}
