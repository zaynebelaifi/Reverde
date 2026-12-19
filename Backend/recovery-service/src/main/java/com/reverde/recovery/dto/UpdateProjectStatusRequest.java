package com.reverde.recovery.dto;

import com.reverde.recovery.domain.ProjectStatus;

public record UpdateProjectStatusRequest(ProjectStatus status, String reason) { }
