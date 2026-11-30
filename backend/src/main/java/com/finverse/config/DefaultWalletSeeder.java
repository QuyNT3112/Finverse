package com.finverse.config;

import com.finverse.entity.User;
import com.finverse.entity.Wallet;
import com.finverse.entity.Wallet.WalletType;
import com.finverse.repository.WalletRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Seeds default wallets for newly registered or existing users without wallets.
 */
@Component
public class DefaultWalletSeeder {

    private final WalletRepository walletRepo;

    public DefaultWalletSeeder(WalletRepository walletRepo) {
        this.walletRepo = walletRepo;
    }

    @Transactional
    public void seedDefaultWallets(User user) {
        if (walletRepo.existsByUser_UserId(user.getUserId())) {
            return;
        }
        walletRepo.saveAll(List.of(
                new Wallet(user, "Tiền mặt", WalletType.CASH, BigDecimal.ZERO, "💵", true),
                new Wallet(user, "Tài khoản ngân hàng", WalletType.BANK, BigDecimal.ZERO, "🏦", false),
                new Wallet(user, "Ví điện tử (MoMo/ZaloPay)", WalletType.EWALLET, BigDecimal.ZERO, "📱", false)
        ));
    }
}
