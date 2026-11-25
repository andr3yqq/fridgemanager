package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.FridgeDto;
import com.example.smartfridge.entities.Fridge;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FridgeMapper {

    @Mapping(source = "owner.id", target = "ownerId")
    FridgeDto toFridgeDto(Fridge fridge);
}
