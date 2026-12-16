package com.riderfoods.auth;

public record LocalOtpChallengeResponse(String devCode, int expiresInSeconds, boolean localOnly) {}
