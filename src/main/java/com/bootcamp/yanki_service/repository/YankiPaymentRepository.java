package com.bootcamp.yanki_service.repository;

import com.bootcamp.yanki_service.model.document.YankiPayment;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface YankiPaymentRepository extends RxJava3CrudRepository<YankiPayment, String> {
}
