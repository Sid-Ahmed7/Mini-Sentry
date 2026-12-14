package com.sentry.backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sentry.backend.dto.request.ChangeRoleRequest;
import com.sentry.backend.dto.request.CreateMemberRequest;
import com.sentry.backend.dto.response.MemberResponse;
import com.sentry.backend.entities.Member;
import com.sentry.backend.mapping.MemberMapper;
import com.sentry.backend.services.members.MembersService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/members")
public class MembersController {

    private final MembersService membersService;

    public MembersController(MembersService membersService) {
        this.membersService = membersService;
    }

    @GetMapping
    public List<Member> list() {
        return membersService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Member create(@Valid @RequestBody CreateMemberRequest member) {
        return membersService.create(member);
    }

    @PatchMapping("/{id}/toggle")
    public Member toggle(@PathVariable UUID id) {
        return membersService.toggleEnabled(id);
    }

    @PatchMapping("/{id}/role")
    public MemberResponse changeRole(@PathVariable UUID id, @Valid @RequestBody ChangeRoleRequest membersRoles) {
        return MemberMapper.toResponse(membersService.changeMemberRole(id, membersRoles.role()));
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        membersService.delete(id);
    }
}
