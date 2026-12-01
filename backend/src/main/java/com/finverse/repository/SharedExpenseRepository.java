package com.finverse.repository;

import com.finverse.entity.SharedExpense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SharedExpenseRepository extends JpaRepository<SharedExpense, Long> {
    List<SharedExpense> findByGroup_GroupIdOrderByExpenseDateDescExpenseIdDesc(Long groupId);
    void deleteByGroup_GroupId(Long groupId);
}
