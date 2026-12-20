package com.catalogstudio.internal.dto;

public record StoreStaffInviteResponse(
        Long userId,
        String email,
        String name,
        boolean created
) {}
