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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/grocery")
public class GroceryController {

    private final GroceryService groceryService;

    @GetMapping
    public ResponseEntity<List<GroceryListDto>> getListsByFridge() {
        return ResponseEntity.ok(groceryService.allLists());
    }

    @GetMapping("/{listId}")
    public ResponseEntity<GroceryListDto> getListById(@PathVariable @Positive Long listId) {
        GroceryListDto list = groceryService.getListById(listId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{listId}/history")
    public ResponseEntity<List<ItemChangeDto>> getGroceryListHistory(@PathVariable @Positive Long listId,
                                                                     @RequestParam(defaultValue = "0") @Min(0) int offset,
                                                                     @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(groceryService.getGroceryListHistory(listId, offset, limit));
    }

    @PostMapping
    public ResponseEntity<GroceryListDto> createList(@Valid @RequestBody GroceryListCreateDto dto) {
        GroceryListDto createdList = groceryService.createList(dto.getName(), dto.getDescription());
        return ResponseEntity.created(URI.create("/api/grocery/" + createdList.getId().toString())).body(createdList);
    }

    @DeleteMapping("/{listId}")
    public ResponseEntity<Void> deleteList(@PathVariable @Positive Long listId) {
        groceryService.deleteList(listId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{listId}/items")
    public ResponseEntity<List<GroceryItemDto>> getItemsByListId(@PathVariable @Positive Long listId) {
        List<GroceryItemDto> items = groceryService.getItemsByListId(listId);
        return ResponseEntity.ok(items);
    }

    @GetMapping("/items/{id}/history")
    public ResponseEntity<List<ItemChangeDto>> getGroceryItemHistory(@PathVariable @Positive Long id,
                                                                     @RequestParam(defaultValue = "0") @Min(0) int offset,
                                                                     @RequestParam(defaultValue = "50") @Min(1) @Max(FieldLimits.MAX_HISTORY_PAGE) int limit) {
        return ResponseEntity.ok(groceryService.getGroceryItemHistory(id, offset, limit));
    }

    @PostMapping("/{listId}/items")
    public ResponseEntity<GroceryItemDto> addItemToList(@Valid @RequestBody GroceryItemDto groceryItemDto, @PathVariable @Positive Long listId) {
        return ResponseEntity.ok(groceryService.addItemToList(groceryItemDto, listId));
    }

    @DeleteMapping("/{listId}/items/{id}")
    public ResponseEntity<Void> deleteItemFromList(@PathVariable @Positive Long id) {
        groceryService.deleteItem(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{listId}")
    public ResponseEntity<GroceryListDto> updateList(@Valid @RequestBody GroceryListDto groceryListDto, @PathVariable @Positive Long listId) {
        return ResponseEntity.ok(groceryService.updateList(listId, groceryListDto));
    }

    @PutMapping("/items/{id}")
    public ResponseEntity<GroceryItemDto> updateItem(@PathVariable @Positive Long id, @Valid @RequestBody GroceryItemDto groceryItemDto) {
        return ResponseEntity.ok(groceryService.updateItem(id, groceryItemDto));
    }

    @PatchMapping("/items/{itemId}/purchase")
    public ResponseEntity<GroceryItemDto> togglePurchaseItem(@PathVariable @Positive Long itemId, @RequestParam boolean purchased) {
        return ResponseEntity.ok(groceryService.toggleItemPurchased(itemId, purchased));
    }

    @PostMapping("/{listId}/move-to-fridge")
    public ResponseEntity<List<ItemRecordDto>> movePurchasedToFridge(@PathVariable @Positive Long listId, @RequestBody @NotEmpty @Size(max = FieldLimits.MAX_BATCH)
                                                                     List<@Valid MoveToFridgeItemRequest> items) {
        return ResponseEntity.ok(groceryService.copyPurchasedItemsToFridge(listId, items));
    }
}
