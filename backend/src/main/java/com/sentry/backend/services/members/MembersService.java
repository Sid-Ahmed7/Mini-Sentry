package com.sentry.backend.services.members;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.dto.request.CreateMemberRequest;
import com.sentry.backend.entities.Member;
import com.sentry.backend.enumeration.Roles;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.repository.MemberRepository;

@Service
public class MembersService implements IMembersService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final MessageSource messageSource;

    public MembersService(MemberRepository memberRepository, PasswordEncoder passwordEncoder, MessageSource messageSource) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.messageSource = messageSource;
    }

    @Override
    public List<Member> findAll() {
        return memberRepository.findAll();
    }

    @Override
    @Transactional
    public Member create(CreateMemberRequest req) {
        if (memberRepository.existsByUsername(req.username())) {
            throw new ApiException(HttpStatus.CONFLICT,messageSource.getMessage("member.username.taken", new Object[]{req.username()}, CurrentLocale.getCurrentLocale())
            );
        }
        Member newMember = new Member();
        newMember.setUsername(req.username());
        newMember.setPasswordHash(passwordEncoder.encode(req.password()));
        newMember.setRole(req.role() != null ? req.role() : Roles.VIEWER);
        newMember.setEnabled(true);
        newMember.setCreatedAt(Instant.now());
        return memberRepository.save(newMember);
    }

    @Override
    @Transactional
    public Member toggleEnabled(UUID id) {
        Member member = memberRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,messageSource.getMessage("member.notFound", new Object[]{id}, CurrentLocale.getCurrentLocale())));
        member.setEnabled(!member.isEnabled());
        return memberRepository.save(member);
    }

    @Override
    @Transactional
    public Member changeMemberRole(UUID id, Roles role) {
        Member member = memberRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,messageSource.getMessage("member.notFound", new Object[]{id}, CurrentLocale.getCurrentLocale())));
        member.setRole(role);
        return memberRepository.save(member);
    }



    @Override
    @Transactional
    public void delete(UUID id) {
        if (!memberRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND,messageSource.getMessage("member.notFound", new Object[]{id}, CurrentLocale.getCurrentLocale()));
        }
        memberRepository.deleteById(id);
    }
}
