package com.catalogstudio.admin.dto;

public record ExpiryNotifyResult(
        int sent,
        int skipped,
        int failed,
        String message
) {}
