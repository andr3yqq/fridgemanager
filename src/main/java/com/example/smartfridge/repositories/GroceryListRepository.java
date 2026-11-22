package com.example.smartfridge.repositories;

import com.example.smartfridge.entities.GroceryList;
import org.javers.spring.annotation.JaversSpringDataAuditable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
@JaversSpringDataAuditable
public interface GroceryListRepository extends JpaRepository<GroceryList, Long> {
    Page<GroceryList> findAllByFridgeId(Long fridgeId, Pageable pageable);
}
