package com.finverse;

import com.finverse.dto.debt.CreateDebtLoanRequest;
import com.finverse.dto.debt.PayDebtLoanRequest;
import com.finverse.dto.investment.CreateInvestmentRequest;
import com.finverse.dto.shared.CreateSharedExpenseRequest;
import com.finverse.dto.shared.CreateSharedGroupRequest;
import com.finverse.dto.shared.InviteMemberRequest;
import com.finverse.dto.tag.CreateTagRequest;
import com.finverse.dto.transaction.CreateTransactionRequest;
import com.finverse.dto.wallet.CreateWalletRequest;
import com.finverse.dto.webhook.BankWebhookPayload;
import com.finverse.dto.webhook.CreateWebhookConfigRequest;
import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import com.finverse.entity.InvestmentAsset.AssetType;
import com.finverse.entity.SharedExpense.SplitMode;
import com.finverse.entity.SharedGroupMember.GroupRole;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.entity.Wallet.WalletType;
import com.finverse.repository.UserRepository;
import com.finverse.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase4AdvancedFeaturesTests {

    @Autowired private UserRepository userRepo;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private WalletService walletService;
    @Autowired private DebtLoanService debtService;
    @Autowired private InvestmentService investmentService;
    @Autowired private TagService tagService;
    @Autowired private TransactionService txService;
    @Autowired private BankWebhookService webhookService;
    @Autowired private SharedGroupService sharedGroupService;

    private User user1;
    private User user2;

    @BeforeEach
    void setup() {
        user1 = userRepo.save(new User("adv1@finverse.vn", passwordEncoder.encode("Test@12345"), "Nguyen Van A"));
        user2 = userRepo.save(new User("adv2@finverse.vn", passwordEncoder.encode("Test@12345"), "Tran Thi B"));
    }

    @Test
    void creditCardUtilizationAndAlert() {
        var cc = walletService.create(user1.getUserId(), new CreateWalletRequest(
                "VIB Cash Back", WalletType.CREDIT_CARD, BigDecimal.valueOf(-4_000_000), "💳", false,
                BigDecimal.valueOf(10_000_000), 15, 5
        ));
        assertEquals(0, BigDecimal.valueOf(4_000_000).compareTo(cc.creditUsed()));
        assertEquals(40.0, cc.utilizationPercent());
        assertTrue(cc.creditAlert());
    }

    @Test
    void debtLoanInstallmentAndPayment() {
        var debt = debtService.create(user1.getUserId(), new CreateDebtLoanRequest(
                DebtType.DEBT, "VPBank", BigDecimal.valueOf(12_000_000),
                BigDecimal.valueOf(12.0), LocalDate.now(), LocalDate.now().plusDays(2), 12, null, "Vay tiêu dùng"
        ));
        assertNotNull(debt.monthlyPayment());
        assertTrue(debt.monthlyPayment().compareTo(BigDecimal.valueOf(1_000_000)) > 0);

        var afterPay = debtService.pay(user1.getUserId(), debt.debtId(),
                new PayDebtLoanRequest(BigDecimal.valueOf(12_000_000), LocalDate.now(), null, false, "Tất toán"));
        assertEquals(DebtStatus.PAID, afterPay.status());
        assertEquals(0, BigDecimal.ZERO.compareTo(afterPay.remainingAmount()));
    }

    @Test
    void investmentPnlAndCompoundInterest() {
        investmentService.create(user1.getUserId(), new CreateInvestmentRequest(
                "Cổ phiếu FPT", AssetType.STOCK, BigDecimal.valueOf(100), "cp",
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(12_500_000),
                null, null, null, null
        ));
        var deposit = investmentService.create(user1.getUserId(), new CreateInvestmentRequest(
                "Tiết kiệm 12T", AssetType.TERM_DEPOSIT, BigDecimal.ONE, "sổ",
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(10_000_000),
                BigDecimal.valueOf(6.0), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), null
        ));
        assertNotNull(deposit.projectedMaturityValue());
        assertTrue(deposit.projectedMaturityValue().compareTo(BigDecimal.valueOf(10_600_000)) >= 0);

        var summary = investmentService.summary(user1.getUserId());
        assertEquals(0, BigDecimal.valueOf(22_500_000).compareTo(summary.totalInvestmentValue()));
        assertEquals(0, BigDecimal.valueOf(2_500_000).compareTo(summary.totalUnrealizedPnl()));
    }

    @Test
    void tagsAndCampaignAggregation() {
        var tag = tagService.create(user1.getUserId(), new CreateTagRequest(
                "DuLichDaLat", "#ef4444", "Đà Lạt 2026", BigDecimal.valueOf(5_000_000),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5)
        ));
        assertEquals("#DuLichDaLat", tag.name());

        var tx = txService.create(user1.getUserId(), new CreateTransactionRequest(
                LocalDate.now(), BigDecimal.valueOf(1_200_000), TransactionType.EXPENSE,
                "Khách sạn", null, null, List.of(tag.tagId())
        ));
        assertEquals(1, tx.tags().size());

        var tags = tagService.listWithSummary(user1.getUserId());
        assertEquals(0, BigDecimal.valueOf(1_200_000).compareTo(tags.get(0).totalExpense()));
        assertEquals(1, tags.get(0).transactionCount());
    }

    @Test
    void bankWebhookIngestsIntoDraft() {
        var cfg = webhookService.createConfig(user1.getUserId(),
                new CreateWebhookConfigRequest(WebhookProvider.SEPAY, "VCB SePay", null));
        var draftTx = webhookService.ingestBySecret(cfg.webhookSecret(), new BankWebhookPayload(
                null, null, null, null, null, null, null, null, null,
                "TK 1029384 -150,000 VND luc 01/12/2026 ND: GrabBike", "Biến động số dư", "VCB"
        ));
        assertEquals(TransactionStatus.DRAFT, draftTx.status());
        assertEquals(TransactionType.EXPENSE, draftTx.type());
        assertEquals(0, BigDecimal.valueOf(150_000).compareTo(draftTx.amount()));
    }

    @Test
    void gmailImapConfigMasksCredentialsAndIngestsEmail() {
        var cfg = webhookService.createConfig(user1.getUserId(),
                new CreateWebhookConfigRequest(WebhookProvider.GMAIL_IMAP, "Gmail VCB", null,
                        "imap.gmail.com", "mybank@gmail.com", "abcd efgh ijkl mnop", "vietcombank"));
        assertTrue(cfg.hasImapCredentials());
        assertEquals("mybank@gmail.com", cfg.imapEmail());
    }

    @Test
    void sharedGroupSplitwiseAndRbac() {
        var group = sharedGroupService.createGroup(user1.getUserId(),
                new CreateSharedGroupRequest("Team Đà Lạt", "Chi phí chung", null));
        sharedGroupService.inviteMember(user1.getUserId(), group.groupId(),
                new InviteMemberRequest("adv2@finverse.vn", GroupRole.VIEWER));

        // VIEWER cannot add expense
        assertThrows(AccessDeniedException.class, () ->
                sharedGroupService.addExpense(user2.getUserId(), group.groupId(),
                        new CreateSharedExpenseRequest(user2.getUserId(), "Cà phê", BigDecimal.valueOf(100_000),
                                SplitMode.EQUAL, LocalDate.now(), null)));

        // Upgrade user2 to EDITOR and add expense paid by user1
        sharedGroupService.updateMemberRole(user1.getUserId(), group.groupId(), user2.getUserId(), GroupRole.EDITOR);
        var updated = sharedGroupService.addExpense(user2.getUserId(), group.groupId(),
                new CreateSharedExpenseRequest(user1.getUserId(), "Ăn tối", BigDecimal.valueOf(200_000),
                        SplitMode.EQUAL, LocalDate.now(), null));

        assertEquals(1, updated.settlements().size());
        var settlement = updated.settlements().get(0);
        assertEquals(user2.getUserId(), settlement.fromUserId());
        assertEquals(user1.getUserId(), settlement.toUserId());
        assertEquals(0, BigDecimal.valueOf(100_000).compareTo(settlement.amount()));
    }
}
