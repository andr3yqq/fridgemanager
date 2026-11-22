package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.ItemRecordDto;
import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.entities.ItemRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring", uses = StringTrimmer.class)
public interface ItemMapper {

    @Mapping(source = "fridge.id", target = "fridgeId")
    @Mapping(target = "expiryStatus", ignore = true)
    ItemRecordDto toItemRecordDto(ItemRecord itemRecord);

    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(source = "fridgeId", target = "fridge", qualifiedByName = "fridgeIdToFridge")
    ItemRecord toItemRecord(ItemRecordDto itemRecordDto);

    List<ItemRecordDto> toItemRecordDtoList(List<ItemRecord> itemRecords);

    @Named("fridgeIdToFridge")
    default Fridge fridgeIdToFridge(Long id) {
        if (id == null) {
            return null;
        }
        Fridge fridge = new Fridge();
        fridge.setId(id);
        return fridge;
    }

    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "fridge", ignore = true)
    void updateItemRecordFromDto(ItemRecordDto itemRecordDto, @MappingTarget ItemRecord itemRecord);

}
