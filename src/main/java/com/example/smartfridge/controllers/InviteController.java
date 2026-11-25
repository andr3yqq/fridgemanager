package com.example.smartfridge.controllers;

import com.example.smartfridge.dtos.InvitesResponseDto;
import com.example.smartfridge.dtos.PageResponse;
import com.example.smartfridge.dtos.UserDto;
import com.example.smartfridge.services.FridgeService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Invitations addressed to the caller. Sending an invitation is done on the fridge. */
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.INVITES)
public class InviteController {

    private final FridgeService fridgeService;

    /** Open, unexpired invitations for the caller. */
    @GetMapping
    public ResponseEntity<PageResponse<InvitesResponseDto>> getMyInvites(
            @PageableDefault(size = 20, sort = "expiresAt") Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(fridgeService.getInvitesForUser(pageable)));
    }

    /** Accepts an invitation; the caller becomes a member of that fridge. */
    @PostMapping("/{inviteId}/accept")
    public ResponseEntity<UserDto> acceptInvite(@PathVariable @Positive Long inviteId) {
        return ResponseEntity.ok(fridgeService.joinFridge(inviteId));
    }
}
