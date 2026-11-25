package com.example.smartfridge.mappers;

import com.example.smartfridge.dtos.UserLogRecordDto;
import com.example.smartfridge.entities.UserLogRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserLogMapper {
    // field, oldValue and newValue only exist for entries that come from the JaVers change history.
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "fridge.id", target = "fridgeId")
    @Mapping(source = "user.username", target = "username")
    @Mapping(target = "field", ignore = true)
    @Mapping(target = "oldValue", ignore = true)
    @Mapping(target = "newValue", ignore = true)
    UserLogRecordDto toUserLogRecordDto(UserLogRecord userLogRecord);
}
