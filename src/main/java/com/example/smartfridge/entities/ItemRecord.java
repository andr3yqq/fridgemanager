package com.example.smartfridge.entities;

import com.example.smartfridge.dtos.FieldLimits;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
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
@Table(name = "item_record")
public class ItemRecord extends AuditedEntity {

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

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Column
    private LocalDate expirationDate;

    @Column
    private LocalDate buyingDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fridge_id", nullable = false)
    @DiffIgnore
    private Fridge fridge;
}
