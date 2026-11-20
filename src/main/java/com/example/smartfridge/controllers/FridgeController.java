package com.example.smartfridge.controllers;


import com.example.smartfridge.dtos.*;
import com.example.smartfridge.services.FridgeActivityService;
import com.example.smartfridge.services.FridgeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/fridge")
public class FridgeController {

    private final FridgeService fridgeService;
    private final FridgeActivityService fridgeActivityService;

    @GetMapping("/items")
    public ResponseEntity<Page<ItemRecordDto>> allItemsByFridge(@PageableDefault(size = 20, sort = "expirationDate") Pageable pageable) {
        return ResponseEntity.ok(fridgeService.allItemsByFridge(pageable));
    }

    @GetMapping
    public ResponseEntity<FridgeDto> allFridgeInfo() {
        return ResponseEntity.ok(fridgeService.getCurrentUserFridgeDto());
    }

    @PostMapping
    public ResponseEntity<FridgeDto> createFridge(@Valid @RequestBody CreateFridgeRequest request) {
        FridgeDto createdFridge = fridgeService.createFridge(request.name());
        return ResponseEntity.created(URI.create("/fridge/" + createdFridge.getId())).body(createdFridge);
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteFridge() {
        fridgeService.deleteFridge();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/invites")
    public ResponseEntity<List<InvitesResponseDto>> getInvitesForUser() {
        return ResponseEntity.ok(fridgeService.getInvitesForUser());
    }

    @PostMapping("/invites")
    public ResponseEntity<FridgeInvitesDto> inviteUser(@Valid @RequestBody InviteRequest request) {
        return ResponseEntity.ok(fridgeService.inviteUser(request.username()));
    }

    @PostMapping("/invites/join")
    public ResponseEntity<UserDto> joinFridge(@RequestBody @NotNull @Positive Long inviteId) {
        return ResponseEntity.ok(fridgeService.joinFridge(inviteId));
    }

    @PostMapping("/leave")
    public ResponseEntity<UserDto> leaveFridge() {
        return ResponseEntity.ok(fridgeService.leaveFridge());
    }

    @GetMapping("/items/{id}")
    public ResponseEntity<ItemRecordDto> getItem(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(fridgeService.getItemById(id));
    }

    @GetMapping("/items/{id}/history")
    public ResponseEntity<List<ItemChangeDto>> getItemHistory(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(fridgeService.getItemHistory(id, offset, limit));
    }

    @PostMapping("/items")
    public ResponseEntity<ItemRecordDto> createItem(@Valid @RequestBody ItemRecordDto itemRecordDto) {
        ItemRecordDto createdItem = fridgeService.createItem(itemRecordDto);
        return ResponseEntity.created(URI.create("/items/" + createdItem.getId())).body(createdItem);
    }

    @PutMapping("/items/{id}")
    public ResponseEntity<ItemRecordDto> updateItem(@PathVariable @Positive Long id,
                                                    @Valid @RequestBody ItemRecordDto itemRecordDto) {
        return ResponseEntity.ok(fridgeService.updateItem(id, itemRecordDto));
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<ItemRecordDto> deleteItem(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(fridgeService.deleteItem(id));
    }

    @GetMapping({"/activity", "/logs"})
    public ResponseEntity<Slice<UserLogRecordDto>> fridgeActivity(@PageableDefault(size = 50, sort = "timestamp",
            direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(fridgeActivityService.getFridgeActivity(pageable));
    }
}
