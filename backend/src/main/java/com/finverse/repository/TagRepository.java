package com.finverse.repository;

import com.finverse.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {
    List<Tag> findByUser_UserIdOrderByNameAsc(Long userId);
    Optional<Tag> findByUser_UserIdAndTagId(Long userId, Long tagId);
    Optional<Tag> findByUser_UserIdAndNameIgnoreCase(Long userId, String name);
    List<Tag> findByUser_UserIdAndTagIdIn(Long userId, List<Long> tagIds);
}
