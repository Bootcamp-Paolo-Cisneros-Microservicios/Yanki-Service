package com.bootcamp.yanki_service.repository;

import com.bootcamp.yanki_service.model.document.DebitCardSnapshot;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface DebitCardSnapshotRepository extends RxJava3CrudRepository<DebitCardSnapshot, String> {
}
