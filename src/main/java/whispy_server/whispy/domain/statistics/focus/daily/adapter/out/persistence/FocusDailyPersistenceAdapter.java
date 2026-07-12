package whispy_server.whispy.domain.statistics.focus.daily.adapter.out.persistence;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import whispy_server.whispy.domain.focussession.model.types.FocusTag;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.DailyFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.DailyTagFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.HourlyFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.HourlyTagFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.MonthlyFocusAggregationDto;
import whispy_server.whispy.domain.statistics.focus.daily.adapter.out.dto.MonthlyTagFocusAggregationDto;
import whispy_server.whispy.domain.focussession.adapter.out.entity.QFocusSessionJpaEntity;
import whispy_server.whispy.domain.statistics.common.constants.TimeConstants;
import whispy_server.whispy.domain.statistics.focus.summary.adapter.out.dto.TagMinutesDto;
import whispy_server.whispy.domain.statistics.shared.adapter.out.dto.focus.FocusSessionDto;
import whispy_server.whispy.domain.statistics.focus.daily.application.port.out.QueryFocusStatisticsPort;

import java.sql.Date;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 집중 일일 통계 영속성 어댑터.
 *
 * QueryDSL을 사용하여 집중 세션 데이터를 조회하고 집계하는 아웃바운드 어댑터입니다.
 */
@Component
@RequiredArgsConstructor
public class FocusDailyPersistenceAdapter implements QueryFocusStatisticsPort {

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
    public List<HourlyFocusAggregationDto> aggregateHourlyMinutes(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(Projections.constructor(
                        HourlyFocusAggregationDto.class,
                        focusSession.startedAt.hour(),
                        flooredDurationMinutes(focusSession)
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(focusSession.startedAt.hour())
                .orderBy(focusSession.startedAt.hour().asc())
                .fetch();
    }

    @Override
    public List<DailyFocusAggregationDto> aggregateDailyMinutes(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(Projections.constructor(
                        DailyFocusAggregationDto.class,
                        Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt),
                        flooredDurationMinutes(focusSession)
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt))
                .orderBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt).asc())
                .fetch();
    }

    @Override
    public List<MonthlyFocusAggregationDto> aggregateMonthlyMinutes(Long userId, int year) {
        LocalDateTime start = LocalDateTime.of(year, 1, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(year, 12, 31, 23, 59, 59);
        Map<Integer, Integer> monthlyMinutes = new TreeMap<>();

        aggregateDailyMinutes(userId, start, end).forEach(dto ->
                monthlyMinutes.merge(dto.date().getMonthValue(), dto.totalMinutes(), Integer::sum)
        );

        List<MonthlyFocusAggregationDto> result = new ArrayList<>();
        monthlyMinutes.forEach((month, totalMinutes) ->
                result.add(new MonthlyFocusAggregationDto(month, totalMinutes))
        );
        return result;
    }

    @Override
    public int getTotalMinutes(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        Integer totalSeconds = jpaQueryFactory
                .select(focusSession.durationSeconds.sum())
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .fetchOne();

        return totalSeconds != null ? totalSeconds / TimeConstants.SECONDS_PER_MINUTE : 0;
    }

    @Override
    public List<TagMinutesDto> aggregateByTag(Long userId, LocalDateTime start, LocalDateTime end) {
        Map<FocusTag, Integer> tagMinutes = new EnumMap<>(FocusTag.class);

        aggregateDailyByTag(userId, start, end).forEach(dto ->
                tagMinutes.merge(dto.tag(), dto.minutes(), Integer::sum)
        );

        List<TagMinutesDto> result = new ArrayList<>();
        tagMinutes.forEach((tag, minutes) -> result.add(new TagMinutesDto(tag, minutes)));
        return result;
    }

    @Override
    public List<HourlyTagFocusAggregationDto> aggregateHourlyByTag(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(Projections.constructor(
                        HourlyTagFocusAggregationDto.class,
                        focusSession.startedAt.hour(),
                        focusSession.tag,
                        flooredDurationMinutes(focusSession)
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(focusSession.startedAt.hour(), focusSession.tag)
                .orderBy(focusSession.startedAt.hour().asc(), focusSession.tag.asc())
                .fetch();
    }

    @Override
    public List<DailyTagFocusAggregationDto> aggregateDailyByTag(Long userId, LocalDateTime start, LocalDateTime end) {
        QFocusSessionJpaEntity focusSession = QFocusSessionJpaEntity.focusSessionJpaEntity;

        return jpaQueryFactory
                .select(Projections.constructor(
                        DailyTagFocusAggregationDto.class,
                        Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt),
                        focusSession.tag,
                        flooredDurationMinutes(focusSession)
                ))
                .from(focusSession)
                .where(
                        focusSession.userId.eq(userId),
                        focusSession.startedAt.between(start, end)
                )
                .groupBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt), focusSession.tag)
                .orderBy(Expressions.dateTemplate(Date.class, "DATE({0})", focusSession.startedAt).asc(), focusSession.tag.asc())
                .fetch();
    }

    @Override
    public List<MonthlyTagFocusAggregationDto> aggregateMonthlyByTag(Long userId, int year) {
        LocalDateTime start = LocalDateTime.of(year, 1, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(year, 12, 31, 23, 59, 59);
        Map<Integer, Map<FocusTag, Integer>> monthlyTagMinutes = new TreeMap<>();

        aggregateDailyByTag(userId, start, end).forEach(dto -> monthlyTagMinutes
                .computeIfAbsent(dto.date().getMonthValue(), ignored -> new EnumMap<>(FocusTag.class))
                .merge(dto.tag(), dto.minutes(), Integer::sum)
        );

        List<MonthlyTagFocusAggregationDto> result = new ArrayList<>();
        monthlyTagMinutes.forEach((month, tagMinutes) -> tagMinutes.forEach((tag, minutes) ->
                result.add(new MonthlyTagFocusAggregationDto(month, tag, minutes))
        ));
        return result;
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
