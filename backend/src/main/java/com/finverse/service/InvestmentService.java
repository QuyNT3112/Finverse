package com.finverse.service;

import com.finverse.dto.investment.*;
import com.finverse.entity.DebtLoan;
import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import com.finverse.entity.InvestmentAsset;
import com.finverse.entity.InvestmentAsset.AssetType;
import com.finverse.entity.User;
import com.finverse.entity.Wallet;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.DebtLoanRepository;
import com.finverse.repository.InvestmentAssetRepository;
import com.finverse.repository.UserRepository;
import com.finverse.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class InvestmentService {

    private final InvestmentAssetRepository assetRepo;
    private final UserRepository userRepo;
    private final WalletRepository walletRepo;
    private final DebtLoanRepository debtRepo;

    public InvestmentService(
            InvestmentAssetRepository assetRepo,
            UserRepository userRepo,
            WalletRepository walletRepo,
            DebtLoanRepository debtRepo
    ) {
        this.assetRepo = assetRepo;
        this.userRepo = userRepo;
        this.walletRepo = walletRepo;
        this.debtRepo = debtRepo;
    }

    @Transactional(readOnly = true)
    public InvestmentSummaryResponse summary(Long userId) {
        List<InvestmentAsset> entities = assetRepo.findByUser_UserIdOrderByCurrentValueDesc(userId);
        List<InvestmentResponse> assets = entities.stream().map(this::toResponse).toList();

        BigDecimal totalCost = entities.stream()
                .map(InvestmentAsset::getCostBasis)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalValue = entities.stream()
                .map(InvestmentAsset::getCurrentValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPnl = totalValue.subtract(totalCost);
        double totalPnlPct = totalCost.compareTo(BigDecimal.ZERO) > 0
                ? totalPnl.multiply(BigDecimal.valueOf(100))
                        .divide(totalCost, 2, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;

        BigDecimal liquidCash = walletRepo.findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(userId).stream()
                .map(Wallet::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDebt = debtRepo.findByUser_UserIdAndStatusAndType(userId, DebtStatus.ACTIVE, DebtType.DEBT).stream()
                .map(DebtLoan::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalLoan = debtRepo.findByUser_UserIdAndStatusAndType(userId, DebtStatus.ACTIVE, DebtType.LOAN).stream()
                .map(DebtLoan::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal overallNetWorth = liquidCash.add(totalValue).add(totalLoan).subtract(totalDebt);

        return new InvestmentSummaryResponse(
                liquidCash,
                totalCost,
                totalValue,
                totalPnl,
                totalPnlPct,
                totalDebt,
                totalLoan,
                overallNetWorth,
                assets
        );
    }

    @Transactional
    public InvestmentResponse create(Long userId, CreateInvestmentRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        InvestmentAsset a = new InvestmentAsset();
        a.setUser(user);
        a.setName(req.name().trim());
        a.setAssetType(req.assetType());
        a.setQuantity(req.quantity() != null ? req.quantity() : BigDecimal.ONE);
        a.setUnit(req.unit() != null ? req.unit().trim() : null);
        a.setCostBasis(req.costBasis());
        a.setCurrentValue(req.currentValue());
        a.setAnnualInterestRate(req.annualInterestRate());
        a.setStartDate(req.startDate());
        a.setMaturityDate(req.maturityDate());
        a.setNote(req.note() != null ? req.note().trim() : null);

        return toResponse(assetRepo.save(a));
    }

    @Transactional
    public InvestmentResponse update(Long userId, Long assetId, UpdateInvestmentRequest req) {
        InvestmentAsset a = assetRepo.findByUser_UserIdAndAssetId(userId, assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Tài sản đầu tư không tồn tại"));

        if (req.name() != null && !req.name().isBlank()) a.setName(req.name().trim());
        if (req.assetType() != null) a.setAssetType(req.assetType());
        if (req.quantity() != null) a.setQuantity(req.quantity());
        if (req.unit() != null) a.setUnit(req.unit().trim());
        if (req.costBasis() != null) a.setCostBasis(req.costBasis());
        if (req.currentValue() != null) a.setCurrentValue(req.currentValue());
        if (req.annualInterestRate() != null) a.setAnnualInterestRate(req.annualInterestRate());
        if (req.startDate() != null) a.setStartDate(req.startDate());
        if (req.maturityDate() != null) a.setMaturityDate(req.maturityDate());
        if (req.note() != null) a.setNote(req.note().trim());

        return toResponse(assetRepo.save(a));
    }

    @Transactional
    public void delete(Long userId, Long assetId) {
        InvestmentAsset a = assetRepo.findByUser_UserIdAndAssetId(userId, assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Tài sản đầu tư không tồn tại"));
        assetRepo.delete(a);
    }

    private InvestmentResponse toResponse(InvestmentAsset a) {
        BigDecimal pnl = a.getCurrentValue().subtract(a.getCostBasis());
        double pnlPct = a.getCostBasis().compareTo(BigDecimal.ZERO) > 0
                ? pnl.multiply(BigDecimal.valueOf(100))
                        .divide(a.getCostBasis(), 2, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;

        BigDecimal projectedMaturity = null;
        if (a.getAssetType() == AssetType.TERM_DEPOSIT
                && a.getAnnualInterestRate() != null
                && a.getAnnualInterestRate().compareTo(BigDecimal.ZERO) > 0
                && a.getStartDate() != null
                && a.getMaturityDate() != null
                && a.getMaturityDate().isAfter(a.getStartDate())) {
            long days = ChronoUnit.DAYS.between(a.getStartDate(), a.getMaturityDate());
            double years = days / 365.0;
            double r = a.getAnnualInterestRate().doubleValue() / 100.0;
            // Compound interest (monthly compounding)
            double futureVal = a.getCostBasis().doubleValue() * Math.pow(1 + r / 12.0, 12.0 * years);
            projectedMaturity = BigDecimal.valueOf(futureVal).setScale(0, RoundingMode.HALF_UP);
        }

        return new InvestmentResponse(
                a.getAssetId(),
                a.getName(),
                a.getAssetType(),
                a.getQuantity(),
                a.getUnit(),
                a.getCostBasis(),
                a.getCurrentValue(),
                pnl,
                pnlPct,
                a.getAnnualInterestRate(),
                a.getStartDate(),
                a.getMaturityDate(),
                projectedMaturity,
                a.getNote(),
                a.getUpdatedAt()
        );
    }
}
