package com.example.smartfridge.controllers;

import com.example.smartfridge.dtos.*;
import com.example.smartfridge.services.FridgeActivityService;
import com.example.smartfridge.services.FridgeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** The caller's own fridge. A user belongs to at most one fridge, so it is addressed without an ID. */
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.FRIDGE)
public class FridgeController {

    private final FridgeService fridgeService;
    private final FridgeActivityService fridgeActivityService;

    @GetMapping
    public ResponseEntity<FridgeDto> getFridge() {
        return ResponseEntity.ok(fridgeService.getCurrentUserFridgeDto());
    }

    @PostMapping
    public ResponseEntity<FridgeDto> createFridge(@Valid @RequestBody CreateFridgeRequest request) {
        FridgeDto createdFridge = fridgeService.createFridge(request.name(), request.timeZone());
        return ResponseEntity.created(URI.create(ApiPaths.FRIDGE)).body(createdFridge);
    }

    @PatchMapping
    public ResponseEntity<FridgeDto> updateFridge(@Valid @RequestBody UpdateFridgeRequest request) {
        return ResponseEntity.ok(fridgeService.updateFridge(request));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteFridge() {
        fridgeService.deleteFridge();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/members")
    public ResponseEntity<PageResponse<FridgeMemberDto>> getMembers(
            @PageableDefault(size = 50, sort = "username") Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(fridgeService.getMembers(pageable)));
    }

    /** Makes another member the owner. Only the current owner may do this; they stay on as a member. */
    @PutMapping("/owner")
    public ResponseEntity<FridgeDto> transferOwnership(@Valid @RequestBody TransferOwnershipRequest request) {
        return ResponseEntity.ok(fridgeService.transferOwnership(request.newOwnerId()));
    }

    /** The caller leaves the fridge. The owner has to transfer ownership first. */
    @DeleteMapping("/members/me")
    public ResponseEntity<Void> leaveFridge() {
        fridgeService.leaveFridge();
        return ResponseEntity.noContent().build();
    }

    /** Invites a user by username. Only the owner may invite. */
    @PostMapping("/invites")
    public ResponseEntity<FridgeInvitesDto> inviteUser(@Valid @RequestBody InviteRequest request) {
        FridgeInvitesDto invite = fridgeService.inviteUser(request.username());
        return ResponseEntity.created(URI.create(ApiPaths.INVITES + "/" + invite.getId()))
                .body(invite);
    }

    @GetMapping("/items")
    public ResponseEntity<PageResponse<ItemRecordDto>> getItems(
            @RequestParam(required = false) @Size(max = FieldLimits.CATEGORY) String category,
            @RequestParam(required = false) @Size(max = FieldLimits.NAME) String name,
            @RequestParam(required = false) LocalDate expiresBefore,
            @RequestParam(required = false) LocalDate expiresAfter,
            @PageableDefault(size = 20, sort = "expirationDate") Pageable pageable) {
        ItemFilter filter = new ItemFilter(category, name, expiresBefore, expiresAfter);
        return ResponseEntity.ok(PageResponse.of(fridgeService.allItemsByFridge(filter, pageable)));
    }

    @PostMapping("/items")
    public ResponseEntity<ItemRecordDto> createItem(@Valid @RequestBody ItemRecordDto itemRecordDto) {
        ItemRecordDto createdItem = fridgeService.createItem(itemRecordDto);
        return ResponseEntity.created(URI.create(ApiPaths.FRIDGE_ITEMS + "/" + createdItem.getId()))
                .body(createdItem);
    }

    @GetMapping("/items/{id}")
    public ResponseEntity<ItemRecordDto> getItem(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(fridgeService.getItemById(id));
    }

    /** Full replace: every field of the item is set from the body, which must carry the version last read. */
    @PutMapping("/items/{id}")
    public ResponseEntity<ItemRecordDto> updateItem(
            @PathVariable @Positive Long id, @Valid @RequestBody ItemRecordDto itemRecordDto) {
        return ResponseEntity.ok(fridgeService.updateItem(id, itemRecordDto));
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<Void> deleteItem(@PathVariable @Positive Long id) {
        fridgeService.deleteItem(id);
        return ResponseEntity.noContent().build();
    }

    /** 200 with the updated item, or 204 when the last unit was consumed and the item was removed. */
    @PostMapping("/items/{id}/consume")
    public ResponseEntity<ItemRecordDto> consumeItem(
            @PathVariable @Positive Long id, @Valid @RequestBody QuantityChangeRequest request) {
        return fridgeService
                .consumeItem(id, request.amount())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/items/{id}/restock")
    public ResponseEntity<ItemRecordDto> restockItem(
            @PathVariable @Positive Long id, @Valid @RequestBody QuantityChangeRequest request) {
        return ResponseEntity.ok(fridgeService.restockItem(id, request.amount()));
    }

    @GetMapping("/items/{id}/history")
    public ResponseEntity<List<ItemChangeDto>> getItemHistory(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(fridgeService.getItemHistory(id, offset, limit));
    }

    @GetMapping("/activity")
    public ResponseEntity<PageResponse<UserLogRecordDto>> getActivity(
            @PageableDefault(size = 50, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(fridgeActivityService.getFridgeActivity(pageable)));
    }
}
