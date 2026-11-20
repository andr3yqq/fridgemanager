package com.example.smartfridge.entities;

import com.example.smartfridge.dtos.FieldLimits;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.javers.core.metamodel.annotation.DiffIgnore;

import java.time.LocalDateTime;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "grocery_list")
public class GroceryList {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;
    @Column(nullable = false, length = FieldLimits.NAME)
    private String name;
    @Column(length = FieldLimits.DESCRIPTION)
    private String description;
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(
            mappedBy = "groceryList",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    @DiffIgnore
    private List<GroceryItem> items;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fridge_id", nullable = false)
    @DiffIgnore
    private Fridge fridge;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @DiffIgnore
    private User user;

}
