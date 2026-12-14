package com.est.grademanagement.service;

import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.enums.GradeStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class GradeCalculationService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal FOUR = new BigDecimal("4");
    private static final BigDecimal TEN = new BigDecimal("10");
    private static final BigDecimal TWENTY = new BigDecimal("20");

    /**
     * NF_normal = (CC × coef_cc) + (TP × coef_tp) + (EF × coef_ef)
     * If no TP, weight is split: coef_cc + coef_ef must sum to 1.0
     */
    public BigDecimal calculateNFNormal(BigDecimal cc, BigDecimal tp, BigDecimal ef, Module module) {
        BigDecimal result = ZERO;

        if (cc != null) {
            result = result.add(cc.multiply(module.getCoefCc()));
        }
        if (tp != null && Boolean.TRUE.equals(module.getHasTp())) {
            result = result.add(tp.multiply(module.getCoefTp()));
        }
        if (ef != null) {
            result = result.add(ef.multiply(module.getCoefEf()));
        }

        return result.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * NF_final = min(10, max(NF_normal, NF_rattrapage))
     * The retake grade is the EF_rattrapage score only.
     */
    public BigDecimal calculateNFFinal(BigDecimal nfNormal, BigDecimal retakeGrade) {
        if (retakeGrade == null) {
            return nfNormal;
        }
        BigDecimal best = nfNormal.max(retakeGrade);
        return TEN.min(best).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * NF_normal < 4 → FAILED (no retake allowed)
     * 4 ≤ NF_normal < 10 → RETAKE
     * NF_normal ≥ 10 → VALIDATED
     */
    public GradeStatus determineStatus(BigDecimal nfNormal) {
        if (nfNormal.compareTo(FOUR) < 0) {
            return GradeStatus.FAILED;
        } else if (nfNormal.compareTo(TEN) < 0) {
            return GradeStatus.RETAKE;
        } else {
            return GradeStatus.VALIDATED;
        }
    }

    public boolean isRetakePending(Grade grade) {
        return grade.getStatus() == GradeStatus.RETAKE
                && !Boolean.TRUE.equals(grade.getIsRetakeDone())
                && grade.getNfNormal() != null
                && determineStatus(grade.getNfNormal()) == GradeStatus.RETAKE;
    }

    /**
     * Recalculates NF after a claim correction modifies CC/TP/EF.
     * Updates nfNormal, status, and nfFinal accordingly.
     */
    public void recalculateAfterClaimCorrection(Grade grade) {
        BigDecimal newNfNormal = calculateNFNormal(
                grade.getCcGrade(), grade.getTpGrade(), grade.getEfGrade(), grade.getModule());
        grade.setNfNormal(newNfNormal);
        grade.setStatus(determineStatus(newNfNormal));

        BigDecimal newNfFinal = Boolean.TRUE.equals(grade.getIsRetakeDone())
                ? calculateNFFinal(newNfNormal, grade.getRetakeGrade())
                : newNfNormal;
        grade.setNfFinal(newNfFinal);
    }

    public void validateGradeRange(BigDecimal grade, String fieldName) {
        if (grade != null && (grade.compareTo(ZERO) < 0 || grade.compareTo(TWENTY) > 0)) {
            throw new com.est.grademanagement.exception.BusinessException(
                    fieldName + " must be between 0 and 20, got: " + grade);
        }
    }
}
