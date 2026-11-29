package com.mentorx.api;

import com.mentorx.api.feature.wallet.entity.WalletTransaction;
import com.mentorx.api.feature.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class WalletBalanceDetailTest {

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Test
    public void printTxns() {
        System.out.println("============================================");
        java.util.UUID jobId = java.util.UUID.fromString("bdd7c6d7-1fc0-41f7-af08-cfe33308f111");
        List<WalletTransaction> txns = walletTransactionRepository.findByReferenceId(jobId);
        for (WalletTransaction wt : txns) {
            System.out.println(String.format("ID: %s, Wallet: %s, Type: %s, RefType: %s, Dir: %s, Amount: %s", 
                wt.getId(), wt.getWallet().getAccountType(), wt.getTxnType(), wt.getReferenceType(), wt.getDirection(), wt.getAmountMxc()));
        }
        System.out.println("============================================");
    }
}
