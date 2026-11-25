package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.ItemRecordDto;
import com.example.smartfridge.entities.ItemRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

@Mapper(componentModel = "spring", uses = StringTrimmer.class)
public interface ItemMapper {

    // expiryStatus depends on today's date in the fridge's time zone and is filled in by the service.
    @Mapping(source = "fridge.id", target = "fridgeId")
    @Mapping(target = "expiryStatus", ignore = true)
    ItemRecordDto toItemRecordDto(ItemRecord itemRecord);

    List<ItemRecordDto> toItemRecordDtoList(List<ItemRecord> itemRecords);

    // Server-owned fields are never taken from a request body; the service sets the fridge.
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "fridge", ignore = true)
    ItemRecord toItemRecord(ItemRecordDto itemRecordDto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "fridge", ignore = true)
    void updateItemRecordFromDto(ItemRecordDto itemRecordDto, @MappingTarget ItemRecord itemRecord);
}
