package com.catalogstudio.supplier.client;

import java.util.Optional;

/** Invites / provisions store staff accounts on platform-api. */
public interface StoreStaffInviteClient {

    record InviteResult(Long userId, String email, String name, boolean created) {}

    InviteResult invite(String email, String storeName, String roleLabel, String invitedByName);
}
