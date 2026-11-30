package com.sentry.backend.dto.response;

import java.util.List;

import tools.jackson.databind.JsonNode;

public record IssueDetailResponse(IssueResponse issue, List<JsonNode> events, List<HourlyCountResponse> hourly) {}
