package com.example.smartfridge.services;

import com.example.smartfridge.dtos.GroceryItemDto;
import com.example.smartfridge.dtos.GroceryListDto;
import com.example.smartfridge.dtos.ItemChangeDto;
import com.example.smartfridge.dtos.ItemRecordDto;
import com.example.smartfridge.dtos.MoveToFridgeItemRequest;
import com.example.smartfridge.entities.*;
import com.example.smartfridge.exceptions.*;
import com.example.smartfridge.mappers.GroceryItemMapper;
import com.example.smartfridge.mappers.GroceryListMapper;
import com.example.smartfridge.mappers.ItemMapper;
import com.example.smartfridge.repositories.GroceryItemRepository;
import com.example.smartfridge.repositories.GroceryListRepository;
import com.example.smartfridge.repositories.ItemRepository;
import com.example.smartfridge.utils.UserUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.javers.core.Changes;
import org.javers.core.Javers;
import org.javers.core.commit.CommitMetadata;
import org.javers.core.diff.changetype.ValueChange;
import org.javers.repository.jql.QueryBuilder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GroceryService {
    private final ItemRepository itemRecordRepository;
    private final GroceryItemRepository groceryItemRepository;
    private final GroceryListRepository groceryListRepository;
    private final ItemMapper itemRecordMapper;
    private final GroceryListMapper groceryListMapper;
    private final GroceryItemMapper groceryItemMapper;
    private final UserUtils userUtils;
    private final Javers javers;
    private final FridgeCalendar fridgeCalendar;

    // A list or item in another household is reported exactly like one that does not exist,
    // so IDs cannot be probed across households.
    private void requireListInCurrentFridge(GroceryList groceryList) {
        if (!isInCurrentFridge(groceryList)) {
            throw new GroceryListNotFoundException("Grocery list not found");
        }
    }

    private void requireItemInCurrentFridge(GroceryItem groceryItem) {
        if (!isInCurrentFridge(groceryItem.getGroceryList())) {
            throw new GroceryItemNotFoundException("Grocery item not found");
        }
    }

    private boolean isInCurrentFridge(GroceryList groceryList) {
        Fridge userFridge = userUtils.getCurrentUserFridge();
        if (userFridge == null) {
            throw new UserDoesNotHaveFridgeException("User does not have a fridge");
        }
        return Objects.equals(groceryList.getFridge().getId(), userFridge.getId());
    }

    private GroceryList validateListOwnership(Long listId) {
        User user = userUtils.getUserFromAuthentication();
        GroceryList groceryList = groceryListRepository
                .findById(listId)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        boolean isPartOfFridge = user.getFridge() != null
                && Objects.equals(
                        user.getFridge().getId(), groceryList.getFridge().getId());
        if (!isPartOfFridge) {
            throw new GroceryListNotFoundException("Grocery list not found");
        }
        boolean isCreator = Objects.equals(user.getId(), groceryList.getUser().getId());
        boolean isFridgeOwner =
                Objects.equals(user.getId(), groceryList.getFridge().getOwner().getId());
        if (!(isCreator || isFridgeOwner)) {
            throw new UserIsNotOwnerOfGroceryListException("User is not the owner of the grocery list");
        }
        return groceryList;
    }

    @Transactional(readOnly = true)
    public Page<GroceryListDto> allLists(Pageable pageable) {
        SortAllowlist.require(pageable, SortAllowlist.GROCERY_LISTS);
        Fridge userFridge = userUtils.getCurrentUserFridge();
        if (userFridge == null) {
            throw new UserDoesNotHaveFridgeException("User does not have a fridge");
        }
        return groceryListRepository
                .findAllByFridgeId(userFridge.getId(), pageable)
                .map(groceryListMapper::toGroceryListDto);
    }

    @Transactional(readOnly = true)
    public GroceryListDto getListById(Long id) {
        GroceryList groceryList = groceryListRepository
                .findById(id)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        requireListInCurrentFridge(groceryList);
        return groceryListMapper.toGroceryListDto(groceryList);
    }

    @Transactional(readOnly = true)
    public List<ItemChangeDto> getGroceryListHistory(Long id, int offset, int limit) {
        GroceryList groceryList = groceryListRepository
                .findById(id)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        requireListInCurrentFridge(groceryList);
        return getValueChangeHistory(id, GroceryList.class, offset, limit);
    }

    @Transactional(readOnly = true)
    public List<ItemChangeDto> getGroceryItemHistory(Long id, int offset, int limit) {
        GroceryItem groceryItem = groceryItemRepository
                .findById(id)
                .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
        requireItemInCurrentFridge(groceryItem);
        return getValueChangeHistory(id, GroceryItem.class, offset, limit);
    }

    private List<ItemChangeDto> getValueChangeHistory(Long id, Class<?> entityType, int offset, int limit) {
        Changes changes = javers.findChanges(QueryBuilder.byInstanceId(id, entityType)
                .skip(Math.max(0, offset))
                .limit(Math.clamp(limit, 1, 100))
                .build());
        return changes.stream()
                .filter(ValueChange.class::isInstance)
                .map(ValueChange.class::cast)
                .map(change -> {
                    Optional<CommitMetadata> metadata = change.getCommitMetadata();
                    return new ItemChangeDto(
                            metadata.map(CommitMetadata::getAuthor).orElse("unknown"),
                            metadata.map(commit -> commit.getCommitDateInstant().toString())
                                    .orElse(""),
                            change.getPropertyName(),
                            Objects.toString(change.getLeft(), null),
                            Objects.toString(change.getRight(), null));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<GroceryItemDto> getItemsByListId(Long id, Pageable pageable) {
        SortAllowlist.require(pageable, SortAllowlist.GROCERY_ITEMS);
        GroceryList groceryList = groceryListRepository
                .findById(id)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        requireListInCurrentFridge(groceryList);
        return groceryItemRepository
                .findAllByGroceryListId(groceryList.getId(), pageable)
                .map(groceryItemMapper::toGroceryItemDto);
    }

    @Transactional
    public GroceryListDto createList(String groceryListName, String description) {
        User user = userUtils.getUserFromAuthentication();
        if (user.getFridge() == null) {
            throw new UserDoesNotHaveFridgeException("User does not have a fridge");
        }
        String name = groceryListName.strip();
        if (groceryListRepository.existsByFridgeIdAndNameIgnoreCase(
                user.getFridge().getId(), name)) {
            throw new GroceryListNameTakenException(name);
        }
        GroceryList groceryList = new GroceryList();
        groceryList.setName(name);
        groceryList.setDescription(description == null ? null : description.strip());
        groceryList.setFridge(user.getFridge());
        groceryList.setUser(user);
        return groceryListMapper.toGroceryListDto(groceryListRepository.save(groceryList));
    }

    @Transactional
    public GroceryListDto updateList(Long id, GroceryListDto groceryListDto) {
        GroceryList groceryList = validateListOwnership(id);
        VersionCheck.requireCurrentVersion(
                GroceryList.class, id, groceryListDto.getVersion(), groceryList.getVersion());
        String name = groceryListDto.getName() == null
                ? null
                : groceryListDto.getName().strip();
        if (name != null
                && groceryListRepository.existsByFridgeIdAndNameIgnoreCaseAndIdNot(
                        groceryList.getFridge().getId(), name, id)) {
            throw new GroceryListNameTakenException(name);
        }
        groceryListMapper.updateGroceryListFromDto(groceryListDto, groceryList);
        GroceryList saved = groceryListRepository.save(groceryList);
        groceryListRepository.flush();
        return groceryListMapper.toGroceryListDto(saved);
    }

    // The list's items are removed by a database cascade, so the change history records the deletion of the
    // list itself, not one entry per item.
    @Transactional
    public void deleteList(Long id) {
        GroceryList groceryList = validateListOwnership(id);
        groceryListRepository.delete(groceryList);
    }

    @Transactional
    public GroceryItemDto addItemToList(GroceryItemDto groceryItemDto, Long listId) {
        GroceryItem groceryItem = groceryItemMapper.toGroceryItem(groceryItemDto);
        GroceryList groceryList = groceryListRepository
                .findById(listId)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        requireListInCurrentFridge(groceryList);
        groceryItem.setId(null);
        groceryItem.setGroceryList(groceryList);
        return groceryItemMapper.toGroceryItemDto(groceryItemRepository.save(groceryItem));
    }

    // The item-level routes are nested under their list, so an item is only reachable through its own list.
    private void requireItemOnList(Long listId, Long itemId) {
        GroceryItem groceryItem = groceryItemRepository
                .findById(itemId)
                .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
        if (!Objects.equals(groceryItem.getGroceryList().getId(), listId)) {
            throw new GroceryItemNotFoundException("Grocery item not found");
        }
    }

    @Transactional
    public void deleteItem(Long listId, Long itemId) {
        requireItemOnList(listId, itemId);
        deleteItem(itemId);
    }

    @Transactional
    public GroceryItemDto updateItem(Long listId, Long itemId, GroceryItemDto groceryItemDto) {
        requireItemOnList(listId, itemId);
        return updateItem(itemId, groceryItemDto);
    }

    @Transactional
    public GroceryItemDto toggleItemPurchased(Long listId, Long itemId, boolean purchased) {
        requireItemOnList(listId, itemId);
        return toggleItemPurchased(itemId, purchased);
    }

    @Transactional(readOnly = true)
    public List<ItemChangeDto> getGroceryItemHistory(Long listId, Long itemId, int offset, int limit) {
        requireItemOnList(listId, itemId);
        return getGroceryItemHistory(itemId, offset, limit);
    }

    @Transactional
    public void deleteItem(Long id) {
        GroceryItem groceryItem = groceryItemRepository
                .findById(id)
                .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
        validateListOwnership(groceryItem.getGroceryList().getId());
        groceryItemRepository.delete(groceryItem);
    }

    @Transactional
    public GroceryItemDto updateItem(Long id, GroceryItemDto groceryItemDto) {
        GroceryItem groceryItem = groceryItemRepository
                .findById(id)
                .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
        validateListOwnership(groceryItem.getGroceryList().getId());
        VersionCheck.requireCurrentVersion(
                GroceryItem.class, id, groceryItemDto.getVersion(), groceryItem.getVersion());
        groceryItemMapper.updateGroceryItemFromDto(groceryItemDto, groceryItem);
        GroceryItem saved = groceryItemRepository.save(groceryItem);
        groceryItemRepository.flush();
        return groceryItemMapper.toGroceryItemDto(saved);
    }

    @Transactional
    public GroceryItemDto toggleItemPurchased(Long itemId, boolean purchased) {
        GroceryItem groceryItem = groceryItemRepository
                .findById(itemId)
                .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
        requireItemInCurrentFridge(groceryItem);
        groceryItem.setPurchased(purchased);
        GroceryItem saved = groceryItemRepository.save(groceryItem);
        groceryItemRepository.flush();
        return groceryItemMapper.toGroceryItemDto(saved);
    }

    /** Copies purchased items into the fridge and marks them as not purchased, so the list can be reused. */
    @Transactional
    public List<ItemRecordDto> copyPurchasedItemsToFridge(Long listId, List<MoveToFridgeItemRequest> purchasedItems) {
        GroceryList groceryList = groceryListRepository
                .findById(listId)
                .orElseThrow(() -> new GroceryListNotFoundException("Grocery list not found"));
        requireListInCurrentFridge(groceryList);
        List<ItemRecord> fridgeItemsToAdd = new ArrayList<>();
        for (MoveToFridgeItemRequest purchasedItem : purchasedItems) {
            GroceryItem groceryItem = groceryItemRepository
                    .findById(purchasedItem.groceryItemId())
                    .orElseThrow(() -> new GroceryItemNotFoundException("Grocery item not found"));
            if (!Objects.equals(groceryItem.getGroceryList().getId(), groceryList.getId())) {
                throw new GroceryItemNotFoundException("Grocery item not found");
            }
            groceryItem.setPurchased(false);
            groceryItemRepository.save(groceryItem);
            ItemRecord fridgeItem = new ItemRecord();
            fridgeItem.setName(purchasedItem.name().strip());
            fridgeItem.setDescription(
                    purchasedItem.description() == null
                            ? null
                            : purchasedItem.description().strip());
            fridgeItem.setQuantity(purchasedItem.quantity());
            fridgeItem.setCategory(
                    purchasedItem.category() == null
                            ? null
                            : purchasedItem.category().strip());
            fridgeItem.setPrice(purchasedItem.price());
            fridgeItem.setExpirationDate(purchasedItem.expirationDate());
            fridgeItem.setBuyingDate(fridgeCalendar.today(groceryList.getFridge()));
            fridgeItem.setFridge(groceryList.getFridge());
            fridgeItemsToAdd.add(fridgeItem);
        }
        List<ItemRecordDto> saved =
                itemRecordMapper.toItemRecordDtoList(itemRecordRepository.saveAll(fridgeItemsToAdd));
        saved.forEach(dto ->
                dto.setExpiryStatus(fridgeCalendar.expiryStatus(dto.getExpirationDate(), groceryList.getFridge())));
        return saved;
    }
}
