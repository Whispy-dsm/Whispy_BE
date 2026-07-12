package whispy_server.whispy.domain.statistics.focus.summary.adapter.out.persistence.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import whispy_server.whispy.domain.focussession.adapter.out.entity.FocusSessionJpaEntity;
import whispy_server.whispy.domain.focussession.adapter.out.persistence.repository.FocusSessionRepository;
import whispy_server.whispy.domain.focussession.model.types.FocusTag;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.FocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.TagMinutesDto;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.persistence.FocusSummaryPersistenceAdapter;
import whispy_server.whispy.global.support.IntegrationTestSupport;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 집중 요약 통계 영속성 어댑터의 실제 QueryDSL 집계 정책을 검증하는 통합 테스트.
 *
 * 상세 통계와 같은 초 단위 잔여 시간 정책을 요약 총합과 태그 집계에도 적용하는지 확인합니다.
 */
@DisplayName("FocusSummaryPersistenceAdapter 통합 테스트")
class FocusSummaryPersistenceAdapterIntegrationTest extends IntegrationTestSupport {

    private static final long TEST_USER_ID = 9_002L;
    private static final int TEST_YEAR = 2026;
    private static final int TEST_MONTH = 7;

    @Autowired
    private FocusSummaryPersistenceAdapter focusSummaryPersistenceAdapter;

    @Autowired
    private FocusSessionRepository focusSessionRepository;

    @Test
    @DisplayName("요약 기간 총합은 일별 버킷 분 합계와 같은 정책을 사용한다")
    void whenSummaryAggregationHasRemainingSeconds_thenUsesDailyBucketMinutes() {
        // given
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 2, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 3, 9, 0), 180, FocusTag.READ);

        // when
        FocusAggregationDto aggregation = focusSummaryPersistenceAdapter.aggregateByPeriod(
                TEST_USER_ID,
                LocalDateTime.of(TEST_YEAR, 1, 1, 0, 0),
                LocalDateTime.of(TEST_YEAR, 12, 31, 23, 59, 59)
        );

        // then
        assertThat(aggregation.totalCount()).isEqualTo(3);
        assertThat(aggregation.totalMinutes()).isEqualTo(13);
    }

    @Test
    @DisplayName("요약 태그 집계는 일별 태그 버킷 분 합계와 같은 정책을 사용한다")
    void whenSummaryTagAggregationHasRemainingSeconds_thenUsesDailyTagBucketMinutes() {
        // given
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 1, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 2, 9, 0), 350, FocusTag.STUDY);
        saveFocusSession(LocalDateTime.of(TEST_YEAR, TEST_MONTH, 3, 9, 0), 180, FocusTag.READ);

        // when
        Map<FocusTag, Integer> tagMinutes = sumTagMinutes(focusSummaryPersistenceAdapter.aggregateByTag(
                TEST_USER_ID,
                LocalDateTime.of(TEST_YEAR, 1, 1, 0, 0),
                LocalDateTime.of(TEST_YEAR, 12, 31, 23, 59, 59)
        ));

        // then
        assertThat(tagMinutes)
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
     * 태그 집계 결과를 태그별 분 합계로 변환합니다.
     */
    private Map<FocusTag, Integer> sumTagMinutes(List<TagMinutesDto> aggregations) {
        Map<FocusTag, Integer> result = new EnumMap<>(FocusTag.class);
        aggregations.forEach(dto -> result.merge(dto.tag(), dto.minutes(), Integer::sum));
        return result;
    }
}
