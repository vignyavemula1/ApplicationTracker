package com.vignya.tracker.auth;

import com.vignya.tracker.entity.AppUser;

public record UserResponse(Long id, String name, String email) {
    public static UserResponse from(AppUser u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail());
    }
}
