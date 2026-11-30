package com.gymmanagement.api.member.service;

import com.gymmanagement.api.member.repository.MemberRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MemberDisplayNameSynchronizer implements ApplicationRunner {
    private final MemberRepository memberRepository;

    public MemberDisplayNameSynchronizer(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        memberRepository.findAll().forEach(member -> {
            String displayName = member.getAccount().getDisplayName();
            if (displayName == null || displayName.isBlank()) {
                member.getAccount().setDisplayName(member.getFullName());
            }
        });
    }
}
