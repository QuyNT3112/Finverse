package com.finverse.service;

import com.finverse.dto.tag.CreateTagRequest;
import com.finverse.dto.tag.TagResponse;
import com.finverse.entity.Tag;
import com.finverse.entity.Transaction;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.exception.DuplicateResourceException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.TagRepository;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TagService {

    private final TagRepository tagRepo;
    private final UserRepository userRepo;
    private final TransactionRepository txRepo;

    public TagService(TagRepository tagRepo, UserRepository userRepo, TransactionRepository txRepo) {
        this.tagRepo = tagRepo;
        this.userRepo = userRepo;
        this.txRepo = txRepo;
    }

    @Transactional(readOnly = true)
    public List<TagResponse> listWithSummary(Long userId) {
        return tagRepo.findByUser_UserIdOrderByNameAsc(userId).stream()
                .map(t -> toResponse(userId, t))
                .toList();
    }

    @Transactional
    public TagResponse create(Long userId, CreateTagRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        String normalizedName = req.name().trim();
        if (!normalizedName.startsWith("#")) {
            normalizedName = "#" + normalizedName;
        }
        if (tagRepo.findByUser_UserIdAndNameIgnoreCase(userId, normalizedName).isPresent()) {
            throw new DuplicateResourceException("Thẻ " + normalizedName + " đã tồn tại");
        }

        Tag tag = new Tag();
        tag.setUser(user);
        tag.setName(normalizedName);
        tag.setColor(req.color() != null && !req.color().isBlank() ? req.color().trim() : "#6366f1");
        tag.setCampaignName(req.campaignName() != null && !req.campaignName().isBlank() ? req.campaignName().trim() : null);
        tag.setBudgetAmount(req.budgetAmount());
        tag.setStartDate(req.startDate());
        tag.setEndDate(req.endDate());

        return toResponse(userId, tagRepo.save(tag));
    }

    @Transactional
    public void delete(Long userId, Long tagId) {
        Tag tag = tagRepo.findByUser_UserIdAndTagId(userId, tagId)
                .orElseThrow(() -> new ResourceNotFoundException("Thẻ không tồn tại"));
        // Detach from transactions before deleting
        List<Transaction> txs = txRepo.findByUser_UserIdAndStatusAndTags_TagId(userId, TransactionStatus.CONFIRMED, tagId);
        for (Transaction tx : txs) {
            tx.getTags().remove(tag);
            txRepo.save(tx);
        }
        tagRepo.delete(tag);
    }

    private TagResponse toResponse(Long userId, Tag tag) {
        List<Transaction> txs = txRepo.findByUser_UserIdAndStatusAndTags_TagId(
                userId, TransactionStatus.CONFIRMED, tag.getTagId());

        BigDecimal income = txs.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal expense = txs.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new TagResponse(
                tag.getTagId(),
                tag.getName(),
                tag.getColor(),
                tag.getCampaignName(),
                tag.getBudgetAmount(),
                tag.getStartDate(),
                tag.getEndDate(),
                income,
                expense,
                txs.size()
        );
    }
}
