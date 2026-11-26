package com.example.smartfridge.mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.example.smartfridge.dtos.UserDto;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.enums.Role;
import java.lang.reflect.Field;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class UserMapperTests {

    private final UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @Test
    void toUserDtoNeverCarriesThePasswordHash() throws IllegalAccessException {
        User user = User.builder()
                .id(1L)
                .username("alice")
                .email("alice@example.com")
                .password("$2a$10$hashhashhashhashhashhash")
                .role(Role.USER)
                .build();

        UserDto dto = userMapper.toUserDto(user);

        assertEquals("alice", dto.getUsername());
        for (Field field : UserDto.class.getDeclaredFields()) {
            field.setAccessible(true);
            assertNotEquals(
                    user.getPassword(),
                    field.get(dto),
                    "UserDto field '" + field.getName() + "' exposes the password hash");
        }
        assertEquals(
                0,
                Arrays.stream(UserDto.class.getDeclaredFields())
                        .filter(field -> field.getName().toLowerCase().contains("password"))
                        .count());
    }
}
