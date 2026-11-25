package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.AuthResponseDto;
import com.example.smartfridge.dtos.UserDto;
import com.example.smartfridge.dtos.UserResponseDto;
import com.example.smartfridge.entities.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** None of the user DTOs has a password field, so the hash can never be mapped into a response. */
@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(source = "fridge.id", target = "fridgeId")
    UserDto toUserDto(User user);

    @Mapping(source = "fridge.id", target = "fridgeId")
    UserResponseDto toUserResponseDto(User user);

    default AuthResponseDto toAuthResponseDto(User user, String token) {
        return new AuthResponseDto(toUserResponseDto(user), token);
    }
}
