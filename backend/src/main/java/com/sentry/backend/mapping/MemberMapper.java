package com.sentry.backend.mapping;

import com.sentry.backend.dto.response.MemberResponse;
import com.sentry.backend.entities.Member;

import lombok.NoArgsConstructor;

@NoArgsConstructor
public class MemberMapper {
    
    public static MemberResponse toResponse(Member member) {
        return new MemberResponse(member.getId(), member.getUsername(), member.getRole().name(), member.isEnabled(), member.getCreatedAt(), member.getGithubLogin());
    }
}
