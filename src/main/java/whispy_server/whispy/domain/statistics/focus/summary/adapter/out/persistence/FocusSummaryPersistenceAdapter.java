package whispy_server.whispy.domain.statistics.focus.summary.adapter.out.persistence;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import whispy_server.whispy.domain.focussession.adapter.out.entity.QFocusSessionJpaEntity;
import whispy_server.whispy.domain.focussession.model.types.FocusTag;
import whispy_server.whispy.domain.statistics.common.constants.TimeConstants;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.FocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.summary.application.port.out.QueryFocusStatisticsPort;
import whispy_server.whispy.domain.statistics.shared.adapter.out.dto.focus.FocusSessionDto;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.TagMinutesDto;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 집중 요약 통계 영속성 어댑터.
 *
 * QueryDSL을 사용하여 집중 세션 데이터를 조회하고 요약 통계를 생성하는 아웃바운드 어댑터입니다.
 */
@Component
@RequiredArgsConstructor
public class FocusSummaryPersistenceAdapter implements QueryFocusStatisticsPort {

    private final JPAQueryFactory jpaQueryFactory;

    /**
     * 기간 내 사용자의 집중 세션을 조회합니다.
     *
     * @param userId 사용자 ID
     * @param start 조회 시작 시간
     * @param end 조회 종료 시간
     * @return 집중 세션 DTO 목록
     */
    @Override
    public List<FocusSessionDto> findByUserIdAndPeriod(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(Projections.constructor(
                        FocusSessionDto.class,
                        focusSession.id,
                        focusSession.userId,
                        focusSession.startedAt,
                        focusSession.endedAt,
                        focusSession.durationSeconds,
                        focusSession.tag,
                        focusSession.createdAt
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .orderBy(focusSession.startedAt.desc())
                .fetch();
    }

    @Override
    public FocusAggregationDto aggregateByPeriod(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        Long totalCount = jpaQueryFactory
                .select(focusSession.count())
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .fetchOne();

        return new FocusAggregationDto(
                totalCount != null ? totalCount.intValue() : 0,
                sumDailyBucketMinutes(userId, start, end)
        );
    }

    @Override
    public int sumMinutesByDate(Long userId, LocalDate date) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        Integer result = jpaQueryFactory
                .select(flooredDurationMinutes(focusSession))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(
                                date.atStartOfDay(),
                                date.atTime(TimeConstants.END_OF_DAY)
                        )
                )
                .fetchOne();

        return result != null ? result : 0;
    }

    @Override
    public List<TagMinutesDto> aggregateByTag(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;
        Map<FocusTag, Integer> tagMinutes = new EnumMap<>(FocusTag.class);

        jpaQueryFactory
                .select(Projections.constructor(
                        TagMinutesDto.class,
                        focusSession.tag,
                        flooredDurationMinutes(focusSession)
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt), focusSession.tag)
                .fetch()
                .forEach(dto -> tagMinutes.merge(dto.tag(), dto.minutes(), Integer::sum));

        List<TagMinutesDto> result = new ArrayList<>();
        tagMinutes.forEach((tag, minutes) -> result.add(new TagMinutesDto(tag, minutes)));
        return result;
    }

    @Override
    public int countDistinctDays(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        Long count = jpaQueryFactory
                .select(focusSession.startedAt.stringValue().substring(0, 10).countDistinct())
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .fetchOne();

        return count != null ? count.intValue() : 0;
    }

    /**
     * 기간 내 날짜별 집중 분 버킷을 합산해 화면 그래프와 같은 총합 정책을 적용합니다.
     *
     * @param userId 사용자 ID
     * @param start  조회 시작 시간
     * @param end    조회 종료 시간
     * @return 날짜별로 내림 처리한 집중 분 합계
     */
    private int sumDailyBucketMinutes(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(flooredDurationMinutes(focusSession))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt))
                .fetch()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    /**
     * DB별 정수 캐스팅 반올림 차이를 피하기 위해 초 합계를 명시적으로 내림 처리한 분으로 변환합니다.
     *
     * @param focusSession 집중 세션 QueryDSL 엔티티 경로
     * @return 합산된 초를 60으로 나눈 뒤 내림 처리한 분 표현식
     */
    private NumberExpression<Integer> flooredDurationMinutes(QFocusSessionJpaEntity focusSession) {
        return Expressions.numberTemplate(
                Integer.class,
                "floor({0} / {1})",
                focusSession.durationSeconds.sum(),
                TimeConstants.SECONDS_PER_MINUTE
        );
    }
}
