package com.example.smartfridge.entities;

import com.example.smartfridge.dtos.FieldLimits;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "fridges")
public class Fridge extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "fridge_id")
    private Long id;
    @Column(nullable = false, length = FieldLimits.NAME)
    private String name;
    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;
    @OneToMany(mappedBy = "fridge")
    private List<User> users = new ArrayList<>();
    @OneToMany(
            mappedBy = "fridge",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    private List<ItemRecord> items = new ArrayList<>();
    @OneToMany(
            mappedBy = "fridge",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    private List<UserLogRecord> userLogs = new ArrayList<>();
    @OneToMany(
            mappedBy = "fridge",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    private List<GroceryList> groceryLists = new ArrayList<>();


}
