package com.example.smartfridge.controllers;

import com.example.smartfridge.dtos.*;
import com.example.smartfridge.services.GroceryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/** Grocery lists of the caller's fridge and the items on them. */
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.GROCERY_LISTS)
public class GroceryController {

    private final GroceryService groceryService;

    @GetMapping
    public ResponseEntity<PageResponse<GroceryListDto>> getLists(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(groceryService.allLists(pageable)));
    }

    @PostMapping
    public ResponseEntity<GroceryListDto> createList(@Valid @RequestBody GroceryListCreateDto dto) {
        GroceryListDto createdList = groceryService.createList(dto.getName(), dto.getDescription());
        return ResponseEntity.created(URI.create(ApiPaths.GROCERY_LISTS + "/" + createdList.getId()))
                .body(createdList);
    }

    @GetMapping("/{listId}")
    public ResponseEntity<GroceryListDto> getList(@PathVariable @Positive Long listId) {
        return ResponseEntity.ok(groceryService.getListById(listId));
    }

    /** Full replace of name and description; the body must carry the version last read. */
    @PutMapping("/{listId}")
    public ResponseEntity<GroceryListDto> updateList(@PathVariable @Positive Long listId,
                                                     @Valid @RequestBody GroceryListDto groceryListDto) {
        return ResponseEntity.ok(groceryService.updateList(listId, groceryListDto));
    }

    @DeleteMapping("/{listId}")
    public ResponseEntity<Void> deleteList(@PathVariable @Positive Long listId) {
        groceryService.deleteList(listId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{listId}/history")
    public ResponseEntity<List<ItemChangeDto>> getListHistory(
            @PathVariable @Positive Long listId,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(groceryService.getGroceryListHistory(listId, offset, limit));
    }

    @GetMapping("/{listId}/items")
    public ResponseEntity<PageResponse<GroceryItemDto>> getItems(
            @PathVariable @Positive Long listId,
            @PageableDefault(size = 50, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(groceryService.getItemsByListId(listId, pageable)));
    }

    @PostMapping("/{listId}/items")
    public ResponseEntity<GroceryItemDto> addItem(@PathVariable @Positive Long listId,
                                                  @Valid @RequestBody GroceryItemDto groceryItemDto) {
        GroceryItemDto created = groceryService.addItemToList(groceryItemDto, listId);
        return ResponseEntity.created(
                        URI.create(ApiPaths.GROCERY_LISTS + "/" + listId + "/items/" + created.getId()))
                .body(created);
    }

    /** Full replace of the grocery item; the body must carry the version last read. */
    @PutMapping("/{listId}/items/{itemId}")
    public ResponseEntity<GroceryItemDto> updateItem(@PathVariable @Positive Long listId,
                                                     @PathVariable @Positive Long itemId,
                                                     @Valid @RequestBody GroceryItemDto groceryItemDto) {
        return ResponseEntity.ok(groceryService.updateItem(listId, itemId, groceryItemDto));
    }

    /** Partial update: marks the item as purchased or not, leaving everything else as it is. */
    @PatchMapping("/{listId}/items/{itemId}")
    public ResponseEntity<GroceryItemDto> setPurchased(@PathVariable @Positive Long listId,
                                                       @PathVariable @Positive Long itemId,
                                                       @Valid @RequestBody PurchaseRequest request) {
        return ResponseEntity.ok(groceryService.toggleItemPurchased(listId, itemId, request.purchased()));
    }

    @DeleteMapping("/{listId}/items/{itemId}")
    public ResponseEntity<Void> deleteItem(@PathVariable @Positive Long listId,
                                           @PathVariable @Positive Long itemId) {
        groceryService.deleteItem(listId, itemId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{listId}/items/{itemId}/history")
    public ResponseEntity<List<ItemChangeDto>> getItemHistory(
            @PathVariable @Positive Long listId,
            @PathVariable @Positive Long itemId,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(groceryService.getGroceryItemHistory(listId, itemId, offset, limit));
    }

    /** Creates fridge items from purchased grocery items and resets those grocery items for reuse. */
    @PostMapping("/{listId}/move-to-fridge")
    public ResponseEntity<List<ItemRecordDto>> movePurchasedToFridge(
            @PathVariable @Positive Long listId,
            @RequestBody @NotEmpty @Size(max = FieldLimits.MAX_BATCH) List<@Valid MoveToFridgeItemRequest> items) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groceryService.copyPurchasedItemsToFridge(listId, items));
    }
}
