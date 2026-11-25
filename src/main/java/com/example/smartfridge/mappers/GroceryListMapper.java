package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.GroceryListDto;
import com.example.smartfridge.entities.GroceryList;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring", uses = StringTrimmer.class)
public interface GroceryListMapper {
    @Mapping(source = "fridge.id", target = "fridgeId")
    @Mapping(source = "user.id", target = "userId")
    GroceryListDto toGroceryListDto(GroceryList groceryList);

    // Server-owned fields are never taken from a request body.
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "fridge", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "items", ignore = true)
    void updateGroceryListFromDto(GroceryListDto groceryListDto, @MappingTarget GroceryList groceryList);
}
