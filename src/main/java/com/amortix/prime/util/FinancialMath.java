package com.amortix.prime.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * High-Precision Financial Math Engine for Cooperative Banking.
 * Faithfully mirrors legacy stored procedure amortix.SP_Calculations with exact BigDecimal precision.
 */
public final class FinancialMath {

    private FinancialMath() {}

    /**
     * Calculates Equated Monthly Installment (EMI) on Reducing Balance.
     * Formula: E = [P * r * (1 + r)^n] / [(1 + r)^n - 1]
     */
    public static BigDecimal calculateReducingBalanceEmi(BigDecimal principal, double annualRate, int tenureMonths) {
        if (principal == null || principal.compareTo(BigDecimal.ZERO) <= 0 || tenureMonths <= 0) {
            return BigDecimal.ZERO;
        }
        if (annualRate <= 0.0) {
            return principal.divide(BigDecimal.valueOf(tenureMonths), 2, RoundingMode.HALF_UP);
        }

        BigDecimal monthlyRate = BigDecimal.valueOf(annualRate)
                .divide(BigDecimal.valueOf(1200), MathContext.DECIMAL128);
        BigDecimal factor = BigDecimal.ONE.add(monthlyRate).pow(tenureMonths, MathContext.DECIMAL128);
        BigDecimal numerator = principal.multiply(monthlyRate, MathContext.DECIMAL128)
                .multiply(factor, MathContext.DECIMAL128);
        BigDecimal denominator = factor.subtract(BigDecimal.ONE, MathContext.DECIMAL128);

        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates Fixed Deposit (FXD) Maturity Amount.
     * Supports Quarterly compounding (Standard Indian Cooperative Banking & legacy SP_Calculations).
     * Formula: A = P * (1 + r / (4 * 100)) ^ (4 * (tenureMonths / 12))
     */
    public static BigDecimal calculateFixedDepositMaturity(BigDecimal principal, double annualRate, int tenureMonths, String compounding) {
        if (principal == null || principal.compareTo(BigDecimal.ZERO) <= 0 || tenureMonths <= 0) {
            return BigDecimal.ZERO;
        }
        if (annualRate <= 0.0) {
            return principal;
        }

        if ("SIMPLE".equalsIgnoreCase(compounding)) {
            // A = P + (P * r * (months/12)) / 100
            BigDecimal interest = principal.multiply(BigDecimal.valueOf(annualRate))
                    .multiply(BigDecimal.valueOf(tenureMonths))
                    .divide(BigDecimal.valueOf(1200), 2, RoundingMode.HALF_UP);
            return principal.add(interest);
        }

        // Standard Quarterly Compounding
        int frequency = "MONTHLY".equalsIgnoreCase(compounding) ? 12 :
                       "HALF_YEARLY".equalsIgnoreCase(compounding) ? 2 :
                       "YEARLY".equalsIgnoreCase(compounding) ? 1 : 4; // default Quarterly

        BigDecimal ratePerPeriod = BigDecimal.valueOf(annualRate)
                .divide(BigDecimal.valueOf(frequency * 100L), MathContext.DECIMAL128);

        BigDecimal growthFactor;
        long totalMonthsPeriods = (long) frequency * tenureMonths;
        if (totalMonthsPeriods % 12L == 0L) {
            int exactPeriods = (int) (totalMonthsPeriods / 12L);
            growthFactor = BigDecimal.ONE.add(ratePerPeriod).pow(exactPeriods, MathContext.DECIMAL128);
        } else {
            double totalPeriods = (double) frequency * ((double) tenureMonths / 12.0);
            growthFactor = BigDecimal.valueOf(Math.pow(1.0 + ratePerPeriod.doubleValue(), totalPeriods));
        }

        return principal.multiply(growthFactor, MathContext.DECIMAL128).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates Recurring Cumulative Deposit (RCD) Maturity Amount.
     * Monthly deposits compounded quarterly.
     */
    public static BigDecimal calculateRcdMaturity(BigDecimal monthlyInstallment, double annualRate, int tenureMonths) {
        if (monthlyInstallment == null || monthlyInstallment.compareTo(BigDecimal.ZERO) <= 0 || tenureMonths <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal ratePerQuarter = BigDecimal.valueOf(annualRate)
                .divide(BigDecimal.valueOf(400), MathContext.DECIMAL128);
        BigDecimal maturity = BigDecimal.ZERO;

        for (int m = 1; m <= tenureMonths; m++) {
            int monthsRemaining = tenureMonths - m + 1;
            BigDecimal growthFactor;
            if (monthsRemaining % 3 == 0) {
                growthFactor = BigDecimal.ONE.add(ratePerQuarter).pow(monthsRemaining / 3, MathContext.DECIMAL128);
            } else {
                growthFactor = BigDecimal.valueOf(Math.pow(1.0 + ratePerQuarter.doubleValue(), monthsRemaining / 3.0));
            }
            maturity = maturity.add(monthlyInstallment.multiply(growthFactor, MathContext.DECIMAL128));
        }

        return maturity.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates Maturity Date adhering to Legacy Society cutoff rule:
     * Legacy rule from SP_Calculations:
     * If deposit day <= 3: maturity is on the same day in month + Duration.
     * If deposit day > 3: maturity day becomes 1st of month + Duration + 1.
     */
    public static LocalDate calculateDepositMaturityDate(LocalDate depositDate, int tenureMonths) {
        if (depositDate == null || tenureMonths <= 0) {
            return LocalDate.now().plusMonths(12);
        }

        int day = depositDate.getDayOfMonth();
        if (day <= 3) {
            return depositDate.plusMonths(tenureMonths);
        } else {
            return depositDate.plusMonths(tenureMonths + 1).withDayOfMonth(1);
        }
    }
}
