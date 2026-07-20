package whispy_server.whispy.domain.sleepsession.adapter.out.persistence.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import whispy_server.whispy.domain.sleepsession.adapter.out.mapper.SleepSessionMapper;
import whispy_server.whispy.domain.sleepsession.adapter.out.persistence.SleepSessionPersistenceAdapter;
import whispy_server.whispy.domain.sleepsession.adapter.out.persistence.repository.SleepSessionRepository;
import whispy_server.whispy.domain.sleepsession.model.SleepSession;
import whispy_server.whispy.global.support.IntegrationTestSupport;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 수면 기록의 종료 시각 정렬 계약을 검증합니다.
 */
@DisplayName("수면 기록 종료 시각 정렬 통합 테스트")
class SleepSessionWakeTimeOrderIntegrationTest extends IntegrationTestSupport {

    private static final long TEST_USER_ID = 9_101L;

    @Autowired
    private SleepSessionPersistenceAdapter sleepSessionPersistenceAdapter;

    @Autowired
    private SleepSessionRepository sleepSessionRepository;

    @Autowired
    private SleepSessionMapper sleepSessionMapper;

    /**
     * 수면 기록 페이지가 시작 시각이 아니라 종료 시각의 역순으로 정렬되는지 검증합니다.
     */
    @Test
    @DisplayName("수면 기록 목록은 기상 시각의 역순으로 정렬한다")
    void whenSessionsOverlap_thenHistoryOrdersByWakeTimeDescending() {
        // given
        LocalDateTime laterWakeTime = LocalDateTime.of(2026, 7, 2, 10, 0);
        LocalDateTime earlierWakeTime = LocalDateTime.of(2026, 7, 2, 1, 0);
        saveSleepSession(LocalDateTime.of(2026, 7, 1, 20, 0), laterWakeTime);
        saveSleepSession(LocalDateTime.of(2026, 7, 1, 23, 0), earlierWakeTime);

        // when
        List<SleepSession> sessions = sleepSessionPersistenceAdapter
                .findByUserId(TEST_USER_ID, PageRequest.of(0, 20))
                .getContent();

        // then
        assertThat(sessions)
                .extracting(SleepSession::endedAt)
                .containsExactly(laterWakeTime, earlierWakeTime);
    }

    /**
     * 테스트용 수면 세션을 저장하고 즉시 flush합니다.
     *
     * @param startedAt 수면 시작 시각
     * @param endedAt 수면 종료 시각
     */
    private void saveSleepSession(LocalDateTime startedAt, LocalDateTime endedAt) {
        SleepSession sleepSession = new SleepSession(
                null,
                TEST_USER_ID,
                startedAt,
                endedAt,
                (int) java.time.Duration.between(startedAt, endedAt).toSeconds(),
                LocalDateTime.now()
        );
        sleepSessionRepository.saveAndFlush(sleepSessionMapper.toEntity(sleepSession));
    }
}
