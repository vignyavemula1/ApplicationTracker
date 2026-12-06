package com.vignya.tracker.dto;

import java.util.Map;

public record StatsResponse(long total, Map<String, Long> byStatus) {}
