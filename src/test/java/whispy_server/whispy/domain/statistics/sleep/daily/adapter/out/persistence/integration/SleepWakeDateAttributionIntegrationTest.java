package whispy_server.whispy.domain.statistics.sleep.daily.adapter.out.persistence.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import whispy_server.whispy.domain.sleepsession.adapter.out.entity.SleepSessionJpaEntity;
import whispy_server.whispy.domain.sleepsession.adapter.out.persistence.SleepSessionPersistenceAdapter;
import whispy_server.whispy.domain.sleepsession.adapter.out.persistence.repository.SleepSessionRepository;
import whispy_server.whispy.domain.sleepsession.model.SleepSession;
import whispy_server.whispy.domain.statistics.activity.adapter.out.persistence.WeeklySessionCheckPersistenceAdapter;
import whispy_server.whispy.domain.statistics.sleep.comparison.adapter.out.persistence.SleepComparisonPersistenceAdapter;
import whispy_server.whispy.domain.statistics.sleep.daily.adapter.out.dto.DailySleepAggregationDto;
import whispy_server.whispy.domain.statistics.sleep.daily.adapter.out.dto.MonthlySleepAggregationDto;
import whispy_server.whispy.domain.statistics.sleep.daily.adapter.out.persistence.SleepDailyPersistenceAdapter;
import whispy_server.whispy.domain.statistics.sleep.summary.adapter.out.dto.SleepAggregationDto;
import whispy_server.whispy.domain.statistics.sleep.summary.adapter.out.dto.SleepDetailedAggregationDto;
import whispy_server.whispy.domain.statistics.sleep.summary.adapter.out.persistence.SleepSummaryPersistenceAdapter;
import whispy_server.whispy.global.support.IntegrationTestSupport;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

/**
 * 자정을 넘긴 수면 세션을 기상일 기준으로 귀속하는 실제 QueryDSL 계약을 검증합니다.
 */
@DisplayName("수면 통계 기상일 귀속 통합 테스트")
class SleepWakeDateAttributionIntegrationTest extends IntegrationTestSupport {

    private static final long TEST_USER_ID = 9_101L;

    @Autowired
    private SleepDailyPersistenceAdapter sleepDailyPersistenceAdapter;

    @Autowired
    private SleepSummaryPersistenceAdapter sleepSummaryPersistenceAdapter;

    @Autowired
    private SleepComparisonPersistenceAdapter sleepComparisonPersistenceAdapter;

    @Autowired
    private SleepSessionPersistenceAdapter sleepSessionPersistenceAdapter;

    @Autowired
    private SleepSessionRepository sleepSessionRepository;

    @Autowired
    private WeeklySessionCheckPersistenceAdapter weeklySessionCheckPersistenceAdapter;

    /**
     * 전날 시작해 다음 날 끝난 수면의 전체 시간을 종료일 통계에만 포함하는지 검증합니다.
     */
    @Test
    @DisplayName("자정을 넘긴 수면은 기상일에만 전체 시간으로 집계한다")
    void whenSleepCrossesMidnight_thenAllStatisticsUseWakeDate() {
        // given
        LocalDateTime startedAt = LocalDateTime.of(2026, 6, 30, 23, 0);
        LocalDateTime endedAt = LocalDateTime.of(2026, 7, 1, 7, 0);
        saveSleepSession(startedAt, endedAt);

        LocalDateTime juneStart = LocalDate.of(2026, 6, 30).atStartOfDay();
        LocalDateTime juneEnd = LocalDate.of(2026, 6, 30).atTime(23, 59, 59);
        LocalDateTime julyStart = LocalDate.of(2026, 7, 1).atStartOfDay();
        LocalDateTime julyEnd = LocalDate.of(2026, 7, 1).atTime(23, 59, 59);

        // when
        List<DailySleepAggregationDto> daily = sleepDailyPersistenceAdapter.aggregateDailyMinutes(
                TEST_USER_ID,
                juneStart,
                julyEnd
        );
        List<MonthlySleepAggregationDto> monthly =
                sleepDailyPersistenceAdapter.aggregateMonthlyMinutes(TEST_USER_ID, 2026);
        SleepAggregationDto juneSummary =
                sleepSummaryPersistenceAdapter.aggregateByPeriod(TEST_USER_ID, juneStart, juneEnd);
        SleepAggregationDto julySummary =
                sleepSummaryPersistenceAdapter.aggregateByPeriod(TEST_USER_ID, julyStart, julyEnd);
        SleepDetailedAggregationDto julyDetails =
                sleepSummaryPersistenceAdapter.aggregateDetailedStatistics(TEST_USER_ID, julyStart, julyEnd);

        // then
        assertThat(daily)
                .extracting(DailySleepAggregationDto::date, DailySleepAggregationDto::totalMinutes)
                .containsExactly(tuple(LocalDate.of(2026, 7, 1), 480));
        assertThat(monthly)
                .extracting(MonthlySleepAggregationDto::month, MonthlySleepAggregationDto::totalMinutes)
                .containsExactly(tuple(7, 480));
        assertThat(sleepDailyPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, juneStart, juneEnd)).isEmpty();
        assertThat(sleepDailyPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, julyStart, julyEnd)).hasSize(1);
        assertThat(sleepSummaryPersistenceAdapter.sumMinutesByDate(TEST_USER_ID, LocalDate.of(2026, 6, 30)))
                .isZero();
        assertThat(sleepSummaryPersistenceAdapter.sumMinutesByDate(TEST_USER_ID, LocalDate.of(2026, 7, 1)))
                .isEqualTo(480);
        assertThat(juneSummary.totalCount()).isZero();
        assertThat(juneSummary.totalMinutes()).isZero();
        assertThat(julySummary.totalCount()).isEqualTo(1);
        assertThat(julySummary.totalMinutes()).isEqualTo(480);
        assertThat(julyDetails.totalCount()).isEqualTo(1);
        assertThat(julyDetails.totalMinutes()).isEqualTo(480);
        assertThat(sleepSummaryPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, juneStart, juneEnd)).isEmpty();
        assertThat(sleepSummaryPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, julyStart, julyEnd)).hasSize(1);
        assertThat(sleepComparisonPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, juneStart, juneEnd)).isEmpty();
        assertThat(sleepComparisonPersistenceAdapter.findByUserIdAndPeriod(TEST_USER_ID, julyStart, julyEnd)).hasSize(1);
        assertThat(weeklySessionCheckPersistenceAdapter.findSessionDatesInPeriod(TEST_USER_ID, juneStart, julyEnd))
                .containsExactly(LocalDate.of(2026, 7, 1));
        assertThat(weeklySessionCheckPersistenceAdapter.findSessionMinutesInPeriod(TEST_USER_ID, juneStart, julyEnd))
                .containsExactlyEntriesOf(java.util.Map.of(LocalDate.of(2026, 7, 1), 480));
    }

    /**
     * 수면 기록 페이지가 시작 시각이 아니라 종료 시각의 역순으로 정렬되는지 검증합니다.
     */
    @Test
    @DisplayName("수면 기록 목록은 기상 시각의 역순으로 정렬한다")
    void whenSessionsOverlap_thenHistoryOrdersByWakeTimeDescending() {
        // given
        SleepSessionJpaEntity laterWakeSession = saveSleepSession(
                LocalDateTime.of(2026, 7, 1, 20, 0),
                LocalDateTime.of(2026, 7, 2, 10, 0)
        );
        SleepSessionJpaEntity earlierWakeSession = saveSleepSession(
                LocalDateTime.of(2026, 7, 1, 23, 0),
                LocalDateTime.of(2026, 7, 2, 1, 0)
        );

        // when
        List<SleepSession> sessions = sleepSessionPersistenceAdapter
                .findByUserId(TEST_USER_ID, PageRequest.of(0, 20))
                .getContent();

        // then
        assertThat(sessions)
                .extracting(SleepSession::id)
                .containsExactly(laterWakeSession.getId(), earlierWakeSession.getId());
    }

    /**
     * 테스트용 수면 세션을 저장하고 즉시 flush합니다.
     *
     * @param startedAt 수면 시작 시각
     * @param endedAt 수면 종료 시각
     * @return 저장된 JPA entity
     */
    private SleepSessionJpaEntity saveSleepSession(LocalDateTime startedAt, LocalDateTime endedAt) {
        return sleepSessionRepository.saveAndFlush(SleepSessionJpaEntity.builder()
                .userId(TEST_USER_ID)
                .startedAt(startedAt)
                .endedAt(endedAt)
                .durationSeconds((int) java.time.Duration.between(startedAt, endedAt).toSeconds())
                .build());
    }
}
