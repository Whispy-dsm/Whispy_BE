package whispy_server.whispy.domain.statistics.focus.daily.adapter.out.persistence.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import whispy_server.whispy.domain.focussession.adapter.out.entity.FocusSessionJpaEntity;
import whispy_server.whispy.domain.focussession.adapter.out.persistence.repository.FocusSessionRepository;
import whispy_server.whispy.domain.focussession.model.types.FocusTag;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.DailyFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.DailyTagFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.MonthlyFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.MonthlyTagFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.persistence.FocusDailyPersistenceAdapter;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.TagMinutesDto;
import whispy_server.whispy.global.support.IntegrationTestSupport;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 집중 상세 통계 영속성 어댑터의 실제 QueryDSL 집계 정책을 검증하는 통합 테스트.
 *
 * H2 테스트 DB에 초 단위 잔여 시간이 있는 집중 세션을 저장해 집계 쿼리의 실제 결과를 확인합니다.
 */
@DisplayName("FocusDailyPersistenceAdapter 통합 테스트")
class FocusDailyPersistenceAdapterIntegrationTest extends IntegrationTestSupport {

    private static final long TEST_USER_ID = 9_001L;
    private static final int TEST_YEAR = 2026;
    private static final int TEST_MONTH = 7;

    @Autowired
    private FocusDailyPersistenceAdapter focusDailyPersistenceAdapter;

    @Autowired
    private FocusSessionRepository focusSessionRepository;

    @Test
    @DisplayName("연간 월별 집중 시간은 일별 버킷 분 합계와 같은 정책을 사용한다")
    void whenYearlyMonthlyAggregationHasRemainingSeconds_thenMatchesDailyBucketMinutes() {
        // given
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 2, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 3, 9, 0), 180, FocusTag.READ);

        // when
        int monthlyDailyMinutes = focusDailyPersistenceAdapter.aggregateDailyMinutes(
                        TEST_USER_ID,
                        LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 0, 0),
                        LocalDateTime.of(TEST_YEAR, TEST_MONTH, 31, 23, 59, 59)
                ).stream()
                .mapToInt(DailyFocusAggregationDto::totalMinutes)
                .sum();
        int yearlyJulyMinutes = focusDailyPersistenceAdapter.aggregateMonthlyMinutes(TEST_USER_ID, TEST_YEAR)
                .stream()
                .filter(dto -> dto.month() == TEST_MONTH)
                .mapToInt(MonthlyFocusAggregationDto::totalMinutes)
                .sum();

        // then
        assertThat(monthlyDailyMinutes).isEqualTo(13);
        assertThat(yearlyJulyMinutes).isEqualTo(monthlyDailyMinutes);
    }

    @Test
    @DisplayName("연간 월별 태그 집계는 일별 태그 버킷 분 합계와 같은 정책을 사용한다")
    void whenYearlyTagAggregationHasRemainingSeconds_thenMatchesDailyTagBucketMinutes() {
        // given
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 2, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 3, 9, 0), 180, FocusTag.READ);

        // when
        Map<FocusTag, Integer> monthlyDailyTagMinutes = sumDailyTagMinutes(focusDailyPersistenceAdapter.aggregateDailyByTag(
                TEST_USER_ID,
                LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 0, 0),
                LocalDateTime.of(TEST_YEAR, TEST_MONTH, 31, 23, 59, 59)
        ));
        Map<FocusTag, Integer> yearlyJulyTagMinutes = sumMonthlyTagMinutes(
                focusDailyPersistenceAdapter.aggregateMonthlyByTag(TEST_USER_ID, TEST_YEAR),
                TEST_MONTH
        );
        Map<FocusTag, Integer> genericTagMinutes = sumTagMinutes(focusDailyPersistenceAdapter.aggregateByTag(
                TEST_USER_ID,
                LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 0, 0),
                LocalDateTime.of(TEST_YEAR, TEST_MONTH, 31, 23, 59, 59)
        ));

        // then
        assertThat(monthlyDailyTagMinutes)
                .containsEntry(FocusTag.STUDY, 10)
                .containsEntry(FocusTag.READ, 3);
        assertThat(yearlyJulyTagMinutes)
                .containsEntry(FocusTag.STUDY, 10)
                .containsEntry(FocusTag.READ, 3);
        assertThat(genericTagMinutes)
                .containsEntry(FocusTag.STUDY, 10)
                .containsEntry(FocusTag.READ, 3);
    }

    /**
     * 초 단위 잔여 시간을 포함할 수 있는 테스트 집중 세션을 저장합니다.
     */
    private void saveFocusSession(LocalDateTime startedAt, int durationSeconds, FocusTag tag) {
        focusSessionRepository.saveAndFlush(FocusSessionJpaEntity.builder()
                .userId(TEST_USER_ID)
                .startedAt(startedAt)
                .endedAt(startedAt.plusSeconds(durationSeconds))
                .durationSeconds(durationSeconds)
                .tag(tag)
                .build());
    }

    /**
     * 일별 태그 집계 결과를 월 조회 화면의 태그 카드 합산 방식으로 변환합니다.
     */
    private Map<FocusTag, Integer> sumDailyTagMinutes(List<DailyTagFocusAggregationDto> aggregations) {
        Map<FocusTag, Integer> result = new EnumMap<>(FocusTag.class);
        aggregations.forEach(dto -> result.merge(dto.tag(), dto.minutes(), Integer::sum));
        return result;
    }

    /**
     * 연간 월별 태그 집계에서 특정 월의 태그 분만 추출합니다.
     */
    private Map<FocusTag, Integer> sumMonthlyTagMinutes(List<MonthlyTagFocusAggregationDto> aggregations, int month) {
        Map<FocusTag, Integer> result = new EnumMap<>(FocusTag.class);
        aggregations.stream()
                .filter(dto -> dto.month() == month)
                .forEach(dto -> result.merge(dto.tag(), dto.minutes(), Integer::sum));
        return result;
    }

    /**
     * 일반 태그 집계 결과를 태그별 분 합계로 변환합니다.
     *
     * @param aggregations 태그별 집중 분 집계 결과
     * @return 태그별 집중 분 합계
     */
    private Map<FocusTag, Integer> sumTagMinutes(List<TagMinutesDto> aggregations) {
        Map<FocusTag, Integer> result = new EnumMap<>(FocusTag.class);
        aggregations.forEach(dto -> result.merge(dto.tag(), dto.minutes(), Integer::sum));
        return result;
    }
}
