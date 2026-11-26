package com.example.smartfridge.entities;

import com.example.smartfridge.dtos.FieldLimits;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.javers.core.metamodel.annotation.DiffIgnore;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "grocery_item")
public class GroceryItem extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Column(nullable = false, length = FieldLimits.NAME)
    private String name;

    @Column(length = FieldLimits.DESCRIPTION)
    private String description;

    @Column(nullable = false)
    private Integer quantity;

    @Column(length = FieldLimits.CATEGORY)
    private String category;

    private boolean purchased = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grocery_list_id", nullable = false)
    @DiffIgnore
    private GroceryList groceryList;
}
