package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.GroceryItemDto;
import com.example.smartfridge.entities.GroceryItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring", uses = StringTrimmer.class)
public interface GroceryItemMapper {
    GroceryItemDto toGroceryItemDto(GroceryItem groceryItem);

    // Server-owned fields are never taken from a request body.
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "groceryList", ignore = true)
    GroceryItem toGroceryItem(GroceryItemDto groceryItemDto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "groceryList", ignore = true)
    void updateGroceryItemFromDto(GroceryItemDto groceryItemDto, @MappingTarget GroceryItem groceryItem);
}
