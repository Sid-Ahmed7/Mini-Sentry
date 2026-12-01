package com.sentry.backend.security;

import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import com.sentry.backend.entities.Member;
import com.sentry.backend.enumeration.Roles;
import com.sentry.backend.repository.MemberRepository;

@Service
public class GitHubOAuth2UserService extends DefaultOAuth2UserService {

    private final MemberRepository memberRepository;

    public GitHubOAuth2UserService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        OAuth2User oauthUser = super.loadUser(request);

        String githubId = String.valueOf(oauthUser.getAttribute("id"));
        String githubLogin = oauthUser.getAttribute("login");
        String accessToken = request.getAccessToken().getTokenValue();

        Member member = memberRepository.findByGithubId(githubId).orElseGet(() -> {
            Member newMember = new Member();
            newMember.setUsername(githubLogin);
            newMember.setGithubId(githubId);
            newMember.setGithubLogin(githubLogin);
            newMember.setPasswordHash("");
            newMember.setRole(Roles.VIEWER);
            newMember.setEnabled(true);
            return newMember;
        });

        member.setGithubAccessToken(accessToken);
        memberRepository.save(member);

        return new DefaultOAuth2User(
            List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())),Map.of("id", githubId, "login", githubLogin), "login");
    }
}
