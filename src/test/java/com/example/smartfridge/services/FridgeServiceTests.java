package com.example.smartfridge.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.smartfridge.config.AppProperties;
import com.example.smartfridge.dtos.*;
import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.entities.FridgeInvites;
import com.example.smartfridge.entities.ItemRecord;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.enums.AuditAction;
import com.example.smartfridge.enums.AuditEntityType;
import com.example.smartfridge.enums.FridgeInviteStatus;
import com.example.smartfridge.exceptions.*;
import com.example.smartfridge.mappers.FridgeInvitesMapper;
import com.example.smartfridge.mappers.FridgeMapper;
import com.example.smartfridge.mappers.ItemMapper;
import com.example.smartfridge.mappers.UserMapper;
import com.example.smartfridge.repositories.FridgeInvitesRepository;
import com.example.smartfridge.repositories.FridgeRepository;
import com.example.smartfridge.repositories.ItemRepository;
import com.example.smartfridge.repositories.UserRepository;
import com.example.smartfridge.utils.UserUtils;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.javers.core.Javers;
import org.javers.core.JaversBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class FridgeServiceTests {

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private ItemMapper itemMapper;

    @Mock
    private FridgeMapper fridgeMapper;

    @Mock
    private FridgeInvitesMapper fridgeInvitesMapper;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FridgeRepository fridgeRepository;

    @Mock
    private FridgeInvitesRepository fridgeInvitesRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private UserUtils userUtils;

    @Mock
    private FridgeActivityService fridgeActivityService;

    @Mock
    private Javers javers;

    @Mock
    private AuditHistoryCleaner auditHistoryCleaner;

    private static final Instant NOW = Instant.parse("2026-09-20T10:00:00Z");
    private static final Duration INVITE_TTL = Duration.ofDays(7);

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AppProperties appProperties = new AppProperties(
            new AppProperties.Invites(INVITE_TTL),
            new AppProperties.Fridge(ZoneId.of("Europe/Vilnius")),
            new AppProperties.Items(3));
    private FridgeService fridgeService;

    private User user;
    private User otherUser;
    private Fridge fridge;

    @BeforeEach
    void setUp() {
        fridgeService = new FridgeService(
                itemRepository,
                itemMapper,
                fridgeMapper,
                fridgeInvitesMapper,
                userRepository,
                fridgeRepository,
                fridgeInvitesRepository,
                userMapper,
                userUtils,
                fridgeActivityService,
                javers,
                clock,
                appProperties,
                new FridgeCalendar(clock, appProperties),
                auditHistoryCleaner);
        user = new User();
        user.setId(1L);
        user.setUsername("current");

        otherUser = new User();
        otherUser.setId(2L);
        otherUser.setUsername("other");

        fridge = new Fridge();
        fridge.setId(10L);
        fridge.setName("Home");
        fridge.setTimeZone("Europe/Vilnius");
        fridge.setOwner(user);
        fridge.setUsers(new ArrayList<>());
        user.setFridge(fridge);
    }

    @Test
    void getCurrentUserFridgeDtoMapsCurrentFridge() {
        FridgeDto expected = new FridgeDto();
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(fridgeMapper.toFridgeDto(fridge)).thenReturn(expected);

        assertSame(expected, fridgeService.getCurrentUserFridgeDto());
    }

    @Test
    void allItemsByFridgeLoadsAndMapsCurrentFridgeItemsPreservingPagination() {
        PageRequest pageable = PageRequest.of(1, 2, Sort.by("expirationDate"));
        ItemRecord item = new ItemRecord();
        ItemRecordDto expected = new ItemRecordDto();
        Page<ItemRecord> items = new PageImpl<>(List.of(item), pageable, 3);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findAllByFridge(fridge, pageable)).thenReturn(items);
        when(itemMapper.toItemRecordDto(item)).thenReturn(expected);

        Page<ItemRecordDto> result = fridgeService.allItemsByFridge(pageable);

        assertEquals(List.of(expected), result.getContent());
        assertEquals(pageable, result.getPageable());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertTrue(result.isLast());
        verify(itemRepository).findAllByFridge(fridge, pageable);
    }

    @Test
    void allItemsByFridgeReturnsEmptyPageWhenFridgeHasNoItems() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findAllByFridge(fridge, pageable)).thenReturn(Page.empty(pageable));

        Page<ItemRecordDto> result = fridgeService.allItemsByFridge(pageable);

        assertTrue(result.isEmpty());
        assertEquals(pageable, result.getPageable());
        assertEquals(0, result.getTotalElements());
        verifyNoInteractions(itemMapper);
    }

    @Test
    void allItemsByFridgeReturnsEmptyPageBeyondLastPagePreservingTotal() {
        PageRequest pageable = PageRequest.of(3, 2);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findAllByFridge(fridge, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 3));

        Page<ItemRecordDto> result = fridgeService.allItemsByFridge(pageable);

        assertTrue(result.isEmpty());
        assertEquals(pageable, result.getPageable());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        verifyNoInteractions(itemMapper);
    }

    @Test
    void allItemsByFridgeRejectsUserWithoutFridgeBeforeQueryingItems() {
        when(userUtils.getCurrentUserFridge())
                .thenThrow(new UserDoesNotHaveFridgeException("User does not have a fridge"));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> fridgeService.allItemsByFridge(PageRequest.of(0, 20)));

        verifyNoInteractions(itemRepository, itemMapper);
    }

    @ParameterizedTest
    @CsvSource({"100, 5, 5, 5, 1", "-1, 0, 1, 105, 105", "0, -5, 1, 105, 105", "0, 101, 100, 105, 6"})
    void itemHistoryAppliesPaginationAndClampsBounds(
            int offset, int limit, int expectedSize, String firstValue, String lastValue) {
        ItemRecord item = new ItemRecord();
        item.setId(30L);
        item.setFridge(fridge);
        var realJavers = JaversBuilder.javers().build();
        for (int quantity = 0; quantity <= 105; quantity++) {
            item.setQuantity(quantity);
            realJavers.commit("current", item);
        }
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(javers.findChanges(any())).thenAnswer(invocation -> realJavers.findChanges(invocation.getArgument(0)));

        List<ItemChangeDto> history = fridgeService.getItemHistory(item.getId(), offset, limit);

        assertEquals(expectedSize, history.size());
        assertEquals(firstValue, history.getFirst().newValue());
        assertEquals(lastValue, history.getLast().newValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"read", "update", "delete", "history"})
    void itemOperationsRejectMissingItemsWithoutWritesOrHistoryAccess(String operation) {
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findById(30L)).thenReturn(Optional.empty());

        assertThrows(ItemNotFoundException.class, () -> accessItem(operation, 30L));

        verify(itemRepository, never()).save(any());
        verify(itemRepository, never()).delete(any(ItemRecord.class));
        verifyNoInteractions(itemMapper, javers);
    }

    @ParameterizedTest
    @ValueSource(strings = {"read", "update", "delete", "history"})
    void itemOperationsRejectAnotherFridgesItemsWithoutWritesOrHistoryAccess(String operation) {
        Fridge otherFridge = new Fridge();
        otherFridge.setId(11L);
        ItemRecord item = item(otherFridge);
        givenCurrentFridgeAndItem(item);

        assertThrows(ItemNotFoundException.class, () -> accessItem(operation, item.getId()));

        assertSame(otherFridge, item.getFridge());
        verify(itemRepository, never()).save(any());
        verify(itemRepository, never()).delete(any(ItemRecord.class));
        verifyNoInteractions(itemMapper, javers);
    }

    @ParameterizedTest
    @ValueSource(strings = {"read", "update", "delete", "history"})
    void itemOperationsRejectUserWithoutFridgeBeforeAccessingItems(String operation) {
        when(userUtils.getCurrentUserFridge())
                .thenThrow(new UserDoesNotHaveFridgeException("User does not have a fridge"));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> accessItem(operation, 30L));

        verifyNoInteractions(itemRepository, itemMapper, javers);
    }

    @Test
    void getItemByIdReturnsItemFromCurrentFridge() {
        ItemRecord item = item(fridge);
        ItemRecordDto expected = new ItemRecordDto();
        givenCurrentFridgeAndItem(item);
        when(itemMapper.toItemRecordDto(item)).thenReturn(expected);

        assertSame(expected, fridgeService.getItemById(item.getId()));
    }

    @Test
    void getItemByIdThrowsWhenItemBelongsToAnotherFridge() {
        Fridge otherFridge = new Fridge();
        otherFridge.setId(11L);
        ItemRecord item = item(otherFridge);
        givenCurrentFridgeAndItem(item);

        assertThrows(ItemNotFoundException.class, () -> fridgeService.getItemById(item.getId()));
    }

    @Test
    void createItemClearsIdAssociatesCurrentFridgeAndMapsSavedItem() {
        ItemRecordDto input = new ItemRecordDto(
                99L,
                "Milk",
                "Whole",
                2,
                "Dairy",
                new BigDecimal("2.50"),
                LocalDate.of(2026, 9, 25),
                LocalDate.of(2026, 9, 19),
                null,
                null,
                null);
        ItemRecord item = new ItemRecord();
        ItemRecordDto expected = new ItemRecordDto();
        when(itemMapper.toItemRecord(input)).thenReturn(item);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.save(item)).thenReturn(item);
        when(itemMapper.toItemRecordDto(item)).thenReturn(expected);

        assertSame(expected, fridgeService.createItem(input));

        assertNull(input.getId());
        assertSame(fridge, item.getFridge());
        verify(itemRepository).save(item);
    }

    @Test
    void createItemRejectsUserWithoutFridgeWithoutSavingItem() {
        ItemRecordDto input = new ItemRecordDto();
        when(itemMapper.toItemRecord(input)).thenReturn(new ItemRecord());
        when(userUtils.getCurrentUserFridge())
                .thenThrow(new UserDoesNotHaveFridgeException("User does not have a fridge"));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> fridgeService.createItem(input));

        verifyNoInteractions(itemRepository, fridgeActivityService);
    }

    @Test
    void updateItemMapsDtoAndSavesItem() {
        ItemRecord item = item(fridge);
        item.setVersion(4L);
        ItemRecordDto update = new ItemRecordDto(
                30L,
                "Bread",
                "Sourdough",
                1,
                "Bakery",
                new BigDecimal("3.00"),
                LocalDate.of(2026, 9, 26),
                LocalDate.of(2026, 9, 19),
                fridge.getId(),
                null,
                4L);
        ItemRecordDto expected = new ItemRecordDto();
        givenCurrentFridgeAndItem(item);
        when(itemRepository.save(item)).thenReturn(item);
        when(itemMapper.toItemRecordDto(item)).thenReturn(expected);

        assertSame(expected, fridgeService.updateItem(item.getId(), update));

        verify(itemMapper).updateItemRecordFromDto(update, item);
        verify(itemRepository).save(item);
    }

    @Test
    void deleteItemDeletesAndReturnsItemDto() {
        ItemRecord item = item(fridge);
        ItemRecordDto expected = new ItemRecordDto();
        givenCurrentFridgeAndItem(item);
        when(itemMapper.toItemRecordDto(item)).thenReturn(expected);

        assertSame(expected, fridgeService.deleteItem(item.getId()));

        verify(itemRepository).delete(item);
    }

    @Test
    void getItemRecordByIdThrowsWhenItemDoesNotExist() {
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findById(30L)).thenReturn(Optional.empty());

        assertThrows(ItemNotFoundException.class, () -> fridgeService.getItemRecordById(30L));
    }

    @Test
    void createFridgeAssignsOwnerAndSavesUser() {
        FridgeDto expected = new FridgeDto();
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeMapper.toFridgeDto(any(Fridge.class))).thenReturn(expected);

        assertSame(expected, fridgeService.createFridge("New fridge"));

        ArgumentCaptor<Fridge> fridgeCaptor = ArgumentCaptor.forClass(Fridge.class);
        verify(fridgeRepository).save(fridgeCaptor.capture());
        Fridge savedFridge = fridgeCaptor.getValue();
        assertEquals("New fridge", savedFridge.getName());
        assertSame(user, savedFridge.getOwner());
        assertSame(savedFridge, user.getFridge());
        verify(userRepository).save(user);
    }

    @Test
    void createFridgeThrowsWhenUserAlreadyHasFridge() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);

        assertThrows(UserAlreadyHasFridgeException.class, () -> fridgeService.createFridge("Another"));
        verify(fridgeRepository, never()).save(any());
    }

    @Test
    void deleteFridgeClearsMembersAndDeletesOwnedFridge() {
        User member = new User();
        member.setId(3L);
        member.setFridge(fridge);
        fridge.setUsers(new ArrayList<>(List.of(user, member)));
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        fridgeService.deleteFridge();

        assertNull(user.getFridge());
        assertNull(member.getFridge());
        verify(userRepository).saveAll(fridge.getUsers());
        verify(fridgeInvitesRepository).deleteByFridge(fridge);
        verify(fridgeRepository).delete(fridge);
        verify(auditHistoryCleaner).deleteHistoryOfFridge(fridge.getId());
    }

    @Test
    void deleteFridgeThrowsWhenCurrentUserIsNotOwner() {
        fridge.setOwner(otherUser);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        assertThrows(UserIsNotOwnerOfFridgeException.class, () -> fridgeService.deleteFridge());
        assertSame(fridge, user.getFridge());
        verifyNoInteractions(
                userRepository, fridgeRepository, fridgeInvitesRepository, fridgeActivityService, auditHistoryCleaner);
    }

    @Test
    void deleteFridgeRejectsUserWithoutFridgeWithoutDeletingData() {
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge())
                .thenThrow(new UserDoesNotHaveFridgeException("User does not have a fridge"));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> fridgeService.deleteFridge());

        verifyNoInteractions(
                userRepository, fridgeRepository, fridgeInvitesRepository, fridgeActivityService, auditHistoryCleaner);
    }

    @Test
    void inviteUserCreatesInviteForUserWithoutFridge() {
        user.setFridge(fridge);
        otherUser.setFridge(null);
        FridgeInvitesDto expected = new FridgeInvitesDto();
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(otherUser.getUsername())).thenReturn(Optional.of(otherUser));
        when(fridgeInvitesRepository.findByFridgeAndInvitedUserAndStatus(fridge, otherUser, FridgeInviteStatus.INVITED))
                .thenReturn(Optional.empty());
        when(fridgeInvitesMapper.toDto(any(FridgeInvites.class))).thenReturn(expected);

        assertSame(expected, fridgeService.inviteUser(otherUser.getUsername()));

        ArgumentCaptor<FridgeInvites> captor = ArgumentCaptor.forClass(FridgeInvites.class);
        verify(fridgeInvitesRepository).save(captor.capture());
        FridgeInvites invite = captor.getValue();
        assertSame(fridge, invite.getFridge());
        assertSame(user, invite.getUser());
        assertSame(otherUser, invite.getInvitedUser());
        assertEquals(FridgeInviteStatus.INVITED, invite.getStatus());
        assertEquals(NOW, invite.getCreatedAt());
        assertEquals(NOW.plus(INVITE_TTL), invite.getExpiresAt());
    }

    @Test
    void inviteUserRejectsMemberWhoIsNotTheOwner() {
        fridge.setOwner(otherUser);
        User invited = new User();
        invited.setId(3L);
        invited.setUsername("invited");
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername("invited")).thenReturn(Optional.of(invited));

        assertThrows(UserIsNotOwnerOfFridgeException.class, () -> fridgeService.inviteUser("invited"));

        verifyNoInteractions(fridgeInvitesRepository, fridgeInvitesMapper, fridgeActivityService);
    }

    @Test
    void inviteUserReplacesAnExpiredPendingInvite() {
        otherUser.setFridge(null);
        FridgeInvites lapsed = invite(39L, user, otherUser, fridge, FridgeInviteStatus.INVITED);
        lapsed.setExpiresAt(NOW);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(otherUser.getUsername())).thenReturn(Optional.of(otherUser));
        when(fridgeInvitesRepository.findByFridgeAndInvitedUserAndStatus(fridge, otherUser, FridgeInviteStatus.INVITED))
                .thenReturn(Optional.of(lapsed));

        fridgeService.inviteUser(otherUser.getUsername());

        assertEquals(FridgeInviteStatus.EXPIRED, lapsed.getStatus());
        verify(fridgeInvitesRepository).saveAndFlush(lapsed);
        ArgumentCaptor<FridgeInvites> captor = ArgumentCaptor.forClass(FridgeInvites.class);
        verify(fridgeInvitesRepository).save(captor.capture());
        assertEquals(FridgeInviteStatus.INVITED, captor.getValue().getStatus());
        assertEquals(NOW.plus(INVITE_TTL), captor.getValue().getExpiresAt());
    }

    @Test
    void inviteUserThrowsWhenInvitedUserDoesNotExist() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> fridgeService.inviteUser("missing"));
    }

    @Test
    void inviteUserThrowsWhenInvitingSelf() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(user.getUsername())).thenReturn(Optional.of(user));

        assertThrows(InviteConflictException.class, () -> fridgeService.inviteUser(user.getUsername()));
    }

    @Test
    void inviteUserThrowsWhenCurrentUserHasNoFridge() {
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(otherUser.getUsername())).thenReturn(Optional.of(otherUser));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> fridgeService.inviteUser(otherUser.getUsername()));
    }

    @Test
    void inviteUserThrowsWhenInviteAlreadyExists() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(otherUser.getUsername())).thenReturn(Optional.of(otherUser));
        otherUser.setFridge(null);
        when(fridgeInvitesRepository.findByFridgeAndInvitedUserAndStatus(fridge, otherUser, FridgeInviteStatus.INVITED))
                .thenReturn(Optional.of(invite(39L, user, otherUser, fridge, FridgeInviteStatus.INVITED)));

        assertThrows(InviteConflictException.class, () -> fridgeService.inviteUser(otherUser.getUsername()));
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(fridgeInvitesMapper, fridgeActivityService);
    }

    @Test
    void inviteUserRejectsUserWhoAlreadyHasFridgeWithoutCreatingInvite() {
        Fridge otherFridge = new Fridge();
        otherFridge.setId(11L);
        otherUser.setFridge(otherFridge);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userRepository.findUserByUsername(otherUser.getUsername())).thenReturn(Optional.of(otherUser));

        assertThrows(UserAlreadyHasFridgeException.class, () -> fridgeService.inviteUser(otherUser.getUsername()));

        assertSame(otherFridge, otherUser.getFridge());
        verifyNoInteractions(fridgeInvitesRepository, fridgeInvitesMapper, fridgeActivityService);
    }

    @Test
    void getInvitesForUserReturnsEmptyListWhenThereAreNoInvites() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        PageRequest pageable = PageRequest.of(0, 20);
        when(fridgeInvitesRepository.findAllByInvitedUserAndStatusAndExpiresAtAfter(
                        user, FridgeInviteStatus.INVITED, NOW, pageable))
                .thenReturn(Page.empty(pageable));

        assertTrue(fridgeService.getInvitesForUser(pageable).isEmpty());
    }

    @Test
    void getInvitesForUserAsksOnlyForPendingUnexpiredInvitesAndMapsThem() {
        FridgeInvites pending = invite(40L, user, otherUser, fridge, FridgeInviteStatus.INVITED);
        when(userUtils.getUserFromAuthentication()).thenReturn(otherUser);
        PageRequest pageable = PageRequest.of(0, 20);
        when(fridgeInvitesRepository.findAllByInvitedUserAndStatusAndExpiresAtAfter(
                        otherUser, FridgeInviteStatus.INVITED, NOW, pageable))
                .thenReturn(new PageImpl<>(List.of(pending), pageable, 1));

        List<InvitesResponseDto> result =
                fridgeService.getInvitesForUser(pageable).getContent();

        assertEquals(1, result.size());
        assertEquals(40L, result.getFirst().getId());
        assertEquals(user.getUsername(), result.getFirst().getUsername());
        assertEquals(fridge.getName(), result.getFirst().getFridgeName());
        assertEquals(pending.getExpiresAt(), result.getFirst().getExpiresAt());
    }

    @Test
    void joinFridgeRejectsExpiredInviteWithoutJoining() {
        user.setFridge(null);
        FridgeInvites invite = invite(40L, otherUser, user, fridge, FridgeInviteStatus.INVITED);
        invite.setExpiresAt(NOW.minusSeconds(1));
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));

        assertThrows(InviteAlreadyProcessedException.class, () -> fridgeService.joinFridge(invite.getId()));

        assertNull(user.getFridge());
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(fridgeRepository, userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void leaveFridgeClearsFridgeForNonOwner() {
        UserDto expected = new UserDto();
        fridge.setOwner(otherUser);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(userMapper.toUserDto(user)).thenReturn(expected);

        assertSame(expected, fridgeService.leaveFridge());

        assertNull(user.getFridge());
        verify(userRepository).save(user);
    }

    @Test
    void leaveFridgeThrowsForOwner() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        assertThrows(UserIsOwnerOfThisFridgeException.class, () -> fridgeService.leaveFridge());
        assertSame(fridge, user.getFridge());
        verifyNoInteractions(userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void leaveFridgeRejectsUserWithoutFridgeWithoutSavingOrLogging() {
        user.setFridge(null);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge())
                .thenThrow(new UserDoesNotHaveFridgeException("User does not have a fridge"));

        assertThrows(UserDoesNotHaveFridgeException.class, () -> fridgeService.leaveFridge());

        verifyNoInteractions(userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void joinFridgeAssignsFridgeAndAcceptsInvite() {
        user.setFridge(null);
        FridgeInvites invite = invite(40L, user, user, fridge, FridgeInviteStatus.INVITED);
        UserDto expected = new UserDto();
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));
        when(fridgeRepository.findById(fridge.getId())).thenReturn(Optional.of(fridge));
        when(userMapper.toUserDto(user)).thenReturn(expected);

        assertSame(expected, fridgeService.joinFridge(invite.getId()));

        assertSame(fridge, user.getFridge());
        assertEquals(FridgeInviteStatus.ACCEPTED, invite.getStatus());
        verify(fridgeInvitesRepository).save(invite);
        verify(userRepository).save(user);
    }

    @Test
    void joinFridgeThrowsWhenInviteDoesNotExist() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(40L)).thenReturn(Optional.empty());

        assertThrows(InviteNotOwnedException.class, () -> fridgeService.joinFridge(40L));
    }

    @Test
    void joinFridgeRejectsExistingMembershipWithoutConsumingInvite() {
        Fridge targetFridge = new Fridge();
        targetFridge.setId(11L);
        FridgeInvites invite = invite(40L, otherUser, user, targetFridge, FridgeInviteStatus.INVITED);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));

        assertThrows(UserAlreadyHasFridgeException.class, () -> fridgeService.joinFridge(invite.getId()));

        assertSame(fridge, user.getFridge());
        assertEquals(FridgeInviteStatus.INVITED, invite.getStatus());
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(fridgeRepository, userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void joinFridgeThrowsWhenInviteBelongsToAnotherUser() {
        user.setFridge(null);
        FridgeInvites invite = invite(40L, otherUser, otherUser, fridge, FridgeInviteStatus.INVITED);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));

        assertThrows(InviteNotOwnedException.class, () -> fridgeService.joinFridge(invite.getId()));
        assertNull(user.getFridge());
        assertEquals(FridgeInviteStatus.INVITED, invite.getStatus());
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(fridgeRepository, userRepository, userMapper, fridgeActivityService);
    }

    @ParameterizedTest
    @EnumSource(
            value = FridgeInviteStatus.class,
            names = {"ACCEPTED", "REJECTED"})
    void joinFridgeThrowsWhenInviteWasAlreadyProcessed(FridgeInviteStatus status) {
        user.setFridge(null);
        FridgeInvites invite = invite(40L, user, user, fridge, status);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));

        assertThrows(InviteAlreadyProcessedException.class, () -> fridgeService.joinFridge(invite.getId()));
        assertNull(user.getFridge());
        assertEquals(status, invite.getStatus());
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(fridgeRepository, userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void joinFridgeThrowsWhenTargetFridgeDoesNotExist() {
        user.setFridge(null);
        FridgeInvites invite = invite(40L, user, user, fridge, FridgeInviteStatus.INVITED);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(fridgeInvitesRepository.findById(invite.getId())).thenReturn(Optional.of(invite));
        when(fridgeRepository.findById(fridge.getId())).thenReturn(Optional.empty());

        assertThrows(FridgeNotFoundException.class, () -> fridgeService.joinFridge(invite.getId()));
        assertNull(user.getFridge());
        assertEquals(FridgeInviteStatus.INVITED, invite.getStatus());
        verify(fridgeInvitesRepository, never()).save(any());
        verifyNoInteractions(userRepository, userMapper, fridgeActivityService);
    }

    @Test
    void transferOwnershipMakesAnotherMemberTheOwnerAndRecordsIt() {
        otherUser.setFridge(fridge);
        FridgeDto expected = new FridgeDto();
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(userRepository.findById(otherUser.getId())).thenReturn(Optional.of(otherUser));
        when(fridgeRepository.saveAndFlush(fridge)).thenReturn(fridge);
        when(fridgeMapper.toFridgeDto(fridge)).thenReturn(expected);

        assertSame(expected, fridgeService.transferOwnership(otherUser.getId()));

        assertSame(otherUser, fridge.getOwner());
        assertSame(fridge, user.getFridge());
        verify(fridgeActivityService)
                .recordUserLog(
                        user,
                        AuditAction.OWNERSHIP_TRANSFERRED,
                        AuditEntityType.FRIDGE,
                        fridge,
                        fridge.getId(),
                        fridge.getName(),
                        Map.of("previousOwner", "current", "newOwner", "other"));
    }

    @Test
    void transferOwnershipRejectsCallerWhoIsNotTheOwner() {
        fridge.setOwner(otherUser);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        assertThrows(UserIsNotOwnerOfFridgeException.class, () -> fridgeService.transferOwnership(3L));

        assertSame(otherUser, fridge.getOwner());
        verifyNoInteractions(userRepository, fridgeRepository, fridgeActivityService);
    }

    @Test
    void transferOwnershipRejectsTransferToSelf() {
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);

        assertThrows(InvalidRequestException.class, () -> fridgeService.transferOwnership(user.getId()));

        assertSame(user, fridge.getOwner());
        verifyNoInteractions(userRepository, fridgeRepository, fridgeActivityService);
    }

    @Test
    void transferOwnershipRejectsUsersOutsideTheFridge() {
        Fridge otherFridge = new Fridge();
        otherFridge.setId(11L);
        otherUser.setFridge(otherFridge);
        User withoutFridge = new User();
        withoutFridge.setId(3L);
        when(userUtils.getUserFromAuthentication()).thenReturn(user);
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(userRepository.findById(otherUser.getId())).thenReturn(Optional.of(otherUser));
        when(userRepository.findById(3L)).thenReturn(Optional.of(withoutFridge));
        when(userRepository.findById(4L)).thenReturn(Optional.empty());

        for (Long outsiderId : List.of(otherUser.getId(), 3L, 4L)) {
            assertThrows(FridgeMemberNotFoundException.class, () -> fridgeService.transferOwnership(outsiderId));
        }

        assertSame(user, fridge.getOwner());
        verifyNoInteractions(fridgeRepository, fridgeActivityService);
    }

    private void accessItem(String operation, Long itemId) {
        switch (operation) {
            case "read" -> fridgeService.getItemById(itemId);
            case "update" -> fridgeService.updateItem(itemId, new ItemRecordDto());
            case "delete" -> fridgeService.deleteItem(itemId);
            case "history" -> fridgeService.getItemHistory(itemId, 0, 50);
            default -> throw new IllegalArgumentException("Unknown item operation: " + operation);
        }
    }

    private ItemRecord item(Fridge itemFridge) {
        ItemRecord item = new ItemRecord();
        item.setId(30L);
        item.setFridge(itemFridge);
        return item;
    }

    private void givenCurrentFridgeAndItem(ItemRecord item) {
        when(userUtils.getCurrentUserFridge()).thenReturn(fridge);
        when(itemRepository.findById(item.getId())).thenReturn(Optional.of(item));
    }

    private FridgeInvites invite(
            Long id, User inviter, User invitedUser, Fridge invitedFridge, FridgeInviteStatus status) {
        FridgeInvites invite = new FridgeInvites();
        invite.setId(id);
        invite.setUser(inviter);
        invite.setInvitedUser(invitedUser);
        invite.setFridge(invitedFridge);
        invite.setStatus(status);
        invite.setCreatedAt(NOW.minus(Duration.ofDays(1)));
        invite.setExpiresAt(NOW.plus(Duration.ofDays(6)));
        return invite;
    }
}
