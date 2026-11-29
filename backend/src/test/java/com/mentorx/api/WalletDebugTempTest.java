package com.mentorx.api;

import com.mentorx.api.feature.wallet.entity.WalletTransaction;
import com.mentorx.api.feature.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class WalletDebugTempTest {

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Test
    public void printRecentTransactions() {
        System.out.println("============================================");
        System.out.println("DEBUG RECENT WALLET TRANSACTIONS:");
        List<WalletTransaction> txns = walletTransactionRepository.findAll();
        txns.stream()
            .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
            .limit(10)
            .forEach(wt -> {
                System.out.println(String.format("ID: %s, Type: %s, Direction: %s, Amount: %s, Status: %s, Reference: %s, Date: %s",
                        wt.getId(), wt.getTxnType(), wt.getDirection(), wt.getAmountMxc(), wt.getTxnStatus(), wt.getReferenceType(), wt.getCreatedAt()));
            });
        System.out.println("============================================");
    }
}
