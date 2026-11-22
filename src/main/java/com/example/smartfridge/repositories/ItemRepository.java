package com.example.smartfridge.repositories;

import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.entities.ItemRecord;
import jakarta.persistence.LockModeType;
import org.javers.spring.annotation.JaversSpringDataAuditable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@JaversSpringDataAuditable
public interface ItemRepository extends JpaRepository<ItemRecord, Long>, JpaSpecificationExecutor<ItemRecord> {
    Page<ItemRecord> findAllByFridge(Fridge fridge, Pageable pageable);

    /** Loads the item and locks its row until the transaction ends, so quantity changes cannot interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from ItemRecord item where item.id = :id")
    Optional<ItemRecord> findByIdForUpdate(@Param("id") Long id);
}
