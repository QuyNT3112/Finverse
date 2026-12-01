package com.finverse.repository;

import com.finverse.entity.SharedGroupMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SharedGroupMemberRepository extends JpaRepository<SharedGroupMember, Long> {
    List<SharedGroupMember> findByUser_UserIdOrderByJoinedAtDesc(Long userId);
    List<SharedGroupMember> findByGroup_GroupIdOrderByJoinedAtAsc(Long groupId);
    Optional<SharedGroupMember> findByGroup_GroupIdAndUser_UserId(Long groupId, Long userId);
    void deleteByGroup_GroupId(Long groupId);
}
