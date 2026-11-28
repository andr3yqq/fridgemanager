package com.example.smartfridge.dtos;

/**
 * A member of the caller's fridge. Deliberately without the email address.
 *
 * @param owner whether this member is the fridge's owner
 */
public record FridgeMemberDto(Long id, String username, boolean owner) {}
