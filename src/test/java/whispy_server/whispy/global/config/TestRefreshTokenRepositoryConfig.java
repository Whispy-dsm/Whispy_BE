package whispy_server.whispy.global.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.repository.CrudRepository;
import whispy_server.whispy.global.security.jwt.domain.entity.RefreshToken;
import whispy_server.whispy.global.security.jwt.domain.repository.RefreshTokenRepository;

/**
 * 통합 테스트에서 Redis 연결 없이 refresh token 저장 흐름을 검증하기 위한 테스트 설정입니다.
 */
@TestConfiguration
public class TestRefreshTokenRepositoryConfig {

    /**
     * 실제 Redis repository 대신 메모리 기반 repository를 우선 주입합니다.
     *
     * @return 테스트 실행 중 refresh token을 메모리에 보관하는 repository
     */
    @Bean
    @Primary
    public RefreshTokenRepository inMemoryRefreshTokenRepository() {
        return new InMemoryRefreshTokenRepository();
    }

    /**
     * Spring Data Redis 연결 없이 {@link RefreshTokenRepository} 계약을 만족하는 테스트 전용 구현체입니다.
     */
    private static final class InMemoryRefreshTokenRepository implements RefreshTokenRepository {

        private final Map<Long, RefreshToken> tokens = new ConcurrentHashMap<>();

        /**
         * Refresh token을 사용자 식별자 기준으로 저장하거나 교체합니다.
         *
         * @param entity 저장할 refresh token
         * @param <S> 저장 대상 타입
         * @return 저장된 refresh token
         */
        @Override
        public <S extends RefreshToken> S save(S entity) {
            tokens.put(entity.getId(), entity);
            return entity;
        }

        /**
         * 여러 refresh token을 순서대로 저장합니다.
         *
         * @param entities 저장할 refresh token 목록
         * @param <S> 저장 대상 타입
         * @return 저장된 refresh token 목록
         */
        @Override
        public <S extends RefreshToken> Iterable<S> saveAll(Iterable<S> entities) {
            List<S> saved = new ArrayList<>();
            for (S entity : entities) {
                saved.add(save(entity));
            }
            return saved;
        }

        /**
         * 사용자 식별자로 refresh token을 조회합니다.
         *
         * @param id 사용자 식별자
         * @return 저장된 refresh token
         */
        @Override
        public Optional<RefreshToken> findById(Long id) {
            return Optional.ofNullable(tokens.get(id));
        }

        /**
         * 사용자 식별자에 refresh token이 저장되어 있는지 확인합니다.
         *
         * @param id 사용자 식별자
         * @return 저장 여부
         */
        @Override
        public boolean existsById(Long id) {
            return tokens.containsKey(id);
        }

        /**
         * 저장된 모든 refresh token을 반환합니다.
         *
         * @return 저장된 refresh token 목록
         */
        @Override
        public Iterable<RefreshToken> findAll() {
            return Collections.unmodifiableCollection(tokens.values());
        }

        /**
         * 여러 사용자 식별자에 해당하는 refresh token을 반환합니다.
         *
         * @param ids 사용자 식별자 목록
         * @return 조회된 refresh token 목록
         */
        @Override
        public Iterable<RefreshToken> findAllById(Iterable<Long> ids) {
            List<RefreshToken> found = new ArrayList<>();
            for (Long id : ids) {
                findById(id).ifPresent(found::add);
            }
            return found;
        }

        /**
         * 저장된 refresh token 개수를 반환합니다.
         *
         * @return 저장 개수
         */
        @Override
        public long count() {
            return tokens.size();
        }

        /**
         * 사용자 식별자로 refresh token을 삭제합니다.
         *
         * @param id 사용자 식별자
         */
        @Override
        public void deleteById(Long id) {
            tokens.remove(id);
        }

        /**
         * 전달된 refresh token과 같은 사용자 식별자의 값을 삭제합니다.
         *
         * @param entity 삭제할 refresh token
         */
        @Override
        public void delete(RefreshToken entity) {
            deleteById(entity.getId());
        }

        /**
         * 여러 사용자 식별자에 해당하는 refresh token을 삭제합니다.
         *
         * @param ids 사용자 식별자 목록
         */
        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (Long id : ids) {
                deleteById(id);
            }
        }

        /**
         * 여러 refresh token을 삭제합니다.
         *
         * @param entities 삭제할 refresh token 목록
         */
        @Override
        public void deleteAll(Iterable<? extends RefreshToken> entities) {
            for (RefreshToken entity : entities) {
                delete(entity);
            }
        }

        /**
         * 저장된 모든 refresh token을 삭제합니다.
         */
        @Override
        public void deleteAll() {
            tokens.clear();
        }

        /**
         * refresh token 문자열로 저장된 토큰을 조회합니다.
         *
         * @param token 클라이언트가 제시한 refresh token
         * @return 저장된 refresh token
         */
        @Override
        public Optional<RefreshToken> findByToken(String token) {
            return tokens.values().stream()
                    .filter(refreshToken -> refreshToken.getToken().equals(token))
                    .findFirst();
        }
    }
}
