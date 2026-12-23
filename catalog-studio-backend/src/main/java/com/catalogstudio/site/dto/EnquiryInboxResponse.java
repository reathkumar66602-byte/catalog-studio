package com.catalogstudio.site.dto;

import com.catalogstudio.site.dto.SitePublicResponse.EnquiryAdminResponse;
import java.util.List;

public record EnquiryInboxResponse(
        List<EnquiryAdminResponse> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        EnquiryCounts counts
) {
    public record EnquiryCounts(
            long all,
            long newCount,
            long readCount,
            long repliedCount,
            long archivedCount
    ) {}
}
