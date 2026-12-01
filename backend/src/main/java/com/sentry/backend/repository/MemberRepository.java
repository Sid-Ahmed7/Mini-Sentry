package com.sentry.backend.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sentry.backend.entities.Member;

public interface MemberRepository extends JpaRepository<Member, UUID> {

     Optional<Member> findByUsername(String username);
    boolean existsByUsername(String username);

    Optional<Member> findByGithubId(String id);
    
}
