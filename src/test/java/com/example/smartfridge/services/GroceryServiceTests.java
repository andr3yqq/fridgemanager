package com.example.smartfridge.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.smartfridge.config.AppProperties;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.javers.core.Javers;
import org.javers.core.JaversBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class GroceryServiceTests {

    @Mock
    private ItemRepository itemRecordRepository;

    @Mock
    private GroceryItemRepository groceryItemRepository;

    @Mock
    private GroceryListRepository groceryListRepository;

    @Mock
    private ItemMapper itemRecordMapper;

    @Mock
    private GroceryListMapper groceryListMapper;

    @Mock
    private GroceryItemMapper groceryItemMapper;

    @Mock
    private UserUtils userUtils;

    @Mock
    private Javers javers;

    // 22:30 UTC on the 20th is already the 21st in the fridge's time zone (Europe/Vilnius, UTC+3).
    private static final Instant NOW = Instant.parse("2026-09-20T22:30:00Z");
    private static final LocalDate TODAY_IN_FRIDGE_ZONE = LocalDate.of(2026, 9, 21);

    private GroceryService groceryService;

    private User user;
    private User otherUser;
    private Fridge fridge;
    private GroceryList groceryList;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        AppProperties appProperties = new AppProperties(
                new AppProperties.Invites(Duration.ofDays(7)),
                new AppProperties.Fridge(ZoneId.of("Europe/Vilnius")),
                new AppProperties.Items(3));
        groceryService = new GroceryService(
                itemRecordRepository,
                groceryItemRepository,
                groceryListRepository,
                itemRecordMapper,
                groceryListMapper,
                groceryItemMapper,
                userUtils,
                javers,
                new FridgeCalendar(clock, appProperties));
        user = new User();
        user.setId(1L);
        otherUser = new User();
        otherUser.setId(2L);

        fridge = new Fridge();
        fridge.setId(10L);
        fridge.setTimeZone("Europe/Vilnius");
        fridge.setOwner(user);
        user.setFridge(fridge);

        groceryList = new GroceryList();
        groceryList.setId(20L);
        groceryList.setFridge(fridge);
        groceryList.setUser(user);
    }

    @Test
    void allListsReturnsListsForCurrentUsersFridge() {
        PageRequest pageable = PageRequest.of(0, 20, Sort.by("name"));
        GroceryListDto expected = new GroceryListDto();
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(groceryListRepository.findAllByFridgeId(fridge.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(groceryList), pageable, 1));
        when(groceryListMapper.toGroceryListDto(groceryList)).thenReturn(expected);

        Page<GroceryListDto> result = groceryService.allLists(pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(expected, result.getContent().getFirst());
    }

    @Test
    void allListsThrowsWhenUserHasNoFridge() {
        when(userUtils.getCurrentUserFridge()).thenReturn(null);

        assertThrows(UserDoesNotHaveFridgeException.class, () -> groceryService.allLists(PageRequest.of(0, 20)));
        verifyNoListLookup();
    }

    @Test
    void getListByIdReturnsListWhenUserHasAccess() {
        GroceryListDto expected = new GroceryListDto();
        givenCurrentFridge();
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryListMapper.toGroceryListDto(groceryList)).thenReturn(expected);

        assertSame(expected, groceryService.getListById(groceryList.getId()));
    }

    @Test
    void getListByIdThrowsWhenListDoesNotExist() {
        when(groceryListRepository.findById(20L)).thenReturn(Optional.empty());

        assertThrows(GroceryListNotFoundException.class, () -> groceryService.getListById(20L));
    }

    @Test
    void getListByIdThrowsWhenUserHasNoAccessToListFridge() {
        Fridge otherFridge = new Fridge();
        otherFridge.setId(11L);
        groceryList.setFridge(otherFridge);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        assertThrows(GroceryListNotFoundException.class, () -> groceryService.getListById(groceryList.getId()));
        verifyNoInteractions(groceryListMapper);
    }

    @Test
    void getItemsByListIdMapsItemsWhenUserHasAccess() {
        PageRequest pageable = PageRequest.of(0, 50);
        GroceryItem item = new GroceryItem();
        GroceryItemDto expected = new GroceryItemDto();
        givenCurrentFridge();
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryItemRepository.findAllByGroceryListId(groceryList.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(item), pageable, 1));
        when(groceryItemMapper.toGroceryItemDto(item)).thenReturn(expected);

        Page<GroceryItemDto> result = groceryService.getItemsByListId(groceryList.getId(), pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(expected, result.getContent().getFirst());
    }

    @Test
    void createListSetsNameDescriptionFridgeAndCreator() {
        GroceryListDto expected = new GroceryListDto();
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.save(any(GroceryList.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(groceryListMapper.toGroceryListDto(any(GroceryList.class))).thenReturn(expected);

        assertSame(expected, groceryService.createList("Weekly shopping", "For this week"));

        ArgumentCaptor<GroceryList> captor = ArgumentCaptor.forClass(GroceryList.class);
        verify(groceryListRepository).save(captor.capture());
        GroceryList saved = captor.getValue();
        assertEquals("Weekly shopping", saved.getName());
        assertEquals("For this week", saved.getDescription());
        assertSame(fridge, saved.getFridge());
        assertSame(user, saved.getUser());
    }

    @Test
    void createListThrowsWhenUserHasNoFridge() {
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);

        assertThrows(UserDoesNotHaveFridgeException.class, () -> groceryService.createList("Shopping", "Description"));
        verify(groceryListRepository, never()).save(any());
    }

    @Test
    void updateListChangesDetailsForCreator() {
        GroceryListDto expected = new GroceryListDto();
        expected.setName("Updated");
        expected.setDescription("New description");
        expected.setVersion(7L);
        groceryList.setVersion(7L);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryListRepository.save(groceryList)).thenReturn(groceryList);
        when(groceryListMapper.toGroceryListDto(groceryList)).thenReturn(expected);

        assertSame(expected, groceryService.updateList(groceryList.getId(), expected));
        verify(groceryListMapper).updateGroceryListFromDto(expected, groceryList);
        verify(groceryListRepository).save(groceryList);
    }

    @Test
    void deleteListThrowsWhenCurrentUserDoesNotOwnList() {
        otherUser.setFridge(fridge);
        when(userUtils.getUserFromAuthentication()).thenReturn(otherUser);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));

        assertThrows(UserIsNotOwnerOfGroceryListException.class, () -> groceryService.deleteList(groceryList.getId()));
        verify(groceryListRepository, never()).delete(any(GroceryList.class));
    }

    @Test
    void deleteListRejectsCreatorAfterLeavingFridge() {
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));

        assertThrows(GroceryListNotFoundException.class, () -> groceryService.deleteList(groceryList.getId()));
        verify(groceryListRepository, never()).delete(any(GroceryList.class));
    }

    @Test
    void groceryHistoriesCanReadUpdatesBeyondFirstHundredSnapshots() {
        GroceryItem item = new GroceryItem();
        item.setId(30L);
        item.setGroceryList(groceryList);
        var realJavers = JaversBuilder.javers().build();
        for (int version = 0; version <= 105; version++) {
            groceryList.setName("List " + version);
            item.setQuantity(version);
            realJavers.commit("current", groceryList);
            realJavers.commit("current", item);
        }
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(javers.findChanges(any())).thenAnswer(invocation -> realJavers.findChanges(invocation.getArgument(0)));

        List<ItemChangeDto> listHistory = groceryService.getGroceryListHistory(groceryList.getId(), 100, 5);
        List<ItemChangeDto> itemHistory = groceryService.getGroceryItemHistory(item.getId(), 100, 5);

        assertEquals(5, listHistory.size());
        assertEquals("List 5", listHistory.getFirst().newValue());
        assertEquals("List 1", listHistory.getLast().newValue());
        assertEquals(5, itemHistory.size());
        assertEquals("5", itemHistory.getFirst().newValue());
        assertEquals("1", itemHistory.getLast().newValue());
    }

    @Test
    void addItemToListAssociatesAndSavesItem() {
        GroceryItemDto input = new GroceryItemDto(null, "Milk", "Whole", 2, "Dairy", false, null);
        GroceryItem item = new GroceryItem();
        GroceryItemDto expected = new GroceryItemDto();
        givenCurrentFridge();
        when(groceryItemMapper.toGroceryItem(input)).thenReturn(item);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryItemRepository.save(item)).thenReturn(item);
        when(groceryItemMapper.toGroceryItemDto(item)).thenReturn(expected);

        assertSame(expected, groceryService.addItemToList(input, groceryList.getId()));
        assertSame(groceryList, item.getGroceryList());
    }

    @Test
    void deleteItemDeletesItemWhenUserOwnsList() {
        GroceryItem item = new GroceryItem();
        item.setId(30L);
        item.setGroceryList(groceryList);
        when(groceryItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));

        groceryService.deleteItem(item.getId());

        verify(groceryItemRepository).delete(item);
    }

    @Test
    void updateItemMapsAndSavesExistingItemWhenUserOwnsList() {
        GroceryItemDto update = new GroceryItemDto(30L, "Bread", "Sourdough", 1, "Bakery", true, 2L);
        GroceryItem item = new GroceryItem();
        item.setId(update.getId());
        item.setVersion(2L);
        item.setGroceryList(groceryList);
        when(groceryItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));

        groceryService.updateItem(update.getId(), update);

        verify(groceryItemMapper).updateGroceryItemFromDto(update, item);
        verify(groceryItemRepository).save(item);
    }

    @Test
    void toggleItemPurchasedUpdatesAndReturnsItem() {
        GroceryItem item = new GroceryItem();
        item.setId(30L);
        item.setGroceryList(groceryList);
        GroceryItemDto expected = new GroceryItemDto();
        givenCurrentFridge();
        when(groceryItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(groceryItemRepository.save(item)).thenReturn(item);
        when(groceryItemMapper.toGroceryItemDto(item)).thenReturn(expected);

        assertSame(expected, groceryService.toggleItemPurchased(item.getId(), true));
        assertTrue(item.isPurchased());
    }

    @Test
    void toggleItemPurchasedThrowsWhenItemDoesNotExist() {
        when(groceryItemRepository.findById(30L)).thenReturn(Optional.empty());

        assertThrows(GroceryItemNotFoundException.class, () -> groceryService.toggleItemPurchased(30L, true));
    }

    @Test
    void copyPurchasedItemsToFridgeUnpurchasesAndCopiesItems() {
        GroceryItem groceryItem = new GroceryItem();
        groceryItem.setId(30L);
        groceryItem.setGroceryList(groceryList);
        MoveToFridgeItemRequest purchased = new MoveToFridgeItemRequest(
                30L, "Milk", "Whole", 2, "Dairy", new BigDecimal("2.50"), LocalDate.of(2026, 9, 25));
        ItemRecordDto expected = new ItemRecordDto();
        ItemRecord savedItem = new ItemRecord();
        givenCurrentFridge();
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryItemRepository.findById(groceryItem.getId())).thenReturn(Optional.of(groceryItem));
        when(groceryItemRepository.save(groceryItem)).thenReturn(groceryItem);
        when(itemRecordRepository.saveAll(any())).thenReturn(List.of(savedItem));
        when(itemRecordMapper.toItemRecordDtoList(List.of(savedItem))).thenReturn(List.of(expected));

        assertEquals(
                List.of(expected), groceryService.copyPurchasedItemsToFridge(groceryList.getId(), List.of(purchased)));
        assertFalse(groceryItem.isPurchased());

        ArgumentCaptor<List<ItemRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(itemRecordRepository).saveAll(captor.capture());
        ItemRecord copied = captor.getValue().getFirst();
        assertEquals("Milk", copied.getName());
        assertEquals("Whole", copied.getDescription());
        assertEquals(2, copied.getQuantity());
        assertEquals("Dairy", copied.getCategory());
        assertEquals(new BigDecimal("2.50"), copied.getPrice());
        assertEquals(purchased.expirationDate(), copied.getExpirationDate());
        assertEquals(TODAY_IN_FRIDGE_ZONE, copied.getBuyingDate());
        assertSame(fridge, copied.getFridge());
    }

    @Test
    void copyPurchasedItemsToFridgeThrowsWhenListDoesNotExist() {
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.empty());

        assertThrows(
                GroceryListNotFoundException.class,
                () -> groceryService.copyPurchasedItemsToFridge(groceryList.getId(), List.of()));
    }

    @Test
    void createListRejectsANameAlreadyUsedInTheSameFridge() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.existsByFridgeIdAndNameIgnoreCase(fridge.getId(), "Weekly shopping"))
                .thenReturn(true);

        assertThrows(
                GroceryListNameTakenException.class,
                () -> groceryService.createList("  Weekly shopping ", "For this week"));

        verify(groceryListRepository, never()).save(any());
    }

    @Test
    void updateListRejectsRenamingToANameUsedByAnotherListOfTheFridge() {
        GroceryListDto update = new GroceryListDto();
        update.setName("Party");
        update.setVersion(7L);
        groceryList.setVersion(7L);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(groceryListRepository.findById(groceryList.getId())).thenReturn(Optional.of(groceryList));
        when(groceryListRepository.existsByFridgeIdAndNameIgnoreCaseAndIdNot(
                        fridge.getId(), "Party", groceryList.getId()))
                .thenReturn(true);

        assertThrows(GroceryListNameTakenException.class, () -> groceryService.updateList(groceryList.getId(), update));

        verify(groceryListRepository, never()).save(any());
        verifyNoInteractions(groceryListMapper);
    }

    private void givenCurrentFridge() {
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
    }

    private void verifyNoListLookup() {
        verify(groceryListRepository, never()).findAllByFridgeId(any(), any());
    }
}
