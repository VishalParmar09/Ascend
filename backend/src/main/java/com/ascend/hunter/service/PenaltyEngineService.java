package com.ascend.hunter.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ascend.hunter.entity.Hunter;
import com.ascend.hunter.entity.Quest;
import com.ascend.hunter.repository.HunterRepository;
import com.ascend.hunter.repository.QuestRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PenaltyEngineService {
    private final HunterRepository hunterRepository;
    private final QuestRepository questRepository;

    /**
     * Automated System Midnight Sweep (00:00:00 daily).
     * Evaluates hunters who missed the previous calendar day and enforces streak decay + Penalty Quests.
     */
    @Scheduled(cron="0 0 0 * * *")
    public void runMidnightPenaltySweep() {
        LocalDate today = LocalDate.now();
        log.info("[SYSTEM CRON] Initiating Midnight Penalty & Streak Decay Sweep for {}", today);
        int penalized = processMidnightPenalties(today);
        log.info("[SYSTEM CRON] Midnight sweep complete. Hunters penalized: {}", penalized);
    }

    @Transactional
    public int processMidnightPenalties(LocalDate executionDate) {
        LocalDate yesterday = executionDate.minusDays(1);
        List<Hunter> lapsedHunters = hunterRepository.findHuntersWithExpiredStreak(yesterday);

        int penalizedCount = 0;

        for (Hunter hunter : lapsedHunters) {
            int previousStreak = hunter.getStreak();
            hunter.setStreak(0);
            hunter.setInPenaltyZone(true);
            hunter.setPenaltyCount(hunter.getPenaltyCount() + 1);
            hunterRepository.save(hunter);

            // Idempotency guard: only issue one PENALTY quest per hunter per date
            boolean penaltyQuestAlreadyIssued = questRepository
                    .findByHunterIdAndQuestDateAndCategory(hunter.getId(), executionDate, "PENALTY")
                    .isPresent();

            if (!penaltyQuestAlreadyIssued) {
                Quest penaltyQuest = Quest.builder()
                        .title("PENALTY QUEST: Survive the Red Zone (4km Run / 100 Burpees)")
                        .category("PENALTY")
                        .xpReward(150)
                        .statTarget("VIT")
                        .completed(false)
                        .questDate(executionDate)
                        .hunter(hunter)
                        .build();
                questRepository.save(penaltyQuest);
            }

            penalizedCount++;
            log.warn("[PENALTY ZONE] Hunter '{}' missed yesterday ({}). Streak decayed {} -> 0. Penalty #{} issued.",
                    hunter.getUsername(), yesterday, previousStreak, hunter.getPenaltyCount());
        }

        return penalizedCount;
    }
}
