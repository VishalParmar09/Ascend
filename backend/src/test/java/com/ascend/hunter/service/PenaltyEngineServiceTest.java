package com.ascend.hunter.service;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ascend.hunter.entity.Hunter;
import com.ascend.hunter.entity.HunterRank;
import com.ascend.hunter.entity.Quest;
import com.ascend.hunter.repository.HunterRepository;
import com.ascend.hunter.repository.QuestRepository;

@ExtendWith(MockitoExtension.class)
class PenaltyEngineServiceTest {

    @Mock
    private HunterRepository hunterRepository;

    @Mock
    private QuestRepository questRepository;

    @InjectMocks
    private PenaltyEngineService penaltyEngineService;

    private Hunter lapsedHunter;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        today = LocalDate.of(2026, 12, 6);
        lapsedHunter = Hunter.builder()
                .id(1L)
                .username("ShadowMonarch")
                .rank(HunterRank.D)
                .level(12)
                .streak(7)
                .lastActiveDate(today.minusDays(2)) // Missed yesterday (Dec 5)!
                .inPenaltyZone(false)
                .penaltyCount(0)
                .build();
    }

    @Test
    @DisplayName("Midnight Cron: Decay streak to 0, activate Penalty Zone, and issue Penalty Quest")
    void shouldDecayStreakAndIssuePenaltyQuestForLapsedHunter() {
        LocalDate yesterday = today.minusDays(1);
        when(hunterRepository.findHuntersWithExpiredStreak(yesterday)).thenReturn(List.of(lapsedHunter));
        when(questRepository.findByHunterIdAndQuestDateAndCategory(1L, today, "PENALTY"))
                .thenReturn(Optional.empty());

        int count = penaltyEngineService.processMidnightPenalties(today);

        assertEquals(1, count);
        assertEquals(0, lapsedHunter.getStreak());
        assertTrue(lapsedHunter.isInPenaltyZone());
        assertEquals(1, lapsedHunter.getPenaltyCount());

        verify(hunterRepository, times(1)).save(lapsedHunter);

        ArgumentCaptor<Quest> questCaptor = ArgumentCaptor.forClass(Quest.class);
        verify(questRepository, times(1)).save(questCaptor.capture());

        Quest issued = questCaptor.getValue();
        assertEquals("PENALTY", issued.getCategory());
        assertEquals(150, issued.getXpReward());
        assertEquals(today, issued.getQuestDate());
        assertFalse(issued.isCompleted());
    }

    @Test
    @DisplayName("Midnight Cron: Do nothing when all hunters were active yesterday")
    void shouldNotPenalizeActiveHunters() {
        LocalDate yesterday = today.minusDays(1);
        when(hunterRepository.findHuntersWithExpiredStreak(yesterday)).thenReturn(Collections.emptyList());

        int count = penaltyEngineService.processMidnightPenalties(today);

        assertEquals(0, count);
        verify(hunterRepository, never()).save(any());
        verify(questRepository, never()).save(any());
    }

    @Test
    @DisplayName("Midnight Cron: Respect idempotency if Penalty Quest already exists for today")
    void shouldNotDuplicatePenaltyQuestIfAlreadyIssuedToday() {
        LocalDate yesterday = today.minusDays(1);
        Quest existingPenalty = Quest.builder().id(99L).category("PENALTY").questDate(today).build();

        when(hunterRepository.findHuntersWithExpiredStreak(yesterday)).thenReturn(List.of(lapsedHunter));
        when(questRepository.findByHunterIdAndQuestDateAndCategory(1L, today, "PENALTY"))
                .thenReturn(Optional.of(existingPenalty));

        penaltyEngineService.processMidnightPenalties(today);

        assertEquals(0, lapsedHunter.getStreak());
        assertTrue(lapsedHunter.isInPenaltyZone());
        verify(questRepository, never()).save(any(Quest.class));
    }
}