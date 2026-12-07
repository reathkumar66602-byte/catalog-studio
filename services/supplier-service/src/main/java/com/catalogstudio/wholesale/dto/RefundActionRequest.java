package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Size;

public record RefundActionRequest(@Size(max = 2000) String note) {}
