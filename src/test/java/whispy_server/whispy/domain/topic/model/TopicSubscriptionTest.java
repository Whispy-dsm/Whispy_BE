package whispy_server.whispy.domain.topic.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import whispy_server.whispy.domain.topic.model.types.NotificationTopic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 토픽 구독 도메인 모델의 구독 상태 전이를 검증합니다.
 */
@DisplayName("TopicSubscription 테스트")
class TopicSubscriptionTest {

    /**
     * 비활성 구독에 활성화를 요청하면 새 모델이 활성 상태를 가져야 합니다.
     */
    @Test
    @DisplayName("비활성 구독을 활성화할 수 있다")
    void updateSubscriptionChangesFalseToTrue() {
        // given
        TopicSubscription subscription = new TopicSubscription(
                1L,
                "user@example.com",
                NotificationTopic.GENERAL_ANNOUNCEMENT,
                false
        );

        // when
        TopicSubscription updated = subscription.updateSubscription(true);

        // then
        assertTrue(updated.subscribed());
    }

    /**
     * 활성 구독에 비활성화를 요청하면 새 모델이 비활성 상태를 가져야 합니다.
     */
    @Test
    @DisplayName("활성 구독을 비활성화할 수 있다")
    void updateSubscriptionChangesTrueToFalse() {
        // given
        TopicSubscription subscription = new TopicSubscription(
                1L,
                "user@example.com",
                NotificationTopic.GENERAL_ANNOUNCEMENT,
                true
        );

        // when
        TopicSubscription updated = subscription.updateSubscription(false);

        // then
        assertFalse(updated.subscribed());
    }
}
