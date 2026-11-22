package com.example.smartfridge.repositories;

import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.entities.FridgeInvites;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.enums.FridgeInviteStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface FridgeInvitesRepository extends JpaRepository<FridgeInvites, Long> {
    @EntityGraph(attributePaths = {"user", "fridge"})
    Page<FridgeInvites> findAllByInvitedUserAndStatusAndExpiresAtAfter(User invitedUser, FridgeInviteStatus status,
                                                                       Instant now, Pageable pageable);

    Optional<FridgeInvites> findByFridgeAndInvitedUserAndStatus(Fridge fridge, User invitedUser,
                                                                FridgeInviteStatus status);

    void deleteByFridge(Fridge fridge);
}
