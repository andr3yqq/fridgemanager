package com.example.smartfridge.repositories;

import com.example.smartfridge.entities.GroceryList;
import org.javers.spring.annotation.JaversSpringDataAuditable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
@JaversSpringDataAuditable
public interface GroceryListRepository extends JpaRepository<GroceryList, Long> {
    Page<GroceryList> findAllByFridgeId(Long fridgeId, Pageable pageable);

    boolean existsByFridgeIdAndNameIgnoreCase(Long fridgeId, String name);

    boolean existsByFridgeIdAndNameIgnoreCaseAndIdNot(Long fridgeId, String name, Long id);
}
