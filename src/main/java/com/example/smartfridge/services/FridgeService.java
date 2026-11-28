package com.example.smartfridge.services;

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
import com.example.smartfridge.repositories.ItemSpecifications;
import com.example.smartfridge.repositories.UserRepository;
import com.example.smartfridge.utils.DetailsKeys;
import com.example.smartfridge.utils.UserUtils;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.javers.core.Javers;
import org.javers.core.commit.CommitMetadata;
import org.javers.core.diff.changetype.ValueChange;
import org.javers.repository.jql.QueryBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FridgeService {
    private static final Logger LOGGER = LoggerFactory.getLogger(FridgeService.class);

    private final ItemRepository itemRepository;
    private final ItemMapper itemMapper;
    private final FridgeMapper fridgeMapper;
    private final FridgeInvitesMapper fridgeInvitesMapper;
    private final UserRepository userRepository;
    private final FridgeRepository fridgeRepository;
    private final FridgeInvitesRepository fridgeInvitesRepository;
    private final UserMapper userMapper;
    private final UserUtils userUtils;
    private final FridgeActivityService fridgeActivityService;
    private final Javers javers;
    private final Clock clock;
    private final AppProperties appProperties;
    private final FridgeCalendar fridgeCalendar;
    private final AuditHistoryCleaner auditHistoryCleaner;

    @Transactional(readOnly = true)
    public FridgeDto getCurrentUserFridgeDto() {
        return fridgeMapper.toFridgeDto(userUtils.getCurrentUserFridge());
    }

    @Transactional(readOnly = true)
    public Page<ItemRecordDto> allItemsByFridge(Pageable pageable) {
        return allItemsByFridge(ItemFilter.NONE, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ItemRecordDto> allItemsByFridge(ItemFilter filter, Pageable pageable) {
        SortAllowlist.require(pageable, SortAllowlist.FRIDGE_ITEMS);
        Fridge fridge = userUtils.getCurrentUserFridge();
        Page<ItemRecord> items = filter.isEmpty()
                ? itemRepository.findAllByFridge(fridge, pageable)
                : itemRepository.findAll(ItemSpecifications.inFridgeMatching(fridge, filter), pageable);
        return items.map(item -> toDto(item, fridge));
    }

    @Transactional(readOnly = true)
    public ItemRecordDto getItemById(Long id) {
        ItemRecord itemRecord = getItemRecordById(id);
        return toDto(itemRecord, itemRecord.getFridge());
    }

    @Transactional
    public ItemRecordDto createItem(ItemRecordDto itemRecordDto) {
        itemRecordDto.setId(null);
        ItemRecord itemRecord = itemMapper.toItemRecord(itemRecordDto);
        Fridge fridge = userUtils.getCurrentUserFridge();
        requireBuyingDateNotInFuture(itemRecordDto, fridge);
        itemRecord.setFridge(fridge);
        ItemRecord saved = itemRepository.save(itemRecord);
        return toDto(saved, fridge);
    }

    @Transactional
    public ItemRecordDto updateItem(Long id, ItemRecordDto itemRecordDto) {
        ItemRecord itemRecord = getItemRecordById(id);
        VersionCheck.requireCurrentVersion(ItemRecord.class, id, itemRecordDto.getVersion(), itemRecord.getVersion());
        requireBuyingDateNotInFuture(itemRecordDto, itemRecord.getFridge());
        itemMapper.updateItemRecordFromDto(itemRecordDto, itemRecord);
        ItemRecord saved = itemRepository.save(itemRecord);
        // Flush so the response carries the new version the client needs for its next update.
        itemRepository.flush();
        return toDto(saved, itemRecord.getFridge());
    }

    @Transactional(readOnly = true)
    public List<ItemChangeDto> getItemHistory(Long id, int offset, int limit) {
        getItemRecordById(id);
        return javers
                .findChanges(QueryBuilder.byInstanceId(id, ItemRecord.class)
                        .skip(Math.max(0, offset))
                        .limit(Math.clamp(limit, 1, 100))
                        .build())
                .stream()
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

    @Transactional
    public ItemRecordDto deleteItem(Long id) {
        ItemRecord itemRecord = getItemRecordById(id);
        itemRepository.delete(itemRecord);
        return toDto(itemRecord, itemRecord.getFridge());
    }

    /**
     * Takes {@code amount} units out of an item. The row is locked for the duration, so concurrent consumers
     * cannot both take the last unit. An item that reaches zero is removed from the fridge.
     *
     * @return the updated item, or empty when it was used up and removed
     */
    @Transactional
    public Optional<ItemRecordDto> consumeItem(Long id, int amount) {
        ItemRecord itemRecord = lockItemInCurrentFridge(id);
        int remaining = itemRecord.getQuantity() - amount;
        if (remaining < 0) {
            throw new InsufficientQuantityException(
                    "Cannot consume " + amount + ": only " + itemRecord.getQuantity() + " in stock");
        }
        if (remaining == 0) {
            itemRepository.delete(itemRecord);
            return Optional.empty();
        }
        itemRecord.setQuantity(remaining);
        ItemRecord saved = itemRepository.save(itemRecord);
        itemRepository.flush();
        return Optional.of(toDto(saved, itemRecord.getFridge()));
    }

    @Transactional
    public ItemRecordDto restockItem(Long id, int amount) {
        ItemRecord itemRecord = lockItemInCurrentFridge(id);
        long restocked = (long) itemRecord.getQuantity() + amount;
        if (restocked > FieldLimits.MAX_QUANTITY) {
            throw new FieldValidationException("amount", "quantity cannot exceed " + FieldLimits.MAX_QUANTITY);
        }
        itemRecord.setQuantity((int) restocked);
        ItemRecord saved = itemRepository.save(itemRecord);
        itemRepository.flush();
        return toDto(saved, itemRecord.getFridge());
    }

    private ItemRecord lockItemInCurrentFridge(Long itemId) {
        Long fridgeId = userUtils.getCurrentUserFridge().getId();
        ItemRecord itemRecord =
                itemRepository.findByIdForUpdate(itemId).orElseThrow(() -> new ItemNotFoundException("Item not found"));
        if (!fridgeId.equals(itemRecord.getFridge().getId())) {
            throw new ItemNotFoundException("Item not found");
        }
        return itemRecord;
    }

    private ItemRecordDto toDto(ItemRecord itemRecord, Fridge fridge) {
        ItemRecordDto dto = itemMapper.toItemRecordDto(itemRecord);
        if (dto != null) {
            dto.setExpiryStatus(fridgeCalendar.expiryStatus(itemRecord.getExpirationDate(), fridge));
        }
        return dto;
    }

    private void requireBuyingDateNotInFuture(ItemRecordDto itemRecordDto, Fridge fridge) {
        if (itemRecordDto.getBuyingDate() != null
                && itemRecordDto.getBuyingDate().isAfter(fridgeCalendar.today(fridge))) {
            throw new FieldValidationException("buyingDate", "must not be in the future");
        }
    }

    @Transactional
    public FridgeDto createFridge(String fridgeName) {
        return createFridge(fridgeName, null);
    }

    @Transactional
    public FridgeDto createFridge(String fridgeName, String timeZone) {
        User user = userUtils.getUserFromAuthentication();

        if (user.getFridge() != null) {
            throw new UserAlreadyHasFridgeException("User already has a fridge");
        }
        Fridge fridge = new Fridge();
        fridge.setName(fridgeName.strip());
        fridge.setTimeZone(
                timeZone != null
                        ? timeZone
                        : appProperties.fridge().defaultTimeZone().getId());
        fridge.setOwner(user);
        fridgeRepository.save(fridge);
        user.setFridge(fridge);
        userRepository.save(user);
        LOGGER.info("Fridge created: fridgeId={}, ownerId={}", fridge.getId(), user.getId());
        return fridgeMapper.toFridgeDto(fridge);
    }

    /** Renames the fridge or changes its time zone. Only the owner may do this. */
    @Transactional
    public FridgeDto updateFridge(UpdateFridgeRequest request) {
        User user = userUtils.getUserFromAuthentication();
        Fridge fridge = userUtils.getCurrentUserFridge();
        if (!user.getId().equals(fridge.getOwner().getId())) {
            throw new UserIsNotOwnerOfFridgeException("User is not the owner of the fridge");
        }
        VersionCheck.requireCurrentVersion(Fridge.class, fridge.getId(), request.version(), fridge.getVersion());
        if (request.name() != null) {
            fridge.setName(request.name().strip());
        }
        if (request.timeZone() != null) {
            fridge.setTimeZone(request.timeZone());
        }
        Fridge saved = fridgeRepository.saveAndFlush(fridge);
        fridgeActivityService.recordUserLog(
                user,
                AuditAction.FRIDGE_UPDATED,
                AuditEntityType.FRIDGE,
                fridge,
                fridge.getId(),
                fridge.getName(),
                Map.of());
        LOGGER.info("Fridge settings changed: fridgeId={}, userId={}", fridge.getId(), user.getId());
        return fridgeMapper.toFridgeDto(saved);
    }

    /** Everyone who shares the caller's fridge. */
    @Transactional(readOnly = true)
    public Page<FridgeMemberDto> getMembers(Pageable pageable) {
        SortAllowlist.require(pageable, SortAllowlist.MEMBERS);
        Fridge fridge = userUtils.getCurrentUserFridge();
        Long ownerId = fridge.getOwner().getId();
        return userRepository
                .findAllByFridge(fridge, pageable)
                .map(member -> new FridgeMemberDto(
                        member.getId(), member.getUsername(), member.getId().equals(ownerId)));
    }

    /**
     * Hands the fridge over to another member. The previous owner stays in the fridge as an ordinary member
     * and can leave afterwards. The fridge always has exactly one owner.
     */
    @Transactional
    public FridgeDto transferOwnership(Long newOwnerId) {
        User user = userUtils.getUserFromAuthentication();
        Fridge fridge = userUtils.getCurrentUserFridge();
        if (!user.getId().equals(fridge.getOwner().getId())) {
            throw new UserIsNotOwnerOfFridgeException("User is not the owner of the fridge");
        }
        if (user.getId().equals(newOwnerId)) {
            throw new InvalidRequestException("User already owns the fridge");
        }
        // Someone outside this fridge is reported exactly like a user who does not exist.
        User newOwner = userRepository
                .findById(newOwnerId)
                .filter(candidate -> candidate.getFridge() != null
                        && candidate.getFridge().getId().equals(fridge.getId()))
                .orElseThrow(() -> new FridgeMemberNotFoundException("Member not found"));
        fridge.setOwner(newOwner);
        Fridge saved = fridgeRepository.saveAndFlush(fridge);
        fridgeActivityService.recordUserLog(
                user,
                AuditAction.OWNERSHIP_TRANSFERRED,
                AuditEntityType.FRIDGE,
                fridge,
                fridge.getId(),
                fridge.getName(),
                Map.of(DetailsKeys.PREVIOUS_OWNER, user.getUsername(), DetailsKeys.NEW_OWNER, newOwner.getUsername()));
        LOGGER.info(
                "Fridge ownership transferred: fridgeId={}, previousOwnerId={}, newOwnerId={}",
                fridge.getId(),
                user.getId(),
                newOwner.getId());
        return fridgeMapper.toFridgeDto(saved);
    }

    @Transactional
    public void deleteFridge() {
        User user = userUtils.getUserFromAuthentication();
        Fridge fridge = userUtils.getCurrentUserFridge();
        if (!user.getId().equals(fridge.getOwner().getId())) {
            throw new UserIsNotOwnerOfFridgeException("User is not the owner of the fridge");
        }
        List<User> members = fridge.getUsers();
        members.forEach(member -> member.setFridge(null));
        userRepository.saveAll(members);
        fridgeInvitesRepository.deleteByFridge(fridge);
        fridgeRepository.delete(fridge);
        // Items, grocery lists and the activity log go with the fridge through cascades; the change history
        // kept by JaVers lives in its own tables and has to be removed explicitly.
        auditHistoryCleaner.deleteHistoryOfFridge(fridge.getId());
        LOGGER.info(
                "Fridge deleted: fridgeId={}, ownerId={}, membersRemoved={}",
                fridge.getId(),
                user.getId(),
                members.size());
    }

    @Transactional
    public FridgeInvitesDto inviteUser(String username) {
        User currentUser = userUtils.getUserFromAuthentication();
        User invitedUser = userRepository
                .findUserByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (Objects.equals(currentUser.getId(), invitedUser.getId())) {
            throw new InviteConflictException("User cannot invite themselves");
        }
        Fridge fridge = currentUser.getFridge();
        if (fridge == null) {
            throw new UserDoesNotHaveFridgeException("User does not have a fridge");
        }
        if (!Objects.equals(fridge.getOwner().getId(), currentUser.getId())) {
            throw new UserIsNotOwnerOfFridgeException("Only the owner of the fridge can invite members");
        }
        if (invitedUser.getFridge() != null) {
            throw new UserAlreadyHasFridgeException("User already has a fridge");
        }
        Instant now = clock.instant();
        Optional<FridgeInvites> pending = fridgeInvitesRepository.findByFridgeAndInvitedUserAndStatus(
                fridge, invitedUser, FridgeInviteStatus.INVITED);
        if (pending.isPresent()) {
            if (!pending.get().isExpiredAt(now)) {
                throw new InviteConflictException("User already has an invite");
            }
            // Close the lapsed invite so a fresh one can be issued.
            pending.get().setStatus(FridgeInviteStatus.EXPIRED);
            fridgeInvitesRepository.saveAndFlush(pending.get());
        }
        FridgeInvites invite = new FridgeInvites();
        invite.setFridge(fridge);
        invite.setUser(currentUser);
        invite.setInvitedUser(invitedUser);
        invite.setStatus(FridgeInviteStatus.INVITED);
        invite.setCreatedAt(now);
        invite.setExpiresAt(now.plus(appProperties.invites().ttl()));
        fridgeInvitesRepository.save(invite);
        fridgeActivityService.recordUserLog(
                currentUser,
                AuditAction.USER_INVITED,
                AuditEntityType.USER,
                invitedUser.getId(),
                invitedUser.getUsername(),
                Map.of(DetailsKeys.INVITED_BY, currentUser.getUsername()));
        LOGGER.info(
                "Member invited: fridgeId={}, invitedBy={}, invitedUserId={}",
                fridge.getId(),
                currentUser.getId(),
                invitedUser.getId());
        return fridgeInvitesMapper.toDto(invite);
    }

    @Transactional(readOnly = true)
    public Page<InvitesResponseDto> getInvitesForUser(Pageable pageable) {
        SortAllowlist.require(pageable, SortAllowlist.INVITES);
        User currentUser = userUtils.getUserFromAuthentication();
        return fridgeInvitesRepository
                .findAllByInvitedUserAndStatusAndExpiresAtAfter(
                        currentUser, FridgeInviteStatus.INVITED, clock.instant(), pageable)
                .map(invite -> new InvitesResponseDto(
                        invite.getId(),
                        invite.getUser().getUsername(),
                        invite.getFridge().getName(),
                        invite.getExpiresAt()));
    }

    @Transactional
    public UserDto leaveFridge() {
        User user = userUtils.getUserFromAuthentication();
        Fridge fridge = userUtils.getCurrentUserFridge();
        if (fridge.getOwner().getId().equals(user.getId())) {
            throw new UserIsOwnerOfThisFridgeException("User is the owner of the fridge");
        }
        user.setFridge(null);
        userRepository.save(user);
        fridgeActivityService.recordUserLog(
                user, AuditAction.USER_LEFT, AuditEntityType.USER, fridge, user.getId(), user.getUsername(), Map.of());
        LOGGER.info("Member left: fridgeId={}, userId={}", fridge.getId(), user.getId());
        return userMapper.toUserDto(user);
    }

    @Transactional
    public UserDto joinFridge(Long inviteId) {
        User user = userUtils.getUserFromAuthentication();
        FridgeInvites invite = fridgeInvitesRepository
                .findById(inviteId)
                .orElseThrow(() -> new InviteNotOwnedException("Invite not found"));
        if (!user.getId().equals(invite.getInvitedUser().getId())) {
            throw new InviteNotOwnedException("Invite not found");
        }
        if (user.getFridge() != null) {
            throw new UserAlreadyHasFridgeException("User already has a fridge");
        }
        if (!invite.getStatus().equals(FridgeInviteStatus.INVITED) || invite.isExpiredAt(clock.instant())) {
            throw new InviteAlreadyProcessedException("Invite is no longer valid");
        }
        Fridge newFridge = fridgeRepository
                .findById(invite.getFridge().getId())
                .orElseThrow(() -> new FridgeNotFoundException("Fridge not found"));
        user.setFridge(newFridge);
        invite.setStatus(FridgeInviteStatus.ACCEPTED);
        fridgeInvitesRepository.save(invite);
        userRepository.save(user);
        fridgeActivityService.recordUserLog(
                user,
                AuditAction.USER_JOINED,
                AuditEntityType.USER,
                user.getId(),
                user.getUsername(),
                Map.of(DetailsKeys.INVITED_BY, invite.getUser().getUsername()));
        LOGGER.info(
                "Member joined: fridgeId={}, userId={}, inviteId={}", newFridge.getId(), user.getId(), invite.getId());
        return userMapper.toUserDto(user);
    }

    public ItemRecord getItemRecordById(Long itemId) {
        Long fridgeId = userUtils.getCurrentUserFridge().getId();
        ItemRecord itemRecord =
                itemRepository.findById(itemId).orElseThrow(() -> new ItemNotFoundException("Item not found"));
        if (!fridgeId.equals(itemRecord.getFridge().getId())) {
            throw new ItemNotFoundException("Item not found");
        }
        return itemRecord;
    }
}
