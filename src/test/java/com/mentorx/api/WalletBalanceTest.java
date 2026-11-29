package com.mentorx.api;

import com.mentorx.api.feature.wallet.entity.WalletTransaction;
import com.mentorx.api.feature.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class WalletBalanceTest {

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Test
    public void checkBalance() {
        System.out.println("============================================");
        List<WalletTransaction> txns = walletTransactionRepository.findAll();
        for (WalletTransaction wt : txns) {
            if ("JOB_RESERVE".equals(wt.getReferenceType())) {
                System.out.println("Found JOB_RESERVE with jobId: " + wt.getReferenceId());
                java.math.BigDecimal balance = walletTransactionRepository.getJobHoldBalance(wt.getReferenceId());
                System.out.println("Calculated getJobHoldBalance: " + balance);
                break;
            }
        }
        System.out.println("============================================");
    }
}
