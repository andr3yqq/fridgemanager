package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.FridgeInvitesDto;
import com.example.smartfridge.entities.FridgeInvites;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FridgeInvitesMapper {

    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "invitedUser.id", target = "invitedId")
    @Mapping(source = "fridge.id", target = "fridgeId")
    FridgeInvitesDto toDto(FridgeInvites fridgeInvites);
}
