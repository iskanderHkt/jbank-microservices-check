package kg.ademity.transaction_service.fraud.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Configuration properties for fraud detection system.
 * Loaded from application.yaml under "fraud" prefix.
 */
@Component
@ConfigurationProperties(prefix = "fraud")
public class FraudProperties {

    private Rules rules = new Rules();
    private Scoring scoring = new Scoring();

    public Rules getRules() {
        return rules;
    }

    public void setRules(Rules rules) {
        this.rules = rules;
    }

    public Scoring getScoring() {
        return scoring;
    }

    public void setScoring(Scoring scoring) {
        this.scoring = scoring;
    }

    public static class Rules {
        private BigDecimal criticalAmountThreshold = new BigDecimal("50000");
        private BigDecimal largeAmountThreshold = new BigDecimal("10000");
        private int nightStartHour = 2;
        private int nightEndHour = 5;
        private int highVelocityThreshold = 6;
        private int extremeVelocityThreshold = 11;
        private int velocityWindowMinutes = 60;
        private int unusualAmountMultiplier = 3;
        private int unusualAmountDays = 30;

        public BigDecimal getCriticalAmountThreshold() {
            return criticalAmountThreshold;
        }

        public void setCriticalAmountThreshold(BigDecimal criticalAmountThreshold) {
            this.criticalAmountThreshold = criticalAmountThreshold;
        }

        public BigDecimal getLargeAmountThreshold() {
            return largeAmountThreshold;
        }

        public void setLargeAmountThreshold(BigDecimal largeAmountThreshold) {
            this.largeAmountThreshold = largeAmountThreshold;
        }

        public int getNightStartHour() {
            return nightStartHour;
        }

        public void setNightStartHour(int nightStartHour) {
            this.nightStartHour = nightStartHour;
        }

        public int getNightEndHour() {
            return nightEndHour;
        }

        public void setNightEndHour(int nightEndHour) {
            this.nightEndHour = nightEndHour;
        }

        public int getHighVelocityThreshold() {
            return highVelocityThreshold;
        }

        public void setHighVelocityThreshold(int highVelocityThreshold) {
            this.highVelocityThreshold = highVelocityThreshold;
        }

        public int getExtremeVelocityThreshold() {
            return extremeVelocityThreshold;
        }

        public void setExtremeVelocityThreshold(int extremeVelocityThreshold) {
            this.extremeVelocityThreshold = extremeVelocityThreshold;
        }

        public int getVelocityWindowMinutes() {
            return velocityWindowMinutes;
        }

        public void setVelocityWindowMinutes(int velocityWindowMinutes) {
            this.velocityWindowMinutes = velocityWindowMinutes;
        }

        public int getUnusualAmountMultiplier() {
            return unusualAmountMultiplier;
        }

        public void setUnusualAmountMultiplier(int unusualAmountMultiplier) {
            this.unusualAmountMultiplier = unusualAmountMultiplier;
        }

        public int getUnusualAmountDays() {
            return unusualAmountDays;
        }

        public void setUnusualAmountDays(int unusualAmountDays) {
            this.unusualAmountDays = unusualAmountDays;
        }
    }

    public static class Scoring {
        private int blockThreshold = 10;
        private int reviewThreshold = 5;

        public int getBlockThreshold() {
            return blockThreshold;
        }

        public void setBlockThreshold(int blockThreshold) {
            this.blockThreshold = blockThreshold;
        }

        public int getReviewThreshold() {
            return reviewThreshold;
        }

        public void setReviewThreshold(int reviewThreshold) {
            this.reviewThreshold = reviewThreshold;
        }
    }
}
