package com.example.warehouse.dto;

import com.example.warehouse.model.Role;

/** Safe representation of a user for the outer layers. */
public record UserView(long id, String username, String fullName, Role role, boolean active) {
}