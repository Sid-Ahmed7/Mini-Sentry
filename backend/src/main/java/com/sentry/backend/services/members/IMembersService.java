package com.sentry.backend.services.members;

import java.util.List;
import java.util.UUID;

import com.sentry.backend.dto.request.CreateMemberRequest;
import com.sentry.backend.entities.Member;

public interface IMembersService {
    
    List<Member> findAll();
    Member create(CreateMemberRequest member);
    Member toggleEnabled(UUID id);
    void delete(UUID id);

}
